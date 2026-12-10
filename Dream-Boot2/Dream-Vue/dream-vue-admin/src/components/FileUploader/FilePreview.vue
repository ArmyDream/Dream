<template>
  <!--
    通用文件预览组件（与 FileUploader 同目录，可独立使用）
    - 传参：file 对象 / file-id / url / 直接调用 open(source)
    - 来源：优先用直链；无直链时按 id 走 fileApi.preview 或自定义 previewRequest
    - 模式：dialog 弹窗 / window 新窗口 / kk kkFileView
  -->
  <BaseDialog
    :visible.sync="dialogVisible"
    :title="dialogTitle"
    :width="width"
    custom-class="file-preview-dialog"
    :show-confirm="false"
    cancel-text="关 闭"
    :close-on-click-modal="false"
    @close="cleanupContent"
  >
    <!-- 文件名/大小信息条默认不展示；需要时传 show-meta -->
    <div v-if="showMeta" class="file-preview__meta">
      <i class="el-icon-document" />
      <span class="file-preview__name" :title="displayName">{{ displayName }}</span>
      <span v-if="fileSizeText" class="file-preview__size">{{ fileSizeText }}</span>
    </div>

    <div v-loading="loading" class="file-preview" :class="`is-${kind}`">
      <!-- 图片查看器：悬浮工具栏，缩放 / 旋转 / 还原 -->
      <div v-if="kind === 'image' && showImageToolbar" class="file-preview__toolbar">
        <el-tooltip content="缩小" placement="bottom" :open-delay="300">
          <button type="button" class="file-preview__tool" :disabled="imageScale <= 0.25" @click="zoomOut">
            <i class="el-icon-zoom-out" />
          </button>
        </el-tooltip>
        <span class="file-preview__scale">{{ scaleText }}</span>
        <el-tooltip content="放大" placement="bottom" :open-delay="300">
          <button type="button" class="file-preview__tool" :disabled="imageScale >= 4" @click="zoomIn">
            <i class="el-icon-zoom-in" />
          </button>
        </el-tooltip>
        <span class="file-preview__toolbar-divider" />
        <el-tooltip content="旋转 90°" placement="bottom" :open-delay="300">
          <button type="button" class="file-preview__tool" @click="rotateImage">
            <i class="el-icon-refresh-right" />
          </button>
        </el-tooltip>
        <el-tooltip content="还原视图" placement="bottom" :open-delay="300">
          <button type="button" class="file-preview__tool" @click="resetImageTransform">
            <i class="el-icon-refresh-left" />
          </button>
        </el-tooltip>
      </div>

      <div v-if="kind === 'image'" class="file-preview__image-stage">
        <img
          :src="contentUrl"
          class="file-preview__image"
          :alt="displayName"
          :style="{ transform: `scale(${imageScale}) rotate(${imageRotation}deg)` }"
          @dblclick="resetImageTransform"
        >
      </div>
      <iframe v-else-if="kind === 'frame'" :src="contentUrl" class="file-preview__frame" frameborder="0" />
      <div v-else class="file-preview__empty">
        <i class="el-icon-document-delete" />
        <p>{{ emptyText || '暂无可预览内容' }}</p>
      </div>
    </div>
    <template #footer>
      <div class="file-preview__footer">
        <BaseButton
          v-if="canDownload"
          width="auto"
          size="small"
          type="primary"
          :loading="downloading"
          @click="handleDownload"
        >下载</BaseButton>
        <BaseButton width="auto" size="small" @click="close">关 闭</BaseButton>
      </div>
    </template>
  </BaseDialog>
</template>

<script>
import BaseButton from '@/components/BaseButton/index.vue'
import BaseDialog from '@/components/BaseDialog/index.vue'
import { fileApi } from '@/api/system'
import {
  downloadFile, openBlobWindow, openUrlWindow, buildKkPreviewUrl,
  resolveFileUrl, resolveFileObjectUrl, formatFileSize, isImageFile, isPreviewableFile, isBlobError, readBlobError
} from '@/utils/file'

export default {
  name: 'FilePreview',
  components: { BaseButton, BaseDialog },
  props: {
    /** 受控显隐：支持 :visible.sync；不传时可调用组件的 open(source) 自行打开 */
    visible: { type: Boolean, default: false },
    /** 文件对象：{ id, url, originalName, fileSize, mimeType, accessUrl, storagePath ... } */
    file: { type: [Object, String], default: null },
    /** 文件 id（无直链时走通用预览接口） */
    fileId: { type: [String, Number], default: '' },
    /** 文件直链地址（图片/PDF/文本/kk 源） */
    url: { type: String, default: '' },
    /** 展示文件名（不传则从 url / file / id 推断） */
    fileName: { type: String, default: '' },
    /** 弹窗标题（不传自动生成「预览 - 文件名」） */
    title: { type: String, default: '' },
    /** dialog 弹窗 / window 新窗口 / kk kkFileView */
    previewMode: { type: String, default: 'dialog' },
    /** kkFileView 服务地址 */
    kkBase: { type: String, default: process.env.VUE_APP_KKFILEVIEW_URL || '' },
    /** 自定义 kk 地址构造 (file) => url */
    kkUrlBuilder: { type: Function, default: null },
    /** (file) => Promise<Blob>，默认 fileApi.preview(file.id) */
    previewRequest: { type: Function, default: null },
    /** (file) => Promise<Blob>，默认 fileApi.download(file.id) */
    downloadRequest: { type: Function, default: null },
    /** 是否展示下载按钮 */
    showDownload: { type: Boolean, default: true },
    /** 是否展示顶部文件名/大小信息条（默认不展示，弹窗标题已有文件名） */
    showMeta: { type: Boolean, default: false },
    /** 图片预览时是否展示缩放/旋转工具栏 */
    showImageToolbar: { type: Boolean, default: true },
    width: { type: String, default: '860px' }
  },
  data() {
    return {
      /** 未传 visible 时组件自己管理显隐 */
      innerVisible: false,
      /** open(source) 传入的临时来源 */
      internalSource: null,
      loading: false,
      downloading: false,
      kind: 'empty',
      contentUrl: '',
      objectUrl: '',
      emptyText: '',
      imageScale: 1,
      imageRotation: 0,
      requestSeq: 0
    }
  },
  computed: {
    /** 父组件是否显式传了 visible：区分受控 / 自管理 */
    isControlled() {
      const propsData = this.$options.propsData || {}
      return Object.prototype.hasOwnProperty.call(propsData, 'visible')
    },
    dialogVisible: {
      get() {
        return this.isControlled ? this.visible : this.innerVisible
      },
      set(val) {
        this.innerVisible = val
        this.$emit('update:visible', val)
      }
    },
    /** 统一后的文件来源：open 传入 > file 对象 > fileId / url */
    sourceFile() {
      if (this.internalSource) return this.internalSource
      const base = {}
      if (this.file && typeof this.file === 'object') Object.assign(base, this.file)
      else if (typeof this.file === 'string' && this.file) {
        if (/^(https?:|blob:|data:|\/)/i.test(this.file) || this.file.indexOf('/') !== -1) base.url = this.file
        else base.id = this.file
      }
      if (this.fileId !== null && this.fileId !== undefined && this.fileId !== '') base.id = String(this.fileId)
      if (this.url) base.url = this.url
      if (!base.id && !base.url) return null
      if (!base.originalName && !base.name) {
        base.originalName = this.fileName || this.nameFromUrl(base.url) || (base.id ? String(base.id) : '文件预览')
      }
      return base
    },
    /**
     * 可直连地址：绝对 url/accessUrl 优先；否则「VUE_APP_FILE_BASE + 存储路径 storagePath」。
     * 后端 accessUrl 的 /files 只是预留前缀，不代表实际可访问路径。
     */
    directUrl() {
      if (this.url) return resolveFileUrl(this.url)
      return resolveFileObjectUrl(this.sourceFile)
    },
    displayName() {
      const file = this.sourceFile || {}
      return this.fileName || file.originalName || file.name || file.storedName ||
        this.nameFromUrl(this.directUrl) || (file.id ? String(file.id) : '文件预览')
    },
    fileSizeText() {
      const file = this.sourceFile || {}
      const size = file.fileSize !== undefined ? file.fileSize : file.size
      return size === undefined || size === null || size === '' ? '' : formatFileSize(size)
    },
    dialogTitle() {
      return this.title || `预览 - ${this.displayName}`
    },
    scaleText() {
      return `${Math.round(this.imageScale * 100)}%`
    },
    canDownload() {
      const file = this.sourceFile
      return this.showDownload && !!file && !!(file.id || this.directUrl)
    }
  },
  watch: {
    /** 显隐切换时加载/清理预览资源 */
    dialogVisible: {
      immediate: true,
      handler(val) {
        if (val) this.$nextTick(() => this.prepare())
        else if (this.contentUrl || this.objectUrl) this.cleanupContent()
      }
    }
  },
  beforeDestroy() {
    this.revokeObjectUrl()
  },
  methods: {
    /** 命令式打开：open(fileObj) / open(fileId) / open(url) */
    open(source) {
      const wasVisible = this.dialogVisible
      this.internalSource = this.normalizeSource(source)
      this.dialogVisible = true
      if (wasVisible) this.prepare()
    },
    close() {
      this.dialogVisible = false
    },
    zoomIn() {
      this.imageScale = Math.min(4, Number((this.imageScale + 0.25).toFixed(2)))
    },
    zoomOut() {
      this.imageScale = Math.max(0.25, Number((this.imageScale - 0.25).toFixed(2)))
    },
    rotateImage() {
      this.imageRotation = (this.imageRotation + 90) % 360
    },
    resetImageTransform() {
      this.imageScale = 1
      this.imageRotation = 0
    },
    normalizeSource(source) {
      if (!source) return null
      if (typeof source === 'object') return Object.assign({}, source)
      const text = String(source)
      // 完整地址 / 以 / 开头 / 含 / 的相对路径都按地址处理，其余视为文件 id
      if (/^(https?:|blob:|data:|\/)/i.test(text) || text.indexOf('/') !== -1) {
        return { url: text, originalName: this.fileName || this.nameFromUrl(text) || '文件预览' }
      }
      return { id: text, originalName: this.fileName || text }
    },
    nameFromUrl(url) {
      if (!url || /^(data:|blob:)/i.test(url)) return ''
      try {
        const path = new URL(url, window.location.href).pathname
        return decodeURIComponent(path.split('/').pop() || '')
      } catch (e) {
        return String(url).split('?')[0].split('/').pop() || ''
      }
    },
    emitError(msg) {
      this.$message.error(msg)
      this.$emit('error', msg)
    },
    resetContent() {
      this.revokeObjectUrl()
      this.contentUrl = ''
      this.kind = 'empty'
      this.emptyText = ''
      this.loading = false
      this.resetImageTransform()
    },
    cleanupContent() {
      this.resetContent()
      this.internalSource = null
    },
    revokeObjectUrl() {
      if (this.objectUrl) URL.revokeObjectURL(this.objectUrl)
      this.objectUrl = ''
    },
    setContent(url, kind) {
      this.contentUrl = url
      this.kind = kind
      this.emptyText = ''
    },
    setEmpty(text) {
      this.contentUrl = ''
      this.kind = 'empty'
      this.emptyText = text
    },
    /** 加载预览 Blob：默认 fileApi.preview(id)，可被业务替换 */
    loadBlob(file) {
      if (!file || !file.id) return Promise.resolve(null)
      const request = this.previewRequest || (f => fileApi.preview(f.id))
      return Promise.resolve()
        .then(() => request(file))
        .catch(() => {
          this.emitError('预览失败')
          return null
        })
    },
    async openExternal(file) {
      const onError = msg => this.emitError(msg)
      if (this.previewMode === 'kk') {
        const url = typeof this.kkUrlBuilder === 'function'
          ? this.kkUrlBuilder(file)
          : buildKkPreviewUrl(this.directUrl, this.kkBase)
        if (url) {
          openUrlWindow(url, onError)
          return
        }
        openBlobWindow(await this.loadBlob(file), onError)
        return
      }
      if (this.directUrl) {
        openUrlWindow(this.directUrl, onError)
        return
      }
      openBlobWindow(await this.loadBlob(file), onError)
    },
    /** 根据来源与预览方式准备内容；requestSeq 防止快速切换时旧请求覆盖新内容 */
    async prepare() {
      const seq = ++this.requestSeq
      this.resetContent()
      const file = this.sourceFile
      if (!file) {
        this.setEmpty('未提供文件 id 或预览地址')
        return
      }
      if (this.previewMode !== 'dialog') {
        await this.openExternal(file)
        this.close()
        return
      }
      if (this.directUrl && isPreviewableFile(file)) {
        this.setContent(this.directUrl, isImageFile(file) ? 'image' : 'frame')
        return
      }
      if (!file.id) {
        this.setEmpty(isPreviewableFile(file) ? '预览地址不可用' : '该文件类型暂不支持在线预览')
        return
      }
      this.loading = true
      const blob = await this.loadBlob(file)
      if (seq !== this.requestSeq) return
      this.loading = false
      if (!blob) {
        this.setEmpty('预览失败：文件不存在或无权限')
        return
      }
      if (isBlobError(blob)) {
        const msg = await readBlobError(blob)
        if (seq !== this.requestSeq) return
        this.setEmpty(msg || '预览失败')
        return
      }
      const enriched = Object.assign({}, file, {
        type: blob.type || file.type || file.mimeType || ''
      })
      const objectUrl = URL.createObjectURL(blob)
      if (isImageFile(enriched)) {
        this.objectUrl = objectUrl
        this.setContent(objectUrl, 'image')
      } else if (isPreviewableFile(enriched)) {
        this.objectUrl = objectUrl
        this.setContent(objectUrl, 'frame')
      } else {
        URL.revokeObjectURL(objectUrl)
        this.setEmpty('该文件类型暂不支持在线预览')
      }
    },
    async handleDownload() {
      const file = this.sourceFile
      if (!file) return
      this.downloading = true
      try {
        // 统一下载入口：id 走接口（或自定义 downloadRequest）、url 走直链；文件名优先自定义/原始名
        const ok = await downloadFile(file, {
          fileName: this.displayName,
          request: this.downloadRequest,
          onError: msg => this.emitError(msg)
        })
        if (ok) this.$emit('download', file)
      } finally {
        this.downloading = false
      }
    }
  }
}
</script>

<style lang="scss" scoped>
/* 可选信息条：show-meta=true 时才显示 */
.file-preview__meta {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
  padding: 7px 12px;
  border: 1px solid var(--color-border-light, #ebeef5);
  border-radius: 6px;
  background: var(--color-card-bg, #fff);
  font-size: 13px;
  color: var(--color-text-regular, #606266);

  i { color: var(--el-color-primary, #409eff); }
}
.file-preview__name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.file-preview__size {
  flex: none;
  color: var(--color-text-secondary, #909399);
  font-size: 12px;
}

/* 查看器主体：固定可视高度，内容居中，不随空态抖动 */
.file-preview {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  height: 66vh;
  min-height: 320px;
  max-height: 680px;
  padding: 12px;
  border: 1px solid var(--color-border-light, #ebeef5);
  border-radius: 8px;
  overflow: hidden;
  background: linear-gradient(145deg, var(--color-fill-light, #f5f7fa), #edf1f7);
}
.file-preview__toolbar {
  position: absolute;
  top: 16px;
  right: 16px;
  z-index: 2;
  display: flex;
  align-items: center;
  gap: 2px;
  padding: 4px 6px;
  border: 1px solid rgba(0, 0, 0, 0.06);
  border-radius: 20px;
  background: rgba(255, 255, 255, 0.94);
  box-shadow: 0 4px 14px rgba(0, 0, 0, 0.1);
  backdrop-filter: blur(4px);
}
.file-preview__tool {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
  padding: 0;
  border: none;
  border-radius: 50%;
  background: transparent;
  color: var(--color-text-regular, #606266);
  font-size: 15px;
  cursor: pointer;
  transition: color 0.2s, background 0.2s;

  &:hover:not(:disabled) {
    color: var(--el-color-primary, #409eff);
    background: var(--color-fill-light, #f5f7fa);
  }
  &:disabled { opacity: 0.4; cursor: not-allowed; }
}
.file-preview__scale {
  min-width: 42px;
  text-align: center;
  font-size: 12px;
  color: var(--color-text-secondary, #909399);
}
.file-preview__toolbar-divider {
  width: 1px;
  height: 16px;
  margin: 0 4px;
  background: var(--color-border-light, #ebeef5);
}
.file-preview__image-stage {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100%;
  overflow: auto;
}
.file-preview__image {
  max-width: 100%;
  max-height: 100%;
  object-fit: contain;
  border-radius: 6px;
  background: #fff;
  box-shadow: 0 3px 18px rgba(0, 0, 0, 0.12);
  transform-origin: center center;
  transition: transform 0.18s ease;
  cursor: zoom-in;
}
.file-preview__frame {
  width: 100%;
  height: 100%;
  border: none;
  border-radius: 6px;
  background: #fff;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.06);
}
.file-preview__empty {
  text-align: center;
  color: var(--color-text-secondary, #909399);

  i { font-size: 56px; color: var(--color-text-placeholder, #c0c4cc); }
  p { margin: 12px 0 0; font-size: 14px; }
}
.file-preview__footer {
  display: flex;
  justify-content: flex-end;
  align-items: center;
  gap: 8px;
}
</style>

<!-- 弹窗 append-to-body，收紧 body/footer 内边距，给预览内容让出空间 -->
<style lang="scss">
.file-preview-dialog {
  .el-dialog__body { padding: 12px 16px; }
  .el-dialog__footer { padding: 10px 16px 14px; }
}
</style>
