/**
 * 按钮统一模型：把「前端配置按钮」与「后端下发按钮（MenuButtonVo）」收敛成同一结构，
 * 组件只认这里的字段，不直接依赖后端字段名，业务换后端或换字段都不用改组件。
 *
 * 统一字段：
 * {
 *   key, label, icon, type,            // 展示
 *   attrs,                             // 原样透传给 el-button 的属性（plain / round / circle 等）
 *   danger, disabled, loading,         // 状态
 *   visible,                           // 由 show(row) + permission 共同决定
 *   onClick,                           // 不写则组件 emit('action', btn, row)
 *   raw                                // 原始按钮对象，便于业务拿 click / id
 * }
 */
import { hasPermission } from '@/utils/permission'
import { ACTION_CLICKS, ACTION_CLICK_ALIASES } from '@/config'

const DELETE_CLICKS = [ACTION_CLICKS.DEL, ACTION_CLICK_ALIASES.DELETE, ACTION_CLICK_ALIASES.REMOVE]

/** 精确匹配按钮 click，保留 resetPwd 等驼峰事件的大小写语义，不参与 CRUD 分派。 */
export function isActionClick(btn, click) {
  return String(btn.click || '') === click
}

/** 删除按钮兼容大小写无关的 del/delete/remove 及大小写敏感的 perms :delete 后缀。 */
export function isDeleteAction(btn) {
  return DELETE_CLICKS.includes(String(btn.click || '').toLowerCase())
    || String(btn.perms || '').endsWith(':delete')
}

/** 查看按钮兼容大小写无关的 view 及 perms :query 后缀，不判断当前用户权限。 */
export function isViewAction(btn) {
  return String(btn.click || '').toLowerCase() === ACTION_CLICKS.VIEW
    || String(btn.perms || '').endsWith(':query')
}

/** 仅对 predicate 命中的按钮叠加未选择或 blocked 禁用，其余保留原 disabled（含函数），不修改输入。 */
export function withSelectionDisabled(actions, selection, predicate = isDeleteAction, blocked = false) {
  return actions.map(btn => ({
    ...btn,
    disabled: predicate(btn) && (!selection.length || blocked) ? true : btn.disabled
  }))
}

/** 解析展示文案：前端 label 优先，其次后端 VO 的 headText / listText 回退链 */
function resolveLabel(btn, position, row) {
  if (typeof btn.label === 'function') return btn.label(row)
  if (btn.label) return btn.label
  const ordered = position === 'head'
    ? [btn.headText, btn.listText, btn.buttonLabel, btn.menuName]
    : [btn.listText, btn.headText, btn.buttonLabel, btn.menuName]
  return ordered.find(Boolean) || ''
}

/** 权限标识：前端 permission 优先，其次后端 perms */
function resolvePermission(btn) {
  return btn.permission !== undefined ? btn.permission : btn.perms
}

/**
 * 单个按钮归一化
 * @param {Object} btn 前端配置或后端 MenuButtonVo
 * @param {Object} [options]
 * @param {Object} [options.row]          行数据（行内按钮用）
 * @param {'head'|'list'} [options.position] 位置
 * @param {String} [options.defaultType]  默认 el-button type
 * @param {Number} [options.index]        key 缺省时用于保底
 */
export function toAction(btn, options = {}) {
  if (!btn) return null
  const { row = null, position = 'list', defaultType = '', index = 0 } = options
  const rawType = btn.type || btn.btnType || ''
  // 头部：直接采用后端 btnType；
  // 行内：defaultType=text 时保持文字按钮（btnType=danger 只染红文字，不换实心）；
  //        defaultType 非 text 时由 btnType 决定按钮类型，btnType 为空才回退 defaultType
  const type = (position === 'list' && defaultType === 'text')
    ? (btn.type || 'text')
    : (rawType || defaultType)
  return {
    raw: btn,
    key: btn.key || btn.id || `action-${index}`,
    label: resolveLabel(btn, position, row),
    icon: btn.icon || '',
    type,
    /** 排序：数值越小越靠前；未配置的统一排到最后，并保持声明顺序 */
    sortNo: btn.sortNo === undefined || btn.sortNo === null
      ? Number.MAX_SAFE_INTEGER
      : Number(btn.sortNo),
    attrs: btn.attrs || {},
    danger: btn.danger === true || rawType === 'danger',
    disabled: typeof btn.disabled === 'function' ? !!btn.disabled(row) : !!btn.disabled,
    loading: typeof btn.loading === 'function' ? !!btn.loading(row) : !!btn.loading,
    visible: (typeof btn.show === 'function' ? !!btn.show(row) : true) && hasPermission(resolvePermission(btn)),
    onClick: typeof btn.onClick === 'function' ? btn.onClick : null
  }
}
