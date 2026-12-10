<template>
  <!-- 文件管理：SearchForm + DynamicTable + FileUploadDialog，按钮统一由后端 pageKey 下发 -->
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
      :page-key="PAGE_KEYS.SYS.FILE"
      :fetch-data="crudFetch"
      :default-columns="defaultColumns"
      action-width="210"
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
      <template #col-storageType="{ row }">
        <BaseTag :dict-code="DICT_KEYS.STORAGE_TYPE" :value="row.storageType" />
      </template>
      <template #col-fileSize="{ row }">{{ formatSize(row.fileSize) }}</template>
      <template #col-previewCount="{ row }">{{ row.previewCount || 0 }}</template>
      <template #col-lastPreviewTime="{ row }">{{ row.lastPreviewTime || '-' }}</template>
      <template #actions="{ row }">
        <TableActions :actions="filteredRowActions(row)" :row="row" :max="3" @action="runAction" />
      </template>
    </DynamicTable>

    <!-- 上传 / 修改：同一个弹窗，mode 区分；is-privileged 决定字段开放范围 -->
    <FileUploadDialog
      :visible.sync="dialogs.upload.visible"
      :mode="dialogs.upload.mode"
      :record="dialogs.upload.record"
      :is-privileged="isPrivileged"
      @success="handleUploadSuccess"
    />
    <!-- 仅详情查看（只读） -->
    <FileFormDialog
      :visible.sync="dialogs.form.visible"
      :mode="DIALOG_MODES.VIEW"
      :title="dialogs.form.title"
      :record="dialogs.form.record"
    />
    <!-- 文件预览：统一使用预览组件（图片缩放旋转、PDF/文本 iframe、错误提示） -->
    <FilePreview ref="filePreview" />
  </div>
</template>

<script>
import FileUploadDialog from './FileUploadDialog.vue'
import FileFormDialog from './FileFormDialog.vue'
import { fileApi } from '@/api/system'
import { downloadFile, formatFileSize } from '@/utils/file'
import crudPageMixin from '@/mixins/crudPage'
import dialogRegistryMixin, { createDialogState } from '@/mixins/dialogRegistry'
import { PAGE_KEYS, DICT_KEYS, CRUD_MODES, DIALOG_MODES } from '@/config'
import { withSelectionDisabled } from '@/utils/actionButton'
import { isCurrentPrivileged } from '@/utils/role'
import { TENANT_SEARCH_ITEM } from '@/utils/tenantSearch'

/** 破坏性动作：仅超级管理员和管理员可删除文件（修改按角色限制字段，不做整体屏蔽） */
const DESTRUCTIVE_CLICKS = new Set(['del', 'delete'])

export default {
  name: 'SysFile',
  components: { FileUploadDialog, FileFormDialog },
  crudConfig: {
    api: { page: fileApi.page, delete: fileApi.delete, deleteBatch: fileApi.deleteBatch },
    pageKey: PAGE_KEYS.SYS.FILE,
    mode: CRUD_MODES.PAGE,
    defaultQuery: { tenantId: '', businessType: '', originalName: '', storageType: '' },
    nameKey: 'originalName'
  },
  mixins: [crudPageMixin, dialogRegistryMixin],
  data() {
    return {
      searchVisible: true,
      /** 上传 / 替换 / 详情 弹窗统一由 dialogRegistry 管理 */
      dialogs: { upload: createDialogState(), form: createDialogState() },
      searchItems: [
        TENANT_SEARCH_ITEM,
        { prop: 'originalName', label: '文件名', placeholder: '原始文件名' },
        { prop: 'businessType', label: '业务类型', placeholder: '业务类型' },
        { prop: 'storageType', label: '存储类型', type: 'dict', dictType: DICT_KEYS.STORAGE_TYPE }
      ],
      // 动态列接口无 sys:file 列定义时的前端默认列
      defaultColumns: [
        { field: 'originalName', label: '文件名', minWidth: 220, fixed: 'left', align: 'left', clickable: true, copyable: true },
        { field: 'businessType', label: '业务类型', minWidth: 130 },
        { field: 'storageType', label: '存储类型', minWidth: 110 },
        { field: 'fileSize', label: '大小', minWidth: 100 },
        { field: 'createName', label: '上传人', minWidth: 110 },
        { field: 'previewCount', label: '预览次数', minWidth: 100, align: 'center' },
        { field: 'storagePath', label: '存储路径', minWidth: 260, showOverflowTooltip: true, copyable: true },
        { field: 'lastPreviewTime', label: '最后预览时间', minWidth: 170 },
        { field: 'createTime', label: '创建时间', minWidth: 170 },
        // 以下三列默认不展示，可在列设置中开启
        { field: 'remark', label: '备注', minWidth: 200, visible: false },
        { field: 'updateName', label: '修改人', minWidth: 110, visible: false },
        { field: 'updateTime', label: '修改时间', minWidth: 170, visible: false }
      ]
    }
  },
  computed: {
    /** 超级管理员 / 租户管理员（后端 SecurityUtils.isPrivileged 前端等价物） */
    isPrivileged() {
      return isCurrentPrivileged()
    }
  },
  methods: {
    handleSearch() {
      this.crudSearch(this.query)
    },
    handleReset() {
      this.crudReset()
    },
    /** 头部按钮：非管理员移除批量删除 */
    headActionsOf(selection) {
      const head = this.crudHeadActions || []
      const filtered = this.isPrivileged ? head
        : head.filter(btn => !DESTRUCTIVE_CLICKS.has(btn.click))
      return withSelectionDisabled(filtered, selection)
    },
    /** 行内按钮：非管理员移除删除 */
    filteredRowActions(row) {
      const actions = (row && row.actions) || []
      if (this.isPrivileged) return actions
      return actions.filter(btn => !DESTRUCTIVE_CLICKS.has(btn.click))
    },
    /** 统一分派：非管理员拦截删除 */
    runAction(btn, row, selection) {
      if (!this.isPrivileged && DESTRUCTIVE_CLICKS.has(btn.click)) {
        this.$message.warning('仅超级管理员和管理员可删除文件')
        return
      }
      this.crudRunAction(btn, row, selection)
    },
    /** 自定义按钮：上传 / 预览 / 下载 / 详情 */
    crudCustomAction(btn, row) {
      if (btn.click === 'upload') {
        this.openDialog('upload', { mode: DIALOG_MODES.ADD, title: '上传文件', record: null })
        return true
      }
      if (btn.click === 'preview' || btn.click === 'view') {
        this.handlePreview(row)
        return true
      }
      if (btn.click === 'download') {
        this.handleDownload(row)
        return true
      }
      if (btn.click === 'detail') {
        this.openDialog('form', { mode: DIALOG_MODES.VIEW, record: row, title: '文件详情' })
        return true
      }
      return false
    },
    /** 修改 = 上传弹窗的修改模式（管理员可改全部并可替换文件，其他角色仅改文件名/业务类型） */
    crudEdit({ row }) {
      this.openDialog('upload', {
        mode: DIALOG_MODES.EDIT,
        record: row,
        title: '修改文件'
      })
    },
    /** 查看 / 预览 = 直接预览文件内容，不再打开详情 */
    crudView({ row }) {
      this.handlePreview(row)
    },
    /** 上传 / 替换成功后关闭弹窗并刷新列表 */
    handleUploadSuccess() {
      this.closeDialog('upload')
      this.crudRefresh()
    },
    /** 点击文件名单元格 → 预览 */
    handleCellClick(col, row) {
      if (col.field === 'originalName') {
        this.handlePreview(row)
      }
    },
    crudDeleteConfirmText(row) {
      return `确定删除文件「${row.originalName || row.storedName}」吗？`
    },
    crudBatchDeleteConfirmText(ids) {
      return `确定删除选中的 ${ids.length} 个文件吗？`
    },
    /** 预览：统一交给 FilePreview 组件（图片缩放/旋转、PDF/文本 iframe、错误 Blob 解析） */
    handlePreview(row) {
      const preview = this.$refs.filePreview
      if (preview) {
        preview.open(row)
        return
      }
      this.$message.error('预览组件未就绪')
    },
    /** 下载：公共工具 a[download]（含错误 Blob 解析） */
    handleDownload(row) {
      // 统一下载入口：优先原始文件名，缺失时自动生成时间+随机数
      return downloadFile(row, { onError: msg => this.$message.error(msg) })
    },
    formatSize(size) {
      return formatFileSize(size)
    }
  }
}
</script>
