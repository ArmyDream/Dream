<template>
  <!--
    详情展示：el-descriptions 配置式包装，适合弹窗/抽屉里的只读信息展示。
    - items 支持的配置项：
      { label, prop, slot, span, dictType, formatter, copy, pre, preMaxHeight,
        tooltip, clickable, visible, labelStyle, contentStyle, labelClassName, contentClassName }
      * prop 取 data 里的值；slot 用自定义插槽渲染（作用域暴露 item / data）
      * span 占几列（column=2 时满行为 2）
      * dictType 字典翻译成 DictTag 彩色标签（空值不渲染标签，回退文本）
      * formatter(value, data) 自定义展示文本
      * copy=true 值旁显示复制图标；pre=true 多行文本等宽排版（JSON/堆栈/参数等），
        preMaxHeight(px) 控制滚动高度（默认 200）
      * tooltip=true 悬浮显示完整值，适合长 URI / 长类名
      * clickable=true 值渲染为主题色链接，点击 emit('item-click', item, data) 由业务处理
      * visible 控制展示：false 隐藏，或 (value, data)=>Boolean 动态显隐
    - 组件级：column / border / size / direction / title / loading / extra；
      title、extra 用插槽透传给 el-descriptions
    - 字体：label/content 统一 16px、行高 1.65（沿用日志详情的阅读字号，可外部覆盖）
  -->
  <div v-loading="loading" class="detail-view">
    <el-descriptions
      :column="column"
      :border="border"
      :size="size"
      :direction="direction"
      :title="title"
      v-bind="$attrs"
    >
      <template v-if="$slots.title" slot="title"><slot name="title" /></template>
      <template v-if="$slots.extra" slot="extra"><slot name="extra" /></template>
      <el-descriptions-item
        v-for="item in visibleItems"
        :key="item.prop || item.slot"
        :label="item.label"
        :span="item.span || 1"
        :label-style="item.labelStyle"
        :content-style="item.contentStyle"
        :label-class-name="item.labelClassName"
        :content-class-name="item.contentClassName"
      >
        <slot v-if="item.slot" :name="item.slot" :item="item" :data="data" />
        <dict-tag
          v-else-if="item.dictType && !isEmpty(data[item.prop])"
          :value="data[item.prop]"
          :dict-code="item.dictType"
        />
        <template v-else-if="item.pre">
          <pre class="detail-pre" :style="preStyle(item)">{{ formatValue(item) }}</pre>
        </template>
        <template v-else>
          <el-tooltip v-if="isTooltip(item)" :content="formatValue(item)" placement="top">
            <span class="detail-tooltip-text" :class="contentClass(item)" @click="handleItemClick(item)">
              {{ formatValue(item) }}
            </span>
          </el-tooltip>
          <span v-else :class="contentClass(item)" @click="handleItemClick(item)">{{ formatValue(item) }}</span>
          <copy-text
            v-if="item.copy && !isEmpty(data[item.prop])"
            :text="String(data[item.prop])"
            :show-text="false"
            tooltip="复制"
          />
        </template>
      </el-descriptions-item>
    </el-descriptions>
  </div>
</template>

<script>
import DictTag from '@/components/DictTag/index.vue'
import CopyText from '@/components/CopyText/index.vue'

