<template>
  <el-form
    ref="form"
    :model="model"
    :rules="rules"
    :label-width="labelWidth"
    :label-position="labelPosition"
    :disabled="disabled"
    :inline="inline"
    v-bind="formAttrs"
    :class="['base-form', { 'base-form--inline': inline }]"
    @submit.native.prevent
  >
    <el-row :gutter="gutter">
      <el-col
        v-for="field in visibleFields"
        :key="field.prop || field.slot"
        :span="field.span || 24"
      >
        <el-form-item
          :label="field.label"
          :prop="field.prop"
          :label-width="field.labelWidth"
          :class="field.itemClass || ''"
        >
          <FormLabel
            v-if="field.tooltip"
            slot="label"
            :label="field.label"
            :tooltip="field.tooltip"
          />
          <slot
            v-if="field.slot"
            :name="field.slot"
            :field="field"
            :model="model"
            :form="model"
          />

          <DictSelect
            v-else-if="field.type === 'dict'"
            v-model="model[field.prop]"
            v-bind="field.attrs || {}"
            :dict-code="field.dictCode"
            :fallback-options="field.fallbackOptions || []"
            :multiple="!!field.multiple"
            :collapse-tags="!!field.collapseTags"
            :clearable="field.clearable !== false"
            :disabled="isDisabled(field)"
            :placeholder="field.placeholder || '请选择'"
            class="base-form__control"
          />

          <el-select
            v-else-if="field.type === 'select'"
            v-model="model[field.prop]"
            v-bind="field.attrs || {}"
            :multiple="!!field.multiple"
            :collapse-tags="!!field.collapseTags"
            :filterable="!!field.filterable"
            :clearable="field.clearable !== false"
            :disabled="isDisabled(field)"
            :placeholder="field.placeholder || '请选择'"
            class="base-form__control"
          >
            <el-option
              v-for="option in field.options || []"
              :key="option.value"
              :label="option.label"
              :value="option.value"
              :disabled="!!option.disabled"
            />
          </el-select>

          <el-cascader
            v-else-if="field.type === 'cascader'"
            v-model="model[field.prop]"
            v-bind="field.attrs || {}"
            :options="field.options || []"
            :props="field.cascaderProps || { label: 'label', value: 'value', children: 'children' }"
            :clearable="field.clearable !== false"
            :disabled="isDisabled(field)"
            :placeholder="field.placeholder || '请选择'"
            class="base-form__control"
          />

          <TreePanel
            v-else-if="field.type === 'tree-select'"
            v-model="model[field.prop]"
            v-bind="treeFieldProps(field)"
            selection
            :disabled="isDisabled(field) || !!(field.attrs && field.attrs.disabled)"
            class="base-form__control"
          />

          <el-input
            v-else-if="field.type === 'password'"
            v-model="model[field.prop]"
            v-bind="field.attrs || {}"
            type="password"
            show-password
            :disabled="isDisabled(field)"
            :placeholder="field.placeholder"
            class="base-form__control"
          />

          <IconSelect
            v-else-if="field.type === 'icon'"
            v-model="model[field.prop]"
            :disabled="isDisabled(field)"
            class="base-form__control"
          />

          <el-input
            v-else-if="field.type === 'textarea'"
            v-model="model[field.prop]"
            v-bind="field.attrs || {}"
            type="textarea"
            :rows="field.rows || 2"
            :maxlength="field.maxlength"
            :show-word-limit="!!field.showWordLimit"
            :disabled="isDisabled(field)"
            :placeholder="field.placeholder"
            class="base-form__control"
          />

          <el-input-number
            v-else-if="field.type === 'number'"
            v-model="model[field.prop]"
            v-bind="field.attrs || {}"
            :min="field.min !== undefined ? field.min : 0"
            :max="field.max"
            :precision="field.precision"
            controls-position="right"
            :disabled="isDisabled(field)"
            class="base-form__control"
          />

          <el-date-picker
            v-else-if="field.type === 'date' || field.type === 'datetime'"
            v-model="model[field.prop]"
            v-bind="field.attrs || {}"
            :type="field.type"
            :value-format="field.type === 'datetime' ? 'yyyy-MM-dd HH:mm:ss' : 'yyyy-MM-dd'"
            :format="field.format"
            :clearable="field.clearable !== false"
            :disabled="isDisabled(field)"
            :placeholder="field.placeholder || '请选择'"
            class="base-form__control"
          />

          <el-radio-group
            v-else-if="field.type === 'radio'"
            v-model="model[field.prop]"
            v-bind="field.attrs || {}"
            :disabled="isDisabled(field)"
          >
            <el-radio
              v-for="option in field.options || []"
              :key="option.value"
              :label="option.value"
            >
              {{ option.label }}
            </el-radio>
          </el-radio-group>

          <el-switch
            v-else-if="field.type === 'switch'"
            v-model="model[field.prop]"
            v-bind="field.attrs || {}"
            :active-value="field.activeValue !== undefined ? field.activeValue : '0'"
            :inactive-value="field.inactiveValue !== undefined ? field.inactiveValue : '1'"
            :active-text="field.activeText"
            :inactive-text="field.inactiveText"
            :disabled="isDisabled(field)"
          />

          <el-color-picker
            v-else-if="field.type === 'color'"
            v-model="model[field.prop]"
            v-bind="field.attrs || {}"
            :disabled="isDisabled(field)"
          />

          <el-input
            v-else
            v-model="model[field.prop]"
            v-bind="field.attrs || {}"
            :clearable="field.clearable !== false"
            :readonly="!!field.readonly"
            :maxlength="field.maxlength"
            :show-word-limit="!!field.showWordLimit"
            :disabled="isDisabled(field)"
            :placeholder="field.placeholder"
            class="base-form__control"
          />
        </el-form-item>
      </el-col>
    </el-row>

    <slot name="footer" :model="model" />
  </el-form>
</template>

<script>
/**
 * BaseForm —— 配置式表单渲染器：只负责「字段怎么画」和暴露校验方法，不关心提交与布局容器。
 *
 * 字段定义（fields 数组元素）支持：
 *   prop / label / span / type(input|password|textarea|number|date|datetime|select|dict|cascader|tree-select|radio|switch|color|icon) /
 *   options / dictCode / attrs / placeholder / rows / min / max / precision / tooltip /
 *   hidden(model|Boolean) / disabled(model|Boolean) / slot（具名插槽自定义控件） /
 *   itemClass（透传到 el-form-item 的 class，业务可给「已修改」字段加高亮）
 * 复杂控件用 field.slot 指定具名插槽，插槽参数为 { field, model, form }。
 */
import DictSelect from '@/components/DictSelect/index.vue'
import IconSelect from '@/components/IconSelect/index.vue'
import TreePanel from '@/components/TreePanel/index.vue'
import FormLabel from '@/components/FormLabel/index.vue'

export default {
  name: 'BaseForm',
  components: { DictSelect, IconSelect, TreePanel, FormLabel },
  props: {
    /** 表单数据对象，字段通过 model[field.prop] 双向绑定 */
    model: { type: Object, required: true },
    /** 字段定义数组，见文件头说明 */
    fields: { type: Array, default: () => [] },
    /** el-form 校验规则（prop -> rules） */
    rules: { type: Object, default: null },
    /** 标签宽度 */
    labelWidth: { type: String, default: '90px' },
    /** 标签对齐方式 */
    labelPosition: { type: String, default: 'right' },
    /** 整体禁用，优先级高于字段自身 disabled */
    disabled: { type: Boolean, default: false },
    /** 是否为行内表单 */
    inline: { type: Boolean, default: false },
    /** el-row 的栅格间距 */
    gutter: { type: Number, default: 15 },
    /** 透传给 el-form 的其它原生属性 */
    formAttrs: { type: Object, default: () => ({}) }
  },
  computed: {
    /** 当前需要渲染的字段（过滤 hidden 为 true / 函数返回 true 的字段） */
    visibleFields() {
      return this.fields.filter(field => !this.isHidden(field))
    }
  },
  methods: {
    treeFieldProps(field) {
      const attrs = Object.keys(field.attrs || {}).reduce((props, key) => {
        props[key.replace(/-([a-z])/g, (_, letter) => letter.toUpperCase())] = field.attrs[key]
        return props
      }, {})
      const props = { nodeLabel: 'label', ...attrs }
      const mappings = { treeData: 'data', labelKey: 'nodeLabel' }
      ;['treeData', 'labelKey', 'nodeKey', 'nodeLabel', 'childrenKey', 'disabledKey',
        'lazy', 'load', 'leafKey', 'labelResolver', 'clearable', 'placeholder',
        'showPath', 'filterable', 'showSearch'].forEach(key => {
        if (field[key] !== undefined) props[mappings[key] || key] = field[key]
      })
      if (props.showSearch === undefined) props.showSearch = !!props.filterable
      return props
    },
    /**
     * 字段是否隐藏：hidden 支持布尔值或 (model) => Boolean。
     *
     * @param {Object} field 字段定义
     * @returns {Boolean}
     */
    isHidden(field) {
      return typeof field.hidden === 'function' ? !!field.hidden(this.model) : !!field.hidden
    },
    /**
     * 字段是否禁用：整体 disabled 优先，否则取字段自身 disabled（布尔或函数）。
     *
     * @param {Object} field 字段定义
     * @returns {Boolean}
     */
    isDisabled(field) {
      if (this.disabled) return true
      return typeof field.disabled === 'function' ? !!field.disabled(this.model) : !!field.disabled
    },
    /**
     * 校验整个表单（转发 el-form.validate）。
     *
     * @param {Function} callback (valid) => void
     */
    validate(callback) {
      return this.$refs.form.validate(callback)
    },
    /** 重置表单字段值与校验状态 */
    resetFields() {
      return this.$refs.form.resetFields()
    },
    /**
     * 清空校验提示。
     *
     * @param {String|Array} [props] 字段名，省略则清空全部
     */
    clearValidate(props) {
      return this.$refs.form.clearValidate(props)
    },
    /**
     * 校验指定字段。
     *
     * @param {String|Array} props   字段名
     * @param {Function}     callback (errorMessage) => void
     */
    validateField(props, callback) {
      return this.$refs.form.validateField(props, callback)
    }
  }
}
</script>

<style lang="scss" scoped>
.base-form {
  .base-form__control {
    width: 100%;
  }
}
</style>
