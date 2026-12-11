<template>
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
              @change="value => handleFieldChange(field, value)"
            />
          </el-form-item>
        </el-col>
      </el-row>
    </el-form>
  </BaseDialog>
</template>

<script>
// 角色业务弹窗：只声明字段和默认值，打开、校验、提交统一交给 formDialogMixin。
import { roleApi, tenantApi } from '@/api/system'
import formDialogMixin from '@/mixins/formDialog'
import { DICT_KEYS, DIALOG_MODES, ENABLE_STATUS, ROLE_CODES } from '@/config'

const DEFAULT_SORT_NO = 0
const DEFAULT_DATA_SCOPE = 'ALL'
const BUILTIN_ROLE_CODES = [ROLE_CODES.SUPER_ADMIN, ROLE_CODES.ADMIN]
const isBuiltinRole = form => BUILTIN_ROLE_CODES.indexOf(form && form.roleCode) >= 0

const ROLE_FIELDS = [
  {
    prop: 'roleCode', label: '角色编码', span: 24, required: true,
    placeholder: '请输入角色编码',
    editable: mode => mode === DIALOG_MODES.ADD
  },
  {
    prop: 'roleName', label: '角色名称', span: 24, required: true,
    placeholder: '请输入角色名称'
  },
  { prop: 'sortNo', label: '显示顺序', span: 24, control: 'number' },
  {
    prop: 'status', label: '状态', span: 24, control: 'radio',
    dictCode: DICT_KEYS.ENABLE_STATUS
  },
  {
    prop: 'dataScope', label: '数据范围', span: 24,
    dictCode: DICT_KEYS.DATA_SCOPE,
    tooltip: '内置管理员角色的范围固定为全部数据，无需配置',
    editable: (mode, form) => !isBuiltinRole(form)
  },
  { prop: 'remark', label: '备注', span: 24, control: 'textarea' }
]

export default {
  name: 'RoleFormDialog',
  dialogConfig: {
    entityName: '角色',
    api: {
      add: roleApi.add,
      update: roleApi.update,
      detail: roleApi.get
    },
    fields: ROLE_FIELDS
  },
  mixins: [formDialogMixin],
  props: {
    /** 列表当前租户筛选：超管新增角色时按筛选值预填，未筛选则留空由用户选择 */
    defaultTenantId: { type: String, default: '' }
  },
  data() {
    return {
      /** 平台超管新增角色时的租户候选 */
      tenantOptions: []
    }
  },
  computed: {
    isSuperAdmin() {
      return !!this.$store.getters.superAdmin
    },
    /** 超管可新增/修改角色编码和所属租户；普通用户只按当前租户上下文创建 */
    dialogFields() {
      if (!this.isSuperAdmin) return ROLE_FIELDS
      const fields = ROLE_FIELDS.map(field => field.prop === 'roleCode'
        ? { ...field, editable: mode => mode === DIALOG_MODES.ADD || mode === DIALOG_MODES.EDIT }
        : field)
      return [
        {
          prop: 'tenantId', label: '所属租户', span: 24, control: 'select', required: true,
          placeholder: '请选择租户',
          editable: mode => mode === DIALOG_MODES.ADD || mode === DIALOG_MODES.EDIT,
          options: this.tenantOptions
        },
        ...fields
      ]
    }
  },
  methods: {
    /** 新增角色时补默认启用状态、排序和数据范围；超管按当前租户筛选值归属 */
    dialogDefaultForm() {
      const form = {
        status: ENABLE_STATUS.ENABLE,
        sortNo: DEFAULT_SORT_NO,
        dataScope: DEFAULT_DATA_SCOPE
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
