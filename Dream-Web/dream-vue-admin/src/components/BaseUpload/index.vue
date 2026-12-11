<template>
  <!--
    文件上传：包装 el-upload，统一 token 头、地址前缀与响应解析。
    - props：action(必填，相对后端路径) / prefix(代理前缀，默认走 VUE_APP_BASE_API) / fileList(.sync) / limit / sizeLimit(MB)
    - 统一响应 {code,msg,data}：code 200 时 emit success(data, file, fileList)；否则弹错并剔除失败文件
    - 其余 el-upload 能力（accept / multiple / listType / data / autoUpload…）经 $attrs 透传
  -->
  <el-upload
    class="base-upload"
    :action="fullAction"
    :headers="headers"
    :name="name"
    :limit="limit"
    :accept="accept"
    :list-type="listType"
    :file-list="fileList"
    :show-file-list="showFileList"
    :multiple="multiple"
    :disabled="disabled"
    :on-success="handleSuccess"
    :on-error="handleError"
    :on-exceed="handleExceed"
    :on-change="handleChange"
    :on-remove="handleRemove"
    :before-upload="beforeUpload"
    v-bind="$attrs"
  >
    <slot>
      <el-button size="small" type="primary" icon="el-icon-upload2">点击上传</el-button>
    </slot>
    <div v-if="tip" slot="tip" class="base-upload__tip">{{ tip }}</div>
  </el-upload>
</template>

<script>
import { getToken, getTokenName } from '@/utils/auth'

/** 默认接口前缀（未传 prefix 时使用环境变量 VUE_APP_BASE_API） */
const BASE_API = process.env.VUE_APP_BASE_API || '/api'

export default {
  name: 'BaseUpload',
  inheritAttrs: false,
  props: {
    /** 上传接口地址（相对路径或完整 URL） */
    action: { type: String, required: true },
    /** 接口前缀（默认走 VUE_APP_BASE_API） */
    prefix: { type: String, default: '' },
    /** 上传文件字段名 */
    name: { type: String, default: 'file' },
    /** 文件列表（.sync） */
    fileList: { type: Array, default: () => [] },
    /** 最多上传文件数 */
    limit: { type: Number, default: 1 },
    /** 单文件大小上限（MB） */
    sizeLimit: { type: Number, default: 10 },
    /** 接受的文件类型（accept 字符串） */
    accept: { type: String, default: '' },
    /** el-upload 的 list-type */
    listType: { type: String, default: 'text' },
    /** 是否多选 */
    multiple: { type: Boolean, default: false },
    /** 是否禁用 */
    disabled: { type: Boolean, default: false },
    /** 是否显示文件列表 */
    showFileList: { type: Boolean, default: true },
    /** 提示文案（tip 插槽） */
    tip: { type: String, default: '' }
  },
  computed: {
    /** 完整接口地址：http(s) 原样返回，否则拼 prefix/BASE_API */
    fullAction() {
      if (/^https?:\/\//i.test(this.action)) return this.action
      const base = (this.prefix || BASE_API).replace(/\/+$/, '')
      return `${base}/${this.action.replace(/^\/+/, '')}`
    },
    /** 上传请求头：按项目 token 字段名注入令牌 */
    headers() {
      const token = getToken()
      return token ? { [getTokenName()]: token } : {}
    }
  },
  methods: {
    /**
     * 上传前校验文件大小。
     *
     * @param {File} file
     * @returns {Boolean} 是否允许上传
     */
    beforeUpload(file) {
      if (file.size / 1024 / 1024 > this.sizeLimit) {
        this.$message.warning(`文件大小不能超过 ${this.sizeLimit}MB`)
        return false
      }
      return true
    },
    /**
     * 上传成功：code=200 时 emit success(data)；否则剔除失败文件并 emit error。
     *
     * @param {Object} res      后端响应 { code, msg, data }
     * @param {File}   file     当前文件
     * @param {Array}  fileList 当前文件列表
     */
    handleSuccess(res, file, fileList) {
      if (res && res.code === 200) {
        this.$emit('success', res.data, file, fileList)
        return
      }
      // 上传失败：剔除该文件，避免列表里残留假条目
      const index = fileList.indexOf(file)
      if (index > -1) fileList.splice(index, 1)
      this.$emit('update:fileList', fileList)
      this.$emit('error', res, file, fileList)
      this.$message.error((res && res.msg) || '上传失败，请稍后重试')
    },
    /** 网络错误回调：提示检查网络 */
    handleError() {
      this.$message.error('上传失败，请检查网络后重试')
    },
    /** 超出数量限制回调 */
    handleExceed() {
      this.$message.warning(`最多只能上传 ${this.limit} 个文件`)
    },
    /**
     * 文件状态变化：透传 change 并同步 .sync 文件列表。
     *
     * @param {File}  file
     * @param {Array} fileList
     */
    handleChange(file, fileList) {
      this.$emit('change', file, fileList)
      this.$emit('update:fileList', fileList)
    },
    /**
     * 移除文件：透传 remove 并同步 .sync 文件列表。
     *
     * @param {File}  file
     * @param {Array} fileList
     */
    handleRemove(file, fileList) {
      this.$emit('remove', file, fileList)
      this.$emit('update:fileList', fileList)
    }
  }
}
</script>

<style lang="scss" scoped>
.base-upload {
  &__tip {
    font-size: 12px;
    color: var(--color-text-secondary);
    line-height: 1.6;
  }
}
</style>
