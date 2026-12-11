/**
 * 用户模块：登录 / 登出 / 档案 / 权限判断
 */
import { login, logout, getProfile } from '@/api/auth'
import {
  getToken, setToken, setTokenName,
  getProfile as getCachedProfile, setProfile, clearAuth
} from '@/utils/auth'

/** 首屏同步恢复：刷新时 profile 来自 localStorage，权限必须从同一份档案一起恢复，
 *  否则 v-permission 在 inserted 阶段读到空数组会把按钮永久移除（它只有 inserted 钩子）。 */
const cachedProfile = getCachedProfile()

const state = {
  token: getToken(),
  profile: cachedProfile,
  // 缓存档案只用于首帧；profileLoaded 标记本次会话是否已向服务端刷新过（刷新页面会重置）
  profileLoaded: false,
  permissions: (cachedProfile && cachedProfile.permissions) || [],
  superAdmin: !!(cachedProfile && cachedProfile.superAdmin)
}

const mutations = {
  SET_TOKEN(state, token) {
    state.token = token
  },
  SET_PROFILE(state, profile) {
    state.profile = profile
    state.permissions = (profile && profile.permissions) || []
    state.superAdmin = !!(profile && profile.superAdmin)
  },
  SET_PROFILE_LOADED(state, loaded) {
    state.profileLoaded = loaded
  }
}

const actions = {
  /** 登录：保存 tokenName 与 accessToken */
  login({ commit }, loginForm) {
    return new Promise((resolve, reject) => {
      login(loginForm).then(res => {
        const data = res.data || {}
        setTokenName(data.tokenName || 'token')
        setToken(data.accessToken)
        commit('SET_TOKEN', data.accessToken)
        // 新登录必须按新账号重新拉取菜单树与档案
        commit('SET_PROFILE_LOADED', false)
        commit('permission/SET_ROUTES', [], { root: true })
        commit('permission/RESET_ROUTES_LOADED', null, { root: true })
        resolve(res)
      }).catch(reject)
    })
  },

  /** 拉取用户档案并缓存 */
  getProfile({ commit }) {
    return new Promise((resolve, reject) => {
      getProfile().then(res => {
        const profile = res.data
        setProfile(profile)
        commit('SET_PROFILE', profile)
        commit('SET_PROFILE_LOADED', true)
        resolve(profile)
      }).catch(reject)
    })
  },

  /** 登出：调用后端后清理本地状态 */
  logout({ commit, dispatch }) {
    return new Promise(resolve => {
      logout().catch(() => {}).finally(() => {
        clearAuth()
        commit('SET_TOKEN', null)
        commit('SET_PROFILE', null)
        commit('SET_PROFILE_LOADED', false)
        // 换账号登录必须重新拉菜单树，否则会沿用上一人的动态路由
        // SET_ROUTES 会把 routesLoaded 置 true，故最后再复位该标志
        commit('permission/SET_ROUTES', [], { root: true })
        commit('permission/RESET_ROUTES_LOADED', null, { root: true })
        dispatch('tagsView/clearViews', null, { root: true })
        resolve()
      })
    })
  },

  /** 仅清理本地登录态（401 时用） */
  resetToken({ commit, dispatch }) {
    return new Promise(resolve => {
      clearAuth()
      commit('SET_TOKEN', null)
      commit('SET_PROFILE', null)
      commit('SET_PROFILE_LOADED', false)
      // 401 后重新登录同样要重建菜单树
      commit('permission/SET_ROUTES', [], { root: true })
      commit('permission/RESET_ROUTES_LOADED', null, { root: true })
      dispatch('tagsView/clearViews', null, { root: true })
      resolve()
    })
  }
}

export default {
  namespaced: true,
  state,
  mutations,
  actions
}
