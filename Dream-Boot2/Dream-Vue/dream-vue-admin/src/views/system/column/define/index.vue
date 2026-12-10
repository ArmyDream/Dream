<template>
  <!--
    列定义管理：与其它列表页一致（SearchForm + DynamicTable + 弹窗 CRUD）。
    传 page-key="sys:column" 走后端动态列查询接口，列设置的保存/重置也走用户列接口；
    页面内 defaultColumns 仅作兜底：接口无数据或未连通时以此渲染，维护页不会白屏。
  -->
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
      :page-key="PAGE_KEYS.SYS.COLUMN"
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
      <template #col-mustShow="{ row }">
        <BaseTag :dict-code="DICT_KEYS.YES_NO" :value="row.mustShow" />
      </template>
      <template #col-defaultVisible="{ row }">
        <BaseTag :dict-code="DICT_KEYS.YES_NO" :value="row.defaultVisible" />
      </template>
      <template #col-sortable="{ row }">
        <BaseTag :dict-code="DICT_KEYS.YES_NO" :value="row.sortable" />
      </template>
      <template #col-showType="{ row }">
        <BaseTag :dict-code="DICT_KEYS.COLUMN_SHOW_TYPE" :value="row.showType" />
      </template>
      <!-- 单元格能力：只标出开启的，一列看完不用逐行点开编辑 -->
      <template #col-ability="{ row }">
        <BaseTag v-if="row.copyable === COLUMN_FLAGS.ON" size="mini" type="info" label="复制" />
        <BaseTag v-if="row.clickable === COLUMN_FLAGS.ON" size="mini" type="info" label="点击" />
        <BaseTag v-if="row.changeConfirm === COLUMN_FLAGS.ON" size="mini" type="warning" label="确认" />
        <span v-if="row.copyable !== COLUMN_FLAGS.ON && row.clickable !== COLUMN_FLAGS.ON && row.changeConfirm !== COLUMN_FLAGS.ON">-</span>
      </template>
      <template #col-status="{ row }">
        <BaseTag :dict-code="DICT_KEYS.ENABLE_STATUS" :value="row.status" />
      </template>
      <template #actions="{ row }">
        <TableActions :actions="row.actions" :row="row" :max="3" @action="runAction" />
      </template>
    </DynamicTable>

    <ColumnDefineFormDialog
      ref="formDialog"
      :visible.sync="dialogs.form.visible"
      :mode="dialogs.form.mode"
      :title="dialogs.form.title"
      :record="dialogs.form.record"
      @success="handleDialogSuccess"
    />
  </div>
</template>

<script>
import ColumnDefineFormDialog from './ColumnDefineFormDialog.vue'
import { columnDefineApi } from '@/api/system'
import crudPageMixin from '@/mixins/crudPage'
import dialogRegistryMixin, { createDialogState } from '@/mixins/dialogRegistry'
import {
  PAGE_KEYS,
  DICT_KEYS,
  CRUD_MODES,
  DIALOG_MODES,
  COLUMN_FLAGS
} from '@/config'
import { withSelectionDisabled } from '@/utils/actionButton'

export default {
  name: 'SysColumnDefine',
  components: { ColumnDefineFormDialog },
  crudConfig: {
    api: { page: columnDefineApi.page, delete: columnDefineApi.delete, deleteBatch: columnDefineApi.deleteBatch },
    pageKey: PAGE_KEYS.SYS.COLUMN,
    mode: CRUD_MODES.PAGE,
    defaultQuery: { pageKey: '', field: '', label: '' },
    nameKey: 'label'
  },
  mixins: [crudPageMixin, dialogRegistryMixin],
  data() {
    return {
      searchVisible: true,
      dialogs: { form: createDialogState() },
      searchItems: [
        { prop: 'pageKey', label: '页面标识', placeholder: '如 sys:user' },
        { prop: 'field', label: '字段', placeholder: '别名' },
        { prop: 'label', label: '列标题', placeholder: '列标题' }
      ],
      // 接口无数据 / 未连通时的兜底形状；字段与 data.sql 中 sys:column 的 13 条列定义一一对应
      defaultColumns: [
        { field: 'pageKey', label: '页面标识', width: 110, align: 'center' },
        { field: 'columnName', label: '表字段名', minWidth: 110, align: 'center' },
        { field: 'tableAlias', label: '表别名', width: 90, align: 'center' },
        { field: 'field', label: '别名', minWidth: 110, align: 'center', clickable: true },
        { field: 'label', label: '列标题', minWidth: 120, align: 'center', clickable: true },
        { field: 'mustShow', label: '必须展示', width: 90 },
        { field: 'defaultVisible', label: '默认显示', width: 90 },
        { field: 'sortNo', label: '显示顺序', width: 100 },
        { field: 'showType', label: '渲染', width: 80 },
        { field: 'ability', label: '能力', width: 120 },
        { field: 'minWidth', label: '最小列宽', width: 90 },
        { field: 'status', label: '状态', width: 90 },
        { field: 'sortable', label: '可排序', width: 90 }
      ]
    }
  },
  methods: {
    /** 列定义查询条件位于 params，pageKey 由统一 CRUD 放在顶层 */
    crudBuildParams(params) {
      return { ...params, params: this.crudCleanQuery(this.query) }
    },
    crudDeleteConfirmText(row) {
      return `确定删除列「${row.label}」吗？删除后用户自定义配置将级联清理。`
    },
    crudBatchDeleteConfirmText(ids) {
      return `确定删除选中的 ${ids.length} 条列定义吗？删除后用户自定义配置将级联清理。`
    },
    /** 删除本页自身的列定义时，列视图也要重新拉一次 */
    crudAfterDelete(rows) {
      this.reloadSelfColumns(rows)
    },
    /** 删除类按钮未选中时禁用 */
    headActionsOf(selection) {
      return withSelectionDisabled(this.crudHeadActions, selection)
    },
    /** 删除命中本页的列定义时，重新拉取当前页面的列视图 */
    reloadSelfColumns(rows) {
      if ((rows || []).some(row => row && row.pageKey === PAGE_KEYS.SYS.COLUMN) && this.$refs.table.loadColumns) {
        this.$refs.table.loadColumns()
      }
    },
    handleSearch() {
      this.crudSearch(this.query)
    },
    handleReset() {
      this.crudReset()
    },
    /** 新增或修改本页列定义后立即重拉列视图，其它页面列定义不影响本页 */
    handleDialogSuccess() {
      const record = this.dialogs.form.record
      const form = record || (this.$refs.formDialog && this.$refs.formDialog.dialogForm)
      if (form && form.pageKey === PAGE_KEYS.SYS.COLUMN) this.reloadSelfColumns()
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
      if (col.field !== 'field' && col.field !== 'label') return
      this.crudView({ row })
    }
  }
}
</script>
