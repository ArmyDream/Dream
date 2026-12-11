/**
 * 主题模块：明暗模式 + 主色切换，持久化到 localStorage
 */
import { getStoredTheme, storeTheme, applyTheme, normalizePrimary, resolveMode, DEFAULT_PRIMARY } from '@/utils/theme'

const state = {
  mode: 'light',
  primary: DEFAULT_PRIMARY
}

const mutations = {
  SET_MODE(state, mode) {
    state.mode = mode
  },
  SET_PRIMARY(state, primary) {
    state.primary = primary
  }
}

const getters = {
  /** 实际生效的明暗：auto 由系统偏好解析，顶栏图标和提示文案都读这个，不看原始 mode */
  effectiveMode: state => resolveMode(state.mode)
}

const actions = {
  /** 初始化主题（页面加载时调用） */
  initTheme({ commit }) {
    const theme = getStoredTheme()
    commit('SET_MODE', theme.mode)
    commit('SET_PRIMARY', theme.primary)
    applyTheme(theme)
  },
  /**
   * 一键切换明暗（顶栏图标用）。
   * 按「当前实际生效」的明暗翻转：auto / eye 下用户看到的就是深色，再点一次要回浅色，
   * 直接比较 state.mode 会把 auto 解析出来的深色当成「非深色」再切一次深色。
   */
  toggleMode({ commit, state }) {
    const mode = resolveMode(state.mode) === 'dark' ? 'light' : 'dark'
    commit('SET_MODE', mode)
    const theme = { mode, primary: state.primary }
    storeTheme(theme)
    applyTheme(theme)
  },
  /** 直接设置主题模式：light / dark / eye / auto */
  setMode({ commit, state }, mode) {
    if (!['light', 'dark', 'eye', 'auto'].includes(mode)) return
    if (mode === state.mode) return
    commit('SET_MODE', mode)
    const theme = { mode, primary: state.primary }
    storeTheme(theme)
    applyTheme(theme)
  },
  /** 设置主色 */
  setPrimary({ commit, state }, primary) {
    const color = normalizePrimary(primary)
    if (color === state.primary) return
    commit('SET_PRIMARY', color)
    const theme = { mode: state.mode, primary: color }
    storeTheme(theme)
    applyTheme(theme)
  },
  /** 恢复默认主题：浅色模式 + 默认主色 */
  resetTheme({ commit }) {
    commit('SET_MODE', 'light')
    commit('SET_PRIMARY', DEFAULT_PRIMARY)
    const theme = { mode: 'light', primary: DEFAULT_PRIMARY }
    storeTheme(theme)
    applyTheme(theme)
  }
}

export default {
  namespaced: true,
  state,
  getters,
  mutations,
  actions
}