export default {
  name: 'DetailView',
  components: { DictTag, CopyText },
  props: {
    /** 数据源对象 */
    data: { type: Object, default: () => ({}) },
    /** 展示项定义数组，见模板头注释 */
    items: { type: Array, default: () => [] },
    /** 每行展示几项（el-descriptions column） */
    column: { type: Number, default: 2 },
    /** 是否显示边框 */
    border: { type: Boolean, default: true },
    /** el-descriptions 尺寸（medium 对齐日志详情等页面的默认字体） */
    size: { type: String, default: 'medium' },
    /** 排列方向 */
    direction: { type: String, default: 'horizontal' },
    /** 描述标题（也可用 #title 插槽） */
    title: { type: String, default: '' },
    /** 异步取数时显示加载中 */
    loading: { type: Boolean, default: false }
  },
  computed: {
    /**
     * 实际展示的项：visible=false 直接隐藏，visible 传函数时用 (value, data) 动态判定。
     *
     * @returns {Array} 展示项
     */
    visibleItems() {
      return this.items.filter(item => {
        if (typeof item.visible === 'function') {
          return !!item.visible(this.data[item.prop], this.data)
        }
        return item.visible !== false
      })
    }
  },
  methods: {
    /**
     * 判断空值（null / undefined / ''）。
     *
     * @param {*} value
     * @returns {Boolean}
     */
    isEmpty(value) {
      return value === null || value === undefined || value === ''
    },
    /**
     * 多行文本块的内联样式：preMaxHeight 覆盖默认滚动高度。
     *
     * @param {Object} item 展示项定义
     * @returns {Object|undefined} style 对象
     */
    preStyle(item) {
      return item.preMaxHeight ? { maxHeight: `${item.preMaxHeight}px` } : undefined
    },
    /**
     * 是否渲染悬浮完整值提示。
     *
     * @param {Object} item 展示项定义
     * @returns {Boolean}
     */
    isTooltip(item) {
      return !!item.tooltip && !this.isEmpty(this.data[item.prop])
    },
    /**
     * 是否可点击：clickable=true 且值非空。
     *
     * @param {Object} item 展示项定义
     * @returns {Boolean}
     */
    isClickable(item) {
      return !!item.clickable && !this.isEmpty(this.data[item.prop])
    },
    /**
     * 内容 class：可点击项渲染为主题色链接样式（与表格 cell-link 同款观感）。
     *
     * @param {Object} item 展示项定义
     * @returns {String} class 名
     */
    contentClass(item) {
      return this.isClickable(item) ? 'detail-link' : ''
    },
    /**
     * 点击可点击项：emit item-click(item, data)，跳转/弹窗等行为由业务决定。
     *
     * @param {Object} item 展示项定义
     */
    handleItemClick(item) {
      if (!this.isClickable(item)) return
      this.$emit('item-click', item, this.data)
    },
    /**
     * 格式化展示值：优先用 item.formatter(value, data)，空值统一显示 '-'。
     *
     * @param {Object} item 展示项定义
     * @returns {*} 展示文本
     */
    formatValue(item) {
      const value = this.data[item.prop]
      if (typeof item.formatter === 'function') return item.formatter(value, this.data)
      return this.isEmpty(value) ? '-' : value
    }
  }
}
</script>

<style lang="scss" scoped>
/* 字号沿用日志详情规范：16px 正文 + 1.65 行高，label 不折行 */
.detail-view ::v-deep .el-descriptions-item__label,
.detail-view ::v-deep .el-descriptions-item__content {
  font-size: 16px;
  line-height: 1.65;
}
.detail-view ::v-deep .el-descriptions-item__label {
  white-space: nowrap;
}
/* 长值（路径/MIME/MD5）按字符断行，避免撑出参差不齐的换行 */
.detail-view ::v-deep .el-descriptions-item__content {
  word-break: break-all;
}
.detail-pre {
  margin: 0;
  white-space: pre-wrap;
  word-break: break-all;
  max-height: 200px;
  overflow: auto;
  line-height: 1.65;
}
/* 复制图标与内容留出间距，贴太近视觉上像连体字符 */
.detail-view ::v-deep .copy-text {
  margin-left: 6px;
}
.detail-tooltip-text {
  cursor: default;
}
/* 可点击项：主色链接样式（与表格 cell-link 同款），hover 下划线 */
.detail-link {
  color: var(--el-color-primary, #409eff);
  cursor: pointer;
  transition: opacity 0.2s;

  &:hover {
    text-decoration: underline;
    opacity: 0.85;
  }
}
</style>
