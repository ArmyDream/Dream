<template>
  <!-- 表单项标签：文字后追加问号图标 + 提示气泡，不传 tooltip 时等同普通标签 -->
  <span class="form-label">
    {{ label }}
    <el-tooltip v-if="tooltip" :content="tooltip" placement="top" :open-delay="200">
      <i class="el-icon-question form-label__tip" />
    </el-tooltip>
  </span>
</template>

<script>
/**
 * 通用表单标签：配合 el-form-item 的 label 插槽使用，
 * 字段定义里声明 tooltip 文案即可显示帮助图标，避免各页面重复写 el-tooltip。
 */
export default {
  name: 'FormLabel',
  props: {
    /** 标签文字 */
    label: { type: String, default: '' },
    /** 帮助提示文案，为空时不显示问号图标 */
    tooltip: { type: String, default: '' }
  }
}
</script>

<style scoped>
.form-label__tip {
  margin-left: 4px;
  color: var(--color-text-secondary, #909399);
  font-size: 14px;
  vertical-align: middle;
  cursor: help;
}
</style>
