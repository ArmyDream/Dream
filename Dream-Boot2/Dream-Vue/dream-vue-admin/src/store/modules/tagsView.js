/**
 * 标签页模块：维护已打开的页面标签（visitedViews）与 keep-alive 缓存列表（cachedViews）
 * 两个列表持久化到 localStorage，刷新或关闭浏览器后再进来还是同一批标签（key 命名沿用 settings 模块）
 * 是否持久化由「项目配置 → 刷新后保留页签」控制，开关值存在 settings 模块里
 */
import settingsModule from './settings'

const STORAGE_KEY = 'dream-tags-view'

/* ESM 保证被导入模块先执行完，所以这里能直接读到 settings 已校验过的开关初值 */
let persistEnabled = settingsModule.state.persistTags

function getStored() {
  try {
    const raw = JSON.parse(localStorage.getItem(STORAGE_KEY) || '{}')
    return {
      visitedViews: Array.isArray(raw.visitedViews) ? raw.visitedViews : [],
      cachedViews: Array.isArray(raw.cachedViews) ? raw.cachedViews : []
    }
  } catch (e) {
    return { visitedViews: [], cachedViews: [] }
  }
}

/** 标签只需 path/fullPath/query/name/title/affix，均可 JSON 序列化 */
function persist(state) {
  if (!persistEnabled) return
  localStorage.setItem(STORAGE_KEY, JSON.stringify({
    visitedViews: state.visitedViews,
    cachedViews: state.cachedViews
  }))
}

const stored = getStored()

const state = {
  visitedViews: stored.visitedViews,
  cachedViews: stored.cachedViews
}

const mutations = {
  ADD_VIEW(state, view) {
    if (!state.visitedViews.some(v => v.path === view.path)) {
      state.visitedViews.push(view)
      /* 固定标签（首页）恒在最左：直接访问其它菜单时首页标签会是后追加的，需重排到队首，
         非固定标签仍按访问顺序排列 */
      state.visitedViews = [
        ...state.visitedViews.filter(v => v.affix),
        ...state.visitedViews.filter(v => !v.affix)
      ]
      persist(state)
    }
  },
  /**
   * 回写页面组件名。keep-alive 的 include 匹配组件 name，而路由 name 是菜单 ID，
   * 两者不能混用；因此标签创建后需在页面渲染完成时补上真实组件名。
   */
  SET_VIEW_CACHE_NAME(state, { path, cacheName }) {
    const view = state.visitedViews.find(v => v.path === path)
    if (!view || !cacheName) return
    const previous = view.cacheName
    view.cacheName = cacheName
    if (previous && previous !== cacheName) {
      const oldIndex = state.cachedViews.indexOf(previous)
      if (oldIndex !== -1) state.cachedViews.splice(oldIndex, 1)
    }
    if (!state.cachedViews.includes(cacheName)) state.cachedViews.push(cacheName)
    persist(state)
  },
  DEL_VIEW(state, view) {
    const index = state.visitedViews.findIndex(v => v.path === view.path)
    if (index !== -1) state.visitedViews.splice(index, 1)
    const ci = state.cachedViews.indexOf(view.cacheName || view.name)
    if (ci !== -1) state.cachedViews.splice(ci, 1)
    persist(state)
  },
  DEL_CACHED_VIEW(state, view) {
    const ci = state.cachedViews.indexOf(view.cacheName || view.name)
    if (ci !== -1) state.cachedViews.splice(ci, 1)
    persist(state)
  },
  DEL_OTHERS(state, view) {
    state.visitedViews = state.visitedViews.filter(v => v.affix || v.path === view.path)
    state.cachedViews = state.visitedViews.map(v => v.cacheName || v.name).filter(Boolean)
    persist(state)
  },
  DEL_LEFT(state, view) {
    const index = state.visitedViews.findIndex(v => v.path === view.path)
    if (index === -1) return
    state.visitedViews = state.visitedViews.filter((v, i) => i >= index || v.affix)
    state.cachedViews = state.visitedViews.map(v => v.cacheName || v.name).filter(Boolean)
    persist(state)
  },
  DEL_RIGHT(state, view) {
    const index = state.visitedViews.findIndex(v => v.path === view.path)
    if (index === -1) return
    state.visitedViews = state.visitedViews.filter((v, i) => i <= index || v.affix)
    state.cachedViews = state.visitedViews.map(v => v.cacheName || v.name).filter(Boolean)
    persist(state)
  },
  DEL_ALL(state) {
    state.visitedViews = state.visitedViews.filter(v => v.affix)
    state.cachedViews = state.visitedViews.map(v => v.cacheName || v.name).filter(Boolean)
    persist(state)
  },
  CLEAR_VIEWS(state) {
    state.visitedViews = []
    state.cachedViews = []
    localStorage.removeItem(STORAGE_KEY)
  }
}

const actions = {
  addView({ commit }, view) {
    commit('ADD_VIEW', view)
  },
  delView({ commit, state }, view) {
    return new Promise(resolve => {
      commit('DEL_VIEW', view)
      resolve([...state.visitedViews])
    })
  },
  /** 页面渲染后回写真实组件名，供 keep-alive include 使用 */
  setCacheName({ commit }, payload) {
    commit('SET_VIEW_CACHE_NAME', payload)
  },
  delCachedView({ commit }, view) {
    return new Promise(resolve => {
      commit('DEL_CACHED_VIEW', view)
      resolve()
    })
  },
  delOthersViews({ commit, state }, view) {
    return new Promise(resolve => {
      commit('DEL_OTHERS', view)
      resolve([...state.visitedViews])
    })
  },
  delLeftViews({ commit, state }, view) {
    return new Promise(resolve => {
      commit('DEL_LEFT', view)
      resolve([...state.visitedViews])
    })
  },
  delRightViews({ commit, state }, view) {
    return new Promise(resolve => {
      commit('DEL_RIGHT', view)
      resolve([...state.visitedViews])
    })
  },
  delAllViews({ commit, state }) {
    return new Promise(resolve => {
      commit('DEL_ALL')
      resolve([...state.visitedViews])
    })
  },
  /** 清空标签与持久化数据（登出用，避免同一浏览器里下一个用户继承上一个用户的标签） */
  clearViews({ commit }) {
    commit('CLEAR_VIEWS')
  },
  /**
   * 页签持久化开关（由 settings/setPersistTags 转达）：
   * 关掉时只停写并清掉旧快照，当前已打开的页签不动，避免关个开关就把用户正在看的标签清空
   */
  setPersist({ state }, enabled) {
    persistEnabled = !!enabled
    if (persistEnabled) {
      persist(state)
    } else {
      localStorage.removeItem(STORAGE_KEY)
    }
  }
}

export default {
  namespaced: true,
  state,
  mutations,
  actions
}