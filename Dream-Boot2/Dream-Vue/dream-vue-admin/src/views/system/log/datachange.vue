<template>
  <!-- 数据变更记录：SearchForm + DynamicTable(动态列+默认列兜底) + 详情弹窗，按钮由后端下发 -->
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
      :page-key="PAGE_KEYS.SYS.DATACHANGE"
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
      <template #actions="{ row }">
        <TableActions :actions="row.actions" :row="row" :max="3" @action="runAction" />
      </template>
    </DynamicTable>

    <LogDetailDialog
      :visible.sync="dialogs.detail.visible"
      :title="dialogs.detail.title"
      :record="dialogs.detail.record"
      :items="detailItems"
      width="760px"
    />
  </div>
</template>

<script>
import LogDetailDialog from './LogDetailDialog.vue'
import { dataChangeApi } from '@/api/system'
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
  name: 'DataChange',
  components: { LogDetailDialog },
  crudConfig: {
    api: { page: dataChangeApi.page, delete: dataChangeApi.delete, deleteBatch: dataChangeApi.deleteBatch },
    pageKey: PAGE_KEYS.SYS.DATACHANGE,
    mode: CRUD_MODES.PAGE,
    defaultQuery: { tenantId: '', tableName: '', dataId: '', operationType: '' },
    nameKey: 'tableName'
  },
  mixins: [crudPageMixin, dialogRegistryMixin],
  data() {
    return {
      searchVisible: true,
      searchItems: [
        TENANT_SEARCH_ITEM,
        { prop: 'tableName', label: '表名', placeholder: '表名' },
        { prop: 'dataId', label: '数据ID', placeholder: '数据ID' },
        {
          prop: 'operationType', label: '操作类型', type: 'dict', width: '130px',
          dictType: DICT_KEYS.OPER_TYPE
        }
      ],
      // 动态列接口无 sys:datachange 列定义时的前端默认列（默认居中）
      defaultColumns: [
        {
          field: 'tableName', label: '表名', minWidth: 140,
          fixed: 'left', clickable: true
        },
        { field: 'tableDesc', label: '表说明', minWidth: 120, align: 'center' },
        { field: 'dataId', label: '数据ID', minWidth: 110, align: 'center', copyable: true },
        { field: 'operationType', label: '操作类型', minWidth: 90 },
        { field: 'fieldName', label: '字段', minWidth: 120, align: 'center' },
        { field: 'fieldDesc', label: '字段说明', minWidth: 110, align: 'center' },
        { field: 'oldValue', label: '旧值', minWidth: 140, align: 'center' },
        { field: 'newValue', label: '新值', minWidth: 140, align: 'center' },
        { field: 'createTime', label: '变更时间', minWidth: 160 }
      ],
      /** 弹窗状态统一由 dialogRegistry 管理 */
      dialogs: { detail: createDialogState() }
    }
  },
  computed: {
    /** 详情展示项：操作类型走字典彩色标签，旧值/新值等宽排版 */
    detailItems() {
      return [
        { label: '表名', prop: 'tableName' },
        { label: '表说明', prop: 'tableDesc' },
        { label: '数据ID', prop: 'dataId', copy: true },
        { label: '操作类型', prop: 'operationType', dictType: DICT_KEYS.OPER_TYPE },
        { label: '字段', prop: 'fieldName' },
        { label: '字段说明', prop: 'fieldDesc' },
        { label: '旧值', prop: 'oldValue', pre: true },
        { label: '新值', prop: 'newValue', pre: true },
        { label: '变更时间', prop: 'createTime' }
      ]
    }
  },
  methods: {
    /** 日志查询条件位于 params，pageKey 由统一 CRUD 放在顶层 */
    crudBuildParams(params) {
      return { ...params, params: this.crudCleanQuery(this.query) }
    },
    crudDeleteConfirmText() {
      return '确定删除该条数据变更记录吗？'
    },
    crudBatchDeleteConfirmText(ids) {
      return `确定删除选中的 ${ids.length} 条数据变更记录吗？`
    },
    headActionsOf(selection) {
      return withSelectionDisabled(this.crudHeadActions, selection)
    },
    /** 记录没有独立详情接口，直接展示当前行完整字段 */
    handleView(row) {
      this.openDialog('detail', { record: { ...row }, title: '数据变更详情' })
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
      if (col.field !== 'tableName') return
      this.handleView(row)
    }
  }
}
</script>
