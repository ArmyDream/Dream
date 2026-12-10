/**
 * 复制到剪贴板。
 * 优先异步 Clipboard API；非安全上下文（例如 http://局域网IP 访问后台）该 API 不可用，
 * 退回隐藏 textarea + execCommand，避免「点了没反应」。
 * @param {string|number} text 待复制内容
 * @returns {Promise<void>} 由调用方决定成功/失败提示
 */
export function copyText(text) {
  const value = String(text === null || text === undefined ? '' : text)
  if (!value) {
    return Promise.reject(new Error('内容为空'))
  }
  if (navigator.clipboard && window.isSecureContext) {
    return navigator.clipboard.writeText(value)
  }
  return new Promise((resolve, reject) => {
    const area = document.createElement('textarea')
    area.value = value
    area.setAttribute('readonly', '')
    // 移出可视区域但不脱离文档流，否则 execCommand 复制不到；用 top 避免移动端键盘弹起抖动
    area.style.position = 'fixed'
    area.style.top = '-9999px'
    document.body.appendChild(area)
    area.select()
    try {
      document.execCommand('copy') ? resolve() : reject(new Error('浏览器不支持复制'))
    } catch (e) {
      reject(e)
    } finally {
      document.body.removeChild(area)
    }
  })
}
