<template>
  <!-- 单个查询字段渲染：按 item.type 分发控件，规则（宽度/格式/快捷/空值）统一走 fieldConfig -->
  <div class="search-field">
    <!-- 字典下拉：DictSelect 的 prop 是 dictCode，item 上兼容 dictCode / dictType 两种写法；支持多选 -->
    <DictSelect
      v-if="item.type === 'dict'"
      v-model="model[item.prop]"
      :dict-code="item.dictCode || item.dictType"
      :multiple="!!item.multiple"
      :collapse-tags="!!item.collapseTags"
      :clearable="item.clearable !== false"
      :disabled="disabled"
      :placeholder="item.placeholder || '全部'"
      :style="{ width }"
      @change="handleChange"
    />
    <!-- 普通下拉：options 可为数组，或由 SearchForm 解析函数/联动后下发 -->
    <el-select
      v-else-if="item.type === 'select'"
      v-model="model[item.prop]"
      :multiple="!!item.multiple"
      :collapse-tags="!!item.collapseTags"
      :filterable="!!item.filterable"
      :clearable="item.clearable !== false"
      :disabled="disabled"
      :loading="loading"
      :placeholder="item.placeholder || '全部'"
      :style="{ width }"
      @change="handleChange"
    >
      <el-option
        v-for="opt in options"
        :key="opt.value"
        :label="opt.label"
        :value="opt.value"
        :disabled="!!opt.disabled"
      />
    </el-select>
    <!-- 级联（省市区等）：静态 options 或 lazyLoad 远程逐级加载 -->
    <el-cascader
      v-else-if="item.type === 'cascader'"
      v-model="model[item.prop]"
      :options="options"
      :props="cascaderProps"
      :clearable="item.clearable !== false"
      :filterable="!!item.filterable"
      :disabled="disabled"
      :collapse-tags="!!item.collapseTags"
      :placeholder="item.placeholder || '全部'"
      :style="{ width }"
      @change="handleChange"
    />
    <!-- 树形选择：单选 / 多选 -->
    <SearchTree
      v-else-if="item.type === 'tree'"
      v-model="model[item.prop]"
      :data="options"
      :item="item"
      :disabled="disabled"
      :width="width"
      @change="handleChange"
    />
    <!--
      Element UI 2.x 没有 yearrange 面板：传该 type 会退化成日期面板且不响应聚焦，选不了年。
      用两个 type=year 拼出年份区间，值仍是 ['yyyy','yyyy']，后端 BETWEEN + AUTO 契约不变。
    -->
    <div v-else-if="item.type === 'yearrange'" class="year-range" :style="{ width }">
      <el-date-picker
        type="year"
        :value="yearPair[0]"
        value-format="yyyy"
        :format="item.displayFormat || 'yyyy'"
        :placeholder="item.startPlaceholder || '开始年份'"
        :picker-options="yearPickerOptions[0]"
        :clearable="item.clearable !== false"
        :editable="item.editable !== false"
        :disabled="disabled"
        @input="handleYearInput(0, $event)"
      />
      <span class="year-range-separator">{{ item.rangeSeparator || '至' }}</span>
      <el-date-picker
        type="year"
        :value="yearPair[1]"
        value-format="yyyy"
        :format="item.displayFormat || 'yyyy'"
        :placeholder="item.endPlaceholder || '结束年份'"
        :picker-options="yearPickerOptions[1]"
        :clearable="item.clearable !== false"
        :editable="item.editable !== false"
        :disabled="disabled"
        @input="handleYearInput(1, $event)"
      />
    </div>
    <!-- 时间类：year / month / date / datetime 及对应 range，格式与后端粒度对齐 -->
    <el-date-picker
      v-else-if="meta"
      v-model="model[item.prop]"
      :type="meta.picker"
      :value-format="meta.format"
      :format="item.displayFormat || meta.format"
      :range-separator="item.rangeSeparator || '至'"
      :start-placeholder="item.startPlaceholder || '开始'"
      :end-placeholder="item.endPlaceholder || '结束'"
      :placeholder="item.placeholder || '请选择'"
      :picker-options="pickerOptions"
      :clearable="item.clearable !== false"
      :editable="item.editable !== false"
      :disabled="disabled"
      :style="{ width }"
      @change="handleChange"
    />
    <!-- 数字 -->
    <el-input-number
      v-else-if="item.type === 'number'"
      v-model="model[item.prop]"
      controls-position="right"
      :min="item.min"
      :max="item.max"
      :precision="item.precision"
      :disabled="disabled"
      :placeholder="item.placeholder"
      :style="{ width }"
      @change="handleChange"
    />
    <!-- 开关 -->
    <el-switch
      v-else-if="item.type === 'switch'"
      v-model="model[item.prop]"
      :active-value="item.activeValue !== undefined ? item.activeValue : '1'"
      :inactive-value="item.inactiveValue !== undefined ? item.inactiveValue : '0'"
      :active-text="item.activeText"
      :inactive-text="item.inactiveText"
      :disabled="disabled"
      @change="handleChange"
    />
    <!-- 文本（默认） -->
    <el-input
      v-else
      v-model="model[item.prop]"
      :clearable="item.clearable !== false"
      :readonly="!!item.readonly"
      :disabled="disabled"
      :placeholder="item.placeholder"
      :style="{ width }"
      @keyup.enter.native="$emit('enter')"
      @change="handleChange"
    />
  </div>
</template>

<script>
import DictSelect from '@/components/DictSelect/index.vue'
import SearchTree from './SearchTree.vue'
import {
  dateMeta, dateShortcuts, dateShortcutValues, mergeYearRange,
  normalizeWidth, resolveWidth, toYearValue
} from './fieldConfig'

/**
 * 单个查询字段：由 SearchForm 按配置分发渲染，自定义 slot 字段由父级处理。
 *
 * props:
 *   item:         字段配置，见 SearchForm 的 items 说明
 *   model:        查询条件对象（直接读写 model[item.prop]）
 *   options:      SearchForm 解析后的选项（item.options 为函数或配了 deps 联动时由父级下发）
 *   defaultWidth: 全局默认宽度
 *   rangeWidth:   全局范围宽度
 *   fluid:        栅格模式：未显式配 item.width 时控件撑满整列（显式宽度仍优先）
 *
 * events:
 *   @enter:  文本框回车（由 SearchForm 转发为 search）
 *   @change: 值变化（SearchForm 据此触发联动子字段重载）
 */
export default {
  name: 'SearchField',
  components: { DictSelect, SearchTree },
  props: {
    item: { type: Object, required: true },
    model: { type: Object, required: true },
    options: { type: Array, default: () => [] },
    loading: { type: Boolean, default: false },
    defaultWidth: { type: [String, Number], default: '' },
    rangeWidth: { type: [String, Number], default: '' },
    fluid: { type: Boolean, default: false }
  },
  computed: {
    meta() {
      return dateMeta(this.item.type)
    },
    width() {
      if (this.fluid && !normalizeWidth(this.item.width)) return '100%'
      return resolveWidth(this.item, this.defaultWidth, this.rangeWidth)
    },
    disabled() {
      return typeof this.item.disabled === 'function' ? !!this.item.disabled(this.model) : !!this.item.disabled
    },
    /** yearrange 两端：非数组（初始空值、外部清成字符串）都规范成 ['',''] */
    yearPair() {
      const value = this.model[this.item.prop]
      return Array.isArray(value) ? [toYearValue(value[0]), toYearValue(value[1])] : ['', '']
    },
    /**
     * 两个 year 选择器各自的 picker-options：快捷项一次写入完整区间，
     * 再借 panel 的 pick 事件让面板正常收起（随后 picker 的 input 再写本端，值一致）。
     */
    yearPickerOptions() {
      const build = side => {
        const options = { ...(this.item.pickerOptions || {}) }
        const entries = dateShortcutValues(this.item.type, this.item.shortcuts)
        if (entries.length) {
          options.shortcuts = entries.map(entry => ({
            text: entry.text,
            onClick: panel => {
              this.setYearPair([toYearValue(entry.dates[0]), toYearValue(entry.dates[1])])
              if (panel && typeof panel.$emit === 'function') panel.$emit('pick', entry.dates[side])
            }
          }))
        }
        if (this.item.disabledDate) options.disabledDate = this.item.disabledDate
        return Object.keys(options).length ? options : undefined
      }
      return [build(0), build(1)]
    },
    /** 快捷选择默认不开：shortcuts 未传时不注入 picker-options，保持 Element 原样 */
    pickerOptions() {
      const shortcuts = dateShortcuts(this.item.type, this.item.shortcuts)
      const options = { ...(this.item.pickerOptions || {}) }
      if (shortcuts) options.shortcuts = shortcuts
      if (this.item.disabledDate) options.disabledDate = this.item.disabledDate
      return Object.keys(options).length ? options : undefined
    },
    cascaderProps() {
      const props = {
        value: 'value',
        label: 'label',
        children: 'children',
        checkStrictly: !!this.item.checkStrictly,
        multiple: !!this.item.multiple,
        expandTrigger: this.item.expandTrigger || 'click',
        ...(this.item.props || {})
      }
      if (this.item.lazyLoad) {
        props.lazy = true
        props.lazyLoad = this.item.lazyLoad
      }
      return props
    }
  },
  methods: {
    handleChange(value) {
      this.$emit('change', { prop: this.item.prop, value, item: this.item })
    },
    /**
     * Vue2 侦测不到数组索引赋值，年份区间一律整体 $set 替换。
     * 快捷项会先写完整区间、再由 picker 的 input 写回本端，值相同时不重复发 change。
     */
    setYearPair(pair) {
      const current = this.model[this.item.prop]
      if (Array.isArray(current) && current[0] === pair[0] && current[1] === pair[1]) return
      this.$set(this.model, this.item.prop, pair)
      this.handleChange(pair)
    },
    handleYearInput(index, value) {
      this.setYearPair(mergeYearRange(this.yearPair, index, value))
    }
  }
}
</script>
