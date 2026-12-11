/**
 * 通用工具函数：时间格式化、列表转树、多值序列化等（不依赖 moment/dayjs）
 */

/**
 * 时间格式化
 * @param {Date|string|number} value 时间值
 * @param {string} pattern 格式，默认 YYYY-MM-DD HH:mm:ss
 */
export function formatTime(value, pattern = 'YYYY-MM-DD HH:mm:ss') {
  if (!value) return ''
  const date = value instanceof Date ? value : new Date(value)
  if (isNaN(date.getTime())) return ''
  const pad = n => String(n).padStart(2, '0')
  return pattern
    .replace('YYYY', date.getFullYear())
    .replace('MM', pad(date.getMonth() + 1))
    .replace('DD', pad(date.getDate()))
    .replace('HH', pad(date.getHours()))
    .replace('mm', pad(date.getMinutes()))
    .replace('ss', pad(date.getSeconds()))
}

/**
 * 扁平列表转树（按 id / parentId）
 * @param {Array} list 扁平数据
 * @param {string} rootId 根节点 parentId，默认 '0'
 */
export function listToTree(list, rootId = '0') {
  const map = {}
  const tree = []
  ;(list || []).forEach(item => {
    map[item.id] = { ...item, children: [] }
  })
  ;(list || []).forEach(item => {
    const node = map[item.id]
    const pid = item.parentId === undefined || item.parentId === null ? rootId : String(item.parentId)
    if (pid === rootId || !map[pid]) {
      tree.push(node)
    } else {
      map[pid].children.push(node)
    }
  })
  // 清理空 children，避免 el-table 展开图标误显示
  Object.values(map).forEach(node => {
    if (!node.children.length) delete node.children
  })
  return tree
}

/** 过滤查询参数：剔除空串/null/undefined，避免后端误匹配 */
export function cleanParams(obj) {
  const result = {}
  Object.keys(obj || {}).forEach(key => {
    const val = obj[key]
    if (val !== '' && val !== null && val !== undefined) {
      result[key] = val
    }
  })
  return result
}

/**
 * 回显归一：把默认值/现值统一成多选控件需要的数组。
 * 数组原样（去空），分隔串按分隔符拆分，标量包成单元素，空值给 []。
 * @param {*} value 数组 / 逗号串 / 标量
 * @param {string} separator 分隔符，默认逗号
 * @returns {Array}
 */
export function splitValues(value, separator = ',') {
  if (Array.isArray(value)) return value.filter(v => v !== '' && v !== null && v !== undefined)
  if (value === null || value === undefined || value === '') return []
  if (typeof value === 'string') {
    return value.split(separator).map(s => s.trim()).filter(s => s !== '')
  }
  return [value]
}

/**
 * 参数组装：多选数组默认拼成逗号串发后端（对应 @QueryCondition(splitToIn=true) 的 IN 语义）。
 * @param {*} value 数组 / 标量
 * @param {string} separator 分隔符，默认逗号
 * @returns {string}
 */
export function joinValues(value, separator = ',') {
  const list = Array.isArray(value) ? value : [value]
  return list
    .filter(v => v !== '' && v !== null && v !== undefined)
    .map(v => String(v))
    .join(separator)
}
