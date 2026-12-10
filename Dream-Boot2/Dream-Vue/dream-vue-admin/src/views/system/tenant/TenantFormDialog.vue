<template>
  <!-- 租户新增/编辑/查看弹窗：保留编辑态租户编码只读规则，通用流程交给 formDialog mixin -->
  <BaseDialog
    :visible.sync="dialogVisible"
    :title="dialogTitle"
    :show-confirm="dialogMode !== DIALOG_MODES.VIEW"
    :cancel-text="dialogMode === DIALOG_MODES.VIEW ? BUTTON_TEXTS.CLOSE : BUTTON_TEXTS.CANCEL"
    :confirm-text="dialogConfirmText"
    :confirm-loading="dialogSubmitting"
    width="600px"
    @confirm="dialogValidate"
  >
    <el-form
      ref="form"
      :model="dialogForm"
      :rules="dialogRules"
      label-width="100px"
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
import { tenantApi } from '@/api/system'
import formDialogMixin from '@/mixins/formDialog'
import { DICT_KEYS, DIALOG_MODES, ENABLE_STATUS, TENANT_TYPES } from '@/config'

/** 新增租户默认类型 */
const DEFAULT_TENANT_TYPE = TENANT_TYPES.ENTERPRISE

export default {
  name: 'TenantFormDialog',
  dialogConfig: {
    entityName: '租户',
    api: {
      add: tenantApi.add,
      update: tenantApi.update,
      detail: tenantApi.get
    },
    fields: [
      {
        prop: 'tenantCode', label: '租户编码', span: 12, required: true,
        placeholder: '请输入租户编码',
        editable: mode => mode === DIALOG_MODES.ADD
      },
      { prop: 'tenantName', label: '租户名称', span: 12, required: true, placeholder: '请输入租户名称' },
      { prop: 'shortName', label: '简称', span: 12 },
      {
        prop: 'tenantType', label: '租户类型', span: 12, control: 'select',
        options: [
          { label: '企业', value: TENANT_TYPES.ENTERPRISE },
          { label: '个人', value: TENANT_TYPES.PERSONAL },
          { label: '服务商', value: TENANT_TYPES.PROVIDER }
        ]
      },
      { prop: 'contactName', label: '联系人', span: 12 },
      { prop: 'contactPhone', label: '联系电话', span: 12 },
      { prop: 'contactEmail', label: '联系邮箱', span: 12 },
      { prop: 'expireTime', label: '过期时间', span: 12, control: 'datetime', placeholder: '不选为永久' },
      { prop: 'address', label: '地址' },
      { prop: 'status', label: '状态', span: 12, control: 'radio', dictCode: DICT_KEYS.ENABLE_STATUS },
      { prop: 'remark', label: '备注', control: 'textarea' }
    ]
  },
  mixins: [formDialogMixin],
  methods: {
    /** 新增租户默认启用、企业类型且永久有效 */
    dialogDefaultForm() {
      return {
        status: ENABLE_STATUS.ENABLE,
        tenantType: DEFAULT_TENANT_TYPE,
        expireTime: null
      }
    }
  }
}
</script>
