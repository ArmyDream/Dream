<template>
  <!-- 租户管理：SearchForm(可折叠查询) + DynamicTable(动态列+默认列兜底) + TenantFormDialog -->
  <div class="app-card list-page">
    <CollapseTransition :when="searchVisible">
      <SearchForm
        :items="searchItems"
        :model="query"
        :show-rows="1"
        @search="handleSearch"
        @reset="handleReset"
      />
    </CollapseTransition>

    <DynamicTable
      ref="table"
      :page-key="PAGE_KEYS.SYS.TENANT"
      :fetch-data="crudFetch"
      :default-columns="defaultColumns"
      action-width="180"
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
      <template #col-isBuiltin="{ row }">
        <el-tag v-if="row.isBuiltin === YES_NO.YES" type="warning" size="small">内置</el-tag>
        <span v-else>-</span>
      </template>
      <template #col-expireTime="{ row }">{{ row.expireTime || '永久' }}</template>
      <template #col-status="{ row }">
        <BaseTag :dict-code="DICT_KEYS.ENABLE_STATUS" :value="row.status" />
      </template>
      <template #actions="{ row }">
        <TableActions :actions="rowActionsOf(row)" :row="row" :max="3" @action="runAction" />
      </template>
    </DynamicTable>

    <TenantFormDialog
      :visible.sync="dialogs.form.visible"
      :mode="dialogs.form.mode"
      :title="dialogs.form.title"
      :record="dialogs.form.record"
      @success="handleDialogSuccess"
    />
  </div>
</template>

<script>
import TenantFormDialog from './TenantFormDialog.vue'
import { tenantApi } from '@/api/system'
import crudPageMixin from '@/mixins/crudPage'
import dialogRegistryMixin, { createDialogState } from '@/mixins/dialogRegistry'
import {
  PAGE_KEYS,
  DICT_KEYS,
  YES_NO,
  CRUD_MODES,
  DIALOG_MODES
} from '@/config'
import { isDeleteAction, withSelectionDisabled } from '@/utils/actionButton'

export default {
  name: 'SysTenant',
  components: { TenantFormDialog },
  crudConfig: {
    api: { page: tenantApi.page, delete: tenantApi.delete, deleteBatch: tenantApi.deleteBatch },
    pageKey: PAGE_KEYS.SYS.TENANT,
    mode: CRUD_MODES.PAGE,
    defaultQuery: { tenantCode: '', tenantName: '', status: '' },
    nameKey: 'tenantName'
  },
  mixins: [crudPageMixin, dialogRegistryMixin],
  data() {
    return {
      searchVisible: true,
      dialogs: { form: createDialogState() },
      searchItems: [
        { prop: 'tenantCode', label: '租户编码', placeholder: '租户编码' },
        { prop: 'tenantName', label: '租户名称', placeholder: '租户名称' },
        { prop: 'status', label: '状态', type: 'dict', dictType: DICT_KEYS.ENABLE_STATUS }
      ],
      // 动态列接口无 sys:tenant 列定义时的前端默认列（默认居中）
      defaultColumns: [
        { field: 'tenantCode', label: '租户编码', minWidth: 110, fixed: 'left' },
        { field: 'tenantName', label: '租户名称', minWidth: 150, align: 'center', clickable: true },
        { field: 'shortName', label: '简称', minWidth: 110 },
        { field: 'contactName', label: '联系人', minWidth: 100 },
        { field: 'contactPhone', label: '联系电话', minWidth: 130 },
        { field: 'expireTime', label: '过期时间', minWidth: 160 },
        { field: 'isBuiltin', label: '内置', minWidth: 70 },
        { field: 'status', label: '状态', minWidth: 90 }
      ]
    }
  },
  methods: {
    /** 保留租户分页接口原有 params 查询结构，并附带动态按钮所需 pageKey */
    crudBuildParams(params) {
      return { ...params, params: this.crudCleanQuery(this.query) }
    },
    crudDeleteConfirmText(row) {
      return `确定删除租户「${row.tenantName}」吗？`
    },
    crudBatchDeleteConfirmText(ids) {
      return `确定删除选中的 ${ids.length} 个租户吗？内置租户不可删除。`
    },
    headActionsOf(selection) {
      return withSelectionDisabled(this.crudHeadActions, selection)
    },
    /** 内置租户不展示删除入口，其他后端按钮保持原样 */
    rowActionsOf(row) {
      return (row.actions || []).filter(btn => row.isBuiltin !== YES_NO.YES || !isDeleteAction(btn))
    },
    handleSearch() {
      this.crudSearch(this.query)
    },
    handleReset() {
      this.crudReset()
    },
    handleDialogSuccess() {
      this.closeDialog('form')
      this.crudRefresh()
    },
    runAction(btn, row, selection) {
      this.crudRunAction(btn, row, selection)
    },
    crudAdd() {
      this.openDialog('form', { mode: DIALOG_MODES.ADD })
    },
    crudEdit({ row }) {
      this.openDialog('form', { mode: DIALOG_MODES.EDIT, record: row })
    },
    crudView({ row }) {
      this.openDialog('form', { mode: DIALOG_MODES.VIEW, record: row })
    },
    handleCellClick(col, row) {
      if (col.field === 'tenantCode') {
        this.crudView({ row })
      }
    }
  }
}
</script>
