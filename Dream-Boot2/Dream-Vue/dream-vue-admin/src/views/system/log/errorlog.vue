<template>
  <!-- 异常日志：SearchForm + DynamicTable(动态列+默认列兜底) + 堆栈详情弹窗，按钮由后端下发 -->
  <div class="app-card list-page">
    <CollapseTransition :when="searchVisible">
      <SearchForm
        :items="searchItems"
        :model="query"
        @search="handleSearch"
        @reset="handleReset"
      />
    </CollapseTransition>

    <DynamicTable
      ref="table"
      :page-key="PAGE_KEYS.SYS.ERRORLOG"
      :fetch-data="crudFetch"
      :default-columns="defaultColumns"
      action-width="120"
      :search-visible.sync="searchVisible"
      @cell-click="handleCellClick"
    >
      <template #toolbar="{ selection }">
        <HeadActions
          v-bind="actionButtonProps"
          :actions="headActionsOf(selection)"
          @action="btn => runAction(btn, null, selection)"
        />
      </template>
      <template #col-exceptionCategory="{ row }">
        <BaseTag :dict-code="DICT_KEYS.EXCEPTION_CATEGORY" :value="row.exceptionCategory" />
      </template>
      <template #actions="{ row }">
        <TableActions :actions="row.actions" :row="row" :max="3" @action="runAction" />
      </template>
    </DynamicTable>

    <LogDetailDialog
      :visible.sync="dialogs.detail.visible"
      :title="dialogs.detail.title"
      :record="dialogs.detail.record"
      :items="detailItems"
      width="800px"
    />
  </div>
</template>

<script>
import LogDetailDialog from './LogDetailDialog.vue'
import { errorLogApi } from '@/api/system'
import crudPageMixin from '@/mixins/crudPage'
import dialogRegistryMixin, { createDialogState } from '@/mixins/dialogRegistry'
import {
  PAGE_KEYS,
  DICT_KEYS,
  CRUD_MODES
} from '@/config'
import { withSelectionDisabled } from '@/utils/actionButton'
import { TENANT_SEARCH_ITEM } from '@/utils/tenantSearch'

export default {
  name: 'ErrorLog',
  components: { LogDetailDialog },
  crudConfig: {
    api: { page: errorLogApi.page, delete: errorLogApi.delete, deleteBatch: errorLogApi.deleteBatch },
    pageKey: PAGE_KEYS.SYS.ERRORLOG,
    mode: CRUD_MODES.PAGE,
    defaultQuery: { tenantId: '', operName: '', exceptionCategory: '' }
  },
  mixins: [crudPageMixin, dialogRegistryMixin],
  data() {
    return {
      searchVisible: true,
      searchItems: [
        TENANT_SEARCH_ITEM,
        { prop: 'operName', label: '操作人', placeholder: '操作人' },
        {
          prop: 'exceptionCategory', label: '异常分类', type: 'dict', width: '150px',
          dictType: DICT_KEYS.EXCEPTION_CATEGORY
        }
      ],
      // 动态列接口无 sys:errorlog 列定义时的前端默认列（默认居中）
      defaultColumns: [
        { field: 'exceptionCategory', label: '分类', minWidth: 100 },
        {
          field: 'exceptionMsg', label: '异常消息', minWidth: 220,
          align: 'center', clickable: true
        },
        { field: 'requestUri', label: '请求URI', minWidth: 160, align: 'center', copyable: true },
        { field: 'httpMethod', label: '方法', minWidth: 70 },
        { field: 'operName', label: '操作人', minWidth: 100 },
        { field: 'operIp', label: 'IP', minWidth: 120, copyable: true },
        { field: 'createTime', label: '发生时间', minWidth: 160 }
      ],
      /** 弹窗状态统一由 dialogRegistry 管理 */
      dialogs: { detail: createDialogState() }
    }
  },
  computed: {
    /** 详情展示项：异常分类走字典彩色标签，堆栈等宽排版（滚动高度放大到 400px） */
    detailItems() {
      return [
        { label: '异常类型', prop: 'exceptionType' },
        { label: '异常消息', prop: 'exceptionMsg' },
        { label: '异常分类', prop: 'exceptionCategory', dictType: DICT_KEYS.EXCEPTION_CATEGORY },
        { label: '请求URI', prop: 'requestUri', tooltip: true, copy: true },
        { label: '请求方法', prop: 'httpMethod' },
        { label: '操作人', prop: 'operName' },
        { label: '操作IP', prop: 'operIp', copy: true },
        { label: '堆栈', prop: 'stackTrace', pre: true, preMaxHeight: 400 },
        { label: '发生时间', prop: 'createTime' }
      ]
    }
  },
  methods: {
    /** 日志查询条件位于 params，pageKey 由统一 CRUD 放在顶层 */
    crudBuildParams(params) {
      return { ...params, params: this.crudCleanQuery(this.query) }
    },
    crudDeleteConfirmText() {
      return '确定删除该条日志吗？'
    },
    crudBatchDeleteConfirmText(ids) {
      return `确定删除选中的 ${ids.length} 条异常日志吗？`
    },
    headActionsOf(selection) {
      return withSelectionDisabled(this.crudHeadActions, selection)
    },
    /** 异常日志没有独立详情接口，直接展示当前行完整字段 */
    handleView(row) {
      this.openDialog('detail', { record: { ...row }, title: '异常堆栈' })
    },
    handleSearch() {
      this.crudSearch(this.query)
    },
    handleReset() {
      this.crudReset()
    },
    runAction(btn, row, selection) {
      this.crudRunAction(btn, row, selection)
    },
    crudView({ row }) {
      this.handleView(row)
    },
    handleCellClick(col, row) {
      if (col.field !== 'exceptionMsg') return
      this.handleView(row)
    }
  }
}
</script>
