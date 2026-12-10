/**
 * 用户自定义列接口：列视图查询 / 覆盖式保存 / 重置。
 * 显示顺序统一使用 sortNo（对应数据库 sort_no），查询列视图与保存列配置均遵循此约定。
 */
import request from '@/utils/request'

export function getUserColumns(pageKey) {
  return request({ url: '/system/column/user/get', method: 'post', data: { pageKey } })
}

export function saveUserColumns(pageKey, columns) {
  return request({ url: '/system/column/user/save', method: 'post', data: { pageKey, columns } })
}

export function resetUserColumns(pageKey) {
  return request({ url: '/system/column/user/reset', method: 'post', data: { pageKey } })
}
