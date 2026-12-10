/**
 * 按钮组公共逻辑：合并前端/后端按钮、统一字段、按权限与 show 过滤、平铺与「更多」切分。
 * 只处理数据，模板由 HeadActions / TableActions 各自决定，避免两个组件各写一套。
 *
 * 使用方式：组件 mixins: [actionGroup]，并按需覆盖：
 * - HeadActions 覆盖 data().actionPosition = 'head'（文案优先 headText、类型用 btnType）
 * - TableActions 覆盖 props.max=3 / defaultType='text'，并声明必填 row
 */
import { toAction } from '@/utils/actionButton'

export default {
  props: {
    /** 后端下发的按钮（MenuButtonVo）或前端配置按钮 */
    actions: { type: Array, default: () => [] },
    /** 前端专属按钮：与 actions 合并，排在前面（如树形「新增子级」） */
    extraActions: { type: Array, default: () => [] },
    /** 平铺上限，超出收进「更多」；<=0 不折叠 */
    max: { type: Number, default: 0 },
    /** 默认 el-button type（行内用 text，头部按 el-button 默认） */
    defaultType: { type: String, default: '' },
    /** 「更多」文案 */
    moreText: { type: String, default: '更多' },
    /** 自定义字段映射：返回 false 表示丢弃该按钮，返回对象会覆盖默认模型字段 */
    mapButton: { type: Function, default: null }
  },
  data() {
    return {
      /** 按钮位置：'list' 行内（默认）/ 'head' 头部；决定 toAction 的文案与类型回退链 */
      actionPosition: 'list'
    }
  },
  computed: {
    /**
     * 全量按钮：前端 extraActions 在前、后端 actions 在后，按 sortNo 升序。
     * sort 在 ES2019 起稳定，相同 sortNo 保持声明顺序。
     */
    allActions() {
      const merged = this.normalizeActions(this.extraActions).concat(this.normalizeActions(this.actions))
      return merged.sort((a, b) => a.sortNo - b.sortNo)
    },
    /** 平铺显示的按钮（max<=0 时显示全部） */
    shownActions() {
      return this.max > 0 ? this.allActions.slice(0, this.max) : this.allActions
    },
    /** 收进「更多」下拉的按钮（max<=0 时为空） */
    moreActions() {
      return this.max > 0 ? this.allActions.slice(this.max) : []
    }
  },
  methods: {
    /**
     * 把原始按钮定义归一化为统一模型：调用 toAction 做字段映射与权限/show 过滤，
     * 再经可选的 mapButton 二次改写。
     *
     * @param {Array} list 原始按钮数组
     * @returns {Array} 可见的按钮模型数组
     */
    normalizeActions(list) {
      const ctx = {
        position: this.actionPosition,
        defaultType: this.defaultType,
        // 头部组件未声明 row，取到 undefined 后按 null 处理（表示无行上下文）
        row: this.row || null
      }
      return (list || []).map((btn, index) => {
        const model = toAction(btn, { ...ctx, index })
        if (!model) return null
        if (!this.mapButton) return model
        const mapped = this.mapButton(btn, { ...ctx, index, model })
        return mapped === false ? null : { ...model, ...(mapped || {}) }
      }).filter(item => item && item.visible)
    },

    /**
     * 点击按钮：优先执行按钮自身的 onClick(row, raw)，否则 emit('action', raw, row)。
     * 禁用态按钮直接忽略。
     *
     * @param {Object} act 按钮模型
     */
    runActionItem(act) {
      if (!act || act.disabled) return
      const row = this.row || null
      if (act.onClick) return act.onClick(row, act.raw)
      this.$emit('action', act.raw, row)
    },

    /**
     * 「更多」下拉项点击：按下标从 moreActions 中取按钮后交给 runActionItem。
     *
     * @param {Number} index moreActions 中的下标
     */
    runMoreItem(index) {
      this.runActionItem(this.moreActions[index])
    }
  }
}
