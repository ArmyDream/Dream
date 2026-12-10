<template>
  <!-- 表单 label 问号提示：悬浮显示字段说明，用于自定义弹窗里的原生 el-form-item -->
  <el-tooltip :content="text" placement="top" :open-delay="200">
    <i class="el-icon-question form-label-help" />
  </el-tooltip>
</template>

<script>
export default {
  name: 'FormLabelHelp',
  props: {
    /** 提示文案 */
    text: { type: String, required: true }
  }
}
</script>

<style lang="scss" scoped>
.form-label-help {
  margin-left: 2px;
  color: var(--color-text-secondary, #909399);
  cursor: help;
  transition: color 0.2s;

  &:hover {
    color: var(--el-color-primary, #409eff);
  }
}
</style>
