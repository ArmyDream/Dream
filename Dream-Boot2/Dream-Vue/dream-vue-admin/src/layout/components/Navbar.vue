<template>
  <!--
    顶部导航栏：参考 Ant Design Pro / Vben 的浅色扁平头部
    品牌区（无侧栏 logo 的布局才显示） → 折叠按钮 / 面包屑 → 全局搜索 → 工具按钮 → 用户下拉。
    弹层（用户下拉、搜索框）挂在 body 下，样式统一放在 styles/index.scss 的「顶部导航弹层」段。
  -->
  <header class="navbar">
    <div v-if="showBrand" class="navbar-brand" @click="$router.push('/')">
      <span class="brand-mark"><i class="el-icon-platform" /></span>
      <span class="brand-name">{{ appName }}</span>
    </div>

    <div class="navbar-left">
      <el-tooltip v-if="showCollapse" :content="collapse ? '展开侧边栏' : '收起侧边栏'" placement="bottom" :open-delay="300">
        <span class="nav-action" @click="$emit('toggle')">
          <i :class="collapse ? 'el-icon-s-unfold' : 'el-icon-s-fold'" />
        </span>
      </el-tooltip>
      <el-tooltip v-else-if="showMenuTrigger" content="打开菜单" placement="bottom" :open-delay="300">
        <span class="nav-action" @click="$emit('open-menu')"><i class="el-icon-menu" /></span>
      </el-tooltip>

      <!-- 混合导航：一级菜单横排，选中态用底部指示线而不是整块染色 -->
      <div v-if="mix" class="mix-nav">
        <div
          v-for="item in mixMenus"
          :key="item.path"
          class="mix-item"
          :class="{ active: item.path === activeTopPath }"
          @click="handleMixClick(item)"
        >
          <i :class="item.icon || 'el-icon-menu'" />
          <span>{{ item.title }}</span>
        </div>
      </div>
      <el-breadcrumb v-else separator="/" class="navbar-breadcrumb">
        <el-breadcrumb-item :to="{ path: '/' }"><i class="el-icon-s-home" /></el-breadcrumb-item>
        <el-breadcrumb-item
          v-for="(item, index) in breadcrumbs"
          :key="item.path"
          :to="index < breadcrumbs.length - 1 ? { path: item.path } : undefined"
        >
          {{ item.meta.title }}
        </el-breadcrumb-item>
      </el-breadcrumb>
    </div>

    <div class="navbar-right">
      <!-- 全局搜索入口：Ctrl/⌘ + K 唤起，窄屏收成图标 -->
      <button type="button" class="nav-search-trigger" @click="openSearch">
        <i class="el-icon-search" />
        <span class="search-placeholder">搜索菜单、页面</span>
        <kbd>{{ shortcutLabel }} K</kbd>
      </button>

      <span class="nav-divider" />

      <el-tooltip :content="isFullscreen ? '退出全屏' : '全屏'" placement="bottom" :open-delay="300">
        <span class="nav-action" @click="toggleFullscreen">
          <i :class="isFullscreen ? 'el-icon-aim' : 'el-icon-full-screen'" />
        </span>
      </el-tooltip>
      <el-tooltip :content="isDarkMode ? '切换为浅色' : '切换为深色'" placement="bottom" :open-delay="300">
        <span class="nav-action" @click="toggleThemeMode">
          <i :class="isDarkMode ? 'el-icon-sunny' : 'el-icon-moon'" />
        </span>
      </el-tooltip>
      <el-tooltip content="项目配置" placement="bottom" :open-delay="300">
        <span class="nav-action" @click="settingsVisible = true"><i class="el-icon-setting" /></span>
      </el-tooltip>

      <!-- 消息通知：未读角标 + 下拉列表 -->
      <NoticeBell />

      <el-dropdown class="avatar-container" trigger="click" @command="handleCommand">
        <div class="avatar-wrapper">
          <FileAvatar :value="profile && profile.avatar" :size="28" />
          <span class="nickname">{{ displayName }}</span>
          <i class="el-icon-arrow-down" />
        </div>
        <el-dropdown-menu slot="dropdown" class="nav-user-dropdown">
          <li class="user-card">
            <FileAvatar :value="profile && profile.avatar" :size="38" />
            <div class="user-card-info">
              <div class="user-card-name">{{ displayName }}</div>
              <div class="user-card-role">{{ userRole }}</div>
            </div>
          </li>
          <el-dropdown-item command="profile" icon="el-icon-user">个人信息</el-dropdown-item>
          <el-dropdown-item command="settings" icon="el-icon-setting">项目配置</el-dropdown-item>
          <el-dropdown-item command="logout" icon="el-icon-switch-button" divided>退出登录</el-dropdown-item>
        </el-dropdown-menu>
      </el-dropdown>

      <SettingsDrawer :visible.sync="settingsVisible" />
    </div>

    <!-- 全局菜单搜索：数据来自当前路由表，无需后端接口 -->
    <el-dialog
      :visible.sync="searchVisible"
      width="560px"
      top="12vh"
      append-to-body
      :show-close="false"
      custom-class="nav-search-dialog"
      @opened="focusSearch"
      @closed="clearSearch"
    >
      <div class="nav-search">
        <el-input
          ref="searchInput"
          v-model="keyword"
          class="nav-search-input"
          prefix-icon="el-icon-search"
          placeholder="搜索菜单、页面名称或路径"
          clearable
          @keydown.native="handleSearchKeydown"
        />
        <div class="nav-search-results">
          <div
            v-for="(item, index) in searchResults"
            :key="item.path"
            class="nav-search-item"
            :class="{ active: index === activeIndex }"
            @mouseenter="activeIndex = index"
            @click="gotoMenu(item)"
          >
            <i :class="item.icon" />
            <div class="search-item-main">
              <span class="search-item-title">{{ item.title }}</span>
              <span class="search-item-path">{{ item.group || '常用' }} · {{ item.path }}</span>
            </div>
            <i class="el-icon-right" />
          </div>
          <div v-if="!searchResults.length" class="nav-search-empty">未找到相关页面</div>
        </div>
        <div class="nav-search-footer">
          <span><kbd>↑</kbd><kbd>↓</kbd> 选择</span>
          <span><kbd>Enter</kbd> 打开</span>
          <span><kbd>Esc</kbd> 关闭</span>
        </div>
      </div>
    </el-dialog>
  </header>
