<template>
  <!-- 行政区划：左侧懒加载区划树，右侧内嵌基本信息表单 -->
  <div class="app-card list-page area-page">
    <div class="area-layout" :class="{ 'is-tree-collapsed': treeCollapsed }">
      <TreePanel
        :key="treeVersion"
        ref="treePanel"
        :data="treeData"
        node-label="label"
        :filter-keys="['label', 'code']"
        title="行政区划"
        :show-all="false"
        :default-expand-all="false"
        show-refresh
        lazy
        leaf-key="leaf"
        :load="loadTree"
        :selected-key.sync="selectedKey"
        :collapsed.sync="treeCollapsed"
        @node-click="handleNodeClick"
        @refresh="refreshTree"
      >
      </TreePanel>

      <section class="area-main">
        <div v-if="formVisible" class="area-panel">
          <div class="area-panel__header">
            <div class="area-panel__title-wrap">
              <span class="area-panel__title">{{ panelTitle }}</span>
              <BaseTag
                v-if="areaForm.status"
                :dict-code="DICT_KEYS.ENABLE_STATUS"
                :value="areaForm.status"
              />
            </div>
            <div class="area-panel__actions">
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
                v-permission="PERMS.SYS.AREA.ADD"
                type="warning"
                icon="el-icon-folder-add"
                @click="startAddRoot"
              >
                新增根级
              </BaseButton>
              <BaseButton
                v-if="canAddChild"
                v-bind="actionButtonProps"
                v-permission="PERMS.SYS.AREA.ADD"
                type="success"
                icon="el-icon-plus"
                @click="startAddChild"
              >
                新增下级
              </BaseButton>
              <BaseButton
                v-if="!isNew"
                v-bind="actionButtonProps"
                v-permission="PERMS.SYS.AREA.DELETE"
                type="danger"
                icon="el-icon-delete"
                @click="handleDelete"
              >
                删除
              </BaseButton>
            </div>
          </div>

          <div class="area-panel__body">
            <BaseForm
              ref="form"
              :model="areaForm"
              :fields="formFields"
              :rules="formRules"
              label-width="100px"
              :gutter="24"
              :disabled="!canEdit"
            />
          </div>
        </div>

        <EmptyState v-else description="请选择左侧行政区划">
          <BaseButton v-permission="PERMS.SYS.AREA.ADD" type="primary" icon="el-icon-plus" width="auto" @click="startAddRoot">
            新增根区划
          </BaseButton>
        </EmptyState>
      </section>
    </div>
  </div>
</template>

<script>
import { areaApi } from '@/api/system'
import { AREA_LEVELS, DICT_KEYS, ENABLE_STATUS, PERMS } from '@/config'
import { hasPermission } from '@/utils/permission'
import { ACTION_BUTTON_PRESETS } from '@/mixins/crudPage'

const ROOT_PARENT_CODE = '0'
const DEFAULT_SORT_NO = 0
const FORM_MODE = Object.freeze({ ADD: 'add', EDIT: 'edit' })
/* 按钮宽度预设由 crudPageMixin 的 ACTION_BUTTON_PRESETS 统一提供 */
const NEXT_LEVEL = Object.freeze({
  [AREA_LEVELS.PROVINCE]: AREA_LEVELS.CITY,
  [AREA_LEVELS.CITY]: AREA_LEVELS.COUNTY,
  [AREA_LEVELS.COUNTY]: AREA_LEVELS.TOWN,
  [AREA_LEVELS.TOWN]: AREA_LEVELS.VILLAGE
})

export default {
  name: 'SysArea',
  data() {
    return {
      actionButtonProps: ACTION_BUTTON_PRESETS.lg,
      treeVersion: 0,
      treeData: [],
      treeCollapsed: false,
      selectedKey: '',
      selectedNode: null,
      formMode: '',
      isNew: true,
      areaForm: {},
      originalForm: null,
      saving: false
    }
  },
  computed: {
    formVisible() {
      return !!this.formMode
    },
    panelTitle() {
      if (!this.isNew) return '行政区划基本信息'
      return this.areaForm.parentCode === ROOT_PARENT_CODE ? '新增根区划' : '新增下级区划'
    },
    canAddChild() {
      return !this.isNew && !!this.selectedNode
        && this.selectedNode.areaLevel !== AREA_LEVELS.VILLAGE
    },
    /** 参与「是否修改」比较的字段 */
    comparedFields() {
      return ['areaCode', 'parentCode', 'shortCode', 'shortParentCode', 'areaName', 'shortName', 'alias', 'areaLevel', 'pinyin', 'jianPin', 'firstLetter', 'isDirect', 'cityCode', 'zipCode', 'lng', 'lat', 'mergerName', 'sortNo', 'status', 'remark']
    },
    /** 相对初始快照被修改过的字段名集合 */
    dirtyFields() {
      if (!this.originalForm || !this.formMode || this.isNew) return []
      const norm = value => (value === null || value === undefined ? '' : String(value))
      return this.comparedFields.filter(field => norm(this.areaForm[field]) !== norm(this.originalForm[field]))
    },
    isDirty() {
      return this.dirtyFields.length > 0
    },
    /** 表单可否编辑：只看权限，避免「未修改 -> 禁用 -> 永远无法输入」的死锁 */
    canEdit() {
      return hasPermission(this.isNew ? PERMS.SYS.AREA.ADD : PERMS.SYS.AREA.EDIT)
    },
    canSave() {
      return this.canEdit && (this.isNew || this.isDirty)
    },
    formFields() {
      const fields = [
        {
          prop: 'areaCode', label: '区划代码', span: 12, required: true,
          readonly: !this.isNew,
          placeholder: '如 110000',
          tooltip: '6/9/12 位纯数字补0完整码，存在下级时不可修改'
        },
        {
          prop: 'parentCode', label: '上级区划', span: 24, required: true, type: 'tree-select',
          lazy: true, load: this.loadParentOptions, labelResolver: this.resolveAreaLabel,
          nodeKey: 'areaCode', labelKey: 'label', childrenKey: 'children',
          placeholder: '不选表示根区划',
          tooltip: '从区划树中选择上级；清空表示根区划'
        },
        { prop: 'shortCode', label: '简码', span: 12, readonly: true, tooltip: '由区划代码自动去尾 0 计算' },
        { prop: 'shortParentCode', label: '上级简码', span: 12, readonly: true, tooltip: '由上级代码自动去尾 0 计算' },
        { prop: 'areaName', label: '名称', span: 12, required: true },
        { prop: 'shortName', label: '简称', span: 12 },
        { prop: 'alias', label: '别称', span: 12, placeholder: '如 京/鄂/川,蜀' },
        {
          prop: 'areaLevel', label: '级别', span: 12, type: 'dict', required: true,
          dictCode: DICT_KEYS.AREA_LEVEL,
          tooltip: '1省 / 2市 / 3区县 / 4乡镇 / 5村'
        },
        { prop: 'pinyin', label: '全拼', span: 12, placeholder: '如 beijing' },
        { prop: 'jianPin', label: '简拼', span: 12, placeholder: '如 bj' },
        { prop: 'firstLetter', label: '首字母', span: 12, placeholder: '如 B' },
        {
          prop: 'isDirect', label: '是否直辖', span: 12, type: 'dict',
          dictCode: DICT_KEYS.YES_NO,
          tooltip: '直辖市、省直辖县级行政单位标记为是'
        },
        { prop: 'cityCode', label: '区号', span: 12 },
        { prop: 'zipCode', label: '邮编', span: 12 },
        {
          prop: 'lng', label: '经度', span: 12, type: 'number',
          min: -180, max: 180, precision: 6, attrs: { step: 0.000001 },
          tooltip: '中心点经度，WGS84 坐标系'
        },
        {
          prop: 'lat', label: '纬度', span: 12, type: 'number',
          min: -90, max: 90, precision: 6, attrs: { step: 0.000001 },
          tooltip: '中心点纬度，WGS84 坐标系'
        },
        { prop: 'mergerName', label: '全路径', span: 24, placeholder: '如 北京,北京市,东城区', tooltip: '从上级到当前的合并名称路径' },
        { prop: 'sortNo', label: '显示顺序', span: 12, type: 'number' },
        {
          prop: 'status', label: '状态', span: 12, type: 'dict',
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
      return {
        areaCode: [{ required: true, message: '请输入区划代码', trigger: 'blur' }],
        areaName: [{ required: true, message: '请输入名称', trigger: 'blur' }],
        areaLevel: [{ required: true, message: '请选择级别', trigger: 'blur' }]
      }
    }
  },
  watch: {
    'areaForm.parentCode'(value) {
      if (this.formMode && (value === null || value === undefined || value === '')) {
        this.$set(this.areaForm, 'parentCode', ROOT_PARENT_CODE)
      }
    }
  },
  methods: {
    /** 懒加载：根节点查 parentCode=0，其余按当前节点 areaCode 查下级 */
    loadTree(node, resolve) {
      const parentCode = node.level === 0
        ? ROOT_PARENT_CODE
        : (node.data && node.data.areaCode)
      if (!parentCode) {
        resolve([])
        return
      }
      areaApi.list({ parentCode }).then(res => {
        const nodes = (res.data || []).map(this.toTreeNode)
        resolve(nodes)
        // 根节点加载完成后，首次打开默认展示第一条（右侧表单不再空白）
        if (node.level === 0 && !this.selectedKey && nodes.length) {
          this.$nextTick(() => this.handleNodeClick(nodes[0]))
        }
      }).catch(() => resolve([]))
    },
    toTreeNode(item) {
      return {
        ...item,
        id: item.id,
        label: item.areaName,
        code: item.areaCode,
        leaf: item.areaLevel === AREA_LEVELS.VILLAGE,
        raw: item
      }
    },
    loadParentOptions(node, resolve) {
      const parentCode = node.level === 0
        ? ROOT_PARENT_CODE
        : (node.data && node.data.areaCode)
      if (!parentCode) {
        resolve([])
        return
      }
      areaApi.list({ parentCode }).then(res => {
        resolve((res.data || []).map(item => ({
          ...item,
          label: item.areaName,
          leaf: item.areaLevel === AREA_LEVELS.VILLAGE
        })))
      }).catch(() => resolve([]))
    },
    resolveAreaLabel(areaCode) {
      if (!areaCode || areaCode === ROOT_PARENT_CODE) return Promise.resolve('根区划')
      return areaApi.list({ areaCode }).then(res => {
        const hit = (res.data || [])[0]
        return hit ? hit.areaName : areaCode
      })
    },
    handleNodeClick(node) {
      this.selectedKey = node.id
      this.selectedNode = node
      this.formMode = FORM_MODE.EDIT
      this.isNew = false
      this.areaForm = { ...node.raw }
      this.syncOriginal()
      this.clearValidate()
    },
    startAddRoot() {
      this.selectedKey = ''
      this.selectedNode = null
      this.formMode = FORM_MODE.ADD
      this.isNew = true
      this.areaForm = this.emptyForm(ROOT_PARENT_CODE, AREA_LEVELS.PROVINCE)
      this.syncOriginal()
      this.clearValidate()
    },
    startAddChild() {
      const parent = this.selectedNode
      if (!parent) return
      this.selectedKey = parent.id
      this.formMode = FORM_MODE.ADD
      this.isNew = true
      this.areaForm = this.emptyForm(
        parent.areaCode,
        NEXT_LEVEL[parent.areaLevel] || parent.areaLevel
      )
      this.syncOriginal()
      this.clearValidate()
    },
    emptyForm(parentCode, areaLevel) {
      return {
        areaCode: '',
        parentCode,
        areaName: '',
        shortName: '',
        areaLevel,
        isDirect: '0',
        pinyin: '',
        cityCode: '',
        zipCode: '',
        sortNo: DEFAULT_SORT_NO,
        status: ENABLE_STATUS.ENABLE,
        remark: ''
      }
    },
    clearForm() {
      this.selectedKey = ''
      this.selectedNode = null
      this.formMode = ''
      this.isNew = true
      this.areaForm = {}
      this.originalForm = null
    },
    clearValidate() {
      this.$nextTick(() => {
        this.$refs.form && this.$refs.form.clearValidate()
      })
    },
    /**
     * 记录表单初始快照：延后到下一帧，等 el-input-number 对 lng/lat 等数值字段
     * 完成精度/类型规范化（字符串转数字）后再取，避免打开即被判为「已修改」。
     */
    syncOriginal() {
      this.originalForm = null
      this.$nextTick(() => {
        this.originalForm = { ...this.areaForm }
      })
    },
    /** 还原：放弃本次未保存的修改，恢复到打开/上次保存时的数据 */
    resetForm() {
      if (!this.originalForm || this.isNew) return
      this.areaForm = { ...this.originalForm }
      this.clearValidate()
      this.$message.info('已还原到修改前的数据')
    },
    submit() {
      const form = this.$refs.form
      if (!form) return
      form.validate(valid => {
        if (!valid) return
        const payload = { ...this.areaForm }
        const request = this.isNew
          ? areaApi.add(payload)
          : areaApi.update(payload)
        this.saving = true
        request.then(res => {
          const saved = res.data || payload
          this.$message.success('保存成功')
          this.applyTreeChange(saved)
          this.selectedKey = saved.id
          this.selectedNode = this.toTreeNode(saved)
          this.formMode = FORM_MODE.EDIT
          this.isNew = false
          this.areaForm = { ...saved }
          this.syncOriginal()
          this.$nextTick(() => this.$refs.treePanel && this.$refs.treePanel.setSelected(saved.id))
        }).catch(() => {}).finally(() => {
          this.saving = false
        })
      })
    },
    /** 节点级同步树：新增 append，编辑原地更新 */
    applyTreeChange(saved) {
      const panel = this.$refs.treePanel
      if (!panel) return
      if (this.isNew) {
        const parentNode = this.areaForm.parentCode === ROOT_PARENT_CODE
          ? null
          : panel.getNode(this.selectedNode && this.selectedNode.id)
        panel.append(this.toTreeNode(saved), parentNode)
        return
      }
      const treeNode = panel.getNode(this.selectedKey)
      if (treeNode) {
        // 懒加载节点数据由 el-tree 持有，用 $set 确保名称等字段触发重新渲染
        const next = this.toTreeNode(saved)
        Object.keys(next).forEach(key => this.$set(treeNode.data, key, next[key]))
      }
    },
    handleDelete() {
      const row = this.areaForm
      if (!row || !row.id) return
      this.$confirm(`确定删除「${row.areaName}」吗？`, '提示', { type: 'warning' }).then(() => {
        return areaApi.delete(row.id).then(() => {
          const panel = this.$refs.treePanel
          const treeNode = panel && panel.getNode(row.id)
          if (treeNode) panel.remove(treeNode.data)
          this.$message.success('删除成功')
          this.clearForm()
        })
      }).catch(() => {})
    },
    refreshTree() {
      this.clearForm()
      this.treeData = []
      this.treeVersion += 1
    }
  }
}
</script>

<style lang="scss" scoped>
.area-layout {
  display: flex;
  flex: 1;
  min-height: 0;
  gap: 12px;
  transition: gap 0.28s ease;

  &.is-tree-collapsed { gap: 0; }
  @media (prefers-reduced-motion: reduce) { transition: none; }
}

.area-main {
  display: flex;
  flex: 1;
  min-width: 0;
  min-height: 0;
}

.area-panel {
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

.area-panel__header {
  display: flex;
  flex: none;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 16px;
  margin-bottom: 20px;
  border-bottom: 1px solid var(--color-border-light);
}

.area-panel__title-wrap {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.area-panel__title {
  color: var(--color-text);
  font-size: 16px;
  font-weight: 600;
}

.area-panel__actions {
  display: flex;
  flex: none;
  align-items: center;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 8px;
}

.area-panel__body {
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
