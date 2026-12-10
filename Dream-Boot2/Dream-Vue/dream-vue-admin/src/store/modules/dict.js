/**
 * 字典模块：按 dictCode 缓存字典数据，避免重复请求
 */
import { dictDataApi } from '@/api/system'

const state = {
  // { dictCode: [ { dictValue, dictLabel, dictColor, ... } ] }
  dictMap: {}
}

const mutations = {
  SET_DICT(state, { dictCode, list }) {
    state.dictMap = { ...state.dictMap, [dictCode]: list }
  },
  CLEAR_DICT(state, dictCode) {
    const dictMap = { ...state.dictMap }
    delete dictMap[dictCode]
    state.dictMap = dictMap
  }
}

// 进行中的请求去重
const pending = {}

const actions = {
  /** 按 dictCode 加载字典（已缓存则直接返回） */
  loadDict({ commit, state }, dictCode) {
    if (!dictCode) return Promise.resolve([])
    const cached = state.dictMap[dictCode]
    if (cached) return Promise.resolve(cached)
    if (pending[dictCode]) return pending[dictCode]
    pending[dictCode] = dictDataApi.list({ dictCode, status: '0' }).then(res => {
      const list = res.data || []
      commit('SET_DICT', { dictCode, list })
      delete pending[dictCode]
      return list
    }).catch(() => {
      delete pending[dictCode]
      return []
    })
    return pending[dictCode]
  },
  /** 清除指定字典缓存 */
  clearDict({ commit }, dictCode) {
    if (dictCode) commit('CLEAR_DICT', dictCode)
  },
  /** 字典维护后刷新缓存，保证下拉与标签立即生效 */
  refreshDict({ commit, dispatch }, dictCode) {
    if (!dictCode) return Promise.resolve([])
    commit('CLEAR_DICT', dictCode)
    delete pending[dictCode]
    return dispatch('loadDict', dictCode)
  }
}

export default {
  namespaced: true,
  state,
  mutations,
  actions
}