</template>

<script>
import { mapGetters } from 'vuex'
import { displayNameOf } from '@/utils/role'
import SettingsDrawer from './SettingsDrawer.vue'

export default {
  name: 'Navbar',
  components: {
    SettingsDrawer,
    // 异步组件：布局层若同步引入 NoticeBell（其内部引 api/system → request → store
    // → permission → router），会形成循环依赖，触发 constantRoutes TDZ 报错
    NoticeBell: () => import('./NoticeBell.vue')
  },
  props: {
    collapse: {
      type: Boolean,
      default: false
    },
    showCollapse: {
      type: Boolean,
      default: true
    },
    /** 混合导航模式：显示一级横向菜单 */
    mix: {
      type: Boolean,
      default: false
    },
    /** 全屏内容模式：显示菜单触发按钮 */
    showMenuTrigger: {
      type: Boolean,
      default: false
    },
    /** 顶部导航 / 混合 / 内容全屏布局没有侧栏 logo，顶栏补一个品牌区 */
    showBrand: {
      type: Boolean,
      default: false
    }
  },
  data() {
    return {
      settingsVisible: false,
      searchVisible: false,
      keyword: '',
      activeIndex: 0,
      isFullscreen: false
    }
  },
  computed: {
    ...mapGetters(['profile', 'routes', 'appName', 'superAdmin']),
    ...mapGetters('theme', ['effectiveMode']),
    /** 深色态（auto 已按系统偏好解析）：决定图标与提示文案 */
    isDarkMode() {
      return this.effectiveMode === 'dark'
    },
    displayName() {
      return displayNameOf(this.profile)
    },
    /** 用户下拉头部的一行身份信息，档案缺失时给中性兜底 */
    userRole() {
      const p = this.profile || {}
      if (this.superAdmin) return '超级管理员'
      const roles = p.roles || p.roleNames
      if (Array.isArray(roles) && roles.length) {
        return roles.map(r => (r && (r.roleName || r.name)) || r).join(' / ')
      }
      return p.deptName || p.tenantName || '当前账号'
    },
    shortcutLabel() {
      return /Mac|iPhone|iPad/.test(navigator.platform || '') ? '⌘' : 'Ctrl'
    },
    breadcrumbs() {
      // 首页固定由面包屑前置的 home 图标表示，避免「图标 / 首页」重复
      return this.$route.matched.filter(item => item.meta && item.meta.title && item.path !== '/home')
    },
    /** 混合导航一级菜单：无标题目录回落到唯一子级标题/图标 */
    mixMenus() {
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
    /** 当前路由所属一级路径 */
    activeTopPath() {
      const matched = this.$route.matched
      return matched && matched.length ? matched[0].path : ''
    },
    /** 路由树摊平成可跳转菜单，供全局搜索过滤（目录本身不跳转） */
    searchMenus() {
      const list = []
      const walk = (routes, basePath, group) => {
        (routes || []).forEach(route => {
          if (route.hidden) return
          const path = this.resolvePath(basePath, route.path)
          const meta = route.meta || {}
          const children = (route.children || []).filter(c => !c.hidden)
          if (children.length) {
            walk(children, path, group || meta.title || '')
          } else if (meta.title && route.name) {
            const keywords = `${meta.title} ${path} ${group || ''}`.toLowerCase()
            list.push({
              path,
              title: meta.title,
              icon: meta.icon || 'el-icon-menu',
              group,
              keywords
            })
          }
        })
      }
      walk(this.routes || [], '', '')
      return list
    },
    /** 空关键词给常用菜单，输入后按标题/路径/所属分组模糊匹配 */
    searchResults() {
      const kw = this.keyword.trim().toLowerCase()
      if (!kw) return this.searchMenus.slice(0, 8)
      return this.searchMenus.filter(m => m.keywords.indexOf(kw) >= 0).slice(0, 10)
    }
  },
  watch: {
    keyword() {
      this.activeIndex = 0
    }
  },
  mounted() {
    document.addEventListener('keydown', this.handleGlobalKeydown)
    document.addEventListener('fullscreenchange', this.syncFullscreen)
  },
  beforeDestroy() {
    document.removeEventListener('keydown', this.handleGlobalKeydown)
    document.removeEventListener('fullscreenchange', this.syncFullscreen)
  },
  methods: {
    /** 把相对子路径拼成完整路径（如 /system + user → /system/user） */
    resolvePath(base, path) {
      if (!path) return base || '/'
      if (path.startsWith('/')) return path
      return `${base}/${path}`.replace(/\/+/g, '/')
    },
    /** 顶栏一键切换明暗，设置抽屉里的四种模式仍走 setMode */
    toggleThemeMode() {
      this.$store.dispatch('theme/toggleMode')
    },
    /** 浏览器原生全屏，与表格工具栏的「内容区全屏」互不干扰 */
    toggleFullscreen() {
      if (document.fullscreenElement) {
        document.exitFullscreen && document.exitFullscreen()
      } else {
        const el = document.documentElement
        const promise = el.requestFullscreen && el.requestFullscreen()
        if (promise && promise.catch) promise.catch(() => {})
      }
    },
    syncFullscreen() {
      this.isFullscreen = !!document.fullscreenElement
    },
    /** 点击一级菜单：跳到第一个可见子级（有子级时）或自身 */
    handleMixClick(item) {
      if (item.children && item.children.length) {
        const child = item.children[0]
        const path = this.resolvePath(item.path, child.path)
        this.$router.push(path).catch(() => {})
      } else if (item.path) {
        this.$router.push(item.path).catch(() => {})
      }
    },
    handleCommand(command) {
      if (command === 'logout') {
        this.$confirm('确定退出登录吗？', '提示', { type: 'warning' }).then(() => {
          this.$store.dispatch('user/logout').then(() => {
            this.$router.push('/login')
          })
        }).catch(() => {})
      } else if (command === 'profile') {
        this.$router.push('/profile').catch(() => {})
      } else if (command === 'settings') {
        this.settingsVisible = true
      }
    },
    /** 全局搜索：快捷键、弹窗焦点、上下键与回车 */
    handleGlobalKeydown(e) {
      const key = (e.key || '').toLowerCase()
      if ((e.ctrlKey || e.metaKey) && key === 'k') {
        e.preventDefault()
        this.openSearch()
      }
    },
    openSearch() {
      this.searchVisible = true
      this.clearSearch()
    },
    clearSearch() {
      this.keyword = ''
      this.activeIndex = 0
    },
    focusSearch() {
      this.$nextTick(() => {
        const input = this.$refs.searchInput
        if (input && input.focus) input.focus()
      })
    },
    handleSearchKeydown(e) {
      const key = (e.key || '').toLowerCase()
      if (key === 'arrowdown') {
        e.preventDefault()
        this.moveSelection(1)
      } else if (key === 'arrowup') {
        e.preventDefault()
        this.moveSelection(-1)
      } else if (key === 'enter') {
        e.preventDefault()
        this.chooseActive()
      }
    },
    moveSelection(step) {
      const len = this.searchResults.length
      if (!len) return
      this.activeIndex = (this.activeIndex + step + len) % len
    },
    chooseActive() {
      const item = this.searchResults[this.activeIndex]
      if (item) this.gotoMenu(item)
    },
    gotoMenu(item) {
      this.searchVisible = false
      if (item.path !== this.$route.path) {
        this.$router.push(item.path).catch(() => {})
      }
    }
  }
}
</script>

<style lang="scss" scoped>
.navbar {
  flex-shrink: 0;
  height: var(--navbar-height, 56px);
  display: flex;
  align-items: center;
  padding: 0 16px;
  background: var(--color-header-bg);
  border-bottom: 1px solid var(--color-header-border, var(--color-border-light));
  color: var(--color-header-text);
}

/* 品牌区：主色方块 + 系统名，右侧细分隔线对齐侧栏视觉 */
.navbar-brand {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  height: 100%;
  padding-right: 18px;
  margin-right: 16px;
  border-right: 1px solid var(--color-border-light);
  cursor: pointer;

  .brand-mark {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    width: 32px;
    height: 32px;
    border-radius: 9px;
    color: #fff;
    font-size: 18px;
    background: var(--el-color-primary, #409eff);
    box-shadow: 0 4px 10px rgba(var(--el-color-primary-rgb, 64, 158, 255), 0.28);
  }
  .brand-name {
    margin-left: 10px;
    font-size: 16px;
    font-weight: 600;
    letter-spacing: 0.2px;
    white-space: nowrap;
  }
}

.navbar-left {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
}

/* 统一的头部图标按钮：hover 才有浅底，避免一排图标钉在栏上 */
.nav-action {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  margin-right: 4px;
  border-radius: 8px;
  font-size: 17px;
  color: var(--color-text-secondary);
  cursor: pointer;
  transition: color 0.2s, background-color 0.2s;

  &:hover {
    color: var(--el-color-primary, #409eff);
    background: var(--color-header-hover, rgba(0, 0, 0, 0.04));
  }
}

/* 混合导航：底部指示线选中态 */
.mix-nav {
  display: flex;
  align-items: center;
  height: 100%;
  margin-left: 6px;
}
.mix-item {
  position: relative;
  display: flex;
  align-items: center;
  height: 100%;
  padding: 0 14px;
  font-size: 14px;
  color: var(--color-text-secondary);
  cursor: pointer;
  transition: color 0.2s, background-color 0.2s;

  i {
    margin-right: 6px;
    font-size: 16px;
  }
  &:hover {
    color: var(--el-color-primary, #409eff);
    background: var(--color-header-hover, rgba(0, 0, 0, 0.04));
  }
  &.active {
    color: var(--el-color-primary, #409eff);
    font-weight: 600;
    &::after {
      content: '';
      position: absolute;
      left: 14px;
      right: 14px;
      bottom: 0;
      height: 2px;
      border-radius: 2px 2px 0 0;
      background: var(--el-color-primary, #409eff);
    }
  }
}

.navbar-breadcrumb {
  margin-left: 6px;
  overflow: hidden;
  white-space: nowrap;
  font-size: 13px;

  ::v-deep .el-breadcrumb__inner {
    font-size: 13px;
    font-weight: 400;
    color: var(--color-text-secondary);
  }
  ::v-deep .el-breadcrumb__item:last-child .el-breadcrumb__inner {
    font-weight: 600;
    color: var(--color-text);
  }
}

.navbar-right {
  flex-shrink: 0;
  display: flex;
  align-items: center;
}

/* 搜索触发器：输入框外形，点击唤起全局搜索 */
.nav-search-trigger {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  height: 32px;
  padding: 0 10px;
  margin-right: 10px;
  font-family: inherit;
  font-size: 13px;
  color: var(--color-text-placeholder);
  background: var(--color-bg);
  border: 1px solid transparent;
  border-radius: 8px;
  cursor: pointer;
  transition: color 0.2s, border-color 0.2s;

  i { font-size: 15px; }
  .search-placeholder { white-space: nowrap; }
  kbd {
    font-family: inherit;
    font-size: 11px;
    line-height: 18px;
    padding: 0 5px;
    color: var(--color-text-placeholder);
    background: var(--color-card-bg);
    border: 1px solid var(--color-border);
    border-radius: 4px;
  }
  &:hover {
    color: var(--color-text-secondary);
    border-color: var(--el-color-primary, #409eff);
  }
}
.nav-divider {
  width: 1px;
  height: 20px;
  margin-right: 10px;
  background: var(--color-border);
}

.avatar-container {
  margin-left: 6px;
  cursor: pointer;
}
.avatar-wrapper {
  display: flex;
  align-items: center;
  gap: 8px;
  height: 36px;
  padding: 0 8px;
  border-radius: 8px;
  font-size: 13px;
  color: var(--color-header-text);
  transition: background-color 0.2s;

  &:hover { background: var(--color-header-hover, rgba(0, 0, 0, 0.04)); }
  .nickname {
    max-width: 90px;
    overflow: hidden;
    white-space: nowrap;
    text-overflow: ellipsis;
  }
  .el-icon-arrow-down {
    font-size: 12px;
    color: var(--color-text-placeholder);
  }
}

/* 窄屏：搜索框收成图标，昵称隐藏，保证工具区不挤爆面包屑 */
@media (max-width: 1100px) {
  .nav-search-trigger {
    width: 34px;
    padding: 0;
    justify-content: center;
    .search-placeholder,
    kbd { display: none; }
  }
  .avatar-wrapper .nickname { display: none; }
}
</style>
