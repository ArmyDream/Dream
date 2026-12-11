<template>
  <!-- 日志详情：四个日志页共用，字段列表由页面通过 items 传入（DetailView 配置式渲染） -->
  <BaseDialog
    :visible.sync="dialogVisible"
    :title="title || '详情'"
    :width="width"
    :show-confirm="false"
    :cancel-text="BUTTON_TEXTS.CLOSE"
  >
    <DetailView :data="record || {}" :items="items" :column="1" border />
  </BaseDialog>
</template>

<script>
import { BUTTON_TEXTS } from '@/config'

export default {
  name: 'LogDetailDialog',
  props: {
    visible: { type: Boolean, default: false },
    /** 弹窗标题（由页面按业务传入，如「操作日志详情」） */
    title: { type: String, default: '' },
    /** 详情数据（当前行完整字段） */
    record: { type: Object, default: null },
    /** DetailView 展示项定义，见 DetailView 头注释 */
    items: { type: Array, default: () => [] },
    /** 弹窗宽度 */
    width: { type: String, default: '700px' }
  },
  computed: {
    dialogVisible: {
      get() { return this.visible },
      set(val) { this.$emit('update:visible', val) }
    }
  }
}
</script>
