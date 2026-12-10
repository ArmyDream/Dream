/**
 * 字典颜色统一工具。
 * 数据库最终统一存 #RRGGBB；历史语义色名在读取时归一化，避免同色不同样式。
 */
const NAMED_COLORS = Object.freeze({
  blue: '#409EFF',
  primary: '#409EFF',
  default: '#409EFF',
  green: '#67C23A',
  success: '#67C23A',
  red: '#F56C6C',
  danger: '#F56C6C',
  orange: '#E6A23C',
  warning: '#E6A23C',
  gray: '#909399',
  info: '#909399',
  purple: '#722ED1',
  cyan: '#13C2C2',
  pink: '#EB2F96',
  yellow: '#FAAD14'
})

/** 转为 #RRGGBB；空值、未知名称或非法色值返回空串 */
export function normalizeDictColor(value) {
  if (value === null || value === undefined) return ''
  const raw = String(value).trim()
  if (!raw) return ''
  const named = NAMED_COLORS[raw.toLowerCase()]
  if (named) return named
  const six = raw.replace(/^#/, '')
  if (/^[0-9a-fA-F]{6}$/.test(six)) return `#${six.toUpperCase()}`
  if (/^[0-9a-fA-F]{3}$/.test(six)) {
    return `#${six.split('').map(ch => ch + ch).join('').toUpperCase()}`
  }
  return ''
}
