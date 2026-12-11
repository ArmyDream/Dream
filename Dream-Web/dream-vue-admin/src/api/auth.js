/**
 * 认证接口：登录 / 登出 / 用户档案 / 是否登录 / 个人中心
 */
import request from '@/utils/request'

export function login(data) {
  return request({ url: '/auth/login', method: 'post', data })
}

export function logout() {
  return request({ url: '/auth/logout', method: 'post' })
}

export function getProfile() {
  return request({ url: '/auth/profile', method: 'get' })
}

export function isLogin() {
  return request({ url: '/auth/isLogin', method: 'get' })
}

/** 个人中心：更新本人基本资料（昵称/手机/邮箱/性别/头像），返回最新档案 */
export function updateProfile(data) {
  return request({ url: '/auth/profile/update', method: 'post', data })
}

/** 个人中心：修改本人密码（成功后服务端强制登出） */
export function updatePassword(data) {
  return request({ url: '/auth/password/update', method: 'post', data })
}
