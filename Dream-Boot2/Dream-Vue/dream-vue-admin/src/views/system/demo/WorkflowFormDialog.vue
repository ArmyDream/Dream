<template>
  <BaseDialog
    :visible.sync="dialogVisible"
    :title="dialogTitle"
    :show-confirm="dialogMode !== DIALOG_MODES.VIEW"
    :cancel-text="dialogMode === DIALOG_MODES.VIEW ? BUTTON_TEXTS.CLOSE : BUTTON_TEXTS.CANCEL"
    :confirm-text="dialogConfirmText"
    :confirm-loading="dialogSubmitting"
    width="620px"
    @confirm="dialogValidate"
  >
    <el-form
      ref="form"
      :model="dialogForm"
      :rules="dialogRules"
      label-width="96px"
      :class="{ 'form-view': dialogMode === DIALOG_MODES.VIEW }"
    >
      <el-row :gutter="16">
        <el-col v-for="field in dialogVisibleFields" :key="field.prop" :span="24">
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
import formDialogMixin from '@/mixins/formDialog'
import { DIALOG_MODES } from '@/config'

const AUDIT_MODES = [DIALOG_MODES.AUDIT, DIALOG_MODES.APPROVE, DIALOG_MODES.VIEW]
const APPROVE_MODES = [DIALOG_MODES.APPROVE, DIALOG_MODES.VIEW]
const APPROVE_OPTIONS = [
  { label: '通过', value: 'PASS' },
  { label: '驳回', value: 'REJECT' }
]
/** 组件测试固定记录：详情接口按 id 返回本地副本 */
export const WORKFLOW_DEMO_RECORD = {
  id: 'WF-DEMO-001',
  name: '合同付款申请',
  code: 'PAY-2026-001',
  amount: 12800,
  auditOpinion: '',
  approveResult: '',
  approveOpinion: ''
}

/** 本地模拟异步提交：只打印载荷，不请求后端、不写数据库 */
function mockSubmit(action, delay = 300) {
  return payload => new Promise(resolve => {
    setTimeout(() => {
      console.info(`[WorkflowDemo] ${action}`, payload)
      resolve()
    }, delay)
  })
}

export default {
  name: 'WorkflowFormDialog',
  dialogConfig: {
    entityName: '付款申请',
    api: {
      add: mockSubmit('新增'),
      update: mockSubmit('编辑'),
      detail: id => Promise.resolve({ data: { ...WORKFLOW_DEMO_RECORD, id } })
    },
    modeConfig: {
      [DIALOG_MODES.AUDIT]: {
        title: '付款申请审核',
        confirmText: '提交审核',
        successMessage: '审核成功（本地 Demo）',
        submit: mockSubmit('审核')
      },
      [DIALOG_MODES.APPROVE]: {
        title: '付款申请审批',
        confirmText: '提交审批',
        successMessage: '审批成功（本地 Demo）',
        submit: mockSubmit('审批')
      }
    },
    fields: [
      {
        prop: 'name', label: '申请名称', required: true,
        placeholder: '请输入申请名称'
      },
      {
        prop: 'code', label: '申请编码', required: true,
        placeholder: '请输入申请编码',
        editable: mode => mode === DIALOG_MODES.ADD
      },
      { prop: 'amount', label: '申请金额', control: 'number' },
      {
        prop: 'auditOpinion', label: '审核意见', control: 'textarea', required: true,
        placeholder: '请输入审核意见',
        visible: mode => AUDIT_MODES.includes(mode),
        editable: mode => mode === DIALOG_MODES.AUDIT
      },
      {
        prop: 'approveResult', label: '审批结果', control: 'radio',
        options: APPROVE_OPTIONS, required: true,
        visible: mode => APPROVE_MODES.includes(mode),
        editable: mode => mode === DIALOG_MODES.APPROVE
      },
      {
        prop: 'approveOpinion', label: '审批意见', control: 'textarea', required: true,
        placeholder: '请输入审批意见',
        visible: mode => APPROVE_MODES.includes(mode),
        editable: mode => mode === DIALOG_MODES.APPROVE
      }
    ]
  },
  mixins: [formDialogMixin],
  methods: {
    dialogDefaultForm() {
      return { name: '', code: '', amount: 0 }
    },
    /** 工作流只提交当前动作所需字段，基础资料仍以 id 定位 */
    dialogBuildPayload(mode, formData) {
      if (mode === DIALOG_MODES.AUDIT) {
        return { id: formData.id, auditOpinion: formData.auditOpinion }
      }
      if (mode === DIALOG_MODES.APPROVE) {
        return {
          id: formData.id,
          approveResult: formData.approveResult,
          approveOpinion: formData.approveOpinion
        }
      }
      return formData
    }
  }
}
</script>
