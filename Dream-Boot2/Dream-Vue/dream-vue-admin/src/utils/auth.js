/**
 * 登录凭证存取：tokenName / accessToken / 用户档案统一走 localStorage
 */
const TOKEN_NAME_KEY = 'Dream-Token-Name'
const TOKEN_VALUE_KEY = 'Dream-Token-Value'
const PROFILE_KEY = 'Dream-Profile'

export function getTokenName() {
  return localStorage.getItem(TOKEN_NAME_KEY) || 'token'
}

export function setTokenName(name) {
  localStorage.setItem(TOKEN_NAME_KEY, name)
}

export function getToken() {
  return localStorage.getItem(TOKEN_VALUE_KEY)
}

export function setToken(token) {
  localStorage.setItem(TOKEN_VALUE_KEY, token)
}

export function removeToken() {
  localStorage.removeItem(TOKEN_NAME_KEY)
  localStorage.removeItem(TOKEN_VALUE_KEY)
}

export function getProfile() {
  const str = localStorage.getItem(PROFILE_KEY)
  try {
    return str ? JSON.parse(str) : null
  } catch (e) {
    return null
  }
}

export function setProfile(profile) {
  localStorage.setItem(PROFILE_KEY, JSON.stringify(profile || {}))
}

export function removeProfile() {
  localStorage.removeItem(PROFILE_KEY)
}

/** 清空全部登录状态 */
export function clearAuth() {
  removeToken()
  removeProfile()
}
