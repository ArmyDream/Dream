<template>
  <!--
    行内操作按钮组：
    - 支持后端下发按钮（MenuButtonVo）与前端配置按钮混排；前端按钮用 extra-actions 传，排在前面
    - show-icon 控制图标（默认显示，图标为空自然不渲染）
    - 默认文字样式（default-type 默认 text），单个按钮可用 type 覆盖
    - 无权限 / show(row) 为 false 的按钮不渲染，也不占折叠名额；超过 max 收进「更多」
  -->
  <span class="table-actions" :class="{ 'is-solid': defaultType !== 'text' }">
    <ActionButton
      v-for="act in shownActions"
      :key="act.key"
      :action="act"
      :row="row"
      size="small"
      :show-icon="showIcon"
      @click="runActionItem(act)"
    />

    <el-dropdown v-if="moreActions.length" trigger="click" @command="runMoreItem">
      <el-button :type="defaultType" size="small">{{ moreText }}<i class="el-icon-arrow-down el-icon--right" /></el-button>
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
 * 行内操作按钮：
 * 1. 后端按钮直接传 actions（自动识别 listText / btnType / perms / id）
 * 2. 前端按钮走 extraActions：[{ label, permission, onClick(row), type, show(row) ... }]
 * 3. 点击优先执行按钮的 onClick，其次 emit('action', 原始按钮, row)
 */
export default {
  name: 'TableActions',
  mixins: [actionGroup],
  props: {
    /** 当前行数据，传给按钮的 onClick(row) 与 emit('action', raw, row) */
    row: { type: Object, required: true },
    /** 平铺按钮上限，超出进入「更多」；<=0 表示不折叠 */
    max: { type: Number, default: 3 },
    /** 行内默认文字按钮，可按需改为 primary 等 */
    defaultType: { type: String, default: 'text' },
    /** 图标总开关：true 显示（默认），false 全部不显示 */
    showIcon: { type: Boolean, default: true }
  }
}
</script>

<style lang="scss" scoped>
.table-actions {
  /* 折叠后按钮数量有上限，通常一行放得下；万一列宽给小了宁可换行也不被 .cell 的 overflow 裁掉 */
  display: inline-flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: center;
  gap: 2px 4px;

  /* Element 相邻按钮默认 margin-left:10px，与 gap 叠加会偏松 */
  .el-button + .el-button {
    margin-left: 0;
  }

  /* 实心按钮体积比文字按钮大，间距放宽、换行留出呼吸感 */
  &.is-solid {
    gap: 6px 8px;

    /* 统一按钮宽度，避免「新增子级」比「修改」宽一截 */
    .el-button {
      min-width: 100px;
    }
  }
}
/* el-button--text 默认主色，删除类按钮用 danger 覆盖（选择器权重高于 Element 自带的状态色） */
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
