/**
 * 系统模块 api 集合：各业务模块标准 CRUD（路径以后端 Controller 为准）
 */
import { createCrudApi } from './crud'
import request from '@/utils/request'

/** 用户管理：标准 CRUD + 重置密码 */
export const userApi = {
  ...createCrudApi('/system/user'),
  /**
   * 重置用户密码
   * @param {String} userId 用户 ID
   * @param {String} newPwd 新密码
   */
  resetPwd(userId, newPwd) {
    return request({ url: '/system/user/resetPwd', method: 'post', data: { userId, newPwd } })
  },
  /** 查询用户已有角色 ID */
  listRoleIds(userId) {
    return request({ url: '/system/user/listRoleIds', method: 'post', data: { id: userId } })
  },
  /** 批量追加角色授权 */
  batchAssignRoles(userIds, roleIds) {
    return request({ url: '/system/user/assignRolesBatch', method: 'post', data: { userIds, roleIds } })
  },
  /** 按 id 集合批量查用户（编辑回显已选用户名） */
  getBatch(ids) {
    return request({ url: '/system/user/get/batch', method: 'post', data: ids })
  }
}
export const roleApi = {
  ...createCrudApi('/system/role'),
  /** 查询角色已分配菜单 ID */
  listMenuIds(roleId) {
    return request({ url: '/system/role/listMenuIds', method: 'post', data: { id: roleId } })
  },
  /** 保存角色菜单权限 */
  assignMenus(roleId, menuIds) {
    return request({ url: '/system/role/assignMenus', method: 'post', data: { roleId, menuIds } })
  },
  /** 查询角色已授权用户 */
  listUsers(roleId) {
    return request({ url: '/system/role/listUsers', method: 'post', data: { id: roleId } })
  },
  /** 追加用户授权 */
  addUsers(roleId, userIds) {
    return request({ url: '/system/role/addUsers', method: 'post', data: { roleId, userIds } })
  },
  /** 批量取消用户授权 */
  removeUsers(roleId, userIds) {
    return request({ url: '/system/role/removeUsers', method: 'post', data: { roleId, userIds } })
  }
}
export const deptApi = {
  ...createCrudApi('/system/dept'),
  /** 全量部门树数据（扁平列表，前端按 parentId 组装） */
  tree() {
    return request({ url: '/system/dept/tree', method: 'get' })
  }
}
export const postApi = {
  ...createCrudApi('/system/post'),
  /** 查询用户已有岗位 ID */
  listPostIdsByUser(userId) {
    return request({ url: '/system/post/listPostIdsByUser', method: 'post', data: { id: userId } })
  }
}
export const menuApi = createCrudApi('/system/menu')
export const dictTypeApi = createCrudApi('/system/dict/type')
export const dictDataApi = createCrudApi('/system/dict/data')
export const tenantApi = createCrudApi('/system/tenant')
export const areaApi = createCrudApi('/system/area')
export const columnDefineApi = createCrudApi('/system/column/define')
export const operLogApi = createCrudApi('/system/log/operLog')
export const loginLogApi = {
  ...createCrudApi('/system/log/loginLog'),
  /** 清空当前租户全部登录日志 */
  clean() {
    return request({ url: '/system/log/loginLog/clean', method: 'post' })
  }
}
export const errorLogApi = createCrudApi('/system/log/errorLog')
export const dataChangeApi = createCrudApi('/system/log/dataChangeRecord')

/** 文件管理：标准 CRUD + 上传 / 预览 / 下载 */
export const fileApi = {
  ...createCrudApi('/system/file'),
  /**
   * 按 id 集合批量查文件（逗号分隔 id 回显用；避免 get(id) 累加预览次数）
   * @param {Array<String>} ids 文件 id 数组
   */
  getBatch(ids) {
    return request({ url: '/system/file/get/batch', method: 'post', data: ids })
  },
  /**
   * 上传文件（multipart/form-data）
   * @param {FormData} formData file + businessType + storageType/bucket/persist（可选）
   * @param {Function} [onUploadProgress] 上传进度回调
   */
  upload(formData, onUploadProgress) {
    return request({ url: '/system/file/upload', method: 'post', data: formData, onUploadProgress })
  },
  /**
   * 预览文件（返回 Blob）
   * @param {String} id 文件记录 ID
   */
  preview(id) {
    return request({ url: '/system/file/preview', method: 'post', data: { id }, responseType: 'blob' })
  },
  /**
   * 下载文件（返回 Blob）
   * @param {String} id 文件记录 ID
   */
  download(id) {
    return request({ url: '/system/file/download', method: 'post', data: { id }, responseType: 'blob' })
  }
}

/** 通知公告：标准 CRUD + 详情聚合 / 阅读标记 / 阅读用户 */
export const noticeApi = {
  ...createCrudApi('/system/notice'),
  /** 详情聚合（机构/用户名称、附件文件名、阅读人数） */
  detail(id) {
    return request({ url: '/system/notice/detail', method: 'post', data: { id } })
  },
  /** 标记当前用户已阅读（幂等：重复打开不重复记录） */
  recordRead(id) {
    return request({ url: '/system/notice/read', method: 'post', data: { id } })
  },
  /** 阅读用户分页（params: { noticeId, pageNum, pageSize }） */
  readers(params) {
    return request({ url: '/system/notice/readers', method: 'post', data: params })
  },
  /** 当前用户未读公告（顶栏铃铛：{ count, notices }） */
  unread() {
    return request({ url: '/system/notice/unread', method: 'post' })
  },
  /** 标记当前用户全部未读公告为已读，返回本次标记条数 */
  readAll() {
    return request({ url: '/system/notice/readAll', method: 'post' })
  }
}
