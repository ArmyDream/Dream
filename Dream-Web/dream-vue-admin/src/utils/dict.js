/**
 * 字典翻译工具：配合 store/modules/dict 使用
 * 使用方式：{{ row.status | dictLabel('sys_enable_status') }}
 * 或组件内：this.$dictLabel('sys_enable_status', value)
 */
import store from '@/store'

/** 将字典值翻译为标签文本 */
export function dictFilter(value, dictCode) {
  const list = store.getters.dictMap[dictCode]
  if (!list || !list.length) {
    // 未加载时异步拉取，下次渲染生效
    store.dispatch('dict/loadDict', dictCode)
    return value
  }
  const item = list.find(d => String(d.dictValue) === String(value))
  return item ? item.dictLabel : value
}

/** 取字典项（含颜色与语义样式） */
export function getDictItem(dictCode, value) {
  const list = store.getters.dictMap[dictCode]
  if (!list || !list.length) {
    store.dispatch('dict/loadDict', dictCode)
    return null
  }
  return list.find(d => String(d.dictValue) === String(value)) || null
}

/** 取字典项语义样式，可直接用于 el-tag / el-button 的 type */
export function getDictStyle(dictCode, value) {
  const item = getDictItem(dictCode, value)
  return item ? (item.dictStyle || '') : ''
}
