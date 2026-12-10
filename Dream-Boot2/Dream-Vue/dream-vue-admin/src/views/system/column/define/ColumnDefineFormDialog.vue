<template>
  <BaseDialog
    :visible.sync="dialogVisible"
    :title="dialogTitle"
    :show-confirm="dialogMode !== DIALOG_MODES.VIEW"
    :cancel-text="dialogMode === DIALOG_MODES.VIEW ? BUTTON_TEXTS.CLOSE : BUTTON_TEXTS.CANCEL"
    :confirm-text="dialogConfirmText"
    :confirm-loading="dialogSubmitting"
    width="720px"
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
        <el-col v-for="field in dialogVisibleFields" :key="field.prop" :span="field.span || 12">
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
import { columnDefineApi } from '@/api/system'
import formDialogMixin from '@/mixins/formDialog'
import {
  DICT_KEYS,
  DIALOG_MODES,
  ENABLE_STATUS,
  COLUMN_SHOW_TYPES,
  COLUMN_ALIGNS,
  COLUMN_FIXED,
  COLUMN_FLAGS,
  COLUMN_MAX_WIDTH,
  COLUMN_SORTABLE,
  DEFAULT_SORT_NO,
  MUST_SHOW,
  YES_NO
} from '@/config'

const ALIGN_OPTIONS = [
  { label: '左', value: COLUMN_ALIGNS.LEFT },
  { label: '中', value: COLUMN_ALIGNS.CENTER },
  { label: '右', value: COLUMN_ALIGNS.RIGHT }
]

const FIXED_OPTIONS = [
  { label: '左', value: COLUMN_FIXED.LEFT },
  { label: '右', value: COLUMN_FIXED.RIGHT }
]

const FLAG_OPTIONS = [
  { label: '是', value: COLUMN_FLAGS.ON },
  { label: '否', value: COLUMN_FLAGS.OFF }
]

const CHANGE_CONFIRM_OPTIONS = [
  { label: '需要', value: COLUMN_FLAGS.ON },
  { label: '不需要', value: COLUMN_FLAGS.OFF }
]

const WIDTH_ATTRS = { min: 0, max: COLUMN_MAX_WIDTH, step: 1 }

/** 列定义新增/编辑/查看弹窗：字段定义留在本组件，通用流程交给 formDialog mixin */
export default {
  name: 'ColumnDefineFormDialog',
  dialogConfig: {
    entityName: '列定义',
    api: {
      add: columnDefineApi.add,
      update: columnDefineApi.update,
      detail: columnDefineApi.get
    },
    fields: [
      { prop: 'pageKey', label: '页面标识', required: true, placeholder: '如 sys:user' },
      { prop: 'columnName', label: '表字段名', required: true, placeholder: '如 user_name' },
      { prop: 'tableAlias', label: '表别名', placeholder: '多表联查填别名，如 u' },
      { prop: 'field', label: '别名', required: true, placeholder: '如 userName' },
      { prop: 'label', label: '列标题', required: true },
      {
        prop: 'mustShow', label: '必须展示', control: 'radio',
        dictCode: DICT_KEYS.YES_NO
      },
      {
        prop: 'defaultVisible', label: '默认显示', control: 'radio',
        dictCode: DICT_KEYS.YES_NO
      },
      { prop: 'width', label: '列宽(px)', control: 'number', attrs: WIDTH_ATTRS },
      { prop: 'minWidth', label: '最小列宽(px)', control: 'number', attrs: WIDTH_ATTRS },
      {
        prop: 'align', label: '对齐方式', control: 'select',
        options: ALIGN_OPTIONS, placeholder: '默认居中'
      },
      {
        prop: 'fixed', label: '固定列', control: 'select',
        options: FIXED_OPTIONS, placeholder: '不固定'
      },
      {
        prop: 'sortable', label: '可排序', control: 'radio',
        dictCode: DICT_KEYS.YES_NO
      },
      {
        prop: 'showType', label: '渲染方式', control: 'select',
        dictCode: DICT_KEYS.COLUMN_SHOW_TYPE, clearable: false
      },
      {
        prop: 'dictCode', label: '字典编码',
        visible: (mode, model) => model.showType === COLUMN_SHOW_TYPES.TAG,
        placeholder: '如 sys_enable_status，留空按原值渲染'
      },
      {
        prop: 'activeValue', label: '开启值',
        visible: (mode, model) => model.showType === COLUMN_SHOW_TYPES.SWITCH,
        placeholder: '如 0'
      },
      {
        prop: 'inactiveValue', label: '关闭值',
        visible: (mode, model) => model.showType === COLUMN_SHOW_TYPES.SWITCH,
        placeholder: '如 1'
      },
      {
        prop: 'changeConfirm', label: '变更确认', control: 'radio', options: CHANGE_CONFIRM_OPTIONS,
        visible: (mode, model) => model.showType === COLUMN_SHOW_TYPES.SWITCH
      },
      {
        prop: 'copyable', label: '可复制', control: 'radio', options: FLAG_OPTIONS,
        visible: (mode, model) => model.showType !== COLUMN_SHOW_TYPES.IMAGE
      },
      {
        prop: 'clickable', label: '可点击', control: 'radio', options: FLAG_OPTIONS,
        visible: (mode, model) => model.showType !== COLUMN_SHOW_TYPES.IMAGE
      },
      {
        prop: 'format', label: '值格式化',
        visible: (mode, model) => model.showType === COLUMN_SHOW_TYPES.TEXT,
        placeholder: 'YYYY-MM-DD HH:mm:ss 或 #,##0.00'
      },
      { prop: 'sortNo', label: '显示顺序', control: 'number' },
      {
        prop: 'status', label: '状态', control: 'radio',
        dictCode: DICT_KEYS.ENABLE_STATUS
      },
      { prop: 'remark', label: '备注', control: 'textarea', rows: 2, span: 24 }
    ]
  },
  mixins: [formDialogMixin],
  methods: {
    /** 新增列定义时沿用表结构默认值 */
    dialogDefaultForm() {
      return {
        mustShow: MUST_SHOW.NO,
        defaultVisible: YES_NO.YES,
        sortable: COLUMN_SORTABLE.UNSORTABLE,
        showType: COLUMN_SHOW_TYPES.TEXT,
        copyable: COLUMN_FLAGS.OFF,
        clickable: COLUMN_FLAGS.OFF,
        changeConfirm: COLUMN_FLAGS.OFF,
        status: ENABLE_STATUS.ENABLE,
        sortNo: DEFAULT_SORT_NO
      }
    }
  }
}
</script>
