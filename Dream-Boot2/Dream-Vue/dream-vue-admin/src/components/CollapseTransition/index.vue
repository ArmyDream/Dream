<template>
  <!--
    纯 CSS Grid 折叠过渡容器（grid-template-rows: 0fr -> 1fr 原生过渡，无 JS 测高，动画顺滑）：
    内容始终挂载（隐藏时仅收起，不销毁），配合 :when 使用。
  -->
  <div class="collapse-ct" :class="{ open: when }">
    <div class="collapse-ct-inner">
      <slot />
    </div>
  </div>
</template>

<script>
/**
 * 折叠过渡容器：
 * - 展开收起由 grid-template-rows 0fr/1fr 过渡实现（浏览器原生动画，不掉帧）
 * - 内容常驻挂载，收起时不销毁内部状态（查询条件、输入值都保留）
 * - 收起后加 visibility:hidden，避免隐藏区域被 Tab 键聚焦
 *
 * props:
 *   when: 是否展开（必填）
 */
export default {
  name: 'CollapseTransition',
  props: {
    /** 是否展开：true 展开内容，false 收起（内容保留挂载） */
    when: { type: Boolean, default: false }
  }
}
</script>

<style lang="scss" scoped>
.collapse-ct {
  display: grid;
  grid-template-rows: 0fr;
  opacity: 0;
  visibility: hidden;
  /* 收起：0.28s 展开/淡出，visibility 延迟到动画结束再隐藏 */
  transition: grid-template-rows 0.28s cubic-bezier(0.4, 0, 0.2, 1),
    opacity 0.28s cubic-bezier(0.4, 0, 0.2, 1), visibility 0s 0.28s;

  &.open {
    grid-template-rows: 1fr;
    opacity: 1;
    visibility: visible;
    transition: grid-template-rows 0.28s cubic-bezier(0.4, 0, 0.2, 1),
      opacity 0.28s cubic-bezier(0.4, 0, 0.2, 1);
  }

  /* 0fr -> 1fr 动画要求内层 min-height:0 + overflow:hidden 才能收起 */
  .collapse-ct-inner {
    min-height: 0;
    overflow: hidden;
  }
}
</style>