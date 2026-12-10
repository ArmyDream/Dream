<script>
import { hasPermission } from '@/utils/permission'

/**
 * BaseButton —— 满足 el-button 全部特性，并自带「等宽 / 气泡提示 / 权限控制」等常用默认。
 *
 * 开箱即用（业务零 CSS）：
 *   默认固定宽度 92px ≈ 2 个汉字 + 1 个图标 + 左右内边距，整组按钮天然等宽；
 *   纯图标按钮（无默认插槽内容，如 circle）自动跳过默认宽度，保持原生尺寸；
 *   相邻按钮 margin-left 内置清零，间距只由容器 gap 决定；
 *   内置 tip 气泡，禁用按钮也能提示，业务不必再套 el-tooltip + span；
 *   permission 内置权限控制（组件级 v-if，无权限时不渲染），推荐代替 v-permission 指令。
 *
 * 灵活覆盖（均为组件属性，不写业务 CSS）：
 *   <BaseButton width="108">新增根级</BaseButton>          长文案加大宽度
 *   <BaseButton width="auto">新增根组织</BaseButton>      关闭固定宽度，回到原生按内容撑开
 *   <BaseButton min-width="120">保存</BaseButton>         只约束下限
 *   <BaseButton tip="未修改或暂无权限">保存</BaseButton>     内置气泡
 *   <BaseButton permission="sys:user:add">新增</BaseButton> 无权限时不渲染
 *   整组改宽度推荐一次 v-bind 共享属性对象，见 dept/index.vue 的 actionButtonProps
 *
 * 其余全部透传 el-button：type / size / icon / loading / disabled / plain / round /
 * circle / native-type / autofocus 以及 click 等所有事件、默认插槽。
 * class / style 无论是否传 tip 始终作用在 el-button 上，行为一致。
 * el-tooltip 专属属性通过透传白名单配置：effect / transition / visible-arrow /
 * popper-class / popper-options / enterable / hide-after / open-delay / placement /
 * content（显式 props tip / tipPlacement / tipDelay 优先级更高）。
 */

/** 默认固定宽度（px）：约 2 个汉字 + 1 个图标 + 左右内边距，兼容默认与 small 尺寸 */
const DEFAULT_WIDTH = 92

/** 透传给 el-tooltip 的属性白名单（其余 $attrs 全部给 el-button） */
const TOOLTIP_PROP_KEYS = [
  'effect', 'content', 'placement', 'transition', 'visibleArrow',
  'popperClass', 'popperOptions', 'enterable', 'hideAfter', 'openDelay'
]

export default {
  name: 'BaseButton',
  inheritAttrs: false,
  props: {
    /** 固定宽度：默认 92px（2 字 + 图标，仅在有文字内容时生效）；数字自动补 px，也可传 '120px' / '50%'；'auto' / 'none' / null 关闭 */
    width: { type: [String, Number], default: undefined },
    /** 最小宽度：与 width 同规则，可与固定宽度叠加 */
    minWidth: { type: [String, Number], default: undefined },
    /** 内置 el-tooltip 文案；为空且未透传 content 时不渲染 tooltip */
    tip: { type: String, default: '' },
    /** tooltip 位置；未显式传时回退到透传 placement，再回退 top */
    tipPlacement: { type: String, default: '' },
    /** tooltip 延迟（毫秒）；未显式传时回退到透传 openDelay，再回退 300 */
    tipDelay: { type: Number, default: undefined },
    /** 权限标识（同 v-permission 规则）：无权限时整个组件不渲染，避免外部指令移除根 DOM 后 tooltip 实例残留 */
    permission: { type: [String, Array], default: '' }
  },
  computed: {
    /** 实际生效宽度：未显式传 width 时取默认等宽 */
    resolvedWidth() {
      return this.width === undefined ? DEFAULT_WIDTH : this.width
    },
    /** 默认插槽是否有可见文字内容（决定默认宽度是否生效，纯图标按钮跳过） */
    hasContent() {
      const nodes = this.$slots.default || []
      return nodes.some(node => {
        if (node.tag) return true
        return node.text !== undefined && String(node.text).trim() !== ''
      })
    },
    /** 从 $attrs 分流出的 el-tooltip 专属属性 */
    tooltipProps() {
      const props = {}
      TOOLTIP_PROP_KEYS.forEach(key => {
        const value = this.$attrs[key]
        if (value !== undefined) props[key] = value
      })
      return props
    },
    /** 剔除 tooltip 专属属性后的 $attrs，透传给 el-button */
    buttonAttrs() {
      const attrs = {}
      Object.keys(this.$attrs).forEach(key => {
        if (!TOOLTIP_PROP_KEYS.includes(key)) attrs[key] = this.$attrs[key]
      })
      return attrs
    },
    /**
     * 按钮内联样式：
     * - width 为 'auto' / 'none' / null 时不输出宽度，回到 el-button 原生行为
     * - 默认宽度仅在按钮有文字内容时生效，纯图标按钮保持原生尺寸；显式传 width 始终生效
     * - marginLeft 统一清零，避免 Element 的 `.el-button + .el-button` 与容器 gap 叠加
     */
    buttonStyle() {
      const toCss = value => {
        if (value === undefined || value === null || value === '' || value === false) return undefined
        if (value === 'auto' || value === 'none') return 'auto'
        return typeof value === 'number' ? `${value}px` : String(value)
      }
      const style = { marginLeft: 0 }
      const width = toCss(this.resolvedWidth)
      const isDefaultWidth = this.width === undefined
      if (width && width !== 'auto' && !(isDefaultWidth && !this.hasContent)) style.width = width
      const minWidth = toCss(this.minWidth)
      if (minWidth && minWidth !== 'auto') style.minWidth = minWidth
      return style
    }
  },
  render(h) {
    // 权限控制：组件级 v-if，无权限时整体不渲染（含 tooltip）
    if (this.permission && !hasPermission(this.permission)) return h()

    // 父级传入的 class / style 统一合并到 el-button 上，与是否包裹 tooltip 无关
    const data = this.$vnode && this.$vnode.data ? this.$vnode.data : {}
    const cls = [data.staticClass, data.class]
    const rawStyle = data.style
    const parentStyle = Array.isArray(rawStyle)
      ? Object.assign({}, ...rawStyle)
      : (rawStyle && typeof rawStyle === 'object' ? rawStyle : {})
    const style = Object.assign({}, parentStyle, this.buttonStyle)

    const button = h('el-button', {
      attrs: this.buttonAttrs,
      on: this.$listeners,
      class: cls,
      style
    }, this.$slots.default)

    // 显式 props 优先于透传属性：tip > content，tipPlacement > placement，tipDelay > openDelay
    const tipContent = this.tip || this.tooltipProps.content
    if (tipContent) {
      return h('el-tooltip', {
        props: {
          ...this.tooltipProps,
          content: tipContent,
          placement: this.tipPlacement || this.tooltipProps.placement || 'top',
          openDelay: this.tipDelay !== undefined
            ? this.tipDelay
            : (this.tooltipProps.openDelay !== undefined ? this.tooltipProps.openDelay : 300)
        }
      }, [button])
    }
    return button
  }
}
</script>
