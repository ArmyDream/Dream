<template>
  <!-- 岗位管理：SearchForm(可折叠查询) + DynamicTable(动态列) + PostFormDialog -->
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
      :page-key="PAGE_KEYS.SYS.POST"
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
      <template #col-status="{ row }">
        <BaseTag :dict-code="DICT_KEYS.ENABLE_STATUS" :value="row.status" />
      </template>
      <template #actions="{ row }">
        <TableActions :actions="row.actions" :row="row" :max="3" @action="runAction" />
      </template>
    </DynamicTable>

    <PostFormDialog
      :visible.sync="dialogs.form.visible"
      :mode="dialogs.form.mode"
      :title="dialogs.form.title"
      :record="dialogs.form.record"
      :parent="dialogs.form.parent"
      :default-tenant-id="query.tenantId"
      @success="handleDialogSuccess('form')"
    />
  </div>
</template>

<script>
import PostFormDialog from './PostFormDialog.vue'
import { postApi } from '@/api/system'
import { TENANT_SEARCH_ITEM } from '@/utils/tenantSearch'
import crudPageMixin from '@/mixins/crudPage'
import dialogRegistryMixin, { createDialogState } from '@/mixins/dialogRegistry'
import {
  PAGE_KEYS,
  DICT_KEYS,
  CRUD_MODES,
  DIALOG_MODES
} from '@/config'
import { withSelectionDisabled } from '@/utils/actionButton'

export default {
  name: 'SysPost',
  components: { PostFormDialog },
  crudConfig: {
    api: { page: postApi.page, delete: postApi.delete, deleteBatch: postApi.deleteBatch },
    pageKey: PAGE_KEYS.SYS.POST,
    mode: CRUD_MODES.PAGE,
    defaultQuery: { tenantId: '', postCode: '', postName: '', status: '' },
    nameKey: 'postName'
  },
  mixins: [crudPageMixin, dialogRegistryMixin],
  data() {
    return {
      searchVisible: true,
      /** 新增、编辑、查看共用一个弹窗注册项 */
      dialogs: { form: createDialogState() },
      searchItems: [
        TENANT_SEARCH_ITEM,
        { prop: 'postCode', label: '岗位编码', placeholder: '岗位编码' },
        { prop: 'postName', label: '岗位名称', placeholder: '岗位名称' },
        { prop: 'status', label: '状态', type: 'dict', dictType: DICT_KEYS.ENABLE_STATUS }
      ],
      // 动态列接口无 sys:post 列定义时的前端默认列（默认居中）
      defaultColumns: [
        { field: 'postCode', label: '岗位编码', minWidth: 140, fixed: 'left', align: 'center' },
        { field: 'postName', label: '岗位名称', minWidth: 140, align: 'center', clickable: true },
        { field: 'sortNo', label: '显示顺序', minWidth: 100 },
        { field: 'status', label: '状态', minWidth: 100 }
      ]
    }
  },
  methods: {
    crudDeleteConfirmText(row) {
      return `确定删除岗位「${row.postName}」吗？`
    },
    crudBatchDeleteConfirmText(ids) {
      return `确定删除选中的 ${ids.length} 个岗位吗？`
    },
    /** 批量删除未选中行时禁用，其余按钮保持后端配置 */
    headActionsOf(selection) {
      return withSelectionDisabled(this.crudHeadActions, selection)
    },
    handleSearch() {
      this.crudSearch(this.query)
    },
    handleReset() {
      this.crudReset()
    },
    /** 弹窗提交成功后关闭并刷新岗位列表 */
    handleDialogSuccess(key) {
      this.closeDialog(key)
      this.crudRefresh()
    },
    /** 后端下发的头部、行级按钮统一交给 CRUD mixin 分派 */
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
      if (col.field === 'postCode') {
        this.crudView({ row })
      }
    }
  }
}
</script>
