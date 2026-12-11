/**
 * 布局设置模块：布局风格 / 侧边栏主题 / 是否显示标签页与页签图标 / 刷新后是否保留页签 / 底部版权 / 折叠，持久化到 localStorage
 * 系统名称（appName / appShortName）为代码级固定配置，见 src/settings.js，不参与持久化
 */
import appConfig from '@/settings'

const STORAGE_KEY = 'dream-settings'

/** 合法布局风格，与 layout/index.vue 的分支一一对应；脏值会让侧边栏和菜单入口同时消失 */
const LAYOUT_STYLES = ['classic', 'topnav', 'columns', 'mix', 'full']
/** 合法侧边栏主题，与 styles/variables.scss 的 .sidebar-* 规则对应（dark 走 :root 默认令牌） */
const SIDEBAR_THEMES = ['dark', 'light', 'blue', 'purple', 'green', 'gray']

function getStored() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    return raw ? JSON.parse(raw) : {}
  } catch (e) {
    return {}
  }
}

const stored = getStored()

const state = {
  // 布局风格：classic（侧边+顶栏）/ topnav（顶部导航）/ columns（分栏）/ mix（混合）/ full（内容全屏）
  layoutStyle: LAYOUT_STYLES.includes(stored.layoutStyle) ? stored.layoutStyle : 'classic',
  // 侧边栏主题：dark（深色）/ light（浅色）/ blue / purple / green / gray
  sidebarTheme: SIDEBAR_THEMES.includes(stored.sidebarTheme) ? stored.sidebarTheme : 'dark',
  // 系统名称：显示在侧边栏 logo 处，代码级配置（src/settings.js）
  appName: appConfig.appName || 'Dream Admin',
  // 折叠时显示的名称：留空则取系统名称首字符，代码级配置（src/settings.js）
  appShortName: appConfig.appShortName || '',
  showTagsView: stored.showTagsView !== false,
  // 页签图标默认显示，只有显式存过 false 才关闭
  showTagsIcon: stored.showTagsIcon !== false,
  // 刷新后保留页签：默认保留，显式存过 false 才不写 localStorage
  persistTags: stored.persistTags !== false,
  // 底部版权条：默认关闭，显式存过 true 才显示（内容见 AppFooter，取系统名称）
  showFooter: stored.showFooter === true,
  collapse: stored.collapse === true
}

const mutations = {
  SET_LAYOUT_STYLE(state, style) {
    state.layoutStyle = style
  },
  SET_SIDEBAR_THEME(state, theme) {
    state.sidebarTheme = theme
  },
  SET_SHOW_TAGS(state, show) {
    state.showTagsView = show
  },
  SET_SHOW_TAGS_ICON(state, show) {
    state.showTagsIcon = show
  },
  SET_PERSIST_TAGS(state, show) {
    state.persistTags = show
  },
  SET_SHOW_FOOTER(state, show) {
    state.showFooter = show
  },
  SET_COLLAPSE(state, collapse) {
    state.collapse = collapse
  }
}

function persist(state) {
  localStorage.setItem(STORAGE_KEY, JSON.stringify({
    layoutStyle: state.layoutStyle,
    sidebarTheme: state.sidebarTheme,
    showTagsView: state.showTagsView,
    showTagsIcon: state.showTagsIcon,
    persistTags: state.persistTags,
    showFooter: state.showFooter,
    collapse: state.collapse
  }))
}

const actions = {
  setLayoutStyle({ commit, state }, style) {
    if (!LAYOUT_STYLES.includes(style) || style === state.layoutStyle) return
    commit('SET_LAYOUT_STYLE', style)
    persist(state)
  },
  setSidebarTheme({ commit, state }, theme) {
    if (!SIDEBAR_THEMES.includes(theme) || theme === state.sidebarTheme) return
    commit('SET_SIDEBAR_THEME', theme)
    persist(state)
  },
  setShowTags({ commit, state }, show) {
    commit('SET_SHOW_TAGS', show)
    persist(state)
  },
  setShowTagsIcon({ commit, state }, show) {
    commit('SET_SHOW_TAGS_ICON', show)
    persist(state)
  },
  /** 刷新后是否保留页签：开关状态转达给 tagsView 模块，由它决定写不写本地存储 */
  setPersistTags({ commit, dispatch, state }, show) {
    commit('SET_PERSIST_TAGS', show)
    persist(state)
    dispatch('tagsView/setPersist', show, { root: true })
  },
  /** 底部版权条开关：只影响显示，无跨模块副作用 */
  setShowFooter({ commit, state }, show) {
    commit('SET_SHOW_FOOTER', show)
    persist(state)
  },
  /** 恢复默认布局设置 */
  resetSettings({ commit, dispatch, state }) {
    commit('SET_LAYOUT_STYLE', 'classic')
    commit('SET_SIDEBAR_THEME', 'dark')
    commit('SET_SHOW_TAGS', true)
    commit('SET_SHOW_TAGS_ICON', true)
    commit('SET_PERSIST_TAGS', true)
    commit('SET_SHOW_FOOTER', false)
    commit('SET_COLLAPSE', false)
    persist(state)
    dispatch('tagsView/setPersist', true, { root: true })
  },
  toggleCollapse({ commit, state }) {
    commit('SET_COLLAPSE', !state.collapse)
    persist(state)
  }
}

export default {
  namespaced: true,
  state,
  mutations,
  actions
}