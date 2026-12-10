<template>
  <!--
    页面头部按钮组：
    - 后端按钮默认使用 btnType（primary / success / danger ...），前端按钮可显式给 type
    - show-icon 控制图标（默认显示）
    - max > 0 时同样支持「更多」折叠
  -->
  <span class="head-actions">
    <ActionButton
      v-for="act in shownActions"
      :key="act.key"
      v-bind="$attrs"
      :action="act"
      :size="size"
      :show-icon="showIcon"
      @click="runActionItem(act)"
    />

    <el-dropdown v-if="moreActions.length" trigger="click" @command="runMoreItem">
      <el-button :type="defaultType" :size="size">{{ moreText }}<i class="el-icon-arrow-down el-icon--right" /></el-button>
      <el-dropdown-menu slot="dropdown">
        <el-dropdown-item
          v-for="(act, idx) in moreActions"
          :key="act.key"
          :command="idx"
          :icon="showIcon ? act.icon : ''"
          :disabled="act.disabled"
        >{{ act.label }}</el-dropdown-item>
      </el-dropdown-menu>
    </el-dropdown>
  </span>
</template>

<script>
import actionGroup from '@/mixins/actionGroup'

/**
 * 头部按钮：
 * 1. 后端按钮直接传 actions（自动识别 headText / btnType / perms / id）
 * 2. 前端按钮走 extraActions：[{ label, type, icon, permission, onClick(), disabled }]
 * 3. 点击优先执行按钮的 onClick，其次 emit('action', 原始按钮, null)
 */
export default {
  name: 'HeadActions',
  mixins: [actionGroup],
  inheritAttrs: false,
  props: {
    /** el-button 尺寸 */
    size: { type: String, default: '' },
    /** 图标总开关：true 显示（默认），false 全部不显示 */
    showIcon: { type: Boolean, default: true }
  },
  data() {
    return {
      // 头部：文案优先 headText，按钮类型直接采用后端 btnType
      actionPosition: 'head'
    }
  }
}
</script>

<style lang="scss" scoped>
.head-actions {
  display: inline-flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 2px 8px;

  /* Element 相邻按钮默认 margin-left:10px，与 gap 叠加会偏松 */
  .el-button + .el-button {
    margin-left: 0;
  }
}
/* 文字型危险按钮统一染红，视觉与行内一致 */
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
