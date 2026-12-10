<template>
  <!--
    复制文本：复用 utils/clipboard 的 copyText（含非安全上下文降级）。
    - show-text 控制是否显示文本；show-icon 控制复制图标
    - silent 时不自动弹提示，交给 @success / @error
    - 文本为空且 hide-when-empty 时整块不渲染
  -->
  <span
    v-if="shouldRender"
    class="copy-text"
    :class="{ 'is-disabled': disabled }"
    @click.stop="handleCopy"
  >
    <span v-if="showText" class="copy-text-label"><slot>{{ displayText }}</slot></span>
    <el-tooltip v-if="showIcon" :content="tooltip" placement="top" :open-delay="300">
      <i :class="iconClass" class="copy-text-icon" />
    </el-tooltip>
  </span>
</template>

<script>
/**
 * CopyText —— 点击复制文本：复用 utils/clipboard 的 copyText（含非安全上下文降级）。
 * 支持 text prop 或默认插槽提供内容，成功/失败通过事件或内置提示反馈。
 */
import { copyText } from '@/utils/clipboard'

export default {
  name: 'CopyText',
  props: {
    /** 待复制内容；不传则取默认插槽文本 */
    text: { type: [String, Number], default: '' },
    /** 是否显示文本 */
    showText: { type: Boolean, default: true },
    /** 是否显示复制图标 */
    showIcon: { type: Boolean, default: true },
    /** 复制图标 class */
    icon: { type: String, default: 'el-icon-copy-document' },
    /** 图标 tooltip 文案 */
    tooltip: { type: String, default: '复制' },
    /** 复制成功提示文案 */
    successText: { type: String, default: '已复制' },
    /** 复制失败提示文案 */
    errorText: { type: String, default: '复制失败，请手动选择文本' },
    /** 不自动提示，由外部监听 success / error */
    silent: { type: Boolean, default: false },
    disabled: { type: Boolean, default: false },
    /** 内容为空时隐藏整块（避免表格里出现无意义的复制图标） */
    hideWhenEmpty: { type: Boolean, default: true }
  },
  computed: {
    /** 复制图标 class（空值时回退默认） */
    iconClass() {
      return this.icon || 'el-icon-copy-document'
    }
  },
  methods: {
    /** 优先取 text prop，空则取默认插槽的文本节点 */
    resolveText() {
      const { text } = this
      if (text !== null && text !== undefined && text !== '') return String(text)
      const nodes = this.$slots.default || []
      return nodes.map(node => node.text || '').join('').trim()
    },
    /** 展示文本（与待复制内容一致） */
    displayText() {
      return this.resolveText()
    },
    /** 是否渲染整块：hideWhenEmpty 开启且内容为空时隐藏 */
    shouldRender() {
      if (!this.hideWhenEmpty) return true
      return !!this.resolveText()
    },
    /** 复制文本：成功后按 silent 决定提示方式并 emit success/error */
    handleCopy() {
      if (this.disabled) return
      const value = this.resolveText()
      copyText(value)
        .then(() => {
          if (!this.silent) this.$message.success(this.successText)
          this.$emit('success', value)
        })
        .catch(err => {
          if (!this.silent) this.$message.error(this.errorText)
          this.$emit('error', err)
        })
    }
  }
}
</script>

<style lang="scss" scoped>
.copy-text {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  max-width: 100%;
  line-height: 1.4;
  cursor: pointer;
}
.copy-text-label {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.copy-text-icon {
  flex: none;
  font-size: 14px;
  /* 图标跟随主题主色，hover 提亮（提亮用透明度，暗色模式同样适用） */
  color: var(--el-color-primary, #409eff);
  opacity: 0.8;
  transition: opacity 0.2s;

  &:hover {
    opacity: 1;
  }
}
.copy-text.is-disabled {
  cursor: not-allowed;
  color: var(--color-text-placeholder);

  .copy-text-icon {
    color: inherit;
  }
}
</style>
