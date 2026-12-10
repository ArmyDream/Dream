/**
 * 菜单接口：当前用户菜单树（动态路由与侧边栏数据源）
 */
import request from '@/utils/request'

export function getUserMenus() {
  return request({ url: '/system/menu/listUserMenus', method: 'get' })
}

export function listPerms() {
  return request({ url: '/system/menu/listPerms', method: 'get' })
}