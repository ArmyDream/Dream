<template>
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
      :page-key="PAGE_KEYS.SYS.ROLE"
      :fetch-data="crudFetch"
      :default-columns="defaultColumns"
      action-width="300"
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
      <template #col-dataScope="{ row }">
        <BaseTag :dict-code="DICT_KEYS.DATA_SCOPE" :value="row.dataScope" />
      </template>
      <template #actions="{ row }">
        <TableActions :actions="rowActionsOf(row)" :row="row" :max="5" @action="runAction" />
      </template>
    </DynamicTable>

    <RoleFormDialog
      :visible.sync="dialogs.form.visible"
      :mode="dialogs.form.mode"
      :title="dialogs.form.title"
      :record="dialogs.form.record"
      :parent="dialogs.form.parent"
      :default-tenant-id="query.tenantId"
      @success="handleDialogSuccess('form')"
    />

    <RoleMenuDialog
      :visible.sync="menuDialog.visible"
      :role="menuDialog.role"
    />
    <RoleUserDialog
      :visible.sync="userDialog.visible"
      :role="userDialog.role"
    />
  </div>
</template>

<script>
import RoleFormDialog from './RoleFormDialog.vue'
import RoleMenuDialog from './RoleMenuDialog.vue'
import RoleUserDialog from './RoleUserDialog.vue'
import { roleApi } from '@/api/system'
import { TENANT_SEARCH_ITEM } from '@/utils/tenantSearch'
import { isActionClick, isDeleteAction, isViewAction, withSelectionDisabled } from '@/utils/actionButton'
import { isProtectedRole, isSuperAdminRole, isAdminRole } from '@/utils/role'
import crudPageMixin from '@/mixins/crudPage'
import dialogRegistryMixin, { createDialogState } from '@/mixins/dialogRegistry'
import {
  PAGE_KEYS,
  DICT_KEYS,
  DIALOG_MODES,
  ACTION_CLICKS,
  CRUD_MODES
} from '@/config'

/** 查询项与 crudConfig.defaultQuery 保持一致，重置时由 SearchForm 写回默认值 */
const SEARCH_ITEMS = [
  TENANT_SEARCH_ITEM,
  { prop: 'roleName', label: '角色名称', placeholder: '角色名称' },
  { prop: 'roleCode', label: '角色编码', placeholder: '角色编码' },
  { prop: 'status', label: '状态', type: 'dict', dictType: DICT_KEYS.ENABLE_STATUS }
]

