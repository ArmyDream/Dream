<template>
  <div />
</template>

<script>
/**
 * 中转路由：用于「刷新当前」标签页。
 * 从 /redirect/:path 跳转到目标完整路径，触发组件重新挂载。
 */
export default {
  name: 'Redirect',
  created() {
    const { params, query } = this.$route
    const { path } = params
    this.$router.replace({ path: '/' + path, query })
  }
}
</script>