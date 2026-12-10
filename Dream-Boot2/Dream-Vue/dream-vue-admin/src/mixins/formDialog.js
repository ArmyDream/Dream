/**
 * 通用表单弹窗 mixin：统一「打开 / 重置 / 校验 / 提交 / 标题 / 字段显隐与可编辑」流程，
 * 只提供流程与状态，字段定义、默认值、联动逻辑仍留在业务弹窗。
 *
 * 使用方式：页面在组件选项上声明 dialogConfig，再 mixins: [formDialogMixin]。
 *   dialogConfig: {
 *     entityName: '菜单',                // 标题里的实体名
 *     api: { add, update, detail },      // 新增、编辑、详情接口
 *     modeConfig: {                     // 审核、审批等业务模式的界面文案与提交接口
 *       audit: { title, confirmText, successMessage, submit }
 *     },
 *     fields: [...],                     // 字段定义，支持 visible / editable / required / onChange
 *     idKey: 'id',                       // 详情接口取主键用的字段名
 *     formRef: 'form',                   // el-form 的 ref
 *     successMessage / successEvent      // 通用成功提示与事件名
 *   }
 *
 * 两种驱动方式：
 *   1. 受控（推荐）：父页面用 :visible.sync + mode/title/record/parent 控制
 *   2. 非受控：直接调用 dialogOpen({ mode, record, parent })
 *
 * title 为父页面传入的自定义标题（如「重置密码」），留空则自动按模式生成「新增/编辑/查看 + entityName」。
 *
 * 业务差异通过覆写以下具名方法实现（mixin 均提供默认实现）：
 *   dialogDefaultForm / dialogAfterOpen / dialogBuildPayload
 */
import { DIALOG_MODES } from '@/config'
import { canEdit, canShow, buildRules } from '@/utils/formAccess'

/** 主键字段默认名（详情接口入参取此字段） */
const DEFAULT_ID_KEY = 'id'
/** 标题实体名默认值 */
const DEFAULT_ENTITY_NAME = '记录'
/** el-form 组件默认 ref */
const DEFAULT_FORM_REF = 'form'
/** 提交成功默认提示 */
const DEFAULT_SUCCESS_MESSAGE = '操作成功'
/** 提交成功默认事件名 */
const DEFAULT_SUCCESS_EVENT = 'success'
/** 默认确认按钮文案 */
const DEFAULT_CONFIRM_TEXT = '确 定'

/** 读取页面声明的 dialogConfig（未声明时返回空对象） */
const configOf = vm => vm.$options.dialogConfig || {}

