<template>
  <!-- 页面容器：统一卡片外框 + 可选标题栏 / 右侧操作区 -->
  <div class="app-card page-container">
    <div v-if="title || $slots.extra" class="page-header">
      <div class="page-title">{{ title }}</div>
      <div v-if="$slots.extra" class="page-extra"><slot name="extra" /></div>
    </div>
    <div class="page-body"><slot /></div>
  </div>
</template>

<script>
/**
 * 页面容器。用法：
 *   <PageContainer title="用户管理">
 *     <template #extra><el-button ...>操作</el-button></template>
 *     ...页面内容...
 *   </PageContainer>
 */
export default {
  name: 'PageContainer',
  props: {
    /** 页面标题（显示在头部左侧） */
    title: { type: String, default: '' }
  }
}
</script>

<style lang="scss" scoped>
.page-container {
  margin-bottom: 15px;
}
.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 15px;
}
.page-title {
  font-size: 16px;
  font-weight: 600;
  color: var(--color-text);
}
.page-extra {
  display: flex;
  align-items: center;
}
</style>