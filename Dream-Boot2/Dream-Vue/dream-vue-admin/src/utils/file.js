/**
 * 文件展示地址解析：把列里的「文件值」换算成浏览器能直连的地址。
 *
 * 业务列存文件有两种写法，这里都兼容：
 * - 完整地址（http/https/blob/data 开头）→ 原样返回
 * - 路径（以 / 开头，或 dream/xx.png 这类相对路径）→ 拼 VUE_APP_FILE_BASE 前缀，
 *   例如 http://127.0.0.1/readfile + /dream/dream_avatar.png
 * - 文件 id（不含斜杠的一串字符）→ 返回空串。id→路径、id→byte[] 的接口还没建，
 *   等文件模块落地后在这个函数里接（两种预览方式都由它决定：能直连走前缀，云存储走 byte[]）。
 */

/**
 * 文件接口惰性加载：本工具被 Navbar 等布局组件直接引用，
 * 顶层 import api/system 会形成 utils/file → api → request → store → permission → router 的循环依赖
 * （router 的 constantRoutes 尚在 TDZ 即被 permission.js 读取，白屏），故改为使用时再取。
 */
function getFileApi() {
  return require('@/api/system').fileApi
}

/**
 * 文件访问前缀：优先读环境变量 VUE_APP_FILE_BASE；
 * 未配置（尤其打包后为空串）时回退到业务统一文件服务地址，
 * 避免拼出 /dream/... 这种站点内相对路径导致预览 404。
 */
const DEFAULT_FILE_BASE = 'http://127.0.0.1/dreamfile'
const FILE_BASE = (process.env.VUE_APP_FILE_BASE || DEFAULT_FILE_BASE).replace(/\/+$/, '')

const ABSOLUTE_URL = /^(https?:|blob:|data:)/i

/**
 * 解析单个文件值
 * @param {string} value 列里的原始值（地址或路径）
 * @returns {string} 可直连地址；解析不出来返回 ''
 */
export function resolveFileUrl(value) {
  const text = String(value === null || value === undefined ? '' : value).trim()
  if (!text) return ''
  if (ABSOLUTE_URL.test(text)) return text
  if (text.charAt(0) === '/') return `${FILE_BASE}${text}`
  if (text.indexOf('/') === -1) return ''
  return `${FILE_BASE}/${text}`
}

/**
 * 拆分逗号分隔的文件引用为数组（trim + 去空）。
 * 头像取第一个、表格图片列全量解析都从这里取，避免各处重复 split。
 * @param {String|Number} value 原始值，如 '1001,1002' 或 '/a.png,/b.png'
 * @returns {Array<String>} 引用数组
 */
export function splitFileRefs(value) {
  return String(value === null || value === undefined ? '' : value)
    .split(',').map(item => item.trim()).filter(Boolean)
}

// ==================== 文件操作公共方法（下载 / 预览 / 错误解析） ====================

/** 后端 error response 被 responseType=blob 当成 Blob 返回时，type 一般是 application/json */
export function isBlobError(blob) {
  return !!blob && typeof blob.type === 'string' && blob.type.indexOf('json') !== -1
}

/**
 * 解析错误 Blob 中的后端 msg
 * @returns {Promise<String>} 错误消息
 */
export function readBlobError(blob) {
  return new Promise(resolve => {
    if (!blob || typeof FileReader === 'undefined') {
      resolve('操作失败')
      return
    }
    const reader = new FileReader()
    reader.onload = () => {
      try {
        const res = JSON.parse(reader.result)
        resolve((res && res.msg) || '操作失败')
      } catch (e) {
        resolve('操作失败')
      }
    }
    reader.onerror = () => resolve('操作失败')
    reader.readAsText(blob)
  })
}

/**
 * Blob 下载：判断错误响应 → a[download] 触发下载 → 定时释放 URL。
 * @param {Blob} blob 文件二进制
 * @param {String} filename 下载文件名
 * @param {Function} [onError] 错误回调（组件里接 $message.error）
 * @returns {Promise<Boolean>} 是否成功发起下载
 */
export async function downloadBlob(blob, filename, onError) {
  if (isBlobError(blob)) {
    const msg = await readBlobError(blob)
    if (typeof onError === 'function') onError(msg)
    return false
  }
  if (!blob) {
    if (typeof onError === 'function') onError('文件不存在')
    return false
  }
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename || 'file'
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  setTimeout(() => URL.revokeObjectURL(url), 10000)
  return true
}

/**
 * Blob 新窗口预览：objectURL 打开新标签页，延迟释放（不能下载完立即 revoke，否则新窗口加载失败）。
 * @returns {Promise<Boolean>} 是否成功打开
 */
export async function openBlobWindow(blob, onError, revokeDelay = 60000) {
  if (isBlobError(blob)) {
    const msg = await readBlobError(blob)
    if (typeof onError === 'function') onError(msg)
    return false
  }
  if (!blob) {
    if (typeof onError === 'function') onError('文件不存在')
    return false
  }
  const url = URL.createObjectURL(blob)
  const opened = window.open(url, '_blank')
  if (!opened && typeof onError === 'function') onError('浏览器拦截了新窗口，请允许弹出窗口后重试')
  setTimeout(() => URL.revokeObjectURL(url), revokeDelay)
  return !!opened
}

/**
 * 从文件对象解析可访问地址。
 * <p>
 * 规则：
 * - 已有的绝对地址（http/https/blob/data）优先：url → accessUrl
 * - 否则使用「VUE_APP_FILE_BASE + 存储路径 storagePath」业务统一拼接方式；
 *   accessUrl 在后端只是预留前缀（如 /files），不代表实际可访问路径，不能优先使用
 * - 纯文件 id 返回空串，交给字节流接口
 * </p>
 *
 * @param {Object|String} file 文件对象或地址字符串
 * @returns {String} 可访问地址
 */
export function resolveFileObjectUrl(file) {
  if (!file) return ''
  if (typeof file !== 'object') return resolveFileUrl(file)
  const candidates = [file.url, file.accessUrl]
  const absolute = candidates.find(v => v && ABSOLUTE_URL.test(String(v)))
  if (absolute) return String(absolute)
  return resolveFileUrl(file.storagePath || file.accessUrl || '')
}

/** 文件 id → 展示地址 的缓存（头像等场景同一 id 会被多处引用） */
const fileSourceCache = new Map()

/**
 * 解析文件引用为可展示地址（异步，带缓存）。
 * <p>
 * 头像等字段统一存文件 id，展示时通过批量接口取记录再拼地址；
 * 历史数据若存的是完整 URL / 存储路径，直接按同步规则解析，保持兼容。
 * </p>
 *
 * @param {String} value 文件 id / 存储路径 / 完整 URL
 * @returns {Promise<String>} 可直连地址（解析失败返回 ''）
 */
export async function resolveFileSource(value) {
  const text = String(value === null || value === undefined ? '' : value).trim()
  if (!text) return ''
  // 非纯 id（含斜杠或是完整地址）：走同步解析，兼容历史路径数据
  if (ABSOLUTE_URL.test(text) || text.indexOf('/') !== -1) return resolveFileUrl(text)
  if (fileSourceCache.has(text)) return fileSourceCache.get(text)
  try {
    const res = await getFileApi().getBatch([text])
    const record = ((res && res.data) || [])[0]
    const url = record ? resolveFileObjectUrl(record) : ''
    fileSourceCache.set(text, url)
    return url
  } catch (e) {
    return ''
  }
}

/** 文件内容被替换（同 id 换图）时调用，清掉展示地址缓存 */
export function clearFileSourceCache(id) {
  if (id !== null && id !== undefined) fileSourceCache.delete(String(id))
}

/**
 * 批量解析文件引用：逗号分隔的 id/路径/URL 混合值 → 可直连地址数组。
 * 表格图片列、多图预览用；解析失败的项直接丢弃，不产生破图。
 *
 * @param {String} value 逗号分隔的文件引用
 * @returns {Promise<Array<String>>} 地址数组
 */
export async function resolveFileSources(value) {
  const list = splitFileRefs(value)
  if (!list.length) return []
  const urls = await Promise.all(list.map(item => resolveFileSource(item)))
  return urls.filter(Boolean)
}

/** 直链下载：a[download] 触发；跨域地址浏览器可能忽略文件名，但仍会打开/下载 */
export function downloadUrl(url, filename, onError) {
  if (!url) {
    if (typeof onError === 'function') onError('下载地址不存在')
    return false
  }
  const link = document.createElement('a')
  link.href = url
  link.download = filename || 'file'
  link.target = '_blank'
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  return true
}

/** 数字补零 */
function pad2(num) {
  return String(num).padStart(2, '0')
}

/**
 * 生成兜底文件名：当前时间 + 随机数（可带扩展名）。
 * 例：20261209170512_3841.png
 *
 * @param {String} [ext] 扩展名（不带点）
 * @returns {String} 文件名
 */
export function buildFallbackFileName(ext = '') {
  const now = new Date()
  const stamp = `${now.getFullYear()}${pad2(now.getMonth() + 1)}${pad2(now.getDate())}`
    + `${pad2(now.getHours())}${pad2(now.getMinutes())}${pad2(now.getSeconds())}`
  const random = String(Math.floor(Math.random() * 10000)).padStart(4, '0')
  const suffix = ext ? `.${String(ext).replace(/^\./, '')}` : ''
  return `${stamp}_${random}${suffix}`
}

/** 从文件名 / URL 中提取扩展名（不含点），取不到返回 '' */
function extractExtension(text) {
  const clean = String(text || '').split(/[?#]/)[0]
  const match = /\.([a-zA-Z0-9]{1,10})$/.exec(clean)
  return match ? match[1] : ''
}

/** 去掉文件名里的非法字符，避免落盘失败 */
function sanitizeFileName(name) {
  return String(name || '').replace(/[\\/:*?"<>|\r\n]/g, '_').trim()
}

/**
 * 统一文件下载入口（多页面复用）。
 * <p>
 * 支持三种来源：
 * - 文件对象：{ id, originalName, url, accessUrl, storagePath, blob/raw ... }
 * - 文件 id（字符串 / 数字）：走默认 fileApi.download(id) 或自定义 request
 * - 文件地址：http(s) / blob / data / 以 / 开头的路径
 * </p>
 * 文件名优先级：options.fileName（自定义） > 原始文件名 > 当前时间 + 随机数。
 *
 * @param {Object|String|Number} source 下载来源
 * @param {Object} [options] 选项
 * @param {String} [options.fileName] 自定义下载文件名
 * @param {Function} [options.request] 自定义下载请求 (file) => Promise<Blob>，默认按 id 走 fileApi.download
 * @param {Function} [options.onError] 错误回调，默认不提示
 * @param {String} [options.fallbackExt] 无名称时兜底文件名的扩展名（不带点）
 * @returns {Promise<Boolean>} 是否成功发起下载
 */
export async function downloadFile(source, options = {}) {
  const { fileName = '', request = null, onError = null, fallbackExt = '' } = options
  const notify = msg => {
    if (typeof onError === 'function') onError(msg)
  }
  if (source === null || source === undefined || source === '') {
    notify('缺少下载来源')
    return false
  }

  // 统一成对象：字符串可能是 id 或 URL
  let file
  if (typeof source === 'object') {
    file = source
  } else {
    const text = String(source).trim()
    if (!text) {
      notify('缺少下载来源')
      return false
    }
    const resolved = resolveFileUrl(text)
    file = resolved ? { url: resolved } : { id: text }
  }

  const id = file.id !== null && file.id !== undefined && file.id !== '' ? String(file.id) : ''
  const inlineBlob = file.blob instanceof Blob
    ? file.blob
    : (file.raw instanceof Blob ? file.raw : null)
  const originalName = file.originalName || file.name || file.storedName || ''
  const resolvedUrl = resolveFileObjectUrl(file)

  // 文件名：自定义 > 原始文件名 > 时间 + 随机数
  let name = sanitizeFileName(fileName || originalName)
  if (!name) {
    const ext = fallbackExt || extractExtension(resolvedUrl) || extractExtension(originalName)
    name = buildFallbackFileName(ext)
  }

  try {
    if (inlineBlob) return await downloadBlob(inlineBlob, name, notify)
    // 有 id 优先走接口（可携带 token，支持私有文件）
    if (id) {
      const req = typeof request === 'function' ? request : (f => getFileApi().download(f.id))
      const blob = await req(Object.assign({}, file, { id }))
      return await downloadBlob(blob, name, notify)
    }
    if (resolvedUrl) return downloadUrl(resolvedUrl, name, notify)
    notify('缺少文件 id 或下载地址')
    return false
  } catch (e) {
    notify('下载失败')
    return false
  }
}

/** 新窗口打开任意 URL（kkFileView / 直链） */
export function openUrlWindow(url, onError) {  if (!url) {
    if (typeof onError === 'function') onError('预览地址不存在')
    return false
  }
  const opened = window.open(url, '_blank')
  if (!opened && typeof onError === 'function') onError('浏览器拦截了新窗口，请允许弹出窗口后重试')
  return !!opened
}

/** kkFileView 预览地址：把文件直链编码到 url 参数 */
export function buildKkPreviewUrl(url, kkBase) {
  const base = String(kkBase || '').replace(/\/+$/, '')
  if (!base || !url) return ''
  return `${base}${base.indexOf('?') === -1 ? '?' : '&'}url=${encodeURIComponent(url)}`
}

/** 按扩展名判断文件是否可在浏览器内直接预览（图片 / PDF / 文本 / 音视频） */
export function isPreviewableFile(file) {
  if (!file) return false
  if (isImageFile(file)) return true
  const type = String(file.type || file.mimeType || '').toLowerCase()
  const name = String(file.name || file.originalName || file.storedName || '').toLowerCase()
  if (/^(application\/pdf|text\/|video\/|audio\/)/.test(type)) return true
  return /\.(pdf|txt|md|log|csv|json|xml|html?|mp4|mp3|webm)$/.test(name)
}

/** 文件大小展示 */
export function formatFileSize(size) {
  if (size === null || size === undefined || size === '') return '0 B'
  const bytes = Number(size)
  if (isNaN(bytes)) return '0 B'
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`
  if (bytes < 1024 * 1024 * 1024) return `${(bytes / 1024 / 1024).toFixed(2)} MB`
  return `${(bytes / 1024 / 1024 / 1024).toFixed(2)} GB`
}

/** 按 MIME/扩展名判断图片文件 */
export function isImageFile(file) {
  if (!file) return false
  const type = String(file.type || file.mimeType || '')
  const name = String(file.name || file.originalName || file.storedName || '')
  return type.indexOf('image/') === 0 || /\.(png|jpe?g|gif|bmp|webp|svg)$/i.test(name)
}
