<template>
  <!-- 只读态：渲染成文本（正文色、无边框），比 disabled 控件清晰；复制需求可用 CSS 允许选中 -->
  <span v-if="!editable" class="form-readonly">{{ displayValue }}</span>

  <!-- 单选：选项来自后端字典（field.dictCode）或字段自带 options -->
  <el-radio-group v-else-if="field.control === 'radio'" v-model="innerValue">
    <el-radio v-for="opt in options" :key="opt.value" :label="opt.value">{{ opt.label }}</el-radio>
  </el-radio-group>

  <!-- 级联：省市区等树形选项；options 支持函数，便于随上级联动重新计算 -->
  <el-cascader
    v-else-if="field.control === 'cascader'"
    v-model="innerValue"
    :options="options"
    :props="field.cascaderProps || { label: 'label', value: 'value', children: 'children' }"
    :placeholder="field.placeholder || `请选择${field.label}`"
    :clearable="field.clearable !== false"
    style="width: 100%"
  />

  <!-- 图标选择：从 Element UI 全部图标中挑选，存 class 全名 -->
  <IconSelect
    v-else-if="field.control === 'icon'"
    v-model="innerValue"
  />

  <!-- 时间选择：固定输出格式化字符串，避免后端收到 Date 或时间戳 -->
  <el-date-picker
    v-else-if="field.control === 'datetime' || field.control === 'date'"
    v-model="innerValue"
    :type="field.control"
    :value-format="field.control === 'date' ? 'yyyy-MM-dd' : 'yyyy-MM-dd HH:mm:ss'"
    :placeholder="field.placeholder || `请选择${field.label}`"
    :clearable="field.clearable !== false"
    style="width: 100%"
    v-bind="field.attrs || {}"
  />

  <el-color-picker
    v-else-if="field.control === 'color'"
    v-model="innerValue"
    :clearable="field.clearable !== false"
  />

  <!-- 下拉：字典字段统一走后端字典 store；普通下拉用 field.options（支持函数） -->
  <el-select
    v-else-if="field.dictCode || field.control === 'select'"
    v-model="innerValue"
    :placeholder="field.placeholder || `请选择${field.label}`"
    :clearable="field.clearable !== false"
    style="width: 100%"
    v-bind="field.attrs || {}"
  >
    <el-option v-for="opt in options" :key="opt.value" :label="opt.label" :value="opt.value" />
  </el-select>

  <el-input-number
    v-else-if="field.control === 'number'"
    v-model="innerValue"
    v-bind="numberAttrs"
    style="width: 100%"
  />

  <el-input
    v-else-if="field.control === 'password'"
    v-model="innerValue"
    type="password"
    show-password
    :placeholder="field.placeholder"
    :maxlength="field.maxlength"
  />

  <el-input
    v-else-if="field.control === 'textarea'"
    v-model="innerValue"
    type="textarea"
    :rows="field.rows || 3"
    :placeholder="field.placeholder"
  />

  <el-input
    v-else
    v-model="innerValue"
    :placeholder="field.placeholder"
    :maxlength="field.maxlength"
    v-bind="field.attrs || {}"
  />
</template>

<script>
/**
 * 单字段渲染器：输入框 / 数字 / 文本域 / 单选 / 下拉 / 级联 / 日期 / 颜色 / 只读文本。
 * 只负责“一个字段怎么画”，不关心表单结构、校验与提交，避免回到万能表单的高耦合。
 *
 * 联动约定：
 * - field.options 可以是数组或函数（函数里可用闭包拿到页面实例的数据）
 * - 任意控件值变化都会 emit('change', value)，由弹窗转给字段的 onChange
 */
import store from '@/store'
import { dictFilter } from '@/utils/dict'

export default {
  name: 'FormField',
  props: {
    /** 字段配置：prop / label / control / dictCode / options / placeholder / onChange */
    field: { type: Object, required: true },
    /** 字段值（v-model） */
    value: { type: [String, Number, Boolean, Array], default: '' },
    /** 是否可编辑（由 formAccess 统一判定后传入） */
    editable: { type: Boolean, default: true }
  },
  computed: {
    /**
     * 字段值双向绑定代理：set 时同时 emit input（更新 v-model）与 change（触发联动）。
     */
    innerValue: {
      get() {
        // 空数字保持留白，避免 el-input-number 把 '' 转成 0
        if (this.field.control === 'number' && (this.value === '' || this.value === null || this.value === undefined)) {
          return undefined
        }
        return this.value
      },
      set(val) {
        this.$emit('input', val)
        // 统一抛出变化事件，联动交给业务字段的 onChange 处理
        this.$emit('change', val)
      }
    },
    /** 数字控件默认不小于 0，字段可通过 attrs 覆盖上下限与步长 */
    numberAttrs() {
      return {
        min: 0,
        controlsPosition: 'right',
        ...(this.field.attrs || {})
      }
    },
    /** 字典项优先，其次字段自带 options；函数形式每次读取都能拿到最新数据 */
    options() {
      if (this.field.dictCode) {
        return (store.getters.dictMap[this.field.dictCode] || []).map(item => ({
          label: item.dictLabel,
          value: item.dictValue
        }))
      }
      const opts = this.field.options
      return typeof opts === 'function' ? (opts() || []) : (opts || [])
    },
    /** 只读态显示值：字典翻译 / 选项翻译 / 数组拼接 / 空值占位 */
    displayValue() {
      const val = this.value
      if (val === null || val === undefined || (Array.isArray(val) && !val.length) || val === '') return '-'
      if (this.field.dictCode) return dictFilter(val, this.field.dictCode)
      if (Array.isArray(val)) return val.join(' / ')
      const hit = this.options.find(opt => String(opt.value) === String(val))
      return hit ? hit.label : val
    }
  },
  watch: {
    'field.dictCode': {
      immediate: true,
      handler(code) {
        if (code) store.dispatch('dict/loadDict', code)
      }
    }
  }
}
</script>

<style lang="scss" scoped>
.form-readonly {
  display: block;
  width: 100%;
  box-sizing: border-box;
  min-height: 32px;
  line-height: 30px;
  padding: 0 10px;
  border: 1px solid transparent;
  border-radius: 4px;
  /* 只读态用浅底块代替 disabled 控件：层次清楚，又能直接选中复制 */
  background: var(--color-fill-light, #f5f7fa);
  color: var(--color-text, #303133);
  word-break: break-all;
  user-select: text;
}
</style>
