<template>
  <!-- 字典标签：根据 dictCode + value 渲染带颜色的 el-tag -->
  <el-tag
    v-if="label !== ''"
    :size="size"
    :effect="effect"
    :type="tagType"
    :style="tagStyle"
    :disable-transitions="true"
  >{{ label }}</el-tag>
  <span v-else>-</span>
</template>

<script>
import { normalizeDictColor } from '@/utils/dictColor'

/**
 * 字典标签。用法：
 *   <DictTag :value="row.status" dict-code="sys_enable_status" />
 * dictStyle 优先映射 el-tag type（success/info/warning/danger，primary 为默认样式）；
 * 未配置 dictStyle 时使用 dictColor 的 #RRGGBB 作为自定义底色，历史颜色名自动归一化。
 */
const TAG_TYPES = ['success', 'info', 'warning', 'danger']
const STYLE_TYPES = ['primary', ...TAG_TYPES]

export default {
  name: 'DictTag',
  props: {
    /** 字典值 */
    value: { type: [String, Number], default: '' },
    /** 字典编码 */
    dictCode: { type: String, required: true },
    /** el-tag 尺寸 */
    size: { type: String, default: 'small' },
    /** el-tag 主题 */
    effect: { type: String, default: 'light' }
  },
  data() {
    return {
      /** 字典项列表（从 dict store 加载） */
      items: []
    }
  },
  computed: {
    /** 当前值对应的字典项（按字符串比较，兼容数字/字符串混用） */
    item() {
      return this.items.find(d => String(d.dictValue) === String(this.value)) || null
    },
    /** 字典标签文案 */
    label() {
      return this.item ? this.item.dictLabel : ''
    },
    /** 语义样式：优先决定 el-tag type */
    dictStyle() {
      return this.item && this.item.dictStyle
        ? String(this.item.dictStyle).trim().toLowerCase()
        : ''
    },
    /** el-tag type：只接受标签支持的语义类型，primary/text 使用默认标签样式 */
    tagType() {
      return TAG_TYPES.includes(this.dictStyle) ? this.dictStyle : ''
    },
    /** 自定义底色：仅在未配置合法 dictStyle 时启用 */
    tagStyle() {
      if (!this.item || STYLE_TYPES.includes(this.dictStyle)) return {}
      const hex = normalizeDictColor(this.item.dictColor)
      return hex ? { backgroundColor: hex, borderColor: hex, color: '#fff' } : {}
    }
  },
  watch: {
    /** 字典编码变化时重新加载 */
    dictCode: {
      immediate: true,
      handler() { this.load() }
    },
    /** 值变化时重新加载（确保字典项已就位） */
    value() { this.load() }
  },
  methods: {
    /** 加载字典项（走 dict/loadDict 缓存） */
    async load() {
      const list = await this.$store.dispatch('dict/loadDict', this.dictCode)
      if (list && this.items !== list) this.items = list
    }
  }
}
</script>