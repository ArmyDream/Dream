<template>
  <!-- 内容区：路由视图，keep-alive 缓存已打开页面以保留查询等状态 -->
  <section class="app-main">
    <keep-alive :include="cachedViews">
      <router-view />
    </keep-alive>
  </section>
</template>

<script>
import { mapGetters } from 'vuex'

export default {
  name: 'AppMain',
  computed: {
    ...mapGetters(['cachedViews'])
  }
}
</script>

<style lang="scss" scoped>
.app-main {
  flex: 1;
  /* flex 子项默认 min-height:auto 会被内容撑开，叠加底部版权后总高超出 .main-container，
     溢出到 body 产生整页上下滚动条；置 0 后高度交给 flex 分配，内部 overflow 自己滚。 */
  min-height: 0;
  overflow: auto;
  padding: 15px;
  background: var(--color-bg);
}
</style>