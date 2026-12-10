<template>
  <BaseDialog
    :title="`分配用户 - ${role ? role.roleName : ''}`"
    :visible.sync="dialogVisible"
    width="980px"
    :show-confirm="false"
    :cancel-text="BUTTON_TEXTS.CLOSE"
  >
    <div class="role-user-dialog">
      <el-alert
        v-if="!canModify"
        title="超级管理员角色不允许调整用户授权，仅可查看"
        type="warning"
        :closable="false"
        show-icon
      />
      <div v-else class="role-user-dialog__toolbar">
        <BaseButton type="success" size="small" icon="el-icon-plus" width="auto" @click="openAddDialog">
          添加用户
        </BaseButton>
        <BaseButton
          type="danger"
          size="small"
          icon="el-icon-delete"
          width="auto"
          :disabled="!selectedUserIds.length"
          :loading="removing"
          @click="handleBatchRemove"
        >
          批量取消授权
        </BaseButton>
      </div>

      <DynamicTable
        ref="table"
        :fetch-data="fetchData"
        :default-columns="defaultColumns"
        :show-actions="false"
        :show-index="false"
        :show-toolbar="false"
        :default-page-size="10"
        :show-selection="canModify"
        :selection-selectable="row => !row.superAdmin"
        :search-visible="false"
        @selection-change="handleSelectionChange"
      >
        <template #col-userName="{ row }">
          {{ row.userName }}
          <el-tag v-if="row.superAdmin" type="danger" size="mini">超管</el-tag>
        </template>
        <template #col-status="{ row }">
          <BaseTag :dict-code="DICT_KEYS.ENABLE_STATUS" :value="row.status" />
        </template>
      </DynamicTable>

      <AddUserDialog
        :visible.sync="addDialogVisible"
        :role="role"
        @success="handleAddSuccess"
      />
    </div>
  </BaseDialog>
</template>

<script>
import AddUserDialog from './AddUserDialog.vue'
import { roleApi, userApi } from '@/api/system'
import { DICT_KEYS } from '@/config'
import { isSuperAdminRole } from '@/utils/role'

export default {
  name: 'RoleUserDialog',
  components: { AddUserDialog },
  props: {
    visible: { type: Boolean, default: false },
    role: { type: Object, default: null }
  },
  data() {
    return {
      DICT_KEYS,
      removing: false,
      selectedUserIds: [],
      addDialogVisible: false,
      defaultColumns: [
        { field: 'account', label: '登录账号', minWidth: 130 },
        { field: 'userName', label: '显示名称', minWidth: 140 },
        { field: 'realName', label: '真实姓名', minWidth: 120 },
        { field: 'phone', label: '手机号', minWidth: 130 },
        { field: 'status', label: '状态', width: 90, align: 'center' }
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
    },
    canModify() {
      return !!this.role && !isSuperAdminRole(this.role)
    }
  },
  watch: {
    visible(value) {
      if (!value) return
      this.selectedUserIds = []
      this.$nextTick(() => {
        const table = this.$refs.table
        if (table) table.refresh()
      })
    }
  },
  methods: {
    fetchData(params) {
      if (!this.role || !this.role.id) return Promise.resolve({ data: { records: [], total: 0 } })
      const query = { ...(params.params || {}), roleId: this.role.id }
      return userApi.page({ ...params, params: query })
    },
    handleSelectionChange(rows) {
      this.selectedUserIds = rows.map(row => row.id)
    },
    openAddDialog() {
      if (!this.canModify) return
      this.addDialogVisible = true
    },
    handleAddSuccess() {
      this.selectedUserIds = []
      this.$nextTick(() => {
        const table = this.$refs.table
        if (table) {
          table.refresh()
          table.clearSelection()
        }
      })
    },
    handleBatchRemove() {
      if (!this.canModify || !this.selectedUserIds.length) return
      this.$confirm(`确定取消 ${this.selectedUserIds.length} 个用户的角色授权吗？`, '提示', { type: 'warning' })
        .then(() => {
          this.removing = true
          return roleApi.removeUsers(this.role.id, this.selectedUserIds).then(() => {
            this.$message.success('取消授权成功')
            this.selectedUserIds = []
            const table = this.$refs.table
            if (table) {
              table.refresh()
              table.clearSelection()
            }
          })
        })
        .catch(() => {})
        .finally(() => {
          this.removing = false
        })
    }
  }
}
</script>

<style lang="scss" scoped>
.role-user-dialog {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.role-user-dialog__toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
}
</style>
