<template>
  <!--
    单按钮统一渲染：头部、行内、弹窗底部共用（基于 BaseButton）。
    - action 支持前端配置或后端 MenuButtonVo（字段兼容交给 utils/actionButton）
    - 无权限 / show(row) 为 false 不渲染
    - 点击优先 action.onClick(row)，否则 emit('click', 原始按钮, row)
    - 其余属性通过 $attrs 透传给 BaseButton / el-button（plain / round / circle / loading ...）
    - 默认宽度 auto：行内文字按钮按内容撑开；需要等宽时显式传 width
  -->
  <BaseButton
    v-if="visible"
    v-bind="buttonAttrs"
    :width="buttonWidth"
    :type="model.type"
    :size="size"
    :icon="showIcon && !$slots.icon ? model.icon : ''"
    :disabled="model.disabled"
    :loading="model.loading"
    :class="{ 'is-danger': textDanger }"
    @click="handleClick"
  >
    <slot v-if="showIcon" name="icon" />
    <slot>{{ model.label }}</slot>
  </BaseButton>
</template>

<script>
import { toAction } from '@/utils/actionButton'

export default {
  name: 'ActionButton',
  inheritAttrs: false,
  props: {
    /** 按钮描述：前端配置或后端 MenuButtonVo */
    action: { type: Object, required: true },
    /** 行级上下文（行内按钮用） */
    row: { type: Object, default: null },
    /** 'list' 文案优先 listText、保持文字样式；'head' 优先 headText、采用后端 btnType */
    position: { type: String, default: 'list' },
    /** 默认 el-button type */
    defaultType: { type: String, default: '' },
    /** el-button 尺寸 */
    size: { type: String, default: '' },
    /** 是否显示图标 */
    showIcon: { type: Boolean, default: true }
  },
  computed: {
    /**
     * 归一化按钮模型：已是模型（带 raw）直接用，否则经 toAction 转换。
     *
     * @returns {Object} { label, type, icon, onClick, raw, visible, disabled, ... }
     */
    model() {
      // 已归一化的按钮模型（带 raw）直接使用：避免重复计算，也保留 mapButton 的结果
      if (this.action && this.action.raw) return this.action
      return toAction(this.action, {
        row: this.row,
        position: this.position,
        defaultType: this.defaultType
      }) || {}
    },
    /** el-button 属性：按钮模型里的 attrs 优先，其次组件上透传的属性 */
    buttonAttrs() {
      return { ...(this.model.attrs || {}), ...this.$attrs }
    },
    /** 宽度：显式传入则用传入值，否则 auto（行内文字按钮按内容撑开，避免被默认等宽拉宽） */
    buttonWidth() {
      const width = this.buttonAttrs.width
      return width === undefined || width === null || width === '' ? 'auto' : width
    },
    /** 仅文字按钮用 danger 染红；实心 danger 按钮保持 Element 自带的红底白字 */
    textDanger() {
      return this.model.danger === true && (!this.model.type || this.model.type === 'text')
    },
    /** 是否显示按钮（模型 visible 为 true） */
    visible() {
      return this.model.visible === true
    }
  },
  methods: {
    /** 点击按钮：禁用/隐藏时不响应，优先执行 onClick，否则 emit click */
    handleClick() {
      if (!this.visible || this.model.disabled) return
      if (this.model.onClick) return this.model.onClick(this.row)
      this.$emit('click', this.model.raw, this.row)
    }
  }
}
</script>

<style lang="scss" scoped>
/* 文字型危险按钮统一染红，与 HeadActions / TableActions 保持一致 */
.el-button.is-danger {
  color: var(--el-color-danger, #f56c6c);

  &:hover,
  &:focus {
    color: #f78989;
  }
  &.is-disabled {
    color: var(--color-text-placeholder);
  }
}
</style>
