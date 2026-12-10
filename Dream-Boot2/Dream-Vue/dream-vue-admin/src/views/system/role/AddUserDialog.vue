<template>
  <BaseDialog
    :title="`添加用户 - ${role ? role.roleName : ''}`"
    :visible.sync="dialogVisible"
    width="900px"
    confirm-text="确认添加"
    :confirm-loading="submitting"
    @confirm="submit"
  >
    <div class="add-user-dialog">
      <div class="add-user-dialog__tip">
        仅展示角色所属租户、且尚未授权该角色的普通用户；勾选后确认添加。
      </div>
      <DynamicTable
        ref="table"
        :fetch-data="fetchData"
        :default-columns="defaultColumns"
        :show-actions="false"
        :show-index="false"
        :show-toolbar="false"
        :default-page-size="10"
        :search-visible="false"
        @selection-change="selection = $event"
      >
        <template #col-status="{ row }">
          <BaseTag :dict-code="DICT_KEYS.ENABLE_STATUS" :value="row.status" />
        </template>
      </DynamicTable>
    </div>
  </BaseDialog>
</template>

<script>
import { roleApi, userApi } from '@/api/system'
import { DICT_KEYS, ENABLE_STATUS } from '@/config'

export default {
  name: 'AddUserDialog',
  props: {
    visible: { type: Boolean, default: false },
    role: { type: Object, default: null }
  },
  data() {
    return {
      DICT_KEYS,
      selection: [],
      submitting: false,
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
    }
  },
  watch: {
    visible(value) {
      if (!value) return
      this.selection = []
      this.$nextTick(() => {
        const table = this.$refs.table
        if (table) {
          table.refresh()
          table.clearSelection()
        }
      })
    }
  },
  methods: {
    fetchData(params) {
      if (!this.role || !this.role.id) return Promise.resolve({ data: { records: [], total: 0 } })
      const query = {
        ...(params.params || {}),
        tenantId: this.role.tenantId,
        excludeRoleId: this.role.id,
        excludeSuperAdmin: true,
        status: ENABLE_STATUS.ENABLE
      }
      return userApi.page({ ...params, params: query })
    },
    submit() {
      if (!this.selection.length) {
        this.$message.warning('请选择要添加的用户')
        return
      }
      this.submitting = true
      roleApi.addUsers(this.role.id, this.selection.map(row => row.id)).then(() => {
        this.$message.success('添加成功')
        this.dialogVisible = false
        this.$emit('success')
      }).catch(() => {}).finally(() => {
        this.submitting = false
      })
    }
  }
}
</script>

<style lang="scss" scoped>
.add-user-dialog__tip {
  margin-bottom: 10px;
  color: var(--color-text-secondary);
  font-size: 13px;
}
</style>
