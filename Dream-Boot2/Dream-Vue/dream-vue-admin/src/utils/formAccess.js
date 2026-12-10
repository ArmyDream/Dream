/**
 * 表单字段访问控制：按弹窗模式（新增/编辑/查看/审核）与当前数据模型，
 * 统一判定字段是否显示、是否可编辑、是否必填，业务模板只调这三个函数。
 */
import { DIALOG_MODES } from '@/config'

/** 字段是否显示：默认显示；field.visible(mode, model) 可自定义 */
export function canShow(field, mode, model) {
  if (typeof field.visible === 'function') return !!field.visible(mode, model)
  return true
}

/** 字段是否可编辑：新增/编辑默认可改，查看与审核审批等业务模式默认只读；field.editable 可声明例外 */
export function canEdit(field, mode, model) {
  if (mode === DIALOG_MODES.VIEW) return false
  if (typeof field.editable === 'function') return !!field.editable(mode, model)
  return mode === DIALOG_MODES.ADD || mode === DIALOG_MODES.EDIT
}

/** 字段是否必填：查看模式恒不校验；只读字段即使必填也不显示星号 */
export function isRequired(field, mode, model) {
  if (!field.required) return false
  if (!canEdit(field, mode, model)) return false
  return typeof field.required === 'function' ? !!field.required(model, mode) : true
}

/**
 * 按模式生成校验规则：只为「显示 + 可编辑 + 必填」的字段生成，
 * 查看/审核只读态天然没有星号与校验。
 */
export function buildRules(fields, mode, model) {
  const rules = {}
  fields.forEach(field => {
    if (!canShow(field, mode, model) || !isRequired(field, mode, model)) return
    const trigger = field.dictCode || field.control === 'radio' || field.control === 'number' ? 'change' : 'blur'
    rules[field.prop] = [{ required: true, message: `请输入${field.label}`, trigger }]
  })
  return rules
}
