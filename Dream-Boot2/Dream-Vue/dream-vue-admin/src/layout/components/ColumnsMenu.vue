<template>
  <!-- 分栏菜单：左侧一级目录（深色），右侧子菜单卡片（浅色） -->
  <div class="columns-menu">
    <div class="main-menu">
      <div class="logo" @click="$router.push('/')">
        <i class="el-icon-platform" />
      </div>
      <div
        v-for="route in menuRoutes"
        :key="route.path"
        class="main-item"
        :class="{ active: isActiveMain(route) }"
        @click="handleMainClick(route)"
      >
        <i :class="route.icon || 'el-icon-menu'" />
        <span class="main-title">{{ route.title }}</span>
      </div>
    </div>

    <div class="sub-menu">
      <div class="sub-menu-title">{{ activeMain.title }}</div>
      <router-link
        v-for="child in currentChildren"
        :key="child.path"
        class="sub-item"
        :class="{ active: isActiveSub(child) }"
        :to="resolvePath(activeMain.path, child.path)"
      >
        <i :class="(child.meta && child.meta.icon) || 'el-icon-menu'" />
        <span>{{ child.meta && child.meta.title }}</span>
      </router-link>
      <div v-if="!currentChildren.length" class="sub-empty">暂无子菜单</div>
    </div>
  </div>
</template>

<script>
import { mapGetters } from 'vuex'

export default {
  name: 'ColumnsMenu',
  computed: {
    ...mapGetters(['routes']),
    /**
     * 归一化一级菜单：`path/title/icon/children` 扁平结构，
     * 无标题目录回落到唯一子级的标题/图标（如根路由 / → 首页）。
     */
    menuRoutes() {
      return (this.routes || [])
        .filter(r => !r.hidden)
        .map(route => {
          const children = (route.children || []).filter(c => !c.hidden)
          const meta = route.meta || {}
          return {
            path: route.path,
            title: meta.title || (children.length === 1 ? children[0].meta && children[0].meta.title : ''),
            icon: meta.icon || (children.length === 1 ? children[0].meta && children[0].meta.icon : ''),
            children
          }
        })
    },
    // 根据当前路由匹配所属一级目录
    activeMain() {
      const matched = this.$route.matched
      const top = matched && matched.length ? matched[0] : null
      if (top) {
        const found = this.menuRoutes.find(r => r.path === top.path)
        if (found) return found
      }
      return this.menuRoutes[0] || { path: '/', title: '菜单', children: [] }
    },
    currentChildren() {
      return (this.activeMain.children || []).filter(c => !c.hidden)
    }
  },
  methods: {
    isActiveMain(route) {
      return this.activeMain.path === route.path
    },
    isActiveSub(child) {
      return this.resolvePath(this.activeMain.path, child.path) === this.$route.path
    },
    resolvePath(base, path) {
      if (!path) return base
      if (path.startsWith('/')) return path
      return `${base}/${path}`.replace(/\/+/g, '/')
    },
    /** 点击一级目录：跳到第一个子菜单（有子级时）或自身 */
    handleMainClick(route) {
      const children = (route.children || []).filter(c => !c.hidden)
      if (children.length) {
        this.$router.push(this.resolvePath(route.path, children[0].path))
      } else if (route.path && route.path !== '/') {
        this.$router.push(route.path)
      }
    }
  }
}
</script>

<style lang="scss" scoped>
.columns-menu {
  display: flex;
  height: 100%;
}
.main-menu {
  width: 90px;
  height: 100%;
  background: var(--color-sidebar-bg);
  overflow-y: auto;
  flex-shrink: 0;
}
.logo {
  height: var(--navbar-height, 56px);
  line-height: var(--navbar-height, 56px);
  text-align: center;
  color: var(--color-sidebar-text-active);
  font-size: 20px;
  cursor: pointer;
}
.main-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 60px;
  color: var(--color-sidebar-text);
  cursor: pointer;
  transition: all 0.2s;
  i {
    font-size: 20px;
    margin-bottom: 4px;
  }
  .main-title {
    font-size: 12px;
  }
  &:hover {
    color: var(--color-sidebar-text-active);
    background: var(--color-sidebar-hover-bg);
  }
  &.active {
    color: var(--color-sidebar-text-active);
    background: var(--el-color-primary, #409eff);
  }
}
.sub-menu {
  flex: 1;
  min-width: 150px;
  height: 100%;
  background: var(--color-card-bg);
  border-right: 1px solid var(--color-border);
  overflow-y: auto;
  padding: 8px 0;
}
.sub-menu-title {
  padding: 12px 16px 8px;
  font-size: 13px;
  font-weight: 600;
  color: var(--color-text-secondary);
}
.sub-item {
  display: flex;
  align-items: center;
  height: 42px;
  padding: 0 16px;
  color: var(--color-text);
  font-size: 14px;
  transition: all 0.2s;
  i {
    margin-right: 8px;
  }
  &:hover {
    color: var(--el-color-primary, #409eff);
    background: rgba(var(--el-color-primary-rgb, 64, 158, 255), 0.08);
  }
  &.active {
    color: var(--el-color-primary, #409eff);
    background: rgba(var(--el-color-primary-rgb, 64, 158, 255), 0.12);
    border-right: 3px solid var(--el-color-primary, #409eff);
  }
}
.sub-empty {
  padding: 20px 16px;
  color: var(--color-text-secondary);
  font-size: 13px;
}
</style>