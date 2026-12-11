<template>
  <BaseDialog
    :visible.sync="dialogVisible"
    :title="simple ? '通知公告' : (title || '通知公告详情')"
    :show-confirm="false"
    :cancel-text="BUTTON_TEXTS.CLOSE"
    :width="simple ? '640px' : '760px'"
    :maximizable="!simple"
    :minimizable="!simple"
  >
    <div v-loading="loading">
      <!-- 阅读态（铃铛消息）：标题 + 发布信息 + 正文 + 附件，隐藏状态/可见范围/备注等后台字段 -->
      <div v-if="simple" class="notice-read">
        <h2 class="notice-read__title">{{ (vo.notice && vo.notice.title) || '' }}</h2>
        <div class="notice-read__meta">
          <BaseTag :dict-code="DICT_KEYS.NOTICE_TYPE" :value="vo.notice && vo.notice.noticeType" />
          <span>{{ (vo.notice && (vo.notice.createName || vo.notice.createBy)) || '-' }}</span>
          <span class="notice-read__dot">·</span>
          <span>{{ (vo.notice && vo.notice.createTime) || '' }}</span>
        </div>
        <!-- 富文本通知按 HTML 渲染，纯文本保留换行 -->
        <div v-if="richContent" class="notice-read__content is-html" v-html="noticeContent" />
        <div v-else class="notice-read__content">{{ noticeContent }}</div>
        <div v-if="(vo.attachments || []).length" class="notice-read__attachments">
          <div class="notice-read__label">附件</div>
          <FileUploader
            :value="vo.attachments"
            value-format="objects"
            read-only
            :limit="0"
            :show-limit-tip="false"
          />
        </div>
      </div>

      <!-- 管理端详情：保留完整字段表格 -->
      <DetailView v-else :data="vo.notice || {}" :items="detailItems" :column="1" border>
        <template #attachments>
          <FileUploader
            :value="vo.attachments || []"
            value-format="objects"
            read-only
            :limit="0"
            :show-limit-tip="false"
            placeholder="无附件"
          />
        </template>
      </DetailView>
    </div>
  </BaseDialog>
</template>

<script>
import { noticeApi } from '@/api/system'
import { DICT_KEYS } from '@/config'
import { BUTTON_TEXTS } from '@/config'

export default {
  name: 'NoticeDetailDialog',
  props: {
    visible: { type: Boolean, default: false },
    title: { type: String, default: '' },
    /** 当前行（取 id 拉取详情聚合并记录阅读） */
    record: { type: Object, default: null },
    /** 阅读态：铃铛消息等面向普通用户，仅展示标题/发布信息/正文/附件 */
    simple: { type: Boolean, default: false }
  },
  data() {
    return {
      loading: false,
      /** 详情聚合数据 { notice, orgNames, userNames, attachments, readCount } */
      vo: {}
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
    /** 正文内容（去除首尾空白） */
    noticeContent() {
      const content = this.vo.notice && this.vo.notice.content
      return content && String(content).trim() ? content : '（无正文）'
    },
    /** 是否富文本：包含 HTML 标签时按 HTML 渲染 */
    richContent() {
      return /<\/?[a-z][\s\S]*?>/i.test(String(this.noticeContent))
    },
    detailItems() {
      const vo = this.vo || {}
      const joinNames = names => (Array.isArray(names) && names.length ? names.join('、') : '全部可见')
      return [
        { label: '标题', prop: 'title', copy: true },
        { label: '类型', prop: 'noticeType', dictType: DICT_KEYS.NOTICE_TYPE },
        { label: '状态', prop: 'status', dictType: DICT_KEYS.ENABLE_STATUS },
        { label: '正文', prop: 'content', pre: true, visible: v => !!v },
        { label: '备注', prop: 'remark', visible: v => !!v },
        { label: '可见机构', formatter: () => joinNames(vo.orgNames), visible: () => !!vo.notice },
        { label: '可见用户', formatter: () => joinNames(vo.userNames), visible: () => !!vo.notice },
        { label: '附件', slot: 'attachments' },
        // vo 初始为 {}：必须兜底 vo.notice 为 undefined 的情况（否则打开弹窗瞬间抛 TypeError）
        { label: '发布人', prop: 'createName', formatter: v => v || (vo.notice && vo.notice.createBy) || '-' },
        { label: '阅读人数', formatter: () => String(vo.readCount || 0) },
        { label: '发布时间', prop: 'createTime' }
      ]
    }
  },
  watch: {
    /** 打开时拉取详情聚合并幂等记录阅读日志 */
    visible(value) {
      if (!value) return
      const id = this.record && this.record.id
      if (!id) return
      this.loading = true
      noticeApi.detail(id)
        .then(res => { this.vo = res.data || {} })
        .catch(() => {})
        .finally(() => { this.loading = false })
      noticeApi.recordRead(id).catch(() => {})
    }
  }
}
</script>

<style lang="scss" scoped>
.notice-read {
  padding: 4px 4px 8px;
}
.notice-read__title {
  margin: 0 0 12px;
  font-size: 20px;
  font-weight: 600;
  line-height: 1.45;
  letter-spacing: 0.2px;
  color: var(--color-text, #303133);
  word-break: break-word;
}
.notice-read__meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  padding-bottom: 14px;
  border-bottom: 1px solid var(--color-border-light, #ebeef5);
  font-size: 12.5px;
  color: var(--color-text-secondary, #909399);
}
.notice-read__dot {
  color: var(--color-text-placeholder, #c0c4cc);
}
.notice-read__content {
  padding: 18px 0;
  min-height: 64px;
  font-size: 15px;
  line-height: 1.85;
  color: var(--color-text, #303133);
  white-space: pre-wrap;
  word-break: break-word;
}
/* 富文本排版：段落、标题、链接、图片、列表、引用、代码 */
.notice-read__content.is-html {
  white-space: normal;

  ::v-deep p {
    margin: 0 0 12px;
    &:last-child { margin-bottom: 0; }
  }
  ::v-deep h1,
  ::v-deep h2,
  ::v-deep h3,
  ::v-deep h4 {
    margin: 22px 0 10px;
    font-weight: 600;
    line-height: 1.4;
    color: var(--color-text, #303133);
  }
  ::v-deep h1 { font-size: 20px; }
  ::v-deep h2 { font-size: 18px; }
  ::v-deep h3 { font-size: 16px; }
  ::v-deep h4 { font-size: 15px; }
  ::v-deep a {
    color: var(--el-color-primary, #409eff);
    text-decoration: none;
    &:hover { text-decoration: underline; }
  }
  ::v-deep img {
    max-width: 100%;
    height: auto;
    border-radius: 6px;
    vertical-align: middle;
  }
  ::v-deep ul,
  ::v-deep ol {
    margin: 0 0 12px;
    padding-left: 22px;
  }
  ::v-deep li { margin: 4px 0; }
  ::v-deep blockquote {
    margin: 12px 0;
    padding: 10px 14px;
    border-left: 3px solid var(--el-color-primary, #409eff);
    border-radius: 4px;
    background: var(--color-fill-light, #f5f7fa);
    color: var(--color-text-secondary, #909399);
  }
  ::v-deep pre {
    margin: 12px 0;
    padding: 12px 14px;
    border-radius: 6px;
    background: var(--color-fill-light, #f5f7fa);
    overflow-x: auto;
  }
  ::v-deep code {
    padding: 1px 5px;
    border-radius: 4px;
    background: var(--color-fill-light, #f5f7fa);
    font-family: Consolas, Monaco, monospace;
    font-size: 13px;
  }
  ::v-deep pre code {
    padding: 0;
    background: transparent;
  }
  ::v-deep table {
    width: 100%;
    margin: 12px 0;
    border-collapse: collapse;
    font-size: 14px;

    th,
    td {
      padding: 8px 10px;
      border: 1px solid var(--color-border-light, #ebeef5);
    }
    th {
      background: var(--color-fill-light, #f5f7fa);
      font-weight: 600;
    }
  }
}
.notice-read__attachments {
  padding-top: 14px;
  border-top: 1px solid var(--color-border-light, #ebeef5);
}
.notice-read__label {
  margin-bottom: 8px;
  font-size: 12.5px;
  color: var(--color-text-secondary, #909399);
}
</style>
