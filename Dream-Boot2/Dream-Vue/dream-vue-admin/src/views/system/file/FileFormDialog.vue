<template>
  <!-- 文件详情：只读展示，所有字段通过 DetailView 呈现 -->
  <BaseDialog
    :visible.sync="dialogVisible"
    :title="dialogTitle"
    width="660px"
    :show-confirm="false"
    cancel-text="关闭"
  >
    <!-- 文件操作统一由 FileUploader 提供：只读态只留预览 / 下载 -->
    <div v-if="record && record.id" class="file-detail__actions">
      <span class="file-detail__label">文件操作</span>
      <FileUploader
        ref="fileUploader"
        :value="fileValue"
        value-format="objects"
        layout="inline"
        read-only
        :auto-resolve="false"
        :show-limit-tip="false"
        :buttons="['preview', 'download']"
      />
    </div>

    <DetailView :data="record || {}" :items="detailItems" :column="2" @item-click="onItemClick" />
  </BaseDialog>
</template>

<script>
import { formatFileSize } from '@/utils/file'
import { DICT_KEYS } from '@/config'

export default {
  name: 'FileFormDialog',
  props: {
    visible: { type: Boolean, default: false },
    mode: { type: String, default: 'view' },
    title: { type: String, default: '' },
    record: { type: Object, default: null }
  },
  computed: {
    dialogVisible: {
      get() { return this.visible },
      set(val) { this.$emit('update:visible', val) }
    },
    dialogTitle() {
      return this.title || '文件详情'
    },
    /** 把当前记录作为单个文件对象传给 FileUploader（不再额外发批量回显请求） */
    fileValue() {
      return this.record && this.record.id ? [this.record] : []
    },
    /** 详情展示项：存储类型走字典，大小做格式化，次数右对齐 */
    detailItems() {
      return [
        { label: '文件名', prop: 'originalName', span: 2, copy : true },
        { label: '业务类型', prop: 'businessType' },
        { label: '存储类型', prop: 'storageType', dictType: DICT_KEYS.STORAGE_TYPE },
        { label: '文件大小', prop: 'fileSize', formatter: v => this.formatSize(v) },
        { label: '桶名', prop: 'bucket' },
        { label: 'MIME', prop: 'mimeType' },
        { label: '存储路径', prop: 'storagePath', span: 2, clickable: true, copy: true },
        { label: 'MD5', prop: 'md5', span: 2 },
        { label: '预览次数', prop: 'previewCount' },
        { label: '最后预览时间', prop: 'lastPreviewTime' },
        { label: '上传人', prop: 'createName' },
        { label: '创建时间', prop: 'createTime' },
        { label: '修改人', prop: 'updateName' },
        { label: '修改时间', prop: 'updateTime' },
        { label: '备注', prop: 'remark', span: 2 }
      ]
    }
  },
  methods: {
    formatSize(size) {
      return size === null || size === undefined || size === '' ? '-' : formatFileSize(size)
    },
    /** 文件名 / 存储路径点击 → 走 FileUploader 的通用预览 */
    onItemClick(item) {
      if (item.prop === 'originalName' || item.prop === 'storagePath') {
        const uploader = this.$refs.fileUploader
        if (uploader && this.record) uploader.previewFile(this.record)
      }
    }
  }
}
</script>

<style lang="scss" scoped>
.file-detail__actions {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  margin-bottom: 14px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--color-border-light, #ebeef5);
}
.file-detail__label {
  flex: none;
  width: 70px;
  line-height: 30px;
  font-size: 13px;
  color: var(--color-text-secondary, #909399);
}
</style>
