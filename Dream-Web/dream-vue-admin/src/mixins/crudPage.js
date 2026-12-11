/**
 * 通用列表页 mixin：统一「取数 / 查询 / 重置 / 刷新 / 删除 / 按钮分派」流程。
 *
 * 使用方式：页面在组件选项上声明 crudConfig，再 mixins: [crudPageMixin]。
 *   crudConfig: {
 *     api: { page?, list?, delete?, deleteBatch? },  // 接口方法，必填项按 mode 决定
 *     pageKey: 'sys:user',       // 传给后端的页面标识，用于下发页面按钮
 *     mode: CRUD_MODES.PAGE,     // page=分页 / list=非分页树表
 *     defaultQuery: {},          // 查询条件默认值，对象或返回对象的函数
 *     idKey: 'id',               // 主键字段名
 *     nameKey: 'name',           // 名称字段名，用于删除确认文案
 *     tableRef: 'table',         // DynamicTable 的 ref
 *     deleteSuccessMessage / batchDeleteSuccessMessage: '删除成功'
 *   }
 *
 * 业务差异通过覆写以下具名方法实现（mixin 均提供默认实现，不覆写也能工作）：
 *   crudDefaultQuery / crudBuildParams / crudCleanQuery / crudPagePayload
 *   crudResolveRows / crudResolveActions / crudTransform / crudNormalize
 *   crudCustomAction / crudDeletePayload / crudBeforeDelete / crudBeforeBatchDelete
 *   crudAfterDelete / crudDeleteConfirmText / crudBatchDeleteConfirmText
 *
 * 设计约定：mixin 只处理通用流程，业务特有的按钮落地（crudAdd/crudEdit/crudView）
 * 默认 emit('action')，由页面同名方法覆写；自定义按钮走 crudCustomAction。
 */
import { cleanParams } from '@/utils'
import { ACTION_CLICKS, BUTTON_POSITIONS, CRUD_MODES } from '@/config'

/** 主键字段默认名 */
const DEFAULT_ID_KEY = 'id'
/** 名称字段默认名（删除确认文案取此字段） */
const DEFAULT_NAME_KEY = 'name'
/** DynamicTable 组件默认 ref */
const DEFAULT_TABLE_REF = 'table'
/** 单条删除成功默认提示 */
const DEFAULT_DELETE_MESSAGE = '删除成功'
/** 批量删除成功默认提示 */
const DEFAULT_BATCH_DELETE_MESSAGE = '删除成功'

/**
 * 按钮宽度预设（px）：按文案字数选，含图标与左右内边距。
 * 1 字≈72、2 字≈92（BaseButton 默认）、3 字≈100、4 字≈108、5 字≈124。
 */
export const BUTTON_WIDTHS = Object.freeze({
  auto: 'auto',
  one: 72,
  two: 92,
  three: 100,
  four: 108,
  five: 124
})

/**
 * 页面按钮组共享属性预设：直接 v-bind 到 HeadActions / BaseButton，
 * 即可让整组按钮等宽；页面也可在 data.actionButtonProps 里覆盖。
 * 行内 TableActions 固定按内容自适应，不做等宽绑定。
 */
export const ACTION_BUTTON_PRESETS = Object.freeze({
  /** 按内容自适应 */
  auto: Object.freeze({ size: 'small', width: BUTTON_WIDTHS.auto }),
  /** 2 字 */
  sm: Object.freeze({ size: 'small', width: BUTTON_WIDTHS.two }),
  /** 3 字 */
  md: Object.freeze({ size: 'small', width: BUTTON_WIDTHS.three }),
  /** 4 字（默认） */
  lg: Object.freeze({ size: 'small', width: BUTTON_WIDTHS.four }),
  /** 5 字 */
  xl: Object.freeze({ size: 'small', width: BUTTON_WIDTHS.five })
})

/**
 * 内置按钮分派表：click 值 -> 执行函数。
 * 函数参数为 (vm, ctx)，ctx = { btn, row, selection }。
 */
const DEFAULT_ACTIONS = {
  [ACTION_CLICKS.ADD]: (vm, ctx) => vm.crudAdd(ctx),
  [ACTION_CLICKS.EDIT]: (vm, ctx) => vm.crudEdit(ctx),
  [ACTION_CLICKS.VIEW]: (vm, ctx) => vm.crudView(ctx),
  [ACTION_CLICKS.DEL]: (vm, ctx) => (ctx.row ? vm.crudDelete(ctx.row) : vm.crudDeleteBatch(ctx.selection || []))
}

/** 读取页面声明的 crudConfig（未声明时返回空对象，保证所有方法都有安全默认值） */
const configOf = vm => vm.$options.crudConfig || {}

