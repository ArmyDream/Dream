/**
 * 时间工具：默认值预设与格式转换（基于 dayjs）。
 * 与控件解耦，页面可直接 import 复用，也便于离线断言。
 */
import dayjs from 'dayjs'

/** 可选时间预设：defaultValue 直接写其中的 value（如 'today'），或用 { preset: 'last7days' } */
export const DATE_PRESETS = [
  { value: 'today', label: '今天' },
  { value: 'yesterday', label: '昨天' },
  { value: 'last7days', label: '最近7天' },
  { value: 'last30days', label: '最近30天' },
  { value: 'thisMonth', label: '本月' },
  { value: 'lastMonth', label: '上月' },
  { value: 'thisYear', label: '今年' },
  { value: 'lastYear', label: '去年' },
  { value: 'now', label: '此刻' }
]
const PRESET_VALUES = DATE_PRESETS.map(p => p.value)

/** Element 的 value-format（yyyy-MM-dd）转 dayjs 格式（YYYY-MM-DD） */
export function elementToDayjsFormat(format) {
  return String(format).replace(/yyyy/g, 'YYYY').replace(/dd/g, 'DD')
}

/** 预设 → [起, 止] 两个 dayjs 边界；范围取两端，单值取起点（now 取精确点） */
function presetBounds(preset, now) {
  const d = now ? dayjs(now) : dayjs()
  switch (preset) {
    case 'today': return [d.startOf('day'), d.endOf('day')]
    case 'yesterday': { const y = d.subtract(1, 'day'); return [y.startOf('day'), y.endOf('day')] }
    case 'last7days': return [d.subtract(6, 'day').startOf('day'), d.endOf('day')]
    case 'last30days': return [d.subtract(29, 'day').startOf('day'), d.endOf('day')]
    case 'thisMonth': return [d.startOf('month'), d.endOf('month')]
    case 'lastMonth': { const m = d.subtract(1, 'month'); return [m.startOf('month'), m.endOf('month')] }
    case 'thisYear': return [d.startOf('year'), d.endOf('year')]
    case 'lastYear': { const y = d.subtract(1, 'year'); return [y.startOf('year'), y.endOf('year')] }
    case 'now': return [d, d]
    default: return null
  }
}

/**
 * 解析时间字段默认值。支持四种写法：
 *   1. 预设串：defaultValue: 'today' / 'last7days' …（见 DATE_PRESETS）
 *   2. 预设对象：defaultValue: { preset: 'thisMonth' }
 *   3. 函数自定义：defaultValue: (now) => '2026-01-01' 或 [起, 止]
 *   4. 显式自定义：defaultValue: '2026-01-01' / ['2026-01-01', '2026-01-31']（原样返回）
 * 预设按字段 value-format 格式化：单值返回串，范围返回 [起, 止]。
 * @param {*} defaultValue 默认值配置
 * @param {Object} meta dateMeta(item.type)，含 format / range
 * @param {Date|number} [now] 基准时间，便于测试；缺省取当前
 * @returns {string|Array|*}
 */
export function resolveDateDefault(defaultValue, meta, now) {
  if (!meta) return defaultValue
  if (typeof defaultValue === 'function') {
    return defaultValue(now ? new Date(now.getTime ? now.getTime() : now) : new Date())
  }
  let preset = null
  if (typeof defaultValue === 'string' && PRESET_VALUES.includes(defaultValue)) {
    preset = defaultValue
  } else if (defaultValue && typeof defaultValue === 'object' && !Array.isArray(defaultValue)
    && PRESET_VALUES.includes(defaultValue.preset)) {
    preset = defaultValue.preset
  }
  if (!preset) return defaultValue
  const pair = presetBounds(preset, now)
  if (!pair) return defaultValue
  const fmt = elementToDayjsFormat(meta.format)
  if (meta.range) return [pair[0].format(fmt), pair[1].format(fmt)]
  return pair[0].format(fmt)
}