<template>
  <!-- 登录日志：SearchForm + DynamicTable(动态列+默认列兜底) + 详情弹窗，按钮由后端下发 -->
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
      :page-key="PAGE_KEYS.SYS.LOGINLOG"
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
      <template #col-loginStatus="{ row }">
        <BaseTag :dict-code="DICT_KEYS.LOG_RESULT" :value="row.loginStatus" />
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
import { loginLogApi } from '@/api/system'
import crudPageMixin from '@/mixins/crudPage'
import dialogRegistryMixin, { createDialogState } from '@/mixins/dialogRegistry'
import {
  PAGE_KEYS,
  DICT_KEYS,
  CRUD_MODES,
  ACTION_CLICKS
} from '@/config'
import { withSelectionDisabled } from '@/utils/actionButton'
import { TENANT_SEARCH_ITEM } from '@/utils/tenantSearch'

export default {
  name: 'LoginLog',
  components: { LogDetailDialog },
  crudConfig: {
    api: { page: loginLogApi.page, delete: loginLogApi.delete, deleteBatch: loginLogApi.deleteBatch },
    pageKey: PAGE_KEYS.SYS.LOGINLOG,
    mode: CRUD_MODES.PAGE,
    defaultQuery: { tenantId: '', account: '', loginStatus: '' }
  },
  mixins: [crudPageMixin, dialogRegistryMixin],
  data() {
    return {
      searchVisible: true,
      searchItems: [
        TENANT_SEARCH_ITEM,
        { prop: 'account', label: '登录账号', placeholder: '登录账号' },
        {
          prop: 'loginStatus', label: '登录状态', type: 'dict',
          dictType: DICT_KEYS.LOG_RESULT
        }
      ],
      // 动态列接口无 sys:loginlog 列定义时的前端默认列（默认居中）
      defaultColumns: [
        {
          field: 'account', label: '登录账号', minWidth: 130, fixed: 'left',
          clickable: true, copyable: true
        },
        { field: 'loginStatus', label: '状态', minWidth: 90 },
        { field: 'loginMessage', label: '消息', minWidth: 150, align: 'center' },
        { field: 'loginIp', label: 'IP', minWidth: 130, copyable: true },
        { field: 'loginLocation', label: '地点', minWidth: 130, align: 'center' },
        { field: 'loginBrowser', label: '浏览器', minWidth: 160, align: 'center' },
        { field: 'loginOs', label: '操作系统', minWidth: 120, align: 'center' },
        { field: 'loginPlatform', label: '平台', minWidth: 100, align: 'center' },
        { field: 'loginType', label: '登录方式', minWidth: 110, align: 'center', visible: false },
        { field: 'loginTime', label: '登录时间', minWidth: 160 }
      ],
      /** 弹窗状态统一由 dialogRegistry 管理 */
      dialogs: { detail: createDialogState() }
    }
  },
  computed: {
    /** 详情展示项：登录状态走字典彩色标签 */
    detailItems() {
      return [
        { label: '登录账号', prop: 'account' },
        { label: '登录状态', prop: 'loginStatus', dictType: DICT_KEYS.LOG_RESULT },
        { label: '登录消息', prop: 'loginMessage' },
        { label: '登录IP', prop: 'loginIp' },
        { label: '登录地点', prop: 'loginLocation' },
        { label: '浏览器', prop: 'loginBrowser' },
        { label: '操作系统', prop: 'loginOs' },
        { label: '登录平台', prop: 'loginPlatform' },
        { label: '登录方式', prop: 'loginType' },
        { label: '登录时间', prop: 'loginTime' }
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
      return `确定删除选中的 ${ids.length} 条登录日志吗？`
    },
    headActionsOf(selection) {
      return withSelectionDisabled(this.crudHeadActions, selection)
    },
    /** 清空按钮属于本页业务动作，由后端 click=clean 下发 */
    crudCustomAction(btn) {
      if (btn.click === ACTION_CLICKS.CLEAN) {
        this.handleClean()
        return true
      }
      return false
    },
    handleClean() {
      this.$confirm('确定清空当前租户的全部登录日志吗？此操作不可恢复。', '提示', { type: 'warning' })
        .then(() => loginLogApi.clean())
        .then(() => {
          this.$message.success('已清空登录日志')
          this.crudRefresh()
        })
        .catch(() => {})
    },
    /** 登录日志没有独立详情接口，直接展示当前行完整字段 */
    handleLoginDetail(row) {
      this.openDialog('detail', { record: { ...row }, title: '登录日志详情' })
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
      this.handleLoginDetail(row)
    },
    handleCellClick(col, row) {
      if (col.field !== 'account') return
      this.handleLoginDetail(row)
    }
  }
}
</script>
