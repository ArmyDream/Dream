/**
 * axios 封装：多后端支持、自动携带 token 头、统一错误提示、401 跳登录
 *
 * 多后端用法：
 * 1) 默认后端：baseURL 取自 VUE_APP_BASE_API（默认 /api），对应 vue.config.js 中 /api 代理
 * 2) 单请求指定其他后端：config 传入 prefix（即代理前缀），例如
 *    request({ url: '/file/upload', method: 'post', prefix: '/file' })
 * 3) 为某后端建立独立实例：const fileRequest = createRequest('/file')
 */
import axios from 'axios'
import { BUTTON_TEXTS } from '@/config'
import { Message, MessageBox } from 'element-ui'
import store from '@/store'
import router from '@/router'
import { getToken, getTokenName } from '@/utils/auth'

// 默认 baseURL，不写死：来自环境变量，缺省回退到 /api
const DEFAULT_BASE_API = process.env.VUE_APP_BASE_API || '/api'

// 防止 401 时重复弹框
let reloginShowing = false

/** 401 处理：提示后清理登录态并跳转登录页 */
function handleUnauthorized() {
  if (reloginShowing) return
  reloginShowing = true
  MessageBox.confirm('登录状态已失效，请重新登录', '系统提示', {
    confirmButtonText: '重新登录',
    cancelButtonText: BUTTON_TEXTS.CANCEL,
    type: 'warning'
  }).then(() => {
    store.dispatch('user/resetToken').then(() => {
      router.push(`/login?redirect=${encodeURIComponent(router.currentRoute.fullPath)}`)
    })
  }).catch(() => {
    // 点「取消」或关闭弹窗会 reject('cancel'/'close')，不接住会冒成 Uncaught runtime error
  }).finally(() => {
    reloginShowing = false
  })
}

/** HTTP 状态码 → 友好提示：接口不可用时不再裸露 "Request failed with status code 500" */
const STATUS_TEXT = {
  400: '请求参数有误',
  403: '没有操作权限',
  404: '请求的接口不存在',
  405: '请求方法不被允许',
  408: '请求超时，请稍后重试',
  429: '操作过于频繁，请稍后再试',
  500: '服务器繁忙，请稍后重试',
  501: '服务未实现',
  502: '网关错误，服务暂不可用',
  503: '服务暂时不可用，请稍后重试',
  504: '服务响应超时，请稍后重试'
}

/** 正在展示的错误文案：相同提示在关闭前只弹一次，避免接口批量失败时刷屏 */
const activeErrors = new Set()
function notifyError(message, duration = 3000) {
  const text = String(message || '')
  if (!text || activeErrors.has(text)) return
  activeErrors.add(text)
  Message({ message: text, type: 'error', duration })
  setTimeout(() => activeErrors.delete(text), duration)
}

/** 把后端/网络错误翻译成友好提示：优先后端 msg，否则按状态码或网络情况兜底 */
function friendlyErrorText(error) {
  const res = error.response && error.response.data
  if (res && typeof res.msg === 'string' && res.msg) return res.msg
  const status = error.response && error.response.status
  if (!status) {
    if (error.code === 'ECONNABORTED' || /timeout/i.test(error.message || '')) return '请求超时，请稍后重试'
    return '网络连接失败，请检查网络后重试'
  }
  return STATUS_TEXT[status] || (status >= 500 ? '服务异常，请稍后重试' : '请求失败，请稍后重试')
}

// 请求拦截器：token 头注入 + 单请求 prefix 覆盖 baseURL（多后端）
function requestInterceptor(config) {
  // 指定代理前缀后，覆盖当前请求的 baseURL，从而路由到不同后端
  if (config.prefix) {
    config.baseURL = config.prefix
    delete config.prefix
  }
  const token = getToken()
  if (token) {
    config.headers[getTokenName()] = token
  }
  return config
}

function responseInterceptorSuccess(response) {
  const res = response.data
  // 二进制流直接放行
  if (response.config.responseType === 'blob' || response.config.responseType === 'arraybuffer') {
    return res
  }
  if (res.code === 200) {
    return res
  }
  if (res.code === 401) {
    handleUnauthorized()
    return Promise.reject(new Error(res.msg || '未认证'))
  }
  notifyError(res.msg || '请求失败')
  return Promise.reject(new Error(res.msg || '请求失败'))
}

function responseInterceptorError(error) {
  const status = error.response && error.response.status
  const res = error.response && error.response.data
  if (status === 401 || (res && res.code === 401)) {
    handleUnauthorized()
  } else {
    notifyError(friendlyErrorText(error))
  }
  return Promise.reject(error)
}

/**
 * 创建 axios 实例工厂：不同 baseURL（代理前缀）各自对应不同后端
 * @param {string} baseURL 代理前缀，如 '/api'、'/file'，缺省取 VUE_APP_BASE_API
 */
export function createRequest(baseURL = DEFAULT_BASE_API) {
  const service = axios.create({ baseURL, timeout: 30000 })
  service.interceptors.request.use(requestInterceptor, error => Promise.reject(error))
  service.interceptors.response.use(responseInterceptorSuccess, responseInterceptorError)
  return service
}

// 默认实例：主后端
const service = createRequest()

export default service