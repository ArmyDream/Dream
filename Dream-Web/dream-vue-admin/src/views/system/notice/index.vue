<template>
  <!-- 通知公告：SearchForm + DynamicTable + 表单/详情/阅读用户弹窗，按钮统一由后端 pageKey 下发 -->
  <div class="app-card list-page">
    <CollapseTransition :when="searchVisible">
      <SearchForm :items="searchItems" :model="query" :show-rows="1" @search="handleSearch" @reset="handleReset" />
    </CollapseTransition>

    <DynamicTable
      ref="table"
      :page-key="PAGE_KEYS.SYS.NOTICE"
      :fetch-data="crudFetch"
      :default-columns="defaultColumns"
      action-width="230"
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
      <template #col-noticeType="{ row }">
        <BaseTag :dict-code="DICT_KEYS.NOTICE_TYPE" :value="row.noticeType" />
      </template>
      <template #col-status="{ row }">
        <BaseTag :dict-code="DICT_KEYS.ENABLE_STATUS" :value="row.status" />
      </template>
      <template #col-attachmentCount="{ row }">{{ attachmentCount(row) }}</template>
      <template #col-content="{ row }">
        <span class="content-cell">{{ row.content || '-' }}</span>
      </template>
      <template #actions="{ row }">
        <TableActions :actions="filteredRowActions(row)" :row="row" :max="3" @action="runAction" />
      </template>
    </DynamicTable>

    <!-- 新增 / 修改：同一个表单弹窗，mode 区分；orgTree 供机构多选 -->
    <NoticeFormDialog
      :visible.sync="dialogs.form.visible"
      :mode="dialogs.form.mode"
      :title="dialogs.form.title"
      :record="dialogs.form.record"
      :org-tree="orgTree"
      @success="handleFormSuccess"
    />
    <!-- 详情：拉取聚合数据并记录阅读日志 -->
    <NoticeDetailDialog
      :visible.sync="dialogs.detail.visible"
      :title="dialogs.detail.title"
      :record="dialogs.detail.record"
    />
    <!-- 阅读用户 -->
    <NoticeReadersDialog
      :visible.sync="dialogs.readers.visible"
      :title="dialogs.readers.title"
      :notice-id="dialogs.readers.record ? dialogs.readers.record.id : ''"
    />
  </div>
</template>
<script>
import NoticeFormDialog from './NoticeFormDialog.vue'
import NoticeDetailDialog from './NoticeDetailDialog.vue'
import NoticeReadersDialog from './NoticeReadersDialog.vue'
import { noticeApi, deptApi } from '@/api/system'
import crudPageMixin from '@/mixins/crudPage'
import dialogRegistryMixin, { createDialogState } from '@/mixins/dialogRegistry'
import { PAGE_KEYS, DICT_KEYS, CRUD_MODES, DIALOG_MODES } from '@/config'
import { withSelectionDisabled } from '@/utils/actionButton'
import { isCurrentPrivileged } from '@/utils/role'
import { TENANT_SEARCH_ITEM } from '@/utils/tenantSearch'

export default {
  name: 'SysNotice',
  components: {
    NoticeFormDialog,
    NoticeDetailDialog,
    NoticeReadersDialog
  },
  crudConfig: {
    api: { page: noticeApi.page, delete: noticeApi.delete, deleteBatch: noticeApi.deleteBatch },
    pageKey: PAGE_KEYS.SYS.NOTICE,
    mode: CRUD_MODES.PAGE,
    defaultQuery: { tenantId: '', title: '', noticeType: '', status: '' },
    nameKey: 'title'
  },
  mixins: [crudPageMixin, dialogRegistryMixin],
  data() {
    return {
      searchVisible: true,
      /** 弹窗状态统一由 dialogRegistry 管理 */
      dialogs: {
        form: createDialogState(),
        detail: createDialogState(),
        readers: createDialogState()
      },
      orgTree: [],
      searchItems: [
        TENANT_SEARCH_ITEM,
        { prop: 'title', label: '标题', placeholder: '公告标题' },
        { prop: 'noticeType', label: '类型', type: 'dict', dictType: DICT_KEYS.NOTICE_TYPE },
        { prop: 'status', label: '状态', type: 'dict', dictType: DICT_KEYS.ENABLE_STATUS }
      ],
      // 动态列接口无 sys:notice 列定义时的前端默认列
      defaultColumns: [
        { field: 'title', label: '标题', minWidth: 220, fixed: 'left', align: 'left', clickable: true },
        { field: 'noticeType', label: '类型', minWidth: 90, align: 'center' },
        { field: 'status', label: '状态', minWidth: 90, align: 'center' },
        { field: 'createName', label: '发布人', minWidth: 110 },
        { field: 'createTime', label: '发布时间', minWidth: 170 },
        { field: 'attachmentCount', label: '附件数', minWidth: 90, align: 'center' },
        { field: 'content', label: '正文', minWidth: 220, showOverflowTooltip: true, visible: false },
        { field: 'remark', label: '备注', minWidth: 180, showOverflowTooltip: true, visible: false }
      ]
    }
  },
  computed: {
    /** 超级管理员 / 租户管理员 */
    isPrivileged() {
      return isCurrentPrivileged()
    }
  },
  created() {
    this.loadOrgTree()
  },
  methods: {
    handleSearch() {
      this.crudSearch(this.query)
    },
    handleReset() {
      this.crudReset()
    },
    /** 组织树：机构多选与查看态名称翻译共用 */
    loadOrgTree() {
      deptApi.tree().then(res => {
        this.orgTree = res.data || []
      }).catch(() => {})
    },
    headActionsOf(selection) {
      return withSelectionDisabled(this.crudHeadActions || [], selection)
    },
    filteredRowActions(row) {
      return (row && row.actions) || []
    },
    runAction(btn, row, selection) {
      this.crudRunAction(btn, row, selection)
    },
    /** 自定义按钮：详情 / 阅读用户 */
    crudCustomAction(btn, row) {
      if (btn.click === 'view' || btn.click === 'detail') {
        this.openDialog('detail', { record: row, title: '通知公告详情' })
        return true
      }
      if (btn.click === 'readers') {
        this.openDialog('readers', { record: row, title: `阅读用户 - ${row.title || ''}` })
        return true
      }
      return false
    },
    /** 修改弹窗复用表单（edit 模式） */
    crudEdit({ row }) {
      this.openDialog('form', { mode: DIALOG_MODES.EDIT, record: row, title: '修改通知公告' })
    },
    /** 新增弹窗 */
    crudAdd() {
      this.openDialog('form', { mode: DIALOG_MODES.ADD, record: null, title: '新增通知公告' })
    },
    /** 点击标题单元格 → 详情 */
    handleCellClick(col, row) {
      if (col.field === 'title') {
        this.openDialog('detail', { record: row, title: '通知公告详情' })
      }
    },
    handleFormSuccess() {
      this.closeDialog('form')
      this.crudRefresh()
    },
    attachmentCount(row) {
      const count = ((row && row.attachmentIds) || '').split(',').filter(Boolean).length
      return count || '-'
    },
    crudDeleteConfirmText(row) {
      return `确定删除通知公告「${row.title || ''}」吗？`
    },
    crudBatchDeleteConfirmText(ids) {
      return `确定删除选中的 ${ids.length} 条通知公告吗？`
    }
  }
}
</script>

<style lang="scss" scoped>
.content-cell {
  display: inline-block;
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  vertical-align: middle;
}
</style>

