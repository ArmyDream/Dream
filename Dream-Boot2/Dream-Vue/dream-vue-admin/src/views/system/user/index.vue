<template>
  <div class="app-card list-page user-page">
    <div class="user-layout" :class="{ 'is-tree-collapsed': treeCollapsed }">
      <!-- 通用树面板：选中父部门时按“本部门及子部门”查询用户 -->
      <TreePanel
        ref="treePanel"
        :data="deptTreeData"
        node-label="deptName"
        :filter-keys="['deptName', 'shortName', 'deptCode']"
        title="组织机构"
        all-text="全部用户"
        filter-placeholder="搜索部门"
        :selected-key.sync="selectedDeptId"
        :collapsed.sync="treeCollapsed"
        @node-click="handleDeptClick"
        @all-click="handleAllDept"
      />

      <section class="user-main">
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
          :page-key="PAGE_KEYS.SYS.USER"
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
          <template #col-gender="{ row }">
            {{ row.gender | dictLabel(DICT_KEYS.USER_GENDER) }}
          </template>
          <template #actions="{ row }">
            <TableActions
              :actions="rowActionsOf(row)"
              :row="row"
              :max="2"
              @action="runAction"
            />
          </template>
        </DynamicTable>
      </section>
    </div>

    <UserFormDialog
      :visible.sync="dialogs.form.visible"
      :mode="dialogs.form.mode"
      :title="dialogs.form.title"
      :record="dialogs.form.record"
      :parent="dialogs.form.parent"
      :dept-tree="deptTreeData"
      :role-options="roleOptions"
      :post-options="postOptions"
      @success="handleDialogSuccess('form')"
    />

    <BaseDialog
      title="批量角色授权"
      :visible.sync="batchRole.visible"
      width="520px"
      :confirm-loading="batchRole.submitting"
      @confirm="submitBatchRoles"
    >
      <div class="batch-role-tip">
        已选择 {{ batchRole.userIds.length }} 个用户，所选角色将追加到各用户现有角色中。
      </div>
      <el-form label-width="70px">
        <el-form-item label="角色">
          <el-select
            v-model="batchRole.roleIds"
            multiple
            placeholder="请选择角色"
            style="width: 100%"
          >
            <el-option
              v-for="item in batchRoleOptions"
              :key="item.id"
              :label="item.roleName"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
      </el-form>
    </BaseDialog>
  </div>
</template>

<script>
import UserFormDialog from './UserFormDialog.vue'
import { deptApi, postApi, roleApi, userApi } from '@/api/system'
import { listToTree } from '@/utils'
import crudPageMixin from '@/mixins/crudPage'
import dialogRegistryMixin, { createDialogState } from '@/mixins/dialogRegistry'
import {
  PAGE_KEYS,
  DICT_KEYS,
  DIALOG_MODES,
  ACTION_CLICKS,
  CRUD_MODES
} from '@/config'
import { buildSearchParams } from '@/components/SearchForm/fieldConfig'
import { TENANT_SEARCH_ITEM } from '@/utils/tenantSearch'
import { isActionClick, isDeleteAction, withSelectionDisabled } from '@/utils/actionButton'
import { filterAssignableRoles } from '@/utils/role'

const SEARCH_ITEMS = [
  TENANT_SEARCH_ITEM,
  { prop: 'account', label: '登录账号', placeholder: '登录账号' },
  { prop: 'userName', label: '显示名称', placeholder: '显示名称' },
  { prop: 'phone', label: '手机号', placeholder: '手机号' },
  { prop: 'status', label: '状态', type: 'dict', dictType: DICT_KEYS.ENABLE_STATUS },
  { prop: 'createTimeRange', label: '创建时间', type: 'daterange', shortcuts: true }
]

/** 本页超级管理员用户的修改保护：删除、编辑、重置密码需隐藏并拦截，后端仍会强制校验。 */
function isModifyAction(btn) {
  return isDeleteAction(btn)
    || isActionClick(btn, ACTION_CLICKS.EDIT)
    || isActionClick(btn, ACTION_CLICKS.RESET_PWD)
}

/* 按钮组共享属性由 crudPageMixin 提供：默认 ACTION_BUTTON_PRESETS.lg（4 字宽 108） */

export default {
  name: 'SysUser',
  components: { UserFormDialog },
  crudConfig: {
    api: { page: userApi.page, delete: userApi.delete, deleteBatch: userApi.deleteBatch },
    pageKey: PAGE_KEYS.SYS.USER,
    mode: CRUD_MODES.PAGE,
    defaultQuery: {
      tenantId: '',
      account: '',
      userName: '',
      phone: '',
      status: '',
      createTimeRange: []
    },
    nameKey: 'userName'
  },
  mixins: [crudPageMixin, dialogRegistryMixin],
  data() {
    return {
      searchVisible: true,
      dialogs: { form: createDialogState() },
      searchItems: SEARCH_ITEMS,
      deptFlat: [],
      deptTreeData: [],
      selectedDeptId: '',
      selectedDeptIds: [],
      treeCollapsed: false,
      selectedDeptNode: null,
      roleOptions: [],
      postOptions: [],
      batchRole: {
        visible: false,
        userIds: [],
        roleIds: [],
        submitting: false
      },
      defaultColumns: [
        { field: 'account', label: '登录账号', minWidth: 140, fixed: 'left', align: 'center' },
        { field: 'userName', label: '显示名称', minWidth: 140, align: 'center' },
        { field: 'phone', label: '手机号', minWidth: 140, align: 'center' },
        { field: 'email', label: '邮箱', minWidth: 180, align: 'center' },
        { field: 'status', label: '状态', minWidth: 100 }
      ]
    }
  },
  computed: {
    /** 非平台超管不能把 super_admin 授给其他用户 */
    batchRoleOptions() {
      return filterAssignableRoles(this.roleOptions, this.$store.getters.superAdmin)
    }
  },
  mounted() {
    this.loadOptions()
  },
  methods: {
    loadOptions() {
      deptApi.tree().then(res => {
        this.deptFlat = res.data || []
        this.deptTreeData = listToTree(this.deptFlat)
      }).catch(() => {})
      roleApi.list({ status: '0' }).then(res => {
        this.roleOptions = res.data || []
      }).catch(() => {})
      postApi.list({ status: '0' }).then(res => {
        this.postOptions = res.data || []
      }).catch(() => {})
    },
    /** 选中父级时查询其整个子树，TreePanel 统一计算子集 */
    crudCleanQuery(query) {
      const params = buildSearchParams(query, SEARCH_ITEMS)
      if (this.selectedDeptIds.length) {
        params.deptIds = this.selectedDeptIds
      }
      return params
    },
    handleDeptClick(node) {
      this.selectedDeptId = node.id
      this.selectedDeptNode = node
      this.selectedDeptIds = this.$refs.treePanel
        ? this.$refs.treePanel.getSubtreeKeys(node)
        : [node.id]
      this.crudSearch(this.query)
    },
    handleAllDept() {
      this.selectedDeptId = ''
      this.selectedDeptIds = []
      this.selectedDeptNode = null
      this.crudSearch(this.query)
    },
    /** 非内置按钮由页面自己处理 */
    crudCustomAction(btn, row, selection) {
      if (isActionClick(btn, ACTION_CLICKS.BATCH_ASSIGN_ROLES)) {
        this.openBatchRoles(selection || [])
        return true
      }
      if (isActionClick(btn, ACTION_CLICKS.RESET_PWD)) {
        this.handleResetPwd(row)
        return true
      }
      return false
    },
    crudDeleteConfirmText(row) {
      return `确定删除用户「${row.userName}」吗？`
    },
    crudBatchDeleteConfirmText(ids) {
      return `确定删除选中的 ${ids.length} 个用户吗？`
    },
    headActionsOf(selection) {
      return withSelectionDisabled(
        this.crudHeadActions,
        selection,
        btn => isDeleteAction(btn) || isActionClick(btn, ACTION_CLICKS.BATCH_ASSIGN_ROLES),
        selection.some(row => row.superAdmin)
      )
    },
    /** 超级管理员只保留查看类行操作 */
    rowActionsOf(row) {
      if (!row.superAdmin) return row.actions || []
      return (row.actions || []).filter(btn => !isModifyAction(btn))
    },
    handleSearch() {
      this.crudSearch(this.query)
    },
    handleReset() {
      this.selectedDeptId = ''
      this.selectedDeptIds = []
      this.selectedDeptNode = null
      this.crudReset()
    },
    handleDialogSuccess(key) {
      this.closeDialog(key)
      this.crudRefresh()
    },
    handleResetPwd(row) {
      if (row.superAdmin) {
        this.$message.warning('超级管理员不允许修改')
        return
      }
      this.$prompt(`请输入「${row.userName}」的新密码`, '重置密码', {
        inputType: 'password',
        inputPattern: /^.{6,20}$/,
        inputErrorMessage: '密码长度需为 6-20 位'
      }).then(({ value }) => {
        userApi.resetPwd(row.id, value).then(() => {
          this.$message.success('密码重置成功')
        }).catch(() => {})
      }).catch(() => {})
    },
    openBatchRoles(selection) {
      if (!selection.length) return
      if (selection.some(row => row.superAdmin)) {
        this.$message.warning('选择中包含超级管理员，不能批量授权')
        return
      }
      this.batchRole.userIds = selection.map(row => row.id)
      this.batchRole.roleIds = []
      this.batchRole.visible = true
    },
    submitBatchRoles() {
      if (!this.batchRole.roleIds.length) {
        this.$message.warning('请选择角色')
        return
      }
      this.batchRole.submitting = true
      userApi.batchAssignRoles(this.batchRole.userIds, this.batchRole.roleIds)
        .then(() => {
          this.$message.success('批量授权成功')
          this.batchRole.visible = false
          this.crudRefresh()
        })
        .catch(() => {})
        .finally(() => {
          this.batchRole.submitting = false
        })
    },
    runAction(btn, row, selection) {
      if (row && row.superAdmin && isModifyAction(btn)) {
        this.$message.warning('超级管理员不允许修改或删除')
        return
      }
      this.crudRunAction(btn, row, selection)
    },
    crudAdd() {
      this.openDialog('form', { mode: DIALOG_MODES.ADD, parent: this.selectedDeptNode })
    },
    crudEdit({ row }) {
      if (row.superAdmin) {
        this.$message.warning('超级管理员不允许修改')
        return
      }
      this.openDialog('form', { mode: DIALOG_MODES.EDIT, record: row })
    },
    crudView({ row }) {
      this.openDialog('form', { mode: DIALOG_MODES.VIEW, record: row })
    },
    handleCellClick(col, row) {
      if (col.field === 'account') {
        this.crudView({ row })
      }
    }
  }
}
</script>

<style lang="scss" scoped>
.user-layout {
  display: flex;
  flex: 1;
  min-height: 0;
  gap: 12px;
  transition: gap 0.28s ease;

  &.is-tree-collapsed { gap: 0; }
  @media (prefers-reduced-motion: reduce) { transition: none; }
}

.user-main {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
  min-height: 0;
}

.user-main ::v-deep .collapse-ct,
.user-main ::v-deep .search-form-wrap {
  flex: none;
}

.user-main ::v-deep .dynamic-table {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-height: 0;
}

.batch-role-tip {
  margin-bottom: 16px;
  color: var(--color-text-secondary, #909399);
  line-height: 20px;
}
</style>
