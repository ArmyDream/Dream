<template>
  <!--
    通用文件上传组件
    - 布局：list 框内列表 / inline 行内链接 / card 图片卡片
    - 按钮：buttons 配置（内置 5 个动作 + 业务自定义 key），scope 决定放工具栏还是文件行
    - 显示：showFileList=false 时仅作为上传入口（不显示文件信息/空占位），showLimitTip 控制数量大小提示
    - 绑定：v-model 默认逗号分隔 id 字符串，传 id 字符串自动批量回显；value-format=objects 输出对象数组
    - 预览：dialog 弹窗 / window 新窗口 / kk kkFileView；图片可选裁剪
    - 上传/删除/预览/回显走通用接口默认实现，下载模板由业务通过 templateUrl / templateRequest 提供
  -->
  <div
    class="file-uploader"
    :class="[`is-${layout}`, `is-border-${borderStyle}`, { 'is-image': image, 'is-readonly': readonly, 'is-drag': drag, 'is-dragging': dragging }]"
  >
    <!-- 工具栏：上传 / 下载模板 / 业务按钮 + 数量大小提示 -->
    <div v-if="showToolbar" class="file-uploader__toolbar">
      <div v-if="toolbarActions.length || $slots.actions" class="file-uploader__actions">
        <template v-for="action in toolbarActions">
          <slot :name="`button-${action.key}`" :action="action" :files="files">
            <BaseButton
              :key="action.key"
              width="auto"
              :type="action.type"
              :size="size"
              :icon="action.icon"
              :permission="action.permission"
              :loading="action.key === 'upload' && uploading"
              :disabled="action.key === 'upload' && !canUpload"
              @click="handleAction(action.key)"
            >{{ action.text }}</BaseButton>
          </slot>
        </template>
        <!-- 业务自定义工具栏按钮：可拿到文件与组件方法 -->
        <slot
          name="actions"
          :files="files"
          :can-upload="canUpload"
          :open-picker="openPicker"
          :preview-file="previewFile"
          :download-file="downloadFile"
          :delete-file="removeFile"
          :get-file-objects="getFileObjects"
        />
      </div>
      <span v-if="limitTip" class="file-uploader__tip">{{ limitTip }}</span>
    </div>

    <!-- 隐藏的 el-upload：只用它的文件选择能力，上传协议仍走 fileApi.upload 的 file + meta -->
    <el-upload
      ref="upload"
      class="file-uploader__input"
      action="#"
      :show-file-list="false"
      :accept="resolvedAccept"
      :multiple="multiple"
      :disabled="readonly"
      :http-request="handleUploadRequest"
    >
      <span />
    </el-upload>

    <!-- 卡片布局：缩略图 + 文件名，悬浮出现操作；showFileList=false 时整个文件区不渲染 -->
    <div v-if="showFileList && layout === 'card'" v-loading="resolving" class="file-uploader__cards">
      <div v-for="(file, index) in files" :key="file.id || index" class="file-card">
        <div class="file-card__preview">
          <img v-if="isImageFile(file) && file.url" :src="file.url" class="file-card__thumb" :alt="fileName(file)">
          <i v-else class="file-card__icon" :class="fileIcon(file)" />
          <div v-if="fileActions.length" class="file-card__ops">
            <BaseButton
              v-for="action in fileActions"
              :key="action.key"
              type="text"
              size="mini"
              width="auto"
              :icon="action.icon"
              :permission="action.permission"
              :title="action.text"
              @click="handleAction(action.key, file)"
            />
          </div>
        </div>
        <div class="file-card__name" :title="fileName(file)">{{ fileName(file) }}</div>
      </div>
      <div v-if="uploadInCard" class="file-card file-card--add" @click="openPicker">
        <i :class="uploading ? 'el-icon-loading' : 'el-icon-plus'" />
        <span>上传</span>
      </div>
    </div>

    <!-- 列表布局：输入框样式的容器，逐行展示 -->
    <div
      v-else-if="showFileList && layout === 'list'"
      v-loading="resolving"
      class="file-uploader__list"
      @dragenter.prevent="dragging = true"
      @dragover.prevent="dragging = true"
      @dragleave.self.prevent="dragging = false"
      @drop.prevent="handleDrop"
    >
      <div v-for="(file, index) in files" :key="file.id || index" class="file-row">
        <img v-if="image && isImageFile(file) && file.url" :src="file.url" class="file-row__thumb" :alt="fileName(file)">
        <i v-else class="file-row__icon" :class="fileIcon(file)" />
        <span
          class="file-row__name"
          :class="{ 'is-link': has('preview') && isPreviewable(file) }"
          :title="fileName(file)"
          @click="has('preview') && previewFile(file)"
        >{{ fileName(file) }}</span>
        <span v-if="fileSize(file)" class="file-row__size">{{ formatFileSize(fileSize(file)) }}</span>
        <span class="file-row__ops">
          <template v-for="action in fileActions">
            <slot :name="`file-button-${action.key}`" :action="action" :file="file" :index="index">
              <BaseButton
                :key="action.key"
                type="text"
                size="mini"
                width="auto"
                :icon="fileActionMode === 'text' ? '' : action.icon"
                :class="{ 'is-danger': action.key === 'delete' }"
                :permission="action.permission"
                :title="fileActionMode === 'icon' ? action.text : ''"
                @click="handleAction(action.key, file)"
              >{{ fileActionMode === 'icon' ? '' : action.text }}</BaseButton>
            </slot>
          </template>
        </span>
      </div>
      <div v-if="!files.length" class="file-uploader__empty">{{ placeholder || '暂无文件' }}</div>
    </div>

    <!-- 行内布局：文件名 chip + 操作链接 -->
    <div v-else-if="showFileList" v-loading="resolving" class="file-uploader__inline">
      <span v-for="(file, index) in files" :key="file.id || index" class="file-inline__item">
        <i class="file-inline__icon" :class="fileIcon(file)" />
        <span
          class="file-inline__name"
          :class="{ 'is-link': has('preview') && isPreviewable(file) }"
          :title="fileName(file)"
          @click="has('preview') && previewFile(file)"
        >{{ fileName(file) }}</span>
        <template v-for="action in fileActions">
          <slot :name="`file-button-${action.key}`" :action="action" :file="file" :index="index">
            <BaseButton
              :key="action.key"
              type="text"
              size="mini"
              width="auto"
              :icon="fileActionMode === 'text' ? '' : action.icon"
              :class="{ 'is-danger': action.key === 'delete' }"
              :permission="action.permission"
              :title="fileActionMode === 'icon' ? action.text : ''"
              @click="handleAction(action.key, file)"
            >{{ fileActionMode === 'icon' ? '' : action.text }}</BaseButton>
          </slot>
        </template>
      </span>
      <span v-if="!files.length" class="file-uploader__empty">{{ placeholder || '暂无文件' }}</span>
    </div>

    <!-- 预览统一委托独立组件 FilePreview：支持 file 对象 / id / url、三种预览方式 -->
    <FilePreview
      ref="filePreview"
      :visible.sync="previewVisible"
      :file="previewing"
      :preview-mode="previewMode"
      :kk-base="kkBase"
      :kk-url-builder="kkUrlBuilder"
      :preview-request="previewRequest"
      :download-request="downloadRequest"
      :show-download="has('download')"
      @close="previewing = null"
    />

    <!-- 图片裁剪：确认后继续走上传流程 -->
    <ImageCropper
      :visible.sync="cropVisible"
      :file="cropSource"
      :aspect="cropAspect"
      :output-size="cropOutputSize"
      @confirm="handleCropConfirm"
      @cancel="handleCropCancel"
    />
  </div>
</template>

<script>
import BaseButton from '@/components/BaseButton/index.vue'
import ImageCropper from './ImageCropper.vue'
import FilePreview from './FilePreview.vue'
import { fileApi } from '@/api/system'
import {
  downloadBlob, downloadFile as downloadSourceFile, openUrlWindow,
  resolveFileObjectUrl, formatFileSize, isImageFile, isPreviewableFile, isBlobError
} from '@/utils/file'

/**
 * 内置动作：buttons 可只传 key 字符串，也可用对象覆盖文案/图标/类型/权限。
 * scope：toolbar 工具栏 / file 文件行 / both 两处都有；默认工具栏放上传、模板，文件行放预览、下载、删除。
 * 业务自定义 key（非内置）点击时触发 @action 事件。
 */
const ACTIONS = {
  upload: { key: 'upload', text: '上传', icon: 'el-icon-upload2', type: 'primary', scope: 'toolbar' },
  template: { key: 'template', text: '下载模板', icon: 'el-icon-download', type: 'warning', scope: 'toolbar' },
  preview: { key: 'preview', text: '预览', icon: 'el-icon-view', type: 'text', scope: 'file' },
  download: { key: 'download', text: '下载', icon: 'el-icon-download', type: 'text', scope: 'file' },
  delete: { key: 'delete', text: '删除', icon: 'el-icon-delete', type: 'text', scope: 'file' }
}
const DEFAULT_BUTTONS = ['upload', 'preview', 'download', 'delete']
const WRITE_ACTIONS = ['upload', 'template', 'delete']

export default {
  name: 'FileUploader',
  components: { BaseButton, ImageCropper, FilePreview },
  props: {
    /**
     * 业务字段值（v-model）：
     * - 传逗号分隔的 id 字符串（默认）：直接绑定业务表字段，组件自动批量查询回显文件名、大小；
     * - 传对象数组：直接使用对象里的 originalName / url 等信息。
     */
    value: { type: [Array, String], default: '' },
    /** v-model 输出格式：ids 逗号分隔 id 字符串（默认）/ objects 文件对象数组 */
    valueFormat: { type: String, default: 'ids' },
    /** 传 id 时是否自动批量回显文件信息 */
    autoResolve: { type: Boolean, default: true },
    /** 是否只读（查看详情）：隐藏上传、下载模板、删除，仅保留预览、下载 */
    readOnly: { type: Boolean, default: false },
    /** 禁用：与只读相同的按钮表现 */
    disabled: { type: Boolean, default: false },
    /** 空列表占位文字 */
    placeholder: { type: String, default: '暂无文件' },
    /** 是否显示文件列表 / 图片卡片：false 时仅作为上传触发器，上传成功后也不展示文件信息 */
    showFileList: { type: Boolean, default: true },
    /** 是否显示「最多 N 个，单个不超过 XMB」提示 */
    showLimitTip: { type: Boolean, default: true },
    /** 是否支持拖拽文件到列表区 */
    drag: { type: Boolean, default: false },
    /** 文件列表外边框样式：solid 实线（默认）/ dashed 虚线 / none 无边框 */
    borderStyle: {
      type: String,
      default: 'solid',
      validator: value => ['solid', 'dashed', 'none'].indexOf(value) !== -1
    },
    /**
     * 选中后是否立即上传，默认 true。
     * false 时仅做校验/裁剪并把原始 File 放在对象 raw 上，通过 @selected 抛出，业务表单自行提交。
     */
    autoUpload: { type: Boolean, default: true },
    /** 达到 limit 后再选文件时，是否用新文件替换已有文件（编辑替换场景） */
    replaceOnSelect: { type: Boolean, default: false },
    /** 删除文件前是否二次确认；纯本地选择场景可关掉 */
    confirmDelete: { type: Boolean, default: true },
    // ===== 按钮 =====
    /**
     * 按钮配置，不传时默认 ['upload','preview','download','delete']（模板按钮需配合 templateUrl 才出现）。
     * 每项可为 key 字符串或对象：{ key, text, icon, type, scope, permission, show }
     */
    buttons: { type: Array, default: null },
    /** 按钮文案覆盖：{ upload: '选择文件', download: '保存到本地' } */
    buttonText: { type: Object, default: () => ({}) },
    /** 工具栏按钮尺寸 */
    size: { type: String, default: 'small' },
    /** 文件行按钮展示：icon-text 图标+文字（默认）/ icon 仅图标 / text 仅文字 */
    fileActionMode: { type: String, default: 'icon-text' },
    /** 上传入口：auto（卡片布局用加号卡片，其它用按钮）/ button / card / both */
    uploadTrigger: { type: String, default: 'auto' },
    // ===== 上传 =====
    /** 业务类型，写入上传 meta */
    businessType: { type: String, default: 'common' },
    persist: { type: Boolean, default: true },
    storageType: { type: String, default: '' },
    bucket: { type: String, default: '' },
    /** 可选文件类型；image 模式默认 image/** */
    accept: { type: String, default: '' },
    /** 图片模式：默认只收图片，列表展示缩略图 */
    image: { type: Boolean, default: false },
    multiple: { type: Boolean, default: true },
    /** 最多文件数，0 不限制 */
    limit: { type: Number, default: 9 },
    /** 单文件大小上限（MB），0 不限制 */
    maxSize: { type: Number, default: 100 },
    // ===== 布局与预览 =====
    /** list 框内列表 / inline 行内链接 / card 图片卡片 */
    layout: { type: String, default: 'list' },
    /** 预览方式：dialog 弹窗 / window 新窗口 / kk kkFileView */
    previewMode: { type: String, default: 'dialog' },
    /** kkFileView 服务地址（如 http://kkfileview/onlinePreview） */
    kkBase: { type: String, default: process.env.VUE_APP_KKFILEVIEW_URL || '' },
    /** 自定义 kk 地址构造 (file) => url，优先级高于 kkBase */
    kkUrlBuilder: { type: Function, default: null },
    /** 图片裁剪 */
    croppable: { type: Boolean, default: false },
    cropAspect: { type: Number, default: 1 },
    cropOutputSize: { type: Number, default: 600 },
    // ===== 模板下载（无通用接口，由业务提供） =====
    templateUrl: { type: String, default: '' },
    templateName: { type: String, default: '模板文件' },
    /** () => Promise<Blob> */
    templateRequest: { type: Function, default: null },
    // ===== 可替换的请求方法（不传走 fileApi 通用接口） =====
    /** (formData, onUploadProgress) => Promise<{ data }> */
    uploadRequest: { type: Function, default: null },
    /** (file) => Promise<Blob> */
    downloadRequest: { type: Function, default: null },
    /** (file) => Promise<Blob> */
    previewRequest: { type: Function, default: null },
    /** (file) => Promise<any> */
    deleteRequest: { type: Function, default: null },
    /** (ids) => Promise<file[]>，默认 fileApi.getBatch */
    resolveRequest: { type: Function, default: null }
  },
  data() {
    return {
      uploading: false,
      dragging: false,
      /** 待上传队列：el-upload 对多文件并发调用 http-request，这里串行消费保证裁剪弹窗不冲突 */
      pendingFiles: [],
      processing: false,
      resolving: false,
      resolveSeq: 0,
      /** id → 文件信息缓存（回显结果、上传结果、缩略图地址） */
      fileMap: {},
      thumbPending: {},
      previewVisible: false,
      /** 当前预览文件对象，交给独立 FilePreview 组件 */
      previewing: null,
      cropVisible: false,
      cropSource: null,
      cropResolve: null
    }
  },
  computed: {
    readonly() {
      return this.readOnly || this.disabled
    },
    /** 统一成对象数组：直接传入的对象保留原有元数据，id 模式下用缓存补全回显信息 */
    files() {
      const raw = Array.isArray(this.value)
        ? this.value
        : (this.value === null || this.value === undefined ? [] : String(this.value).split(','))
      return raw.map(item => {
        const inline = item && typeof item === 'object' ? item : null
        const sourceId = inline ? inline.id : item
        if (sourceId === null || sourceId === undefined || sourceId === '') return null
        const id = String(sourceId).trim()
        if (!id) return null
        // 顺序：占位 < 业务传入的对象 < 批量回显/上传结果，id 始终保留
        return Object.assign({ id, originalName: id }, inline || {}, this.fileMap[id] || {}, { id })
      }).filter(Boolean)
    },
    canUpload() {
      if (this.readonly) return false
      // 仅上传模式下不维护文件列表，数量限制按单次选择处理，不按 v-model 里的 id 数
      if (!this.showFileList || this.limit <= 0) return true
      return this.files.length < this.limit || this.replaceOnSelect
    },
    resolvedAccept() {
      return this.accept || (this.image ? 'image/*' : '')
    },
    /** 上传入口位置 */
    uploadIn() {
      const trigger = this.uploadTrigger === 'auto'
        ? (this.layout === 'card' ? 'card' : 'button')
        : this.uploadTrigger
      return {
        toolbar: this.canUpload && (trigger === 'button' || trigger === 'both'),
        card: this.canUpload && (trigger === 'card' || trigger === 'both')
      }
    },
    limitTip() {
      if (!this.showLimitTip || !this.canUpload) return ''
      const parts = []
      if (this.limit > 0) parts.push(`最多 ${this.limit} 个`)
      if (this.maxSize > 0) parts.push(`单个不超过 ${this.maxSize}MB`)
      return parts.join('，')
    },
    /** 归一化后的全部动作（含业务自定义 key） */
    actions() {
      // 显式传 [] = 一个按钮都不显示（用于隐藏触发器 + 外部按钮调用 openPicker）
      const configured = Array.isArray(this.buttons) ? this.buttons : DEFAULT_BUTTONS
      return configured
        .map(item => {
          const action = typeof item === 'string' ? { key: item } : Object.assign({}, item)
          const base = ACTIONS[action.key] || { text: action.key, icon: '', type: 'text', scope: 'toolbar' }
          const merged = Object.assign({}, base, action)
          merged.text = action.text || this.buttonText[action.key] || base.text
          return merged
        })
        .filter(action => {
          if (action.show === false) return false
          if (this.readonly && WRITE_ACTIONS.indexOf(action.key) !== -1) return false
          if (action.key === 'upload') return this.uploadIn.toolbar
          if (action.key === 'template') return !!this.templateUrl || typeof this.templateRequest === 'function'
          return true
        })
    },
    toolbarActions() {
      return this.actions.filter(action => action.scope === 'toolbar' || action.scope === 'both')
    },
    fileActions() {
      return this.actions.filter(action => action.scope === 'file' || action.scope === 'both')
    },
    showToolbar() {
      return this.toolbarActions.length > 0 || !!this.$slots.actions || !!this.limitTip
    }
  },
  watch: {
    value: {
      immediate: true,
      handler() {
        // 仅上传模式不展示文件信息，避免无意义的批量回显请求
        if (!this.showFileList) return
        if (this.autoResolve) this.resolveFiles()
        this.hydrateThumbs()
      }
    }
  },
  beforeDestroy() {
    Object.keys(this.fileMap).forEach(id => {
      const url = this.fileMap[id] && this.fileMap[id].url
      if (url && url.indexOf('blob:') === 0) URL.revokeObjectURL(url)
    })
  },
  methods: {
    formatFileSize,
    isImageFile,
    isPreviewable(file) {
      return isPreviewableFile(file)
    },
    /** 后端实体 / 上传响应 / 前端 File 统一成组件内部结构 */
    normalizeFile(source = {}) {
      const name = source.originalName || source.name || source.storedName || ''
      // 绝对地址优先；否则统一「VUE_APP_FILE_BASE + 存储路径」，忽略后端预留的 /files 前缀
      const url = resolveFileObjectUrl(source)
      return {
        id: source.id !== undefined && source.id !== null ? String(source.id) : '',
        originalName: name,
        size: source.fileSize !== undefined ? source.fileSize : source.size,
        type: source.mimeType || source.type || '',
        url: url,
        /** 透传存储路径：头像等场景需要把相对路径入库，展示时再拼文件服务前缀 */
        storagePath: source.storagePath || '',
        /** autoUpload=false 时保留原始 File 供业务表单自行提交 */
        raw: source.raw,
        local: !!source.local,
        missing: !!source.missing
      }
    },
    /** 合并进缓存：只覆盖有值的字段，避免局部更新（如只补缩略图）清掉文件名、大小 */
    cacheFiles(list) {
      const map = Object.assign({}, this.fileMap)
      list.forEach(item => {
        if (!item || !item.id) return
        const normalized = this.normalizeFile(item)
        Object.keys(normalized).forEach(key => {
          if (normalized[key] === '' || normalized[key] === undefined) delete normalized[key]
        })
        map[String(item.id)] = Object.assign({}, map[String(item.id)], normalized)
      })
      this.fileMap = map
    },
    fileName(file) {
      if (!file) return ''
      if (file.missing) return `${file.originalName || file.id}（文件已失效）`
      return file.originalName || file.id || '未命名文件'
    },
    fileSize(file) {
      return file && (file.size !== undefined ? file.size : file.fileSize)
    },
    /** 按扩展名给文件图标 */
    fileIcon(file) {
      const name = String((file && (file.originalName || file.name)) || '').toLowerCase()
      if (isImageFile(file)) return 'el-icon-picture-outline'
      if (/\.(xlsx|xls|csv)$/.test(name)) return 'el-icon-s-grid'
      if (/\.(docx|doc|txt|md|pdf)$/.test(name)) return 'el-icon-document'
      if (/\.(zip|rar|7z)$/.test(name)) return 'el-icon-suitcase'
      if (/\.(mp4|mp3|webm)$/.test(name)) return 'el-icon-video-camera-solid'
      return 'el-icon-paperclip'
    },
    has(key) {
      return this.fileActions.some(action => action.key === key)
    },
    /**
     * 传 id 时批量回显文件信息：默认走通用 /system/file/get/batch，一次请求。
     * 不用 get(id)：它会累加预览次数，且是 N 次请求。
     */
    resolveFiles() {
      const ids = this.files.map(file => file.id).filter(id => !this.fileMap[id])
      if (!ids.length) return
      const seq = ++this.resolveSeq
      const request = this.resolveRequest || (list => fileApi.getBatch(list))
      this.resolving = true
      Promise.resolve()
        .then(() => request(ids))
        .then(res => {
          if (seq !== this.resolveSeq) return
          const list = Array.isArray(res) ? res : ((res && res.data) || [])
          this.cacheFiles(list)
          // 查不到的 id 标记为失效，避免每次变化都重复请求
          this.cacheFiles(ids.filter(id => !list.some(item => item && String(item.id) === id))
            .map(id => ({ id, originalName: id, missing: true })))
          this.hydrateThumbs()
        })
        .catch(() => {})
        .finally(() => { this.resolving = false })
    },
    /** 图片模式：没有直链的图片按 id 拉一次预览流做缩略图 */
    hydrateThumbs() {
      if (!this.image) return
      this.files.forEach(file => {
        if (file.url || !file.id || file.missing || !isImageFile(file) || this.thumbPending[file.id]) return
        this.thumbPending[file.id] = true
        this.loadPreviewBlob(file).then(blob => {
          if (!blob || isBlobError(blob)) return
          this.cacheFiles([{ id: file.id, url: URL.createObjectURL(blob) }])
        })
      })
    },
    // ===== 按钮 =====
    /**
     * 动作分发。内置动作组件内处理；业务自定义 key 抛出 @action(key, files, file)。
     */
    handleAction(key, file) {
      switch (key) {
        case 'upload': return this.openPicker()
        case 'template': return this.handleTemplate()
        case 'preview': if (file) return this.previewFile(file)
          break
        case 'download': if (file) return this.downloadFile(file)
          break
        case 'delete': if (file) return this.removeFile(file)
          break
        default: this.$emit('action', key, this.getFileObjects(), file || null)
      }
      return undefined
    },
    // ===== 上传 =====
    openPicker() {
      if (!this.canUpload) return
      const upload = this.$refs.upload
      const input = upload && upload.$el.querySelector('input[type="file"]')
      if (input) input.click()
    },
    /** el-upload http-request 入口：入队后由串行队列消费 */
    handleUploadRequest(options) {
      const raw = options && options.file
      this.enqueueFiles(raw ? [raw] : [])
      if (options && typeof options.onSuccess === 'function') options.onSuccess()
    },
    /** 文件入队（文件选择框与拖拽共用） */
    enqueueFiles(files) {
      if (!files || !files.length) return
      files.forEach(file => this.pendingFiles.push(file))
      this.uploading = true
      this.processQueue()
    },
    handleDrop(event) {
      this.dragging = false
      if (!this.canUpload) return
      this.enqueueFiles(Array.from((event.dataTransfer && event.dataTransfer.files) || []))
    },
    /** 串行处理队列：裁剪弹窗同一时刻只能服务一个文件 */
    async processQueue() {
      if (this.processing) return
      this.processing = true
      this.uploading = true
      try {
        const added = []
        const baseCount = this.showFileList ? this.files.length : 0
        let skipped = false
        let replacedBase = false
        while (this.pendingFiles.length) {
          const rawFile = this.pendingFiles.shift()
          const full = this.limit > 0 && baseCount + added.length >= this.limit
          if (full && !this.replaceOnSelect) {
            skipped = true
            continue
          }
          const result = await this.processFile(rawFile)
          if (!result) continue
          if (full && this.replaceOnSelect) {
            // 编辑替换：已有文件满额时，用新选文件覆盖原文件（多选时保留最后一个）
            if (!added.length) {
              added.push(result)
              replacedBase = baseCount > 0
            } else {
              added[added.length - 1] = result
            }
          } else {
            added.push(result)
          }
        }
        if (skipped) this.$message.warning(`最多上传 ${this.limit} 个文件`)
        if (!added.length) return
        const finalFiles = this.showFileList
          ? (replacedBase ? added.slice() : this.files.concat(added))
          : added.slice()
        if (this.showFileList) {
          this.emitFiles(finalFiles)
        } else if (this.autoUpload) {
          // 仅上传模式：不写 v-model、不展示文件信息，只把本次上传结果抛给业务
          this.$emit('uploaded', finalFiles)
        }
        // autoUpload=false：仅选择文件，业务通过 @selected 拿到含 raw File 的对象
        if (!this.autoUpload) this.$emit('selected', finalFiles)
      } finally {
        this.uploading = false
        this.processing = false
      }
    },
    /** 校验 → 可选裁剪 → 上传（或仅选择） → 归一化结果 */
    async processFile(rawFile) {
      if (!this.validateFile(rawFile)) return null
      let file = rawFile
      if (this.croppable && isImageFile(rawFile)) {
        file = await this.cropFile(rawFile)
        if (!file) return null
      }
      // 业务表单自行提交：只保留本地 File，不发上传请求、不生成后端 id
      if (!this.autoUpload) {
        return {
          id: `local-${Date.now()}-${Math.round(Math.random() * 1000000)}`,
          originalName: file.name,
          size: file.size,
          type: file.type || '',
          url: '',
          raw: file,
          local: true
        }
      }
      const formData = new FormData()
      formData.append('file', file)
      const meta = { businessType: this.businessType, persist: this.persist }
      if (this.storageType) meta.storageType = this.storageType
      if (this.bucket) meta.bucket = this.bucket
      formData.append('meta', new Blob([JSON.stringify(meta)], { type: 'application/json' }))
      const request = this.uploadRequest || (form => fileApi.upload(form))
      try {
        const res = await request(formData)
        const data = res && res.data !== undefined ? res.data : res
        const uploaded = this.normalizeFile(
          typeof data === 'object' && data !== null ? data : { id: data }
        )
        if (!uploaded.id) throw new Error('upload response has no id')
        Object.assign(uploaded, {
          originalName: uploaded.originalName || rawFile.name,
          size: uploaded.size === undefined ? rawFile.size : uploaded.size,
          type: uploaded.type || rawFile.type
        })
        this.$emit('upload-success', uploaded, rawFile)
        return uploaded
      } catch (e) {
        this.$message.error('上传失败')
        return null
      }
    },
    validateFile(file) {
      const name = file.name || ''
      if (this.resolvedAccept) {
        const patterns = this.resolvedAccept.split(',').map(item => item.trim().toLowerCase()).filter(Boolean)
        const matched = patterns.some(pattern => {
          if (pattern === 'image/*') return isImageFile(file)
          if (pattern.charAt(0) === '.') return name.toLowerCase().endsWith(pattern)
          if (pattern.slice(-2) === '/*') return (file.type || '').toLowerCase().indexOf(pattern.slice(0, -1)) === 0
          return (file.type || '').toLowerCase() === pattern
        })
        if (!matched) {
          this.$message.warning(`仅支持 ${this.resolvedAccept} 格式的文件`)
          return false
        }
      }
      if (this.maxSize > 0 && file.size > this.maxSize * 1024 * 1024) {
        this.$message.warning(`「${name}」超过 ${this.maxSize}MB`)
        return false
      }
      return true
    },
    cropFile(file) {
      return new Promise(resolve => {
        this.cropSource = file
        this.cropResolve = resolve
        this.cropVisible = true
      })
    },
    handleCropConfirm(file) {
      if (this.cropResolve) this.cropResolve(file)
      this.cropResolve = null
    },
    handleCropCancel() {
      if (this.cropResolve) this.cropResolve(null)
      this.cropResolve = null
    },
    /** v-model 输出：默认逗号分隔 id 字符串；value-format=objects 时输出对象数组 */
    emitFiles(files) {
      // 先缓存，输出 id 字符串后界面仍能显示文件名、大小
      this.cacheFiles(files)
      const payload = this.valueFormat === 'objects'
        ? files
        : files.map(file => file.id).filter(Boolean).join(',')
      this.$emit('input', payload)
      this.$emit('change', payload, files)
    },
    // ===== 下载 / 模板 =====
    downloadFile(file) {
      if (!file) return
      // 统一下载入口：id 走接口、url 走直链，文件名自动兜底
      return downloadSourceFile(file, {
        request: this.downloadRequest,
        onError: msg => this.$message.error(msg)
      })
    },
    handleTemplate() {
      const onError = msg => this.$message.error(msg)
      if (typeof this.templateRequest === 'function') {
        Promise.resolve(this.templateRequest())
          .then(blob => downloadBlob(blob, this.templateName, onError))
          .catch(() => onError('模板下载失败'))
        return
      }
      if (!this.templateUrl) return
      // 先取成 Blob 走统一下载（保留文件名）；取不到时退回新窗口打开
      fetch(this.templateUrl)
        .then(res => res.blob())
        .then(blob => downloadBlob(blob, this.templateName, onError))
        .catch(() => openUrlWindow(this.templateUrl, onError))
    },
    // ===== 预览 =====
    /** 供图片缩略图回显等场景复用；预览弹窗本身由 FilePreview 组件负责 */
    loadPreviewBlob(file) {
      const request = this.previewRequest || (f => fileApi.preview(f.id))
      return Promise.resolve().then(() => request(file)).catch(() => null)
    },
    /** 委托独立 FilePreview：dialog / window / kk 三种模式由其内部处理 */
    previewFile(file) {
      if (!file) return
      this.previewing = file
      const preview = this.$refs.filePreview
      if (preview) preview.open(file)
      else this.previewVisible = true
    },
    // ===== 删除 =====
    removeFile(file) {
      if (!file) return
      const doRemove = () => {
        // 本地未上传文件不调后端删除接口
        const request = this.deleteRequest || (f => f.local ? Promise.resolve() : fileApi.delete(f.id))
        return Promise.resolve(request(file)).then(() => {
          this.emitFiles(this.files.filter(item => item.id !== file.id))
          this.$emit('delete', file)
        })
      }
      if (!this.confirmDelete || file.local) return doRemove()
      return this.$confirm(`确定删除「${this.fileName(file)}」吗？`, '提示', { type: 'warning' })
        .then(doRemove)
        .catch(() => {})
    },
    // ===== 对外方法 =====
    /** 当前文件对象（含 id / originalName / size / url） */
    getFileObjects() {
      return this.files.slice()
    },
    getFiles() {
      return this.getFileObjects()
    },
    /** 当前文件 id 数组，顺序与界面一致 */
    getFileIds() {
      return this.files.map(file => file.id)
    },
    clear() {
      this.emitFiles([])
    }
  }
}
</script>

<style lang="scss" scoped>
$uploader-border: var(--color-border, #dcdfe6);
$uploader-border-light: var(--color-border-light, #ebeef5);
$uploader-text: var(--color-text-regular, #606266);
$uploader-text-secondary: var(--color-text-secondary, #909399);

.file-uploader {
  width: 100%;

  .file-uploader__toolbar {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 8px 12px;
    margin-bottom: 8px;
  }
  .file-uploader__actions {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 8px;
  }
  .file-uploader__tip {
    font-size: 12px;
    color: $uploader-text-secondary;
  }
  .file-uploader__input { display: none; }
  .file-uploader__empty {
    display: flex;
    align-items: center;
    min-height: 36px;
    color: var(--color-text-placeholder, #c0c4cc);
    font-size: 13px;
  }

  /* 文件行 / 行内 / 卡片的文字按钮 */
  .el-button.is-danger {
    color: var(--el-color-danger, #f56c6c);

    &:hover, &:focus { color: var(--el-color-danger, #f56c6c); }
  }
  .is-link { cursor: pointer; }
}

/* 卡片布局 */
.file-uploader.is-card .file-uploader__cards {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  min-height: 116px;

  .file-card {
    width: 112px;
    border: 1px solid $uploader-border-light;
    border-radius: 6px;
    overflow: hidden;
    background: var(--color-card-bg, #fff);
    transition: box-shadow 0.2s, border-color 0.2s;

    &:hover {
      border-color: var(--el-color-primary-light-5, #a0cfff);
      box-shadow: 0 2px 8px rgba(0, 0, 0, 0.08);
    }
  }
  .file-card__preview {
    position: relative;
    display: flex;
    align-items: center;
    justify-content: center;
    height: 84px;
    background: var(--color-fill-light, #f5f7fa);
  }
  .file-card__thumb {
    width: 100%;
    height: 100%;
    object-fit: cover;
  }
  .file-card__icon {
    font-size: 30px;
    color: $uploader-text-secondary;
  }
  .file-card__ops {
    position: absolute;
    left: 0;
    right: 0;
    bottom: 0;
    display: flex;
    justify-content: center;
    padding: 2px 0;
    background: rgba(0, 0, 0, 0.5);
    opacity: 0;
    transition: opacity 0.2s;

    .el-button { padding: 4px 5px; color: #fff; font-size: 15px; }
  }
  .file-card:hover .file-card__ops { opacity: 1; }
  .file-card__name {
    padding: 0 6px;
    line-height: 30px;
    font-size: 12px;
    color: $uploader-text;
    text-align: center;
    overflow: hidden;
    white-space: nowrap;
    text-overflow: ellipsis;
  }
  .file-card--add {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 6px;
    border-style: dashed;
    color: $uploader-text-secondary;
    cursor: pointer;

    i { font-size: 26px; }
    span { font-size: 12px; }
    &:hover {
      color: var(--el-color-primary, #409eff);
      box-shadow: none;
    }
  }
}

/* 列表布局：外观与输入框一致 */
.file-uploader.is-list .file-uploader__list {
  min-height: 40px;
  padding: 3px 12px;
  border: 1px solid $uploader-border;
  border-radius: 4px;
  background: var(--color-card-bg, #fff);
  transition: border-color 0.2s;

  &:hover { border-color: var(--color-text-placeholder, #c0c4cc); }

  .file-row {
    display: flex;
    align-items: center;
    gap: 8px;
    min-height: 34px;
    font-size: 13px;
    color: $uploader-text;

    & + .file-row { border-top: 1px solid var(--color-border-lighter, #f2f4f7); }
  }
  .file-row__icon,
  .file-inline__icon {
    flex: none;
    font-size: 16px;
    color: var(--el-color-primary, #409eff);
  }
  .file-row__thumb {
    flex: none;
    width: 24px;
    height: 24px;
    border-radius: 3px;
    object-fit: cover;
  }
  .file-row__name {
    flex: 1;
    min-width: 0;
    overflow: hidden;
    white-space: nowrap;
    text-overflow: ellipsis;

    &.is-link:hover { color: var(--el-color-primary, #409eff); }
  }
  .file-row__size {
    flex: none;
    font-size: 12px;
    color: $uploader-text-secondary;
  }
  .file-row__ops {
    flex: none;
    display: inline-flex;
    align-items: center;
    margin-left: 8px;

    .el-button { padding: 3px 5px; font-size: 12px; }
  }
}

/* 拖拽上传区：虚线大框 + 悬浮主色高亮 */
.file-uploader.is-drag .file-uploader__list {
  min-height: 108px;
  padding: 12px;
  border-style: dashed;
}
.file-uploader.is-dragging .file-uploader__list {
  border-color: var(--el-color-primary, #409eff);
  background: rgba(var(--el-color-primary-rgb, 64, 158, 255), 0.06);
}

/* 文件列表外边框：solid 实线（默认）/ dashed 虚线 / none 无边框，显式配置优先 */
.file-uploader.is-border-solid .file-uploader__list { border-style: solid; }
.file-uploader.is-border-dashed .file-uploader__list { border-style: dashed; }
.file-uploader.is-border-none .file-uploader__list { border: none; }

/* 行内布局 */
.file-uploader.is-inline .file-uploader__inline {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  min-height: 30px;

  .file-inline__item {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    max-width: 100%;
    padding: 3px 4px 3px 8px;
    border: 1px solid $uploader-border-light;
    border-radius: 4px;
    font-size: 13px;
    color: $uploader-text;
    transition: border-color 0.2s;

    &:hover { border-color: var(--el-color-primary-light-5, #a0cfff); }
  }
  .file-inline__name {
    max-width: 320px;
    overflow: hidden;
    white-space: nowrap;
    text-overflow: ellipsis;

    &.is-link:hover { color: var(--el-color-primary, #409eff); }
  }
  .el-button { padding: 3px 5px; font-size: 12px; }
}

</style>