export default {
  /**
   * 受控模式的入参：
   * - visible 不传 -> 使用内部 innerVisible，非受控
   * - visible 传入 -> 完全由父页面 .sync 控制
   * - record 与 parent 语义分开：record 是编辑/查看的行，parent 是新增时的父节点
   */
  props: {
    /** 弹窗显示状态（受控） */
    visible: { type: Boolean, default: undefined },
    /** 弹窗模式：add / edit / view */
    mode: { type: String, default: '' },
    /**
     * 自定义标题（受控，由父级通过 dialogs.form.title 传入）。
     * 留空时由 dialogTitle 按模式 + entityName 生成「新增/编辑/查看Xxx」。
     */
    title: { type: String, default: '' },
    /** 编辑 / 查看的当前行 */
    record: { type: Object, default: null },
    /** 新增时的父节点（树形业务用） */
    parent: { type: Object, default: null }
  },
  data() {
    return {
      /** 非受控模式下的显示状态 */
      innerVisible: false,
      /** 当前弹窗模式（add / edit / view） */
      dialogMode: DIALOG_MODES.ADD,
      /** 表单数据，由 dialogDefaultForm 或详情接口填充 */
      dialogForm: {},
      /** 提交中标记，绑定按钮 loading */
      dialogSubmitting: false
    }
  },
  computed: {
    /**
     * 弹窗显示状态（读写双向）：
     * get 受控时取 props.visible，否则取 innerVisible；
     * set 同步内部状态，受控时再 emit('update:visible') 回写父级。
     */
    dialogVisible: {
      get() {
        return this.visible === undefined ? this.innerVisible : this.visible
      },
      set(value) {
        this.innerVisible = value
        if (this.visible !== undefined) this.$emit('update:visible', value)
      }
    },
    /** 字段定义，来自 dialogConfig.fields */
    dialogFields() {
      return configOf(this).fields || []
    },
    /** 当前业务模式配置；审核、审批等模式必须显式声明 submit，避免误走编辑接口 */
    dialogModeConfig() {
      const modeConfig = configOf(this).modeConfig || {}
      return modeConfig[this.dialogMode] || {}
    },
    /** 标题优先级：父级自定义 > 模式配置 > 按新增/编辑/查看生成 */
    dialogTitle() {
      if (this.title) return this.title
      if (this.dialogModeConfig.title) return this.dialogModeConfig.title
      const entityName = configOf(this).entityName || DEFAULT_ENTITY_NAME
      if (this.dialogMode === DIALOG_MODES.VIEW) return `查看${entityName}`
      return this.dialogMode === DIALOG_MODES.ADD ? `新增${entityName}` : `编辑${entityName}`
    },
    /** 确认按钮文案：业务模式可覆盖，新增/编辑使用通用默认值 */
    dialogConfirmText() {
      return this.dialogModeConfig.confirmText || DEFAULT_CONFIRM_TEXT
    },
    /** 当前模式下需要渲染的字段（按字段的 visible(mode, model) 过滤） */
    dialogVisibleFields() {
      return this.dialogFields.filter(field => canShow(field, this.dialogMode, this.dialogForm))
    },
    /** 校验规则：按当前模式与表单数据生成，查看态与只读字段不生成规则 */
    dialogRules() {
      return buildRules(this.dialogFields, this.dialogMode, this.dialogForm)
    }
  },
  watch: {
    /**
     * 受控模式：父级把 visible 置 true 时，按传入的 mode/record/parent 打开弹窗。
     *
     * @param {Boolean} value 新的显示状态
     */
    visible(value) {
      if (this.visible === undefined) return
      if (!value) return
      // 父级常同时替换 visible/mode/record，等本轮属性同步后再读取，避免沿用上一次模式。
      this.$nextTick(() => {
        if (!this.visible) return
        this.dialogOpen({ mode: this.mode || DIALOG_MODES.ADD, record: this.record, parent: this.parent })
      })
    }
  },
  methods: {
    /**
     * 新增表单默认值钩子，仅新增模式调用。
     *
     * @param {Object} ctx 上下文 { record, parent }
     * @returns {Object} 表单初始值
     */
    dialogDefaultForm() {
      return {}
    },

    /**
     * 表单数据准备完成后调用（新增取默认值 / 编辑取详情之后），
     * 用于加载下拉候选、字段联动初始化等。
     *
     * @param {Object} form 当前表单对象
     * @param {String} mode 弹窗模式
     * @param {Object} ctx  上下文 { record, parent }
     */
    dialogAfterOpen() {},

    /**
     * 字段是否可编辑（模板使用，与校验规则同一判定）。
     *
     * @param {String} prop 字段名
     * @returns {Boolean}
     */
    dialogEditable(prop) {
      const field = this.dialogFields.find(item => item.prop === prop)
      return field ? canEdit(field, this.dialogMode, this.dialogForm) : false
    },

    /**
     * 打开弹窗：新增直接用默认值；编辑/查看先请求详情再填充，最后统一做打开后处理。
     *
     * @param {Object} ctx
     * @param {String} [ctx.mode]    add / edit / view
     * @param {Object} [ctx.record]  编辑 / 查看的当前行
     * @param {Object} [ctx.parent]  新增时的父节点
     */
    dialogOpen({ mode = DIALOG_MODES.ADD, record = null, parent = null } = {}) {
      this.dialogMode = mode
      this.dialogVisible = true
      const ctx = { record, parent }
      if (mode === DIALOG_MODES.ADD) {
        this.dialogForm = { ...this.dialogDefaultForm(ctx) }
        this.dialogAfterOpen(this.dialogForm, mode, ctx)
        this.dialogClearValidate()
      } else {
        this.dialogLoadDetail(record).then(data => {
          this.dialogForm = { ...(data || {}) }
          this.dialogAfterOpen(this.dialogForm, mode, ctx)
          this.dialogClearValidate()
        }).catch(() => {})
      }
    },

    /** 下一帧清空 el-form 的校验提示，避免上一轮的残留红字 */
    dialogClearValidate() {
      this.$nextTick(() => {
        const instance = this.$refs[configOf(this).formRef || DEFAULT_FORM_REF]
        if (instance && instance.clearValidate) instance.clearValidate()
      })
    },

    /**
     * 加载详情数据：编辑/查看共用 dialogConfig.api.detail，以 record[idKey] 为入参。
     * 未配置 detail 或没有 record 时返回空对象。
     *
     * @param {Object} record 当前行
     * @returns {Promise<Object>} 表单数据
     */
    dialogLoadDetail(record) {
      const config = configOf(this)
      if (!config.api || !config.api.detail || !record) return Promise.resolve({})
      return config.api.detail(record[config.idKey || DEFAULT_ID_KEY]).then(res => res.data)
    },

    /** 校验表单，通过后提交；取不到 el-form 实例时直接提交 */
    dialogValidate() {
      const instance = this.$refs[configOf(this).formRef || DEFAULT_FORM_REF]
      if (!instance || !instance.validate) return this.dialogSubmit()
      instance.validate(valid => {
        if (valid) this.dialogSubmit()
      })
    },

    /**
     * 提交载荷转换钩子：裁剪或转换表单数据，避免隐藏字段/只读字段进入请求。
     *
     * @param {String} mode     弹窗模式
     * @param {Object} formData 表单数据副本
     * @returns {Object} 最终请求体
     */
    dialogBuildPayload(mode, formData) {
      return formData
    },

    /**
     * 提交：按模式调用 dialogConfig.api.add / update，成功后提示、关闭、emit。
     * 失败静默处理，loading 在 finally 中复位。
     *
     * @returns {Promise}
     */
    dialogSubmit() {
      const config = configOf(this)
      const payload = this.dialogBuildPayload(this.dialogMode, { ...this.dialogForm })
      const modeConfig = this.dialogModeConfig
      let task
      if (this.dialogMode === DIALOG_MODES.ADD) {
        task = config.api.add(payload)
      } else if (this.dialogMode === DIALOG_MODES.EDIT) {
        task = config.api.update(payload)
      } else if (typeof modeConfig.submit === 'function') {
        task = modeConfig.submit(payload)
      } else {
        this.$message.error(`弹窗模式「${this.dialogMode}」未配置提交接口`)
        return Promise.resolve()
      }
      this.dialogSubmitting = true
      return task.then(() => {
        this.$message.success(modeConfig.successMessage || config.successMessage || DEFAULT_SUCCESS_MESSAGE)
        this.dialogVisible = false
        this.$emit(config.successEvent || DEFAULT_SUCCESS_EVENT)
      }).catch(() => {}).finally(() => {
        this.dialogSubmitting = false
      })
    },

    /**
     * 字段变化统一入口：调用字段自身声明的 onChange(value, model, vm)。
     * 联动规则写在 dialogConfig.fields 里，mixin 不内置任何业务联动。
     *
     * @param {Object} field 字段定义
     * @param {*}      value 新值
     */
    handleFieldChange(field, value) {
      if (field && typeof field.onChange === 'function') {
        field.onChange.call(this, value, this.dialogForm, this)
      }
    }
  }
}
