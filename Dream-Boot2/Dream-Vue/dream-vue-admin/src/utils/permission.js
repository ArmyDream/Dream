/**
 * 权限判断：与 v-permission 指令同一套规则（超级管理员放行，或 permissions 命中其一）
 * 指令负责把无权限的元素从 DOM 移除，声明式配置（TableActions）用它决定是否渲染
 */
import store from '@/store'

export function hasPermission(value) {
  if (!value) return true
  if (store.getters.superAdmin) return true
  const needPerms = Array.isArray(value) ? value : [value]
  const permissions = store.getters.permissions || []
  return needPerms.some(p => permissions.indexOf(p) !== -1)
}