export default {
  name: 'SysRole',
  components: { RoleFormDialog, RoleMenuDialog, RoleUserDialog },
  /** 分页、删除接口由页面声明；pageKey 用于后端下发动态列与按钮 */
  crudConfig: {
    api: { page: roleApi.page, delete: roleApi.delete, deleteBatch: roleApi.deleteBatch },
    pageKey: PAGE_KEYS.SYS.ROLE,
    mode: CRUD_MODES.PAGE,
    defaultQuery: { tenantId: '', roleName: '', roleCode: '', status: '' },
    nameKey: 'roleName'
  },
  mixins: [crudPageMixin, dialogRegistryMixin],
  data() {
    return {
      searchVisible: true,
      /** 新增、编辑、查看共用一个弹窗注册项，弹窗内部按 mode 切换能力 */
      dialogs: { form: createDialogState() },
      menuDialog: { visible: false, role: null },
      userDialog: { visible: false, role: null },
      searchItems: SEARCH_ITEMS,
      /** 动态列缺失时兜底；角色编码可点击，其他字段不触发详情 */
      defaultColumns: [
        { field: 'roleCode', label: '角色编码', minWidth: 140, fixed: 'left', align: 'center', clickable: true },
        { field: 'roleName', label: '角色名称', minWidth: 140, align: 'center' },
        { field: 'sortNo', label: '显示顺序', minWidth: 100 },
        { field: 'status', label: '状态', minWidth: 100 },
        { field: 'dataScope', label: '数据范围', minWidth: 120 }
      ]
    }
  },
  methods: {
    crudDeleteConfirmText(row) {
      return `确定删除角色「${row.roleName}」吗？`
    },
    crudBatchDeleteConfirmText(ids) {
      return `确定删除选中的 ${ids.length} 个角色吗？`
    },
    /** 批量删除未选中或包含内置角色时禁用 */
    headActionsOf(selection) {
      return withSelectionDisabled(this.crudHeadActions, selection, isDeleteAction, selection.some(isProtectedRole))
    },
    /**
     * 后端按钮按内置角色裁剪：
     * super_admin 仅查看 + 只读分配用户；admin 仅超管可改，不允许删除或分配菜单。
     */
    rowActionsOf(row) {
      const actions = row.actions || []
      if (isSuperAdminRole(row)) {
        return actions.filter(btn => isViewAction(btn)
          || isActionClick(btn, ACTION_CLICKS.ASSIGN_USERS))
      }
      if (isAdminRole(row)) {
        if (!this.$store.getters.superAdmin) return actions.filter(isViewAction)
        return actions.filter(btn => !isDeleteAction(btn)
          && !isActionClick(btn, ACTION_CLICKS.ASSIGN_MENUS))
      }
      return actions
    },
    openMenuDialog(row) {
      this.menuDialog.role = row
      this.menuDialog.visible = true
    },
    openUserDialog(row) {
      this.userDialog.role = row
      this.userDialog.visible = true
    },
    handleSearch() {
      this.crudSearch(this.query)
    },
    handleReset() {
      this.crudReset()
    },
    /** 弹窗提交成功后关闭对应弹窗，并刷新角色列表 */
    handleDialogSuccess(key) {
      this.closeDialog(key)
      this.crudRefresh()
    },
    /** 后端下发的头部、行级按钮统一交给 CRUD mixin 分派 */
    runAction(btn, row, selection) {
      if (row && isSuperAdminRole(row) && !isViewAction(btn) && !isActionClick(btn, ACTION_CLICKS.ASSIGN_USERS)) {
        this.$message.warning('超级管理员角色不允许修改')
        return
      }
      if (row && isAdminRole(row)) {
        if (!this.$store.getters.superAdmin) {
          this.$message.warning('内置管理员角色仅超级管理员可修改')
          return
        }
        if (isDeleteAction(btn)) {
          this.$message.warning('内置管理员角色不允许删除')
          return
        }
      }
      this.crudRunAction(btn, row, selection)
    },
    crudAdd() {
      this.openDialog('form', { mode: DIALOG_MODES.ADD })
    },
    crudEdit({ row }) {
      if (isSuperAdminRole(row) || (isAdminRole(row) && !this.$store.getters.superAdmin)) {
        this.$message.warning(isSuperAdminRole(row)
          ? '超级管理员角色不允许修改'
          : '内置管理员角色仅超级管理员可修改')
        return
      }
      this.openDialog('form', { mode: DIALOG_MODES.EDIT, record: row })
    },
    crudCustomAction(btn, row) {
      if (isActionClick(btn, ACTION_CLICKS.ASSIGN_MENUS)) {
        if (isProtectedRole(row)) {
          this.$message.warning('当前角色不允许调整菜单权限')
          return true
        }
        this.openMenuDialog(row)
        return true
      }
      if (isActionClick(btn, ACTION_CLICKS.ASSIGN_USERS)) {
        if (isAdminRole(row) && !this.$store.getters.superAdmin) {
          this.$message.warning('内置管理员角色仅超级管理员可分配用户')
          return true
        }
        this.openUserDialog(row)
        return true
      }
      return false
    },
    /** 查看模式由 RoleFormDialog 统一将字段渲染为只读文本 */
    crudView({ row }) {
      this.openDialog('form', { mode: DIALOG_MODES.VIEW, record: row })
    },
    /** 仅角色编码进入详情，其他列即使配置为可点击也不处理 */
    handleCellClick(col, row) {
      if (col.field === 'roleCode') {
        this.crudView({ row })
      }
    }
  }
}
</script>
