<template>
  <!--
    空状态：内联 SVG 插画 + 提示文案 + 操作按钮插槽（如「新建」按钮）。
  -->
  <div class="empty-state">
    <svg class="empty-state__img" viewBox="0 0 120 100" width="120" height="100" aria-hidden="true">
      <ellipse cx="60" cy="90" rx="42" ry="6" fill="var(--color-border-light, #e4e7ed)" opacity="0.6" />
      <rect x="26" y="46" width="68" height="38" rx="6" fill="var(--color-bg, #ffffff)" stroke="var(--color-border, #dcdfe6)" stroke-width="2" />
      <path d="M26 56 h68" stroke="var(--color-border, #dcdfe6)" stroke-width="2" />
      <circle cx="60" cy="24" r="7" fill="var(--color-primary, #409eff)" opacity="0.3" />
      <circle cx="79" cy="15" r="4.5" fill="var(--color-primary, #409eff)" opacity="0.2" />
      <circle cx="41" cy="16" r="3" fill="var(--color-primary, #409eff)" opacity="0.25" />
      <circle cx="90" cy="28" r="2.5" fill="var(--color-primary, #409eff)" opacity="0.18" />
    </svg>
    <p class="empty-state__desc">{{ description }}</p>
    <div v-if="$slots.default" class="empty-state__actions">
      <slot />
    </div>
  </div>
</template>

<script>
/**
 * EmptyState —— 空状态占位：内联 SVG 插画 + 提示文案 + 默认插槽放操作按钮。
 * 无图片依赖，样式随主题 CSS 变量自适应。
 */
export default {
  name: 'EmptyState',
  props: {
    /** 空状态提示文案 */
    description: { type: String, default: '暂无数据' }
  }
}
</script>

<style lang="scss" scoped>
.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 40px 16px;

  &__img {
    margin-bottom: 12px;
  }
  &__desc {
    margin: 0;
    font-size: 13px;
    color: var(--color-text-secondary, #909399);
  }
  &__actions {
    margin-top: 16px;
  }
}
</style>
