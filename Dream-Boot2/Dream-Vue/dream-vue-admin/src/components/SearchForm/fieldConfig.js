/**
 * SearchForm 字段配置纯函数层：类型/格式/宽度/默认值/快捷区间/查询参数组装。
 * 与 .vue 解耦，控件只负责渲染，规则都在这里，便于离线断言。
 */
import { splitValues, joinValues } from '@/utils'
import { resolveDateDefault } from '@/utils/date'

/** 普通控件默认宽度：所有框统一，时间范围除外 */
export const DEFAULT_WIDTH = '180px'

/**
 * 时间类字段：type → el-date-picker 的 type / value-format。
 * 粒度与后端 DateQueryGranularity 对齐：year/month/date 走左闭右开区间，datetime 走精确时间点，
 * 所以 value-format 必须定长补零（yyyy-MM-dd HH:mm:ss），后端 AUTO 才能识别。
 */
export const DATE_TYPES = {
  year: { picker: 'year', format: 'yyyy' },
  month: { picker: 'month', format: 'yyyy-MM' },
  date: { picker: 'date', format: 'yyyy-MM-dd' },
  datetime: { picker: 'datetime', format: 'yyyy-MM-dd HH:mm:ss' },
  /**
   * Element UI 2.x 没有 yearrange 面板（HAVE_TRIGGER_TYPES / getPanel 都不认这个 type），
   * picker 只是「类型标识」用于算粒度与格式：SearchField 会用两个 type=year 拼出区间，
   * 值仍是 ['yyyy','yyyy']，后端 BETWEEN + AUTO 契约不变。
   */
  yearrange: { picker: 'yearrange', format: 'yyyy', range: true },
  monthrange: { picker: 'monthrange', format: 'yyyy-MM', range: true },
  daterange: { picker: 'daterange', format: 'yyyy-MM-dd', range: true },
  datetimerange: { picker: 'datetimerange', format: 'yyyy-MM-dd HH:mm:ss', range: true }
}

/** 范围类默认宽度：带时分秒要放得下两段完整时间；年份区间是两个独立选择器，按日期范围给宽 */
const RANGE_WIDTH = {
  yearrange: '260px',
  monthrange: '240px',
  daterange: '260px',
  datetimerange: '360px'
}

/** 支持多选的控件类型：空值用 [] 而不是 '' */
const MULTIPLE_TYPES = ['cascader', 'tree']

export function dateMeta(type) {
  return DATE_TYPES[type] || null
}

export function isDateType(type) {
  return !!DATE_TYPES[type]
}

export function isRangeType(type) {
  return !!(DATE_TYPES[type] && DATE_TYPES[type].range)
}

/** 该控件是否多选（select/dict 看 multiple，cascader 看 props.multiple，tree 看 multiple） */
export function isMultiple(item) {
  if (!item) return false
  if (item.type === 'select' || item.type === 'dict') return !!item.multiple
  if (MULTIPLE_TYPES.includes(item.type)) {
    return !!(item.multiple || (item.props && item.props.multiple))
  }
  return false
}

/**
 * 扁平多选（select / dict / tree）：值是标量数组，参数默认逗号拼接。
 * cascader 多选值是路径数组（[[省,市,区]]），不做逗号拼接，单独排除。
 */
export function isFlatMultiple(item) {
  return isMultiple(item) && item.type !== 'cascader'
}

/** 宽度归一：数字按 px，字符串原样（支持 % / calc） */
export function normalizeWidth(width) {
  if (width === undefined || width === null || width === '') return ''
  return typeof width === 'number' ? `${width}px` : String(width)
}

/**
 * 单个字段宽度：item.width 优先，其次范围类专属默认，最后全局默认。
 * @param {Object} item 字段配置
 * @param {String|Number} defaultWidth 全局默认宽度（SearchForm 的 width prop）
 * @param {String|Number} rangeWidth 全局范围宽度（SearchForm 的 range-width prop），留空按类型取默认
 */
export function resolveWidth(item, defaultWidth, rangeWidth) {
  const own = normalizeWidth(item && item.width)
  if (own) return own
  if (isRangeType(item && item.type)) {
    return normalizeWidth(rangeWidth) || RANGE_WIDTH[item.type]
  }
  return normalizeWidth(defaultWidth) || DEFAULT_WIDTH
}

/** 未配置默认值时的空值：范围/多选/级联用 []（el-cascader 单选也是数组），其余用 ''（0 与 false 是有效筛选值） */
export function emptyValue(item) {
  if (isRangeType(item && item.type) || isMultiple(item) || (item && item.type === 'cascader')) return []
  return ''
}

/** 深拷贝默认值，避免多个字段共用同一份数组/对象被互相改写 */
export function cloneValue(value) {
  if (Array.isArray(value)) return value.map(cloneValue)
  if (value && typeof value === 'object') {
    return Object.keys(value).reduce((acc, k) => { acc[k] = cloneValue(value[k]); return acc }, {})
  }
  return value
}

/**
 * 字段初始值：defaultValue 优先；没配则取挂载时 model 里的现值（页面预置的固定条件），
 * 再没有才用空值。重置就是回到这份快照。
 * 时间字段 defaultValue 支持预设（'today'/'last7days'…）/ { preset } / 函数 / 显式值；
 * 扁平多选（select/dict/tree）默认值与现值统一归一为数组回显（逗号串自动拆分）。
 */
export function initialValue(item, model) {
  if (item.defaultValue !== undefined) {
    if (isDateType(item.type)) return cloneValue(resolveDateDefault(item.defaultValue, dateMeta(item.type)))
    if (isFlatMultiple(item)) return splitValues(item.defaultValue, item.separator)
    return cloneValue(item.defaultValue)
  }
  const current = model ? model[item.prop] : undefined
  if (current !== undefined) {
    if (isFlatMultiple(item)) return splitValues(current, item.separator)
    return cloneValue(current)
  }
  return emptyValue(item)
}

/** 整表初始值快照 */
export function buildInitialValues(items, model) {
  return (items || []).reduce((acc, item) => {
    if (item && item.prop) acc[item.prop] = initialValue(item, model)
    return acc
  }, {})
}

/** hidden 支持布尔或 (model) => boolean，便于按其它条件动态收起 */
export function isHidden(item, model) {
  if (!item) return false
  return typeof item.hidden === 'function' ? !!item.hidden(model) : !!item.hidden
}

/* ------------------------- 响应式按行折叠 ------------------------- */

/** 单列最小宽度：label + 控件 + 间距，低于它不再加列（对应业内常见的 24 栅格 6 span） */
export const SEARCH_MIN_COLUMN_WIDTH = 240
/** 超宽屏最多几列，避免控件被拉得过长 */
export const SEARCH_MAX_COLUMNS = 4
/** 栅格列间距，与 .search-grid 的 column-gap 一致 */
const SEARCH_COLUMN_GAP = 12

/**
 * 按容器宽度算每行列数，公式与 CSS repeat(auto-fill, minmax(240px, 1fr)) 一致。
 * 操作按钮独占底部一行，不占字段区宽度，所以容器宽度可以全部用于分列。
 * formWidth 为 0（首屏尚未测量）时给一个中等屏兜底列数。
 */
export function resolveSearchColumns(formWidth) {
  if (!formWidth) return 3
  return Math.max(1, Math.min(SEARCH_MAX_COLUMNS,
    Math.floor((formWidth + SEARCH_COLUMN_GAP) / (SEARCH_MIN_COLUMN_WIDTH + SEARCH_COLUMN_GAP))))
}

/**
 * 常显 / 折叠分组：隐藏项不渲染也不占名额，但其值仍参与查询（固定条件）。
 * visibleCount 由调用方按「每行列数 × 行数」算出，不再写死字段个数。
 */
export function splitItems(items, visibleCount, model) {
  const shown = (items || []).filter(item => item && item.prop && !isHidden(item, model))
  const count = Number.isFinite(visibleCount) && visibleCount >= 0 ? visibleCount : shown.length
  return {
    visible: shown.slice(0, count),
    overflow: shown.slice(count),
    expandable: shown.length > count
  }
}

/**
 * 按行折叠：收起态显示 showRows 行，超出的字段进折叠区。
 * collapsible=false 时不做折叠，字段全部常显（对应业务隐藏展开按钮的场景）。
 * 列数始终只由容器尺寸决定，不因字段少而收紧：2 个条件在 4 列下只占前两列，
 * 每个条件保持正常宽度，不会被拉伸成半行宽。
 * 返回 columns 供栅格使用；宽度变化（侧栏折叠、窗口缩放、全屏）后由组件重新调用。
 */
export function splitItemsByRows(items, options, model) {
  const { formWidth = 0, showRows = 1, collapsible = true } = options || {}
  const shown = (items || []).filter(item => item && item.prop && !isHidden(item, model))
  const columns = resolveSearchColumns(formWidth)
  const rows = Number.isFinite(showRows) && showRows >= 1 ? Math.floor(showRows) : 1
  const visibleCount = collapsible ? columns * rows : shown.length
  const expandable = collapsible && shown.length > visibleCount
  return {
    ...splitItems(items, visibleCount, model),
    expandable,
    columns
  }
}

/* ------------------------- 日期快捷选择 ------------------------- */

function startOfDay(date) {
  const d = new Date(date.getTime())
  d.setHours(0, 0, 0, 0)
  return d
}
function endOfDay(date) {
  const d = new Date(date.getTime())
  d.setHours(23, 59, 59, 0)
  return d
}
function shiftDay(date, days) {
  const d = new Date(date.getTime())
  d.setDate(d.getDate() + days)
  return d
}
function shiftMonth(date, months) {
  const d = new Date(date.getTime())
  d.setDate(1)
  d.setMonth(d.getMonth() + months)
  return d
}
function startOfMonth(date) {
  const d = shiftMonth(date, 0)
  return startOfDay(d)
}
function endOfMonth(date) {
  /* 下个月 0 号 = 本月最后一天，避开减 24h 在夏令时地区偏一小时的问题 */
  return endOfDay(new Date(date.getFullYear(), date.getMonth() + 1, 0))
}
function startOfYear(date) {
  const d = new Date(date.getFullYear(), 0, 1)
  return startOfDay(d)
}
function endOfYear(date) {
  return endOfDay(new Date(date.getFullYear(), 11, 31))
}

/**
 * 内置快捷项：返回 [起, 止] 的 Date 对（单值类型只取起）。
 * 范围一律「起点当天 00:00:00 ~ 终点当天 23:59:59」：
 * 日期粒度下终点会被 value-format 截成 yyyy-MM-dd，后端再展开成次日左开区间，不会漏掉终点当天。
 */
function presetRanges(granularity, now) {
  const today = startOfDay(now)
  if (granularity === 'year') {
    return [
      { text: '今年', value: [startOfYear(now), endOfYear(now)] },
      { text: '去年', value: [startOfYear(new Date(now.getFullYear() - 1, 0, 1)), endOfYear(new Date(now.getFullYear() - 1, 0, 1))] },
      { text: '最近3年', value: [startOfYear(new Date(now.getFullYear() - 2, 0, 1)), endOfYear(now)] }
    ]
  }
  if (granularity === 'month') {
    return [
      { text: '本月', value: [startOfMonth(now), endOfMonth(now)] },
      { text: '上月', value: [startOfMonth(shiftMonth(now, -1)), endOfMonth(shiftMonth(now, -1))] },
      { text: '最近3个月', value: [startOfMonth(shiftMonth(now, -2)), endOfMonth(now)] },
      { text: '最近6个月', value: [startOfMonth(shiftMonth(now, -5)), endOfMonth(now)] }
    ]
  }
  if (granularity === 'datetime') {
    return [
      { text: '今天', value: [today, endOfDay(now)] },
      { text: '昨天', value: [shiftDay(today, -1), endOfDay(shiftDay(now, -1))] },
      { text: '最近7天', value: [shiftDay(today, -6), endOfDay(now)] },
      { text: '最近30天', value: [shiftDay(today, -29), endOfDay(now)] }
    ]
  }
  return [
    { text: '今天', value: [today, endOfDay(now)] },
    { text: '昨天', value: [shiftDay(today, -1), endOfDay(shiftDay(now, -1))] },
    { text: '最近7天', value: [shiftDay(today, -6), endOfDay(now)] },
    { text: '最近30天', value: [shiftDay(today, -29), endOfDay(now)] },
    { text: '本月', value: [startOfMonth(now), endOfMonth(now)] },
    { text: '上月', value: [startOfMonth(shiftMonth(now, -1)), endOfMonth(shiftMonth(now, -1))] }
  ]
}

/**
 * 快捷项原始值：返回 [{ text, dates: [起, 止] }]，dates 统一为 Date 对（单值字段只取 dates[0]）。
 * 单独抽出是因为 Element UI 2.x 没有 yearrange 面板，年份区间用两个 year 选择器拼装，
 * 快捷项必须同时写入两端，不能只 emit 一个范围值。
 */
export function dateShortcutValues(type, shortcuts, now) {
  if (!shortcuts) return []
  const meta = dateMeta(type)
  if (!meta) return []
  const base = now ? new Date(now.getTime()) : new Date()
  const granularity = meta.picker.replace('range', '')
  const list = shortcuts === true
    ? presetRanges(granularity, base)
    : (Array.isArray(shortcuts) ? shortcuts : [])
  return list.map(entry => {
    const raw = typeof entry.value === 'function' ? entry.value(base) : entry.value
    const pair = Array.isArray(raw) ? raw : [raw, raw]
    const dates = pair.map(v => (typeof v === 'number' ? shiftDay(startOfDay(base), v) : new Date(v)))
    return { text: entry.text, dates }
  })
}

/**
 * 生成 el-date-picker 的 picker-options.shortcuts。
 * 默认不开快捷（shortcuts 未传 / false）；true 用内置预设；数组则按 { text, value } 自定义，
 * value 可以是 Date / [Date, Date]，也可以是相对天数（如 -7 表示 7 天前）。
 * @returns {Array|undefined} undefined 表示不注入 picker-options
 */
export function dateShortcuts(type, shortcuts, now) {
  const entries = dateShortcutValues(type, shortcuts, now)
  const meta = dateMeta(type)
  if (!meta || !entries.length) return undefined
  return entries.map(entry => ({
    text: entry.text,
    onClick(picker) {
      picker.$emit('pick', meta.range ? entry.dates : entry.dates[0])
    }
  }))
}

/* ------------------------- 年份区间（Element UI 2.x 无 yearrange 面板） ------------------------- */

/** 年份归一：Date / 'yyyy-MM-dd' / 'yyyy' → 'yyyy'；空值 → '' */
export function toYearValue(value) {
  if (value === null || value === undefined || value === '') return ''
  if (value instanceof Date) return String(value.getFullYear()).padStart(4, '0')
  return String(value).slice(0, 4)
}

/**
 * 年份区间只改一端：值仍保持 ['yyyy','yyyy'] 的 BETWEEN 契约；
 * 起点晚于终点时自动把另一端补齐，避免发出倒挂区间。
 */
export function mergeYearRange(pair, index, value) {
  const current = Array.isArray(pair) ? pair : []
  const next = [toYearValue(current[0]), toYearValue(current[1])]
  next[index] = toYearValue(value)
  if (next[0] && next[1]) {
    if (index === 0 && next[0] > next[1]) next[1] = next[0]
    if (index === 1 && next[1] < next[0]) next[0] = next[1]
  }
  return next
}

/* ------------------------- 查询参数组装 ------------------------- */

/** 空值判定：0 / false 是有效筛选值，空数组与全空数组要丢掉（否则后端 BETWEEN 会报「需要两个值」） */
export function isEmptyValue(value) {
  if (value === null || value === undefined || value === '') return true
  if (Array.isArray(value)) return value.length === 0 || value.every(isEmptyValue)
  if (typeof value === 'object') return Object.keys(value).length === 0
  return false
}

/**
 * 组装发给后端的查询参数。
 * 默认范围值以数组落在原 prop 上，对应后端 @QueryCondition(type = BETWEEN)；
 * 配了 startProp / endProp 则拆成两个键，对应后端 GE + LE 两个独立字段。
 * 扁平多选（select/dict/tree）默认逗号拼接成串（对应后端 splitToIn 的 IN），
 * item.separator 换分隔符、item.joinMultiple=false 改发数组。
 * 未在 items 里声明的 model 键（页面预置的固定条件）原样保留，只做空值清洗。
 */
export function buildSearchParams(model, items) {
  const byProp = new Map((items || []).filter(i => i && i.prop).map(i => [i.prop, i]))
  const out = {}
  Object.keys(model || {}).forEach(key => {
    const item = byProp.get(key)
    const value = model[key]
    if (item && isRangeType(item.type) && item.startProp && item.endProp) {
      const pair = Array.isArray(value) ? value : []
      if (!isEmptyValue(pair[0])) out[item.startProp] = pair[0]
      if (!isEmptyValue(pair[1])) out[item.endProp] = pair[1]
      return
    }
    if (item && isFlatMultiple(item) && item.joinMultiple !== false) {
      if (!isEmptyValue(value)) out[key] = joinValues(value, item.separator)
      return
    }
    if (!isEmptyValue(value)) out[key] = value
  })
  return out
}
