/**
 * 颜色工具：hex 与 rgb 互转、按比例混色
 */

/** hex 转 {r,g,b} 字符串（如 "64,158,255"），失败返回 null */
export function hexToRgb(hex) {
  let h = (hex || '').replace('#', '')
  if (h.length === 3) {
    h = h.split('').map(c => c + c).join('')
  }
  if (!/^[0-9a-fA-F]{6}$/.test(h)) {
    return null
  }
  const num = parseInt(h, 16)
  return `${(num >> 16) & 255},${(num >> 8) & 255},${num & 255}`
}

/** 将十六进制颜色分量转为数值 */
function hexComponents(hex) {
  let h = (hex || '').replace('#', '')
  if (h.length === 3) {
    h = h.split('').map(c => c + c).join('')
  }
  const num = parseInt(h, 16)
  return { r: (num >> 16) & 255, g: (num >> 8) & 255, b: num & 255 }
}

/** 按 weight 比例混合两种颜色（weight 越小越接近 color1） */
export function mix(color1, color2, weight) {
  const c1 = hexComponents(color1)
  const c2 = hexComponents(color2)
  const w = typeof weight === 'number' ? weight : 0.5
  const mix1 = 1 - w
  const r = Math.round(c1.r * w + c2.r * mix1)
  const g = Math.round(c1.g * w + c2.g * mix1)
  const b = Math.round(c1.b * w + c2.b * mix1)
  return `#${((1 << 24) + (r << 16) + (g << 8) + b).toString(16).slice(1)}`
}