export default {
  data() {
    return {
      /** 后端下发的页面按钮（已按权限过滤），供 crudHeadActions 与表格行按钮使用 */
      actions: [],
      /** 当前查询条件，由 crudDefaultQuery() 初始化；页面 v-model 直接绑定此对象 */
      query: this.crudDefaultQuery(),
      /** 按钮组共享属性（默认 4 字宽 108），页面 data 里可覆盖为其它预设 */
      actionButtonProps: ACTION_BUTTON_PRESETS.lg
    }
  },
  computed: {
    /** 页面头部按钮：过滤掉仅用于操作列的按钮（buttonPosition='list'） */
    crudHeadActions() {
      return this.actions.filter(btn => btn.buttonPosition !== BUTTON_POSITIONS.LIST)
    }
  },
  methods: {
    /**
     * 初始化查询条件。crudConfig.defaultQuery 支持对象或依赖页面 data 的函数。
     *
     * @returns {Object} 查询条件对象（每次返回新对象，避免重置时共享引用）
     */
    crudDefaultQuery() {
      const value = configOf(this).defaultQuery || {}
      return typeof value === 'function' ? value.call(this) : { ...value }
    },

    /**
     * DynamicTable 的 fetch-data 入口：按 mode 调 page/list 接口，统一附加 pageKey 并规范响应结构。
     *
     * @param {Object} params 表格传入的分页参数（curPage / rowNum 等）
     * @returns {Promise} resolve 为 { ...res, data: { records } }（分页）或 { ...res, data }（非分页）
     */
    crudFetch(params) {
      const config = configOf(this)
      const body = this.crudBuildParams(params)
      const request = config.mode === CRUD_MODES.LIST
        ? config.api.list(body, config.pageKey)
        : config.api.page(this.crudPagePayload(body, config.pageKey))
      return request.then(res => this.crudNormalize(res))
    },

    /**
     * 分页请求体拼装：默认把 pageKey 合并进请求体。
     *
     * @param {Object} body  通用请求体
     * @param {String} key   页面标识
     * @returns {Object} 分页接口入参
     */
    crudPagePayload(body, key) {
      return key ? { ...(body || {}), pageKey: key } : body
    },

    /**
     * 统一整理响应：抽出页面按钮与列表数据，再交给 crudTransform 转换，返回表格期望的结构。
     *
     * @param {Object} res 接口原始响应
     * @returns {Object} 规范后的响应
     */
    crudNormalize(res) {
      this.actions = this.crudResolveActions(res)
      const rows = this.crudTransform(this.crudResolveRows(res))
      return configOf(this).mode === CRUD_MODES.LIST
        ? { ...res, data: rows }
        : { ...res, data: { ...(res.data || {}), records: rows } }
    },

    /**
     * 从响应中取出列表数据：分页取 data.records，非分页取 data。
     *
     * @param {Object} res 接口原始响应
     * @returns {Array} 行数据数组
     */
    crudResolveRows(res) {
      return configOf(this).mode === CRUD_MODES.LIST
        ? (res.data || [])
        : ((res.data && res.data.records) || [])
    },

    /**
     * 从响应中取出页面按钮，后端未下发时返回空数组。
     *
     * @param {Object} res 接口原始响应
     * @returns {Array} 按钮定义数组
     */
    crudResolveActions(res) {
      return res.actions || []
    },

    /**
     * 行数据转换钩子：在交给表格前处理，例如按 sort_no 排序、扁平数据转树、补展示字段。
     *
     * @param {Array} rows 原始行数据
     * @returns {Array} 转换后的行数据
     */
    crudTransform(rows) {
      return rows
    },

    /**
     * 请求参数转换钩子：处理树表、时间范围等特殊查询条件。
     *
     * @param {Object} params 表格传入的参数
     * @returns {Object} 最终请求体
     */
    crudBuildParams(params) {
      return params
    },

    /**
     * 查询条件清理钩子：默认用 cleanParams 去空值，页面可覆写以转换 SearchForm 字段结构。
     *
     * @param {Object} query 查询条件
     * @returns {Object} 清理后的条件
     */
    crudCleanQuery(query) {
      return cleanParams(query)
    },

    /**
     * 触发查询：把条件交给 DynamicTable 的 search 方法。
     *
     * @param {Object} [params] 查询条件，省略时使用当前 query
     */
    crudSearch(params) {
      const target = params === undefined ? this.query : params
      const instance = this.$refs[configOf(this).tableRef || DEFAULT_TABLE_REF]
      if (instance && instance.search) instance.search(this.crudCleanQuery(target))
    },

    /** 恢复默认查询条件并重新查询 */
    crudReset() {
      this.query = this.crudDefaultQuery()
      this.crudSearch(this.query)
    },

    /** 按当前筛选值刷新表格，保持分页与排序 */
    crudRefresh() {
      const instance = this.$refs[configOf(this).tableRef || DEFAULT_TABLE_REF]
      if (instance && instance.refresh) instance.refresh(this.crudCleanQuery(this.query))
    },

    /**
     * 自定义按钮分发钩子：返回 false 表示交给内置动作；其它返回值表示页面已处理。
     *
     * @param {Object} btn       按钮定义
     * @param {Object} row       当前行（行内按钮）或 null
     * @param {Array}  selection 表格选中行
     * @returns {Boolean|*} 是否由页面处理
     */
    crudCustomAction() {
      return false
    },

    /**
     * 统一按钮事件入口：自定义钩子 -> 内置动作 -> emit('action') 兜底。
     *
     * @param {Object} btn       按钮定义（含 click）
     * @param {Object} row       当前行或 null
     * @param {Array}  selection 表格选中行
     */
    crudRunAction(btn, row, selection) {
      const ctx = { btn, row, selection }
      const customResult = this.crudCustomAction(btn, row, selection)
      if (customResult !== false) return customResult
      const builtIn = DEFAULT_ACTIONS[btn.click]
      if (builtIn) return builtIn(this, ctx)
      if (this.$emit) this.$emit('action', ctx)
    },

    /**
     * 内置「新增」动作：默认抛出事件，页面通常覆写为打开弹窗。
     *
     * @param {Object} ctx 动作上下文
     */
    crudAdd(ctx) {
      if (this.$emit) this.$emit('action', { ...ctx, click: ACTION_CLICKS.ADD })
    },

    /**
     * 内置「编辑」动作：默认抛出事件，页面通常覆写为打开弹窗。
     *
     * @param {Object} ctx 动作上下文（含 row）
     */
    crudEdit(ctx) {
      if (this.$emit) this.$emit('action', { ...ctx, click: ACTION_CLICKS.EDIT })
    },

    /**
     * 内置「查看」动作：默认抛出事件，页面通常覆写为打开弹窗。
     *
     * @param {Object} ctx 动作上下文（含 row）
     */
    crudView(ctx) {
      if (this.$emit) this.$emit('action', { ...ctx, click: ACTION_CLICKS.VIEW })
    },

    /**
     * 删除请求载荷转换钩子：把 id 转成接口需要的结构（id / { id } / { ids } 等）。
     *
     * @param {String} id 主键值
     * @returns {*} 删除接口入参
     */
    crudDeletePayload(id) {
      return id
    },

    /**
     * 单条删除前置钩子，在确认后、请求前执行；返回 Promise 时等待完成后再发请求。
     *
     * @param {Object} row 待删除行
     */
    crudBeforeDelete() {
      return null
    },

    /**
     * 批量删除前置钩子，参数依次为 id 数组和原始行数据。
     *
     * @param {Array} ids  主键数组
     * @param {Array} rows 原始行数据
     */
    crudBeforeBatchDelete() {
      return null
    },

    /**
     * 删除成功后置钩子（在统一刷新之前调用），例如刷新菜单动态路由。
     *
     * @param {Array} rows 已删除的行
     */
    crudAfterDelete() {},

    /**
     * 单条删除确认文案。
     *
     * @param {Object} row 待删除行
     * @returns {String} 确认提示文本
     */
    crudDeleteConfirmText(row) {
      const name = row && row[configOf(this).nameKey || DEFAULT_NAME_KEY]
      return `确定删除${name ? `「${name}」` : '该记录'}吗？`
    },

    /**
     * 批量删除确认文案。
     *
     * @param {Array} ids 主键数组
     * @returns {String} 确认提示文本
     */
    crudBatchDeleteConfirmText(ids) {
      return `确定删除选中的 ${ids.length} 条记录吗？`
    },

    /**
     * 单条删除：确认 -> 前置处理 -> 请求 -> 成功提示 -> 后置处理 -> 刷新。
     * 用户取消或任一环节失败时静默结束，不打断页面。
     *
     * @param {Object} row 待删除行
     * @returns {Promise}
     */
    crudDelete(row) {
      const config = configOf(this)
      const idKey = config.idKey || DEFAULT_ID_KEY
      return this.$confirm(this.crudDeleteConfirmText(row), '提示', { type: 'warning' })
        .then(() => this.crudBeforeDelete(row))
        .then(() => config.api.delete(this.crudDeletePayload(row[idKey])))
        .then(() => {
          this.$message.success(config.deleteSuccessMessage || DEFAULT_DELETE_MESSAGE)
          this.crudAfterDelete([row])
          this.crudRefresh()
        })
        .catch(() => {})
    },

    /**
     * 批量删除：同时接受行对象数组或 id 数组，空选择不发起请求。
     *
     * @param {Array} rows 选中行或 id 数组
     * @returns {Promise}
     */
    crudDeleteBatch(rows = []) {
      if (!rows.length) return Promise.resolve()
      const config = configOf(this)
      const idKey = config.idKey || DEFAULT_ID_KEY
      const ids = rows.map(item => (item && typeof item === 'object' ? item[idKey] : item))
      return this.$confirm(this.crudBatchDeleteConfirmText(ids), '提示', { type: 'warning' })
        .then(() => this.crudBeforeBatchDelete(ids, rows))
        .then(() => config.api.deleteBatch(ids))
        .then(() => {
          this.$message.success(config.batchDeleteSuccessMessage || DEFAULT_BATCH_DELETE_MESSAGE)
          this.crudAfterDelete(rows)
          this.crudRefresh()
        })
        .catch(() => {})
    }
  }
}
