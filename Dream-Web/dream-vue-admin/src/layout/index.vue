<template>
  <!-- 主布局：顶栏固定，菜单区由下面的 v-if 按 layoutStyle 切换；
       这里只挂 sidebar-{theme}（variables.scss 里的侧边栏令牌），不再挂 layout-* 死类名 -->
  <div class="app-wrapper" :class="`sidebar-${sidebarTheme}`">
    <Sidebar v-if="layoutStyle === 'classic'" class="sidebar-container" :collapse="sidebarCollapse" />
    <ColumnsMenu v-else-if="layoutStyle === 'columns'" class="sidebar-container" />
    <!-- 混合导航：侧边只显示当前一级菜单的子级 -->
    <Sidebar v-else-if="layoutStyle === 'mix'" class="sidebar-container" :collapse="false" mix />

    <div class="main-container">
      <Navbar
        :collapse="sidebarCollapse"
        :show-collapse="layoutStyle === 'classic'"
        :mix="layoutStyle === 'mix'"
        :show-menu-trigger="layoutStyle === 'full'"
        :show-brand="['topnav', 'mix', 'full'].includes(layoutStyle)"
        @toggle="toggleCollapse"
        @open-menu="menuDrawerVisible = true"
      />
      <Topnav v-if="layoutStyle === 'topnav'" />
      <TagsView v-if="showTagsView" />
      <AppMain />
      <AppFooter v-if="showFooter" />
    </div>

    <!-- 全屏内容：抽屉式完整菜单 -->
    <el-drawer
      v-if="layoutStyle === 'full'"
      :visible.sync="menuDrawerVisible"
      direction="ltr"
      size="220px"
      :with-header="false"
    >
      <Sidebar :collapse="false" @select="menuDrawerVisible = false" />
    </el-drawer>
  </div>
</template>

<script>
import { mapGetters } from 'vuex'
import Sidebar from './components/Sidebar.vue'
import Navbar from './components/Navbar.vue'
import AppMain from './components/AppMain.vue'
import TagsView from './components/TagsView.vue'
import Topnav from './components/Topnav.vue'
import ColumnsMenu from './components/ColumnsMenu.vue'
import AppFooter from './components/AppFooter.vue'

export default {
  name: 'Layout',
  components: { Sidebar, Navbar, AppMain, TagsView, Topnav, ColumnsMenu, AppFooter },
  data() {
    return {
      menuDrawerVisible: false
    }
  },
  computed: {
    ...mapGetters(['layoutStyle', 'sidebarTheme', 'showTagsView', 'showFooter', 'sidebarCollapse'])
  },
  watch: {
    /**
     * 主布局接管全部滚动：开启/关闭底部版权都锁定 body，避免内容区高度差几像素时
     * 把滚动条顶到浏览器窗口。独立页面（登录/注册/404）不经过本组件，body 保持正常滚动。
     */
    showFooter: {
      immediate: true,
      handler() {
        this.$nextTick(() => document.body.classList.add('app-layout-lock'))
      }
    }
  },
  mounted() {
    document.body.classList.add('app-layout-lock')
  },
  beforeDestroy() {
    document.body.classList.remove('app-layout-lock')
  },
  methods: {
    toggleCollapse() {
      this.$store.dispatch('settings/toggleCollapse')
    }
  }
}
</script>

<style lang="scss" scoped>
.app-wrapper {
  display: flex;
  height: 100%;
  width: 100%;
  /* 主布局消化自身高度：开启底部版权后，任何像素级溢出都不外溢到 body 产生整页滚动条，
     滚动只发生在 .app-main 等内部容器。 */
  overflow: hidden;
}
.sidebar-container {
  flex-shrink: 0;
  height: 100%;
  overflow: hidden;
}
.main-container {
  flex: 1;
  min-width: 0;
  min-height: 0; /* flex 纵向子项可收缩，配合内部 .app-main 的高度分配 */
  display: flex;
  flex-direction: column;
  /* 不写 height:100%：父 .app-wrapper 已是确定高度的 flex 容器，靠 flex:1 撑满即可；
     再写 height:100% 会和 flex 分配叠加，加 footer 后产生像素级溢出 */
  overflow: hidden;
}
/* 全屏内容抽屉菜单：去除默认 padding，让侧边栏占满 */
::v-deep .el-drawer__body {
  padding: 0;
  overflow: hidden;
}
</style>