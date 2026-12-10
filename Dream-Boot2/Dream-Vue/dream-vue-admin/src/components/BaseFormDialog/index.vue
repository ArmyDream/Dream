<template>
  <!--
    表单弹窗：组合 BaseDialog + BaseForm 的薄封装（还原原 CrudDialog 对外用法）。
    - props：visible(.sync) / title / form / fields / rules / labelWidth / width / loading / cancelText / confirmText / formAttrs
    - 点「确定」自动执行 BaseForm 校验，通过后 emit submit(form)，由业务提交；loading 驱动确定按钮 loading
    - 其余 BaseDialog 能力（fullscreen / draggable / top / showFooter…）经 $attrs 透传；BaseDialog 事件（cancel/close/open…）经 $listeners 透传
    - 默认插槽内容追加在表单下方；字段级插槽（field.slot）转发给 BaseForm
  -->
  <base-dialog
    :visible="visible"
    :title="title"
    :width="width"
    :confirm-loading="loading"
    :cancel-text="cancelText"
    :confirm-text="confirmText"
    v-bind="$attrs"
    v-on="dialogListeners"
    @confirm="handleConfirm"
  >
    <base-form
      ref="form"
      :model="form"
      :fields="fields"
      :rules="rules"
      :label-width="labelWidth"
      v-bind="formAttrs"
    >
      <template v-for="(_, name) in fieldSlotNames" v-slot:[name]="data">
        <slot :name="name" v-bind="data" />
      </template>
    </base-form>

    <slot />
  </base-dialog>
</template>

<script>
import { BUTTON_TEXTS } from '@/config'

/**
 * BaseFormDialog —— 表单弹窗（BaseDialog + BaseForm 组合，不做重复实现）。
 * 对外事件：submit（校验通过后，参数为 form）、update:visible（.sync）；其余事件透传 BaseDialog。
 */
export default {
  name: 'BaseFormDialog',
  inheritAttrs: false,
  props: {
    /** 显示状态（.sync） */
    visible: { type: Boolean, default: false },
    /** 弹窗标题 */
    title: { type: String, default: '' },
    /** 表单数据对象 */
    form: { type: Object, required: true },
    /** 字段定义数组（同 BaseForm） */
    fields: { type: Array, default: () => [] },
    /** 校验规则 */
    rules: { type: Object, default: null },
    /** 表单标签宽度 */
    labelWidth: { type: String, default: '90px' },
    /** 弹窗宽度 */
    width: { type: String, default: '600px' },
    /** 确定按钮 loading（由业务在 submit 期间控制） */
    loading: { type: Boolean, default: false },
    /** 取消按钮文案 */
    cancelText: { type: String, default: BUTTON_TEXTS.CANCEL },
    /** 确定按钮文案 */
    confirmText: { type: String, default: '确 定' },
    /** 透传给 BaseForm 的原生属性 */
    formAttrs: { type: Object, default: () => ({}) }
  },
  computed: {
    /**
     * 透传给 BaseDialog 的事件监听器：
     * 剔除 confirm（内部处理校验）与 submit（本组件自定义事件），其余原样透传。
     */
    dialogListeners() {
      const listeners = { ...this.$listeners }
      delete listeners.confirm
      delete listeners.submit
      return listeners
    },
    /** 需要转发给 BaseForm 的字段级具名插槽名（排除默认插槽） */
    fieldSlotNames() {
      return Object.keys(this.$scopedSlots).filter(name => name !== 'default')
    }
  },
  methods: {
    /** 确定按钮：先校验表单，通过后 emit('submit', form) 交给业务提交 */
    handleConfirm() {
      this.$refs.form.validate(valid => {
        if (valid) this.$emit('submit', this.form)
      })
    },
    /** 转发表单校验方法，业务可通过 ref 直接调用 */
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
    }
  }
}
</script>
