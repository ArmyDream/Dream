<template>
  <!-- 顶部导航菜单：水平卡片式，一级目录 + 下拉子菜单 -->
  <div class="topnav">
    <el-menu
      :default-active="activeMenu"
      mode="horizontal"
      :ellipsis="false"
      class="topnav-menu"
      router
    >
      <template v-for="item in menuItems">
        <!-- 叶子节点：直接渲染菜单项 -->
        <el-menu-item v-if="item.leaf" :key="item.path" :index="item.path">
          <i :class="(item.meta && item.meta.icon) || 'el-icon-menu'" />
          <span>{{ item.meta && item.meta.title }}</span>
        </el-menu-item>
        <!-- 含多子级的目录：渲染下拉 -->
        <el-submenu v-else :key="item.path" :index="item.path">
          <template slot="title">
            <i :class="(item.meta && item.meta.icon) || 'el-icon-menu'" />
            <span>{{ item.meta && item.meta.title }}</span>
          </template>
          <el-menu-item
            v-for="child in item.children"
            :key="child.path"
            :index="resolvePath(item.path, child.path)"
          >
            <i :class="(child.meta && child.meta.icon) || 'el-icon-menu'" />
            <span>{{ child.meta && child.meta.title }}</span>
          </el-menu-item>
        </el-submenu>
      </template>
    </el-menu>
  </div>
</template>

<script>
import { mapGetters } from 'vuex'

export default {
  name: 'Topnav',
  computed: {
    ...mapGetters(['routes']),
    activeMenu() {
      return this.$route.path
    },
    menuRoutes() {
      return (this.routes || []).filter(r => !r.hidden)
    },
    /**
     * 归一化菜单：无标题且仅一个可见子级的目录展平为叶子（如根路由 / → 首页）。
     */
    menuItems() {
      return this.menuRoutes.map(route => {
        const children = (route.children || []).filter(c => !c.hidden)
        const hasTitle = route.meta && route.meta.title
        if (!hasTitle && children.length === 1) {
          const child = children[0]
          return {
            path: this.resolvePath(route.path, child.path),
            meta: child.meta,
            leaf: true
          }
        }
        return {
          path: route.path,
          meta: route.meta,
          children,
          leaf: children.length === 0
        }
      })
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
/* 顶部二级导航：与顶栏同一底色，一级菜单用下划线选中态，去掉卡片圆角 */
.topnav {
  height: 48px;
  background: var(--color-header-bg);
  border-bottom: 1px solid var(--color-header-border, var(--color-border-light));
}
::v-deep .topnav-menu {
  height: 48px;
  padding: 0 12px;
  background: transparent;
  border-bottom: none;

  .el-menu-item,
  .el-submenu__title {
    height: 48px;
    line-height: 48px;
    margin: 0 4px;
    padding: 0 14px;
    font-size: 14px;
    color: var(--color-text-secondary);
    border-bottom: 2px solid transparent;
    border-radius: 0;
    transition: color 0.2s;

    i {
      margin-right: 6px;
      font-size: 16px;
    }
    &:hover {
      color: var(--el-color-primary, #409eff);
      background: transparent !important;
    }
  }
  .el-menu-item.is-active,
  .el-submenu.is-active .el-submenu__title {
    color: var(--el-color-primary, #409eff) !important;
    font-weight: 600;
    background: transparent !important;
    border-bottom-color: var(--el-color-primary, #409eff);
  }
}
</style>