<template>
  <BaseDialog
    :visible.sync="dialogVisible"
    :title="dialogTitle"
    :show-confirm="dialogMode !== DIALOG_MODES.VIEW"
    :cancel-text="dialogMode === DIALOG_MODES.VIEW ? BUTTON_TEXTS.CLOSE : BUTTON_TEXTS.CANCEL"
    :confirm-text="dialogConfirmText"
    :confirm-loading="dialogSubmitting"
    width="760px"
    @confirm="dialogValidate"
  >
    <el-form
      ref="form"
      :model="dialogForm"
      :rules="dialogRules"
      label-width="90px"
      :class="{ 'form-view': dialogMode === DIALOG_MODES.VIEW }"
    >
      <el-row :gutter="16">
        <el-col v-for="field in dialogVisibleFields" :key="field.prop" :span="field.span || 12">
          <el-form-item :prop="field.prop">
            <!-- 标签右侧「?」悬浮提示（与 FileUploadDialog 等表单一致） -->
            <template #label>
              {{ field.label }}
              <FormLabelHelp v-if="field.help" :text="field.help" />
            </template>
            <!-- 正文：多行文本 -->
            <template v-if="field.prop === 'content'">
              <el-input
                v-if="dialogEditable(field.prop)"
                v-model="dialogForm.content"
                type="textarea"
                :rows="6"
                maxlength="10000"
                show-word-limit
                placeholder="请输入公告正文"
              />
              <span v-else class="form-readonly pre-wrap">{{ dialogForm.content || '-' }}</span>
            </template>

            <!-- 租户：仅超管可见可改 -->
            <template v-else-if="field.prop === 'tenantId'">
              <el-select
                v-if="dialogEditable(field.prop)"
                v-model="dialogForm.tenantId"
                filterable
                clearable
                placeholder="不选则所有租户可见"
                style="width: 100%"
              >
                <el-option v-for="item in tenantOptions" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
              <span v-else class="form-readonly">{{ tenantLabel || '-' }}</span>
            </template>

            <!-- 可见机构：树形多选，不选=全部可见 -->
            <template v-else-if="field.prop === 'targetOrgIds'">
              <el-cascader
                v-if="dialogEditable(field.prop)"
                v-model="dialogForm.orgIds"
                :options="orgTree"
                :props="orgTreeProps"
                placeholder="不选则本租户全部用户可见"
                clearable
                filterable
                style="width: 100%"
              />
              <span v-else class="form-readonly">{{ orgDisplay }}</span>
            </template>

            <!-- 可见用户：远程搜索多选，不选=全部可见 -->
            <template v-else-if="field.prop === 'targetUserIds'">
              <el-select
                v-if="dialogEditable(field.prop)"
                v-model="dialogForm.userIds"
                multiple
                filterable
                remote
                clearable
                reserve-keyword
                :remote-method="remoteUserSearch"
                :loading="userLoading"
                placeholder="不选则本租户全部用户可见"
                style="width: 100%"
              >
                <el-option v-for="item in userOptions" :key="item.id" :label="userLabel(item)" :value="item.id" />
              </el-select>
              <span v-else class="form-readonly">{{ userDisplay }}</span>
            </template>

            <!-- 附件：统一文件上传组件，v-model 直接绑定附件 id 逗号串 -->
            <template v-else-if="field.prop === 'attachmentIds'">
              <FileUploader
                v-if="dialogEditable(field.prop)"
                v-model="dialogForm.attachmentIds"
                business-type="notice"
                :limit="0"
                drag
                placeholder="拖拽文件到此处，或点击上传"
              />
              <!-- 查看态：只读回显，仅保留预览、下载 -->
              <FileUploader
                v-else
                v-model="dialogForm.attachmentIds"
                read-only
              />
            </template>

            <FormField
              v-else
              v-model="dialogForm[field.prop]"
              :field="field"
              :editable="dialogEditable(field.prop)"
              @change="value => handleFieldChange(field, value)"
            />
          </el-form-item>
        </el-col>
      </el-row>
    </el-form>
  </BaseDialog>
</template>

<script>
import { noticeApi, userApi, tenantApi } from '@/api/system'
import formDialogMixin from '@/mixins/formDialog'
import { DICT_KEYS, DIALOG_MODES, ENABLE_STATUS, BUTTON_TEXTS } from '@/config'
import store from '@/store'

export default {
  name: 'NoticeFormDialog',
  props: {
    /** 组织树（页面统一加载，避免弹窗重复请求） */
    orgTree: { type: Array, default: () => [] }
  },
  dialogConfig: {
    entityName: '通知公告',
    api: { add: noticeApi.add, update: noticeApi.update },
    fields: [
      { prop: 'title', label: '标题', span: 12, required: true, help: '公告标题，列表首列展示，建议简明扼要' },
      {
        prop: 'noticeType', label: '类型', span: 12, control: 'select',
        dictCode: DICT_KEYS.NOTICE_TYPE, required: true,
        help: '通知：面向指定范围的信息提醒；公告：面向全员或指定范围的正式公告'
      },
      {
        prop: 'status', label: '状态', span: 12, control: 'radio',
        dictCode: DICT_KEYS.ENABLE_STATUS,
        help: '停用后不再向前台用户展示'
      },
      {
        prop: 'tenantId', label: '租户', span: 12,
        visible: () => store.getters.superAdmin,
        help: '留空 = 所有租户所有用户可见（全局公告）'
      },
      { prop: 'targetOrgIds', label: '可见机构', span: 24, help: '不选 = 全部用户可见；可勾选任意层级机构' },
      { prop: 'targetUserIds', label: '可见用户', span: 24, help: '不选 = 全部用户可见；与可见机构任一命中即可见' },
      { prop: 'attachmentIds', label: '附件', span: 24, help: '随公告上传的文件，用户可在详情中查看下载' },
      { prop: 'content', label: '正文', span: 24, control: 'textarea', help: '公告正文，支持换行，列表中展示摘要' },
      { prop: 'remark', label: '备注', span: 24, control: 'textarea', help: '仅管理端备注信息，不对外展示' }
    ]
  },
  mixins: [formDialogMixin],
  data() {
    return {
      /** 级联只取节点 id，checkStrictly 允许选任意层级 */
      orgTreeProps: {
        value: 'id',
        label: 'deptName',
        children: 'children',
        multiple: true,
        checkStrictly: true,
        emitPath: false
      },
      tenantOptions: [],
      userOptions: [],
      userLoading: false
    }
  },
  computed: {
    isSuperAdmin() {
      return store.getters.superAdmin
    },
    tenantLabel() {
      const hit = this.tenantOptions.find(item => item.value === this.dialogForm.tenantId)
      return hit ? hit.label : this.dialogForm.tenantId
    },
    orgDisplay() {
      return this.displayNames(this.dialogForm.orgIds, this.flattenTree(this.orgTree), 'deptName')
    },
    userDisplay() {
      return this.displayNames(this.dialogForm.userIds, this.userOptions, 'userName')
    }
  },
  methods: {
    /** 新增默认值 */
    dialogDefaultForm() {
      return {
        title: '',
        noticeType: '1',
        status: ENABLE_STATUS.ENABLE,
        orgIds: [],
        userIds: [],
        tenantId: '',
        attachmentIds: '',
        remark: ''
      }
    },
    /**
     * 编辑/查看走详情聚合接口：取公告主体即可，
     * 附件由 FileUploader 根据 attachmentIds 自动批量回显。
     */
    dialogLoadDetail(record) {
      return noticeApi.detail(record.id).then(res => {
        const vo = res.data || {}
        return { ...(vo.notice || {}) }
      })
    },
    /** 打开后拆分可见范围、加载下拉候选 */
    dialogAfterOpen(form) {
      this.$set(this.dialogForm, 'orgIds', this.splitIds(form.targetOrgIds))
      this.$set(this.dialogForm, 'userIds', this.splitIds(form.targetUserIds))
      if (this.dialogForm.attachmentIds === undefined) this.$set(this.dialogForm, 'attachmentIds', '')
      if (this.isSuperAdmin && !this.tenantOptions.length) {
        tenantApi.list({ status: ENABLE_STATUS.ENABLE }).then(res => {
          this.tenantOptions = (res.data || []).map(item => ({
            value: item.id,
            label: item.tenantCode ? `${item.tenantName}（${item.tenantCode}）` : item.tenantName
          }))
        }).catch(() => {})
      }
      if (!this.userOptions.length) this.remoteUserSearch('')
      this.echoSelectedUsers(this.dialogForm.userIds)
    },
    /** 编辑回显：已选用户不在候选里时按 id 批量补齐，避免只显示裸 ID */
    echoSelectedUsers(ids) {
      if (!Array.isArray(ids) || !ids.length) return
      const known = new Set(this.userOptions.map(item => item.id))
      const missing = ids.filter(id => !known.has(id))
      if (!missing.length) return
      userApi.getBatch(missing).then(res => {
        (res.data || []).forEach(user => {
          if (!this.userOptions.some(item => item.id === user.id)) this.userOptions.push(user)
        })
      }).catch(() => {})
    },
    splitIds(csv) {
      return csv ? String(csv).split(',').filter(Boolean) : []
    },
    /** 远程搜索用户候选 */
    remoteUserSearch(query) {
      this.userLoading = true
      userApi.page({ pageNum: 1, pageSize: 50, params: { userName: query || undefined } })
        .then(res => {
          const page = res.data || {}
          const records = page.records || []
          records.forEach(user => {
            if (!this.userOptions.some(item => item.id === user.id)) this.userOptions.push(user)
          })
        })
        .catch(() => {})
        .finally(() => { this.userLoading = false })
    },
    userLabel(user) {
      return user.account ? `${user.userName}（${user.account}）` : user.userName
    },
    /** 提交：数组转逗号串；非超管不带租户字段 */
    dialogBuildPayload(mode, formData) {
      const payload = { ...formData }
      payload.targetOrgIds = (formData.orgIds || []).join(',')
      payload.targetUserIds = (formData.userIds || []).join(',')
      const attachments = formData.attachmentIds
      payload.attachmentIds = Array.isArray(attachments)
        ? attachments.map(file => (file && typeof file === 'object' ? file.id : file)).filter(Boolean).join(',')
        : (attachments || '')
      delete payload.orgIds
      delete payload.userIds
      if (!this.isSuperAdmin) delete payload.tenantId
      return payload
    },
    displayNames(ids, options, labelKey) {
      if (!Array.isArray(ids) || !ids.length) return '全部可见'
      const names = ids.map(id => {
        const hit = (options || []).find(item => item.id === id)
        return hit ? hit[labelKey] : id
      })
      return names.join('、')
    },
    /** 树打平为节点列表，供查看态名称翻译 */
    flattenTree(nodes, result = []) {
      for (const node of nodes || []) {
        result.push(node)
        this.flattenTree(node.children, result)
      }
      return result
    }
  }
}
</script>

<style lang="scss" scoped>
.form-readonly {
  display: block;
  width: 100%;
  box-sizing: border-box;
  min-height: 32px;
  padding: 0 10px;
  border-radius: 4px;
  background: var(--color-fill-light, #f5f7fa);
  color: var(--color-text, #303133);
  line-height: 30px;
  word-break: break-all;
}
.pre-wrap {
  white-space: pre-wrap;
}
</style>
