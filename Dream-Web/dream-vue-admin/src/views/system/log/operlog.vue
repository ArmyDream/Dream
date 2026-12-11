<template>
  <!-- 操作日志：SearchForm + DynamicTable(动态列+默认列兜底) + 详情弹窗，按钮由后端下发 -->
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
      :page-key="PAGE_KEYS.SYS.OPERLOG"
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
      <template #col-operationType="{ row }">
        <BaseTag :dict-code="DICT_KEYS.OPER_TYPE" :value="row.operationType" />
      </template>
      <template #col-success="{ row }">
        <BaseTag :dict-code="DICT_KEYS.LOG_RESULT" :value="row.success" />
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
    />
  </div>
</template>

<script>
import LogDetailDialog from './LogDetailDialog.vue'
import { operLogApi } from '@/api/system'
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
  name: 'OperLog',
  components: { LogDetailDialog },
  crudConfig: {
    api: { page: operLogApi.page, delete: operLogApi.delete, deleteBatch: operLogApi.deleteBatch },
    pageKey: PAGE_KEYS.SYS.OPERLOG,
    mode: CRUD_MODES.PAGE,
    defaultQuery: { tenantId: '', title: '', operName: '', success: '' }
  },
  mixins: [crudPageMixin, dialogRegistryMixin],
  data() {
    return {
      searchVisible: true,
      searchItems: [
        TENANT_SEARCH_ITEM,
        { prop: 'title', label: '模块标题', placeholder: '模块标题' },
        { prop: 'operName', label: '操作人', placeholder: '操作人' },
        {
          prop: 'success', label: '结果', type: 'dict',
          dictType: DICT_KEYS.LOG_RESULT
        }
      ],
      // 动态列接口无 sys:operlog 列定义时的前端默认列（默认居中）
      defaultColumns: [
        {
          field: 'title', label: '模块标题', minWidth: 110, fixed: 'left',
          align: 'center', clickable: true
        },
        { field: 'operationType', label: '操作类型', minWidth: 100 },
        { field: 'operName', label: '操作人', minWidth: 100 },
        { field: 'requestUri', label: '请求URI', minWidth: 180, align: 'center', copyable: true },
        { field: 'httpMethod', label: '方法', minWidth: 70 },
        { field: 'operIp', label: 'IP', minWidth: 120, copyable: true },
        { field: 'costTime', label: '耗时(ms)', minWidth: 90 },
        { field: 'success', label: '结果', minWidth: 80 },
        { field: 'createTime', label: '操作时间', minWidth: 160 }
      ],
      /** 弹窗状态统一由 dialogRegistry 管理 */
      dialogs: { detail: createDialogState() }
    }
  },
  computed: {
    /** 详情展示项：类方法拼接 className.methodName，参数/异常等宽排版，异常无值时整行隐藏 */
    detailItems() {
      return [
        { label: '模块标题', prop: 'title' },
        { label: '操作类型', prop: 'operationType', dictType: DICT_KEYS.OPER_TYPE },
        { label: '操作人', prop: 'operName' },
        { label: '请求URI', prop: 'requestUri', tooltip: true, copy: true },
        { label: '请求方法', prop: 'httpMethod' },
        {
          label: '类方法', prop: 'className',
          formatter: (v, data) => [v, data.methodName].filter(Boolean).join('.') || '-',
          copy: true
        },
        { label: '请求参数', prop: 'params', pre: true },
        { label: '异常信息', prop: 'errorMsg', pre: true, visible: v => !!v },
        { label: '操作时间', prop: 'createTime' }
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
      return `确定删除选中的 ${ids.length} 条操作日志吗？`
    },
    headActionsOf(selection) {
      return withSelectionDisabled(this.crudHeadActions, selection)
    },
    /** 操作日志没有独立详情接口，直接展示当前行完整字段 */
    handleView(row) {
      this.openDialog('detail', { record: { ...row }, title: '操作日志详情' })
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
      if (col.field !== 'title') return
      this.handleView(row)
    }
  }
}
</script>
