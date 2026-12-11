<template>
  <!-- 岗位新增/编辑/查看弹窗：字段能力由 dialogConfig 声明，流程交给 formDialog mixin -->
  <BaseDialog
    :visible.sync="dialogVisible"
    :title="dialogTitle"
    :show-confirm="dialogMode !== DIALOG_MODES.VIEW"
    :cancel-text="dialogMode === DIALOG_MODES.VIEW ? BUTTON_TEXTS.CLOSE : BUTTON_TEXTS.CANCEL"
    :confirm-text="dialogConfirmText"
    :confirm-loading="dialogSubmitting"
    width="500px"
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
        <el-col v-for="field in dialogVisibleFields" :key="field.prop" :span="field.span || 24">
          <el-form-item :label="field.label" :prop="field.prop">
            <FormField
              v-model="dialogForm[field.prop]"
              :field="field"
              :editable="dialogEditable(field.prop)"
            />
          </el-form-item>
        </el-col>
      </el-row>
    </el-form>
  </BaseDialog>
</template>

<script>
// 岗位业务弹窗：保留原有字段与编辑态编码只读规则，通用打开、校验、提交交给 formDialog mixin。
import { postApi, tenantApi } from '@/api/system'
import formDialogMixin from '@/mixins/formDialog'
import { DICT_KEYS, DIALOG_MODES, ENABLE_STATUS } from '@/config'

/** 新增岗位默认排序 */
const DEFAULT_SORT_NO = 0

const POST_FIELDS = [
  {
    prop: 'postCode', label: '岗位编码', required: true,
    placeholder: '请输入岗位编码',
    editable: mode => mode === DIALOG_MODES.ADD
  },
  { prop: 'postName', label: '岗位名称', required: true, placeholder: '请输入岗位名称' },
  { prop: 'sortNo', label: '显示顺序', control: 'number' },
  { prop: 'status', label: '状态', control: 'radio', dictCode: DICT_KEYS.ENABLE_STATUS },
  { prop: 'remark', label: '备注', control: 'textarea' }
]

export default {
  name: 'PostFormDialog',
  dialogConfig: {
    entityName: '岗位',
    api: {
      add: postApi.add,
      update: postApi.update,
      detail: postApi.get
    },
    fields: POST_FIELDS
  },
  mixins: [formDialogMixin],
  props: {
    /** 列表当前租户筛选：超管新增岗位时按筛选值预填，未筛选则留空由用户选择 */
    defaultTenantId: { type: String, default: '' }
  },
  data() {
    return {
      /** 平台超管新增岗位时的租户候选 */
      tenantOptions: []
    }
  },
  computed: {
    isSuperAdmin() {
      return !!this.$store.getters.superAdmin
    },
    /** 超管可新增/修改岗位编码和所属租户；普通用户只按当前租户上下文创建 */
    dialogFields() {
      if (!this.isSuperAdmin) return POST_FIELDS
      const fields = POST_FIELDS.map(field => field.prop === 'postCode'
        ? { ...field, editable: mode => mode === DIALOG_MODES.ADD || mode === DIALOG_MODES.EDIT }
        : field)
      return [
        {
          prop: 'tenantId', label: '所属租户', control: 'select', required: true,
          placeholder: '请选择租户',
          editable: mode => mode === DIALOG_MODES.ADD || mode === DIALOG_MODES.EDIT,
          options: this.tenantOptions
        },
        ...fields
      ]
    }
  },
  methods: {
    /** 新增岗位默认启用并排在首位；超管按当前租户筛选值归属 */
    dialogDefaultForm() {
      const form = {
        status: ENABLE_STATUS.ENABLE,
        sortNo: DEFAULT_SORT_NO
      }
      if (this.isSuperAdmin && this.defaultTenantId) form.tenantId = this.defaultTenantId
      return form
    },
    /** 超管新增/编辑时可选所属租户，查看时只读展示 */
    dialogAfterOpen(form, mode) {
      if (!this.isSuperAdmin) return
      this.loadTenantOptions(form, mode)
    },
    loadTenantOptions(form, mode) {
      const applyDefault = () => {
        if (mode === DIALOG_MODES.ADD && !form.tenantId && this.defaultTenantId) {
          this.$set(form, 'tenantId', this.defaultTenantId)
        }
      }
      if (this.tenantOptions.length) {
        applyDefault()
        return
      }
      tenantApi.list({ status: ENABLE_STATUS.ENABLE }).then(res => {
        this.tenantOptions = (res.data || []).map(item => ({
          value: item.id,
          label: item.tenantCode
            ? `${item.tenantName}（${item.tenantCode}）`
            : item.tenantName
        }))
        applyDefault()
      }).catch(() => {})
    }
  }
}
</script>
