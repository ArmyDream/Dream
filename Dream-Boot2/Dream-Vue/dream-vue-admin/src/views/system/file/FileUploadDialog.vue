<template>
  <!-- 文件上传 / 修改 弹窗：同一个组件，mode 区分新增与修改，字段按角色分层开放 -->
  <BaseDialog
    :visible.sync="dialogVisible"
    :title="dialogTitle"
    width="560px"
    :confirm-text="isEdit ? '保存' : '上传'"
    :confirm-loading="submitting"
    @confirm="handleSubmit"
  >
    <!-- 修改模式：提示当前可编辑范围 -->
    <el-alert
      v-if="isEdit"
      class="mode-alert"
      :closable="false"
      type="info"
      show-icon
      :title="isPrivileged ? '管理员可修改全部信息，并可上传新文件替换原文件' : '仅可修改文件名和业务类型，其余字段只读'"
    />

    <el-form ref="form" :model="form" :rules="rules" label-width="100px">
      <!-- 原始文件名：仅修改模式展示 -->
      <el-form-item v-if="isEdit" prop="originalName">
        <template #label>文件名<FormLabelHelp text="文件的展示名称，可与存储时的物理文件名不同" /></template>
        <el-input v-model="form.originalName" placeholder="请输入文件名" maxlength="255" clearable />
      </el-form-item>

      <el-form-item prop="businessType">
        <template #label>业务类型<FormLabelHelp text="业务归类标识，用于按业务检索文件，如 user_avatar、contract" /></template>
        <el-input v-model="form.businessType" placeholder="如 user_avatar、contract" maxlength="64" clearable />
      </el-form-item>

      <el-form-item>
        <template #label>存储类型<FormLabelHelp text="文件落盘的存储方式；留空使用系统配置的第一个可用类型。修改模式下变更需同时上传新文件" /></template>
        <DictSelect
          v-model="form.storageType"
          :dict-code="dictKeys.STORAGE_TYPE"
          :disabled="!canEditStorage"
          placeholder="自动（按配置第一个可用类型）"
        />
      </el-form-item>

      <el-form-item>
        <template #label>桶名<FormLabelHelp text="对象存储的存储空间名；留空使用系统默认桶" /></template>
        <el-input
          v-model="form.bucket"
          placeholder="可选，默认使用 dream.file.default-bucket"
          :disabled="!canEditStorage"
          clearable
        />
      </el-form-item>

      <!-- 保存方式仅新增模式使用 -->
      <el-form-item v-if="!isEdit">
        <template #label>保存方式<FormLabelHelp text="保存文件=正式入库可长期访问；仅读取信息=只解析文件元信息，临时存储处理后自动删除、不入库" /></template>
        <el-radio-group v-model="form.persist">
          <el-radio :label="true">保存文件</el-radio>
          <el-radio :label="false">仅读取信息（不保存）</el-radio>
        </el-radio-group>
        <div v-if="!form.persist" class="form-tip">仅读取场景将使用本地临时存储，处理后自动删除且不入库</div>
      </el-form-item>

      <!-- 选择文件：复用通用 FileUploader；auto-upload=false 仅本地暂存 File，提交时由本弹窗上传/替换 -->
      <el-form-item v-if="showUpload" :required="!isEdit">
        <template #label>选择文件<FormLabelHelp :text="`单文件不超过 ${MAX_SIZE_MB}MB；修改模式下不选择新文件则仅更新文件信息`" /></template>
        <FileUploader
          ref="uploader"
          v-model="fileList"
          value-format="objects"
          :auto-upload="false"
          :auto-resolve="false"
          :replace-on-select="isEdit"
          :confirm-delete="false"
          :delete-request="localDelete"
          :max-size="MAX_SIZE_MB"
          :multiple="false"
          :limit="1"
          :show-limit-tip="!isEdit"
          drag
          placeholder="拖拽文件到此处，或点击上方按钮选择"
          :buttons="[{ key: 'upload', text: isEdit ? '替换文件' : '选择文件' }, 'delete']"
          @selected="handleSelected"
          @delete="handleFileDelete"
        />
      </el-form-item>
    </el-form>
  </BaseDialog>
</template>

<script>
import { fileApi } from '@/api/system'
import { DICT_KEYS, DIALOG_MODES } from '@/config'

/** 单文件大小上限（MB） */
const MAX_SIZE_MB = 100

export default {
  name: 'FileUploadDialog',
  props: {
    visible: { type: Boolean, default: false },
    /** 弹窗模式：add=上传，edit=修改 */
    mode: { type: String, default: DIALOG_MODES.ADD },
    /** 修改模式下的原文件记录 */
    record: { type: Object, default: null },
    /** 当前用户是否为超级管理员或管理员（决定存储字段、文件替换是否可编辑） */
    isPrivileged: { type: Boolean, default: false }
  },
  data() {
    return {
      MAX_SIZE_MB,
      submitting: false,
      file: null,
      fileList: [],
      form: {
        originalName: '',
        businessType: '',
        storageType: '',
        bucket: '',
        persist: true
      },
      rules: {
        businessType: [{ required: true, message: '请输入业务类型', trigger: 'blur' }],
        originalName: [{ required: true, message: '请输入文件名', trigger: 'blur' }]
      }
    }
  },
  computed: {
    dictKeys() { return DICT_KEYS },
    dialogVisible: {
      get() { return this.visible },
      set(val) { this.$emit('update:visible', val) }
    },
    /** 是否为修改模式 */
    isEdit() {
      return this.mode === DIALOG_MODES.EDIT
    },
    dialogTitle() {
      return this.isEdit ? '修改文件' : '上传文件'
    },
    /** 存储类型 / 桶名是否可编辑：仅管理员，且新增模式始终可编辑 */
    canEditStorage() {
      return !this.isEdit || this.isPrivileged
    },
    /** 是否展示文件上传区：新增始终展示；修改模式仅管理员展示（用于替换文件） */
    showUpload() {
      return !this.isEdit || this.isPrivileged
    }
  },
  watch: {
    visible(val) {
      if (val) this.reset()
    }
  },
  methods: {
    reset() {
      this.file = null
      // 修改模式回显原文件（对象数组直接传给 FileUploader，元信息原样保留）
      this.fileList = this.isEdit && this.record ? [Object.assign({}, this.record)] : []
      if (this.isEdit && this.record) {
        this.form = {
          originalName: this.record.originalName || '',
          businessType: this.record.businessType || '',
          storageType: this.record.storageType || '',
          bucket: this.record.bucket || '',
          persist: true
        }
      } else {
        this.form = { originalName: '', businessType: '', storageType: '', bucket: '', persist: true }
      }
      this.$nextTick(() => this.$refs.form && this.$refs.form.clearValidate())
    },
    /** 本地选择的原始 File 交给弹窗，点「上传 / 保存」时才提交 */
    handleSelected(files) {
      const last = files && files[files.length - 1]
      this.file = last && last.raw ? last.raw : null
    },
    /** 移除已选文件（含编辑态回显项）后清空待提交 File */
    handleFileDelete() {
      this.file = null
    },
    /** 弹窗内删除只是移除选择，不调后端删除接口 */
    localDelete() {
      return Promise.resolve(true)
    },
    handleSubmit() {
      this.$refs.form.validate(valid => {
        if (!valid) return
        if (!this.isEdit && !this.file) {
          this.$message.warning('请选择要上传的文件')
          return
        }
        if (this.isEdit && !(this.record && this.record.id)) {
          this.$message.error('缺少原文件记录，无法修改')
          return
        }
        // 修改模式且选择了新文件 → 走替换（仅管理员能选文件）
        if (this.isEdit && this.file) {
          this.doReplace()
          return
        }
        // 修改模式未选文件 → 仅更新元数据
        if (this.isEdit) {
          // 未上传新文件时，存储类型/桶名无法迁移物理文件，不允许改动
          const changedStorage = this.isPrivileged && this.record && (
            this.form.storageType !== (this.record.storageType || '') ||
            this.form.bucket.trim() !== (this.record.bucket || '')
          )
          if (changedStorage) {
            this.$message.warning('修改存储类型或桶名需同时上传新文件')
            return
          }
          this.doUpdate()
          return
        }
        this.doUpload()
      })
    },
    /** 新增：multipart 上传（file 二进制 + meta JSON 两个 part） */
    doUpload() {
      const formData = new FormData()
      formData.append('file', this.file)
      const meta = {
        businessType: this.form.businessType.trim(),
        persist: this.form.persist,
        storageType: this.form.storageType || undefined,
        bucket: this.form.bucket.trim() || undefined
      }
      formData.append('meta', new Blob([JSON.stringify(meta)], { type: 'application/json' }))
      this.submitting = true
      fileApi.upload(formData)
        .then(res => {
          this.$message.success('上传成功')
          this.$emit('success', res.data)
          this.dialogVisible = false
        })
        .catch(() => {})
        .finally(() => { this.submitting = false })
    },
    /** 修改且选择了新文件：替换文件并更新元数据（file + meta 两个 part） */
    doReplace() {
      const formData = new FormData()
      formData.append('file', this.file)
      const meta = {
        id: this.record.id,
        originalName: this.form.originalName.trim(),
        businessType: this.form.businessType.trim(),
        storageType: this.form.storageType || undefined,
        bucket: this.form.bucket.trim() || undefined
      }
      formData.append('meta', new Blob([JSON.stringify(meta)], { type: 'application/json' }))
      this.submitting = true
      this.$axios.post('/system/file/replace', formData, {
        headers: { 'Content-Type': 'multipart/form-data' }
      }).then(res => {
        if (res.code === 200) {
          this.$message.success('修改成功')
          this.$emit('success', res.data)
          this.dialogVisible = false
        } else {
          this.$message.error(res.msg || '修改失败')
        }
      }).catch(err => {
        this.$message.error((err.response && err.response.data && err.response.data.msg) || '修改失败')
      }).finally(() => { this.submitting = false })
    },
    /** 修改且未选文件：仅更新文件名和业务类型（后端按角色做字段白名单校验） */
    doUpdate() {
      this.submitting = true
      fileApi.update({
        id: this.record.id,
        originalName: this.form.originalName.trim(),
        businessType: this.form.businessType.trim()
      }).then(() => {
        this.$message.success('修改成功')
        this.$emit('success')
        this.dialogVisible = false
      }).catch(() => {})
        .finally(() => { this.submitting = false })
    }
  }
}
</script>

<style lang="scss" scoped>
.form-tip {
  font-size: 12px;
  color: var(--color-text-secondary);
  line-height: 1.6;
}
.mode-alert {
  margin-bottom: 16px;
}
</style>
