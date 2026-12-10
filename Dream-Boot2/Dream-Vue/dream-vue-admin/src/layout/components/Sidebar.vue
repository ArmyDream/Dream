<template>
  <!-- 侧边栏：logo + 依动态路由生成的卡片式 el-menu（宽度随折叠平滑过渡） -->
  <div class="sidebar" :style="{ width: collapse ? '64px' : '210px' }">
    <div v-if="!mix" class="logo" @click="$router.push('/')">
      <template v-if="collapse">
        <span class="logo-mini">{{ appShortName || appName.charAt(0) }}</span>
      </template>
      <template v-else>
        <i class="el-icon-platform" />
        <span class="logo-text">{{ appName }}</span>
      </template>
    </div>
    <el-scrollbar wrap-class="scrollbar-wrapper" :class="{ 'no-logo': mix }">
      <el-menu
        :default-active="activeMenu"
        :collapse="collapse"
        background-color="var(--color-sidebar-bg)"
        text-color="var(--color-sidebar-text)"
        active-text-color="var(--color-menu-active-text)"
        class="sidebar-menu"
        router
        unique-opened
        @select="(...args) => $emit('select', ...args)"
      >
        <SidebarItem
          v-for="route in menuRoutes"
          :key="route.path"
          :item="route"
          :base-path="route.path"
        />
      </el-menu>
    </el-scrollbar>
  </div>
</template>

<script>
import { mapGetters } from 'vuex'
import SidebarItem from './SidebarItem.vue'

export default {
  name: 'Sidebar',
  components: { SidebarItem },
  props: {
    collapse: { type: Boolean, default: false },
    /** 混合导航模式：仅渲染当前一级菜单的子级，且不显示 logo */
    mix: { type: Boolean, default: false }
  },
  computed: {
    ...mapGetters(['routes', 'appName', 'appShortName']),
    activeMenu() {
      return this.$route.path
    },
    menuRoutes() {
      const routes = (this.routes || []).filter(r => !r.hidden)
      if (!this.mix) {
        return routes
      }
      // 混合导航：取当前路由所属一级目录，把其子级路径转绝对后作为菜单树
      const top = this.$route.matched && this.$route.matched[0]
      const current = routes.find(r => r.path === (top && top.path))
      if (!current) {
        return []
      }
      return (current.children || [])
        .filter(c => !c.hidden)
        .map(c => ({ ...c, path: this.resolvePath(current.path, c.path) }))
    }
  },
  methods: {
    /** 把相对子路径拼成完整路径（如 /system + user → /system/user） */
    resolvePath(base, path) {
      if (!path) return base
      if (path.startsWith('/')) return path
      return `${base}/${path}`.replace(/\/+/g, '/')
    }
  }
}
</script>

<style lang="scss" scoped>
.sidebar {
  height: 100%;
  background-color: var(--color-sidebar-bg);
  border-right: 1px solid var(--color-sidebar-border);
  transition: width 0.28s cubic-bezier(0.4, 0, 0.2, 1);
  overflow: hidden;
}
.logo {
  height: var(--navbar-height, 56px);
  padding: 0 16px;
  line-height: var(--navbar-height, 56px);
  text-align: center;
  color: var(--color-sidebar-text-active);
  font-size: 18px;
  font-weight: 600;
  cursor: pointer;
  white-space: nowrap;
  overflow: hidden;
  i {
    margin-right: 6px;
    font-size: 20px;
    vertical-align: middle;
  }
}
.logo-text {
  display: inline-block;
  max-width: 130px;
  vertical-align: middle;
}
/* 折叠态：仅显示名称首字符 */
.logo-mini {
  display: inline-block;
  width: 32px;
  height: 32px;
  line-height: 32px;
  border-radius: 6px;
  background: var(--el-color-primary, #409eff);
  color: #fff;
  font-size: 18px;
  vertical-align: middle;
}
::v-deep .sidebar-menu {
  border-right: none;
  padding: 8px;

  /* 卡片式菜单项：圆角 + 间距 + 悬浮/激活态 */
  .el-menu-item,
  .el-submenu__title {
    height: 46px;
    line-height: 46px;
    margin: 2px 0;
    border-radius: 6px;
    color: var(--color-sidebar-text);
    transition: background-color 0.2s, color 0.2s;
  }
  .el-menu-item:hover,
  .el-submenu__title:hover {
    /* 悬浮色随主色：color-mix 不支持时回退到侧边栏悬浮色 */
    background-color: var(--color-sidebar-hover-bg) !important;
    background-color: color-mix(in srgb, var(--el-color-primary, #409eff) 50%, transparent) !important;
    color: var(--color-sidebar-text-active) !important;
  }
  /* 激活项 + 含激活子项的父菜单：强制高亮，覆盖 el-menu 内联样式 */
  .el-menu-item.is-active,
  .el-submenu.is-active > .el-submenu__title {
    background-color: var(--color-menu-active-bg) !important;
    color: var(--color-menu-active-text) !important;
    box-shadow: 0 2px 8px rgba(0, 0, 0, 0.25);
  }
  /* 子菜单项悬浮态，避免与父级边框混叠 */
  .el-submenu .el-menu-item {
    min-width: 0;
  }
}
::v-deep .el-scrollbar {
  height: calc(100% - 50px);
  /* 混合导航无 logo 时占满高度 */
  &.no-logo {
    height: 100%;
  }
}
/* 折叠态：隐藏子菜单箭头与文字，图标居中 */
::v-deep .sidebar-menu.el-menu--collapse {
  /* el-menu--collapse 固定宽 64px，容器去掉横向 padding 避免溢出裁切导致图标偏位 */
  padding: 8px 0;

  .el-submenu__title span,
  .el-submenu__icon-arrow {
    display: none;
  }
  .el-menu-item,
  .el-submenu__title {
    /* flex 居中：图标在 64px 侧边栏内绝对居中，不受行内布局差异影响 */
    margin: 2px 8px;
    padding: 0 !important;
    display: flex;
    align-items: center;
    justify-content: center;
  }
  .el-menu-item [class^=el-icon-],
  .el-submenu__title [class^=el-icon-] {
    margin-right: 0;
  }
  /* 顶层叶子菜单项（如首页）折叠时会被 el-tooltip 绝对定位包裹并带 padding:0 20px，
     覆盖该包裹层让其居中，与 el-submenu__title 对齐一致 */
  .el-menu-item .el-tooltip {
    display: flex !important;
    align-items: center !important;
    justify-content: center !important;
    padding: 0 !important;
  }
}
</style>