<template>
  <!-- 字典管理：左侧字典树（类型 → 字典项），右侧内嵌基本信息表单 -->
  <div class="app-card list-page dict-page">
    <div class="dict-layout" :class="{ 'is-tree-collapsed': treeCollapsed }">
      <TreePanel
        ref="treePanel"
        :data="treeData"
        :loading="treeLoading"
        node-label="label"
        :filter-keys="['label', 'code']"
        title="字典分类"
        :show-all="false"
        show-refresh
        :selected-key.sync="selectedKey"
        :collapsed.sync="treeCollapsed"
        @node-click="handleNodeClick"
        @refresh="refreshTree"
      >
      </TreePanel>

      <section class="dict-main">
        <div v-if="formVisible" class="dict-panel">
          <div class="dict-panel__header">
            <div class="dict-panel__title-wrap">
              <span class="dict-panel__title">{{ panelTitle }}</span>
              <BaseTag
                v-if="dictForm.status"
                :dict-code="DICT_KEYS.ENABLE_STATUS"
                :value="dictForm.status"
              />
            </div>
            <div class="dict-panel__actions">
              <BaseButton v-bind="actionButtonProps" type="primary" icon="el-icon-check" :disabled="!formVisible || !canSave" :loading="saving" @click="submit">
                保存
              </BaseButton>
              <BaseButton
                v-bind="actionButtonProps"
                type="info"
                icon="el-icon-refresh-left"
                tip="放弃本次修改，恢复到打开时的数据"
                :disabled="!formVisible || isNew || !isDirty"
                @click="resetForm"
              >
                还原
              </BaseButton>
              <BaseButton
                v-bind="actionButtonProps"
                v-permission="PERMS.SYS.DICT.ADD"
                type="warning"
                icon="el-icon-folder-add"
                @click="startAddType"
              >
                新增类型
              </BaseButton>
              <BaseButton
                v-if="canAddItem"
                v-bind="actionButtonProps"
                v-permission="PERMS.SYS.DICT.ADD"
                type="success"
                icon="el-icon-plus"
                @click="startAddData"
              >
                新增字典
              </BaseButton>
              <BaseButton
                v-if="!isNew"
                v-bind="actionButtonProps"
                v-permission="PERMS.SYS.DICT.DELETE"
                type="danger"
                icon="el-icon-delete"
                @click="handleDelete"
              >
                删除
              </BaseButton>
            </div>
          </div>

          <div class="dict-panel__body">
            <BaseForm
              ref="form"
              :model="dictForm"
              :fields="formFields"
              :rules="formRules"
              label-width="110px"
              :gutter="24"
              :disabled="!canEdit"
            />
          </div>
        </div>

        <EmptyState v-else description="请选择左侧字典或字典项">
          <BaseButton v-permission="PERMS.SYS.DICT.ADD" type="primary" icon="el-icon-plus" width="auto" @click="startAddType">
            新增字典类型
          </BaseButton>
        </EmptyState>
      </section>
    </div>
  </div>
</template>

<script>
import { dictDataApi, dictTypeApi } from '@/api/system'
import { DICT_KEYS, ENABLE_STATUS, PERMS } from '@/config'
import { hasPermission } from '@/utils/permission'
import { normalizeDictColor } from '@/utils/dictColor'
import { ACTION_BUTTON_PRESETS } from '@/mixins/crudPage'

const NODE_TYPE = Object.freeze({
  TYPE: 'type',
  DATA: 'data'
})
const DEFAULT_SORT_NO = 0
/* 按钮宽度预设由 crudPageMixin 的 ACTION_BUTTON_PRESETS 统一提供 */

export default {
  name: 'SysDict',
  data() {
    return {
      actionButtonProps: ACTION_BUTTON_PRESETS.lg,
      treeData: [],
      treeLoading: false,
      treeCollapsed: false,
      selectedKey: '',
      selectedNode: null,
      formMode: '',
      isNew: true,
      dictForm: {},
      originalForm: null,
      saving: false
    }
  },
  computed: {
    formVisible() {
      return !!this.formMode
    },
    panelTitle() {
      if (this.formMode === NODE_TYPE.DATA) {
        return this.isNew ? '新增字典项' : '字典项基本信息'
      }
      return this.isNew ? '新增字典类型' : '字典类型基本信息'
    },
    formFields() {
      const fields = this.formMode === NODE_TYPE.TYPE
        ? [
          {
            prop: 'dictCode', label: '字典编码', span: 12,
            readonly: !this.isNew,
            placeholder: '如 sys_enable_status',
            tooltip: '全局唯一编码，业务通过它加载字典数据'
          },
          { prop: 'dictName', label: '字典名称', span: 12 },
          {
            prop: 'status', label: '是否启用', span: 12, type: 'dict',
            dictCode: DICT_KEYS.ENABLE_STATUS
          },
          { prop: 'remark', label: '备注', span: 24, type: 'textarea', rows: 2 }
        ]
        : [
        { prop: 'dictCode', label: '上级字典编码', span: 12, readonly: true },
        { prop: 'parentDictName', label: '上级字典名称', span: 12, readonly: true },
        { prop: 'dictValue', label: '字典值', span: 12 },
        { prop: 'dictLabel', label: '字典名称', span: 12 },
        { prop: 'sortNo', label: '显示顺序', span: 12, type: 'number' },
        {
          prop: 'dictStyle', label: '样式类型', span: 12, type: 'dict',
          dictCode: DICT_KEYS.BTN_TYPE,
          tooltip: '标签/按钮的语义样式，优先于自定义颜色'
        },
        {
          prop: 'dictColor', label: '标签颜色', span: 12, type: 'color',
          tooltip: '自定义标签底色，统一保存为 #RRGGBB'
        },
        {
          prop: 'status', label: '是否启用', span: 12, type: 'dict',
          dictCode: DICT_KEYS.ENABLE_STATUS
        },
        { prop: 'remark', label: '备注', span: 24, type: 'textarea', rows: 2 }
      ]
      // 修改过的字段用主题色标识
      return fields.map(field => ({
        ...field,
        itemClass: this.dirtyFields.includes(field.prop) ? 'is-changed' : ''
      }))
    },
    formRules() {
      if (this.formMode === NODE_TYPE.TYPE) {
        return {
          dictCode: [{ required: true, message: '请输入字典编码', trigger: 'blur' }],
          dictName: [{ required: true, message: '请输入字典名称', trigger: 'blur' }]
        }
      }
      return {
        dictValue: [{ required: true, message: '请输入字典值', trigger: 'blur' }],
        dictLabel: [{ required: true, message: '请输入字典名称', trigger: 'blur' }]
      }
    },
    currentTypeNode() {
      if (!this.selectedNode) return null
      if (this.selectedNode.nodeType === NODE_TYPE.TYPE) return this.selectedNode
      const code = this.dictForm.dictCode || (this.selectedNode.raw && this.selectedNode.raw.dictCode)
      return this.findTypeNodeByCode(code)
    },
    canAddItem() {
      return !this.isNew && !!this.currentTypeNode
    },
    /** 参与「是否修改」比较的字段（字典类型 / 字典项两套） */
    comparedFields() {
      return this.formMode === NODE_TYPE.TYPE
        ? ['dictCode', 'dictName', 'status', 'remark']
        : ['dictCode', 'parentDictName', 'dictValue', 'dictLabel', 'sortNo', 'dictStyle', 'dictColor', 'status', 'remark']
    },
    /** 相对初始快照被修改过的字段名集合 */
    dirtyFields() {
      if (!this.originalForm || !this.formMode || this.isNew) return []
      const norm = value => (value === null || value === undefined ? '' : String(value))
      return this.comparedFields.filter(field => norm(this.dictForm[field]) !== norm(this.originalForm[field]))
    },
    isDirty() {
      return this.dirtyFields.length > 0
    },
    /** 表单可否编辑：只看权限，避免「未修改 -> 禁用 -> 永远无法输入」的死锁 */
    canEdit() {
      return hasPermission(this.isNew ? PERMS.SYS.DICT.ADD : PERMS.SYS.DICT.EDIT)
    },
    canSave() {
      return this.canEdit && (this.isNew || this.isDirty)
    }
  },
  mounted() {
    this.loadData()
  },
  methods: {
    /** 一次加载全部类型与数据项，按 dictCode 组装树 */
    loadData(preferredKey = '') {
      this.treeLoading = true
      Promise.all([
        dictTypeApi.list({}).then(res => res.data || []).catch(() => []),
        dictDataApi.list({}).then(res => res.data || []).catch(() => [])
      ]).then(([types, rows]) => {
        const grouped = {}
        rows.forEach(item => {
          const code = item.dictCode || ''
          if (!grouped[code]) grouped[code] = []
          grouped[code].push(item)
        })
        this.treeData = types.map(type => ({
          id: type.id,
          label: type.dictName,
          code: type.dictCode,
          nodeType: NODE_TYPE.TYPE,
          raw: type,
          children: (grouped[type.dictCode] || [])
            .slice()
            .sort((a, b) => (a.sortNo || 0) - (b.sortNo || 0))
            .map(item => ({
              id: item.id,
              label: item.dictLabel,
              code: item.dictValue,
              nodeType: NODE_TYPE.DATA,
              raw: item
            }))
        }))
        this.resolveSelection(preferredKey)
      }).finally(() => {
        this.treeLoading = false
      })
    },
    refreshTree() {
      this.loadData(this.selectedKey)
    },
    resolveSelection(preferredKey) {
      const target = this.findNode(this.treeData, preferredKey || this.selectedKey) || this.treeData[0]
      if (target) this.selectNode(target)
      else this.clearForm()
    },
    findNode(nodes, key) {
      if (!key) return null
      for (const node of nodes || []) {
        if (node.id === key) return node
        const found = this.findNode(node.children, key)
        if (found) return found
      }
      return null
    },
    findTypeNodeByCode(code) {
      return this.treeData.find(node => node.code === code) || null
    },
    handleNodeClick(node) {
      this.selectNode(node)
    },
    selectNode(node) {
      this.selectedKey = node.id
      this.selectedNode = node
      this.isNew = false
      this.formMode = node.nodeType
      if (node.nodeType === NODE_TYPE.DATA) {
        const parentType = this.parentTypeOf(node)
        this.dictForm = {
          ...node.raw,
          dictColor: normalizeDictColor(node.raw.dictColor),
          parentDictName: parentType && parentType.raw ? parentType.raw.dictName : ''
        }
      } else {
        this.dictForm = { ...node.raw }
      }
      this.syncOriginal()
      this.clearValidate()
    },
    /** 字典项所属的字典类型节点 */
    parentTypeOf(node) {
      return node && node.nodeType === NODE_TYPE.DATA
        ? this.findTypeNodeByCode(node.raw && node.raw.dictCode)
        : null
    },
    clearForm() {
      this.selectedKey = ''
      this.selectedNode = null
      this.formMode = ''
      this.isNew = true
      this.dictForm = {}
      this.originalForm = null
    },
    startAddType() {
      this.selectedKey = ''
      this.selectedNode = null
      this.formMode = NODE_TYPE.TYPE
      this.isNew = true
      this.dictForm = {
        dictCode: '',
        dictName: '',
        status: ENABLE_STATUS.ENABLE,
        remark: ''
      }
      this.syncOriginal()
      this.clearValidate()
    },
    startAddData() {
      const typeNode = this.currentTypeNode
      if (!typeNode) {
        this.$message.warning('请先选择字典类型')
        return
      }
      this.selectedKey = typeNode.id
      this.selectedNode = typeNode
      this.formMode = NODE_TYPE.DATA
      this.isNew = true
      this.dictForm = {
        dictCode: typeNode.code,
        parentDictName: typeNode.raw ? typeNode.raw.dictName : '',
        dictValue: '',
        dictLabel: '',
        sortNo: DEFAULT_SORT_NO,
        dictStyle: '',
        dictColor: '',
        status: ENABLE_STATUS.ENABLE,
        remark: ''
      }
      this.syncOriginal()
      this.clearValidate()
    },
    clearValidate() {
      this.$nextTick(() => {
        this.$refs.form && this.$refs.form.clearValidate()
      })
    },
    /**
     * 记录表单初始快照：延后到下一帧，等 el-input-number 等控件完成值规范化后再取，
     * 避免「打开即被判为已修改」（如 lng/lat 字符串转数字）。
     */
    syncOriginal() {
      this.originalForm = null
      this.$nextTick(() => {
        this.originalForm = { ...this.dictForm }
      })
    },
    /** 还原：放弃本次未保存的修改，恢复到打开/上次保存时的数据 */
    resetForm() {
      if (!this.originalForm || this.isNew) return
      this.dictForm = { ...this.originalForm }
      this.clearValidate()
      this.$message.info('已还原到修改前的数据')
    },
    submit() {
      const form = this.$refs.form
      if (!form) return
      form.validate(valid => {
        if (!valid) return
        const mode = this.formMode
        const isNew = this.isNew
        const payload = { ...this.dictForm }
        delete payload.parentDictName
        if (mode === NODE_TYPE.DATA) {
          payload.dictColor = normalizeDictColor(payload.dictColor) || null
          payload.dictStyle = payload.dictStyle || null
        }
        const request = mode === NODE_TYPE.TYPE
          ? (isNew ? dictTypeApi.add(payload) : dictTypeApi.update(payload))
          : (isNew ? dictDataApi.add(payload) : dictDataApi.update(payload))
        this.saving = true
        request.then(res => {
          const saved = res.data || {}
          const key = saved.id || payload.id || this.selectedKey
          if (mode === NODE_TYPE.DATA) this.refreshDictCache(payload.dictCode)
          this.$message.success('保存成功')
          this.isNew = false
          this.loadData(key)
        }).catch(() => {}).finally(() => {
          this.saving = false
        })
      })
    },
    handleDelete() {
      const mode = this.formMode
      const row = this.dictForm
      if (!row || !row.id) return
      const name = mode === NODE_TYPE.TYPE ? row.dictName : row.dictLabel
      const parentType = this.currentTypeNode
      this.$confirm(`确定删除「${name}」吗？`, '提示', { type: 'warning' }).then(() => {
        const request = mode === NODE_TYPE.TYPE ? dictTypeApi.delete(row.id) : dictDataApi.delete(row.id)
        return request.then(() => {
          if (mode === NODE_TYPE.DATA) {
            this.refreshDictCache(row.dictCode)
            this.loadData(parentType ? parentType.id : '')
          } else {
            this.clearDictCache(row.dictCode)
            this.loadData('')
          }
          this.$message.success('删除成功')
        })
      }).catch(() => {})
    },
    refreshDictCache(dictCode) {
      if (dictCode) this.$store.dispatch('dict/refreshDict', dictCode)
    },
    clearDictCache(dictCode) {
      if (dictCode) this.$store.dispatch('dict/clearDict', dictCode)
    }
  }
}
</script>

<style lang="scss" scoped>
.dict-layout {
  display: flex;
  flex: 1;
  min-height: 0;
  gap: 12px;
  transition: gap 0.28s ease;

  &.is-tree-collapsed { gap: 0; }
  @media (prefers-reduced-motion: reduce) { transition: none; }
}

.dict-main {
  display: flex;
  flex: 1;
  min-width: 0;
  min-height: 0;
}

.dict-panel {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-height: 0;
  padding: 18px 24px 24px;
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-base);
  background: var(--color-card-bg);
  box-shadow: var(--shadow-card);
  overflow: hidden;
}

.dict-panel__header {
  display: flex;
  flex: none;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 16px;
  margin-bottom: 20px;
  border-bottom: 1px solid var(--color-border-light);
}

.dict-panel__title-wrap {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.dict-panel__title {
  color: var(--color-text);
  font-size: 16px;
  font-weight: 600;
}

.dict-panel__actions {
  display: flex;
  flex: none;
  align-items: center;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 8px;
}

.dict-panel__body {
  flex: 1;
  min-height: 0;
  padding-right: 10px;
  overflow-y: auto;
  overflow-x: hidden;
  scrollbar-gutter: stable;

  /* 已修改未保存的字段：标签与控件值跟随主题色，保存前一眼可见 */
  ::v-deep .el-form-item.is-changed {
    > .el-form-item__label {
      color: var(--el-color-primary, #409eff);
    }
    .el-input__inner,
    .el-textarea__inner {
      color: var(--el-color-primary, #409eff);
    }
  }
}

.danger-text {
  color: var(--el-color-danger, #f56c6c);
}
</style>
