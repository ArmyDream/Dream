<template>
  <BaseDialog
    :visible.sync="dialogVisible"
    :title="title || '阅读用户'"
    :show-confirm="false"
    :cancel-text="BUTTON_TEXTS.CLOSE"
    width="560px"
  >
    <!-- 列表统一走 DynamicTable：不传 pageKey 则动态列固定用 defaultColumns，不发列配置接口 -->
    <DynamicTable
      ref="table"
      :fetch-data="fetchData"
      :default-columns="defaultColumns"
      :show-actions="false"
      :show-toolbar="false"
      :default-page-size="10"
      :search-visible="false"
    >
      <template #col-userName="{ row }">{{ row.userName || '-' }}</template>
      <template #col-readTime="{ row }">{{ row.readTime || '-' }}</template>
    </DynamicTable>
  </BaseDialog>
</template>

<script>
import { noticeApi } from '@/api/system'
import { BUTTON_TEXTS } from '@/config'

export default {
  name: 'NoticeReadersDialog',
  props: {
    visible: { type: Boolean, default: false },
    title: { type: String, default: '' },
    /** 公告 ID */
    noticeId: { type: String, default: '' }
  },
  data() {
    return {
      // 固定列定义（阅读用户只有两列业务字段，不接后端动态列配置）
      defaultColumns: [
        { field: 'userName', label: '阅读人', minWidth: 140, align: 'left' },
        { field: 'readTime', label: '首次阅读时间', minWidth: 170, align: 'center' }
      ]
    }
  },
  computed: {
    dialogVisible: {
      get() {
        return this.visible
      },
      set(value) {
        this.$emit('update:visible', value)
      }
    }
  },
  watch: {
    visible(value) {
      if (!value) return
      this.$nextTick(() => {
        const table = this.$refs.table
        if (table) table.refresh()
      })
    }
  },
  methods: {
    /** DynamicTable 分页取数：params.params 上叠加公告 ID（按阅读时间倒序，后端已排序） */
    fetchData(params) {
      if (!this.noticeId) return Promise.resolve({ data: { records: [], total: 0 } })
      const query = { ...(params.params || {}), noticeId: this.noticeId }
      return noticeApi.readers({ ...params, params: query })
    }
  }
}
</script>
