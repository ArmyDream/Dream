<template>
  <!-- 404 错误页：无需登录可访问 -->
  <div class="not-found">
    <h1>404</h1>
    <p>抱歉，您访问的页面不存在</p>
    <el-button type="primary" @click="$router.push('/')">返回首页</el-button>
  </div>
</template>

<script>
export default {
  name: 'NotFound'
}
</script>

<style lang="scss" scoped>
.not-found {
  min-height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: #909399;
}
.not-found h1 {
  margin: 0;
  font-size: 80px;
  color: #409eff;
}
.not-found p {
  margin: 15px 0 25px;
  font-size: 16px;
}
</style>