<template>
  <!-- 部门管理：左侧部门/机构树，右侧内嵌完整属性表单 -->
  <div class="app-card list-page dept-page">
    <!-- 顶部工具行：左侧 = 保存 + 租户筛选（超管） + 树搜索；右侧操作按钮已移到面板头部 -->
    <div class="dept-toolbar">
      <div class="dept-toolbar__filters">
        <template v-if="isSuperAdmin">
          <label for="dept-tenant-filter" class="dept-toolbar__label">租户</label>
          <el-select
            id="dept-tenant-filter"
            v-model="tenantFilter"
            size="small"
            clearable
            placeholder="全部租户"
            class="dept-tenant-filter"
            @change="handleTenantFilter"
          >
            <el-option
              v-for="item in tenantOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </template>
        <el-input
          v-model="treeKeyword"
          size="small"
          clearable
          prefix-icon="el-icon-search"
          placeholder="搜索组织名称 / 编码"
          class="dept-toolbar__search"
          @input="handleTreeSearch"
        />
      </div>
    </div>
    <div class="dept-layout" :class="{ 'is-tree-collapsed': treeCollapsed }">
      <TreePanel
        ref="treePanel"
        :data="treeData"
        node-label="label"
        :filter-keys="['label', 'code']"
        title="组织机构"
        :show-all="false"
        :show-search="false"
        show-refresh
        :selected-key.sync="selectedKey"
        :collapsed.sync="treeCollapsed"
        @node-click="handleNodeClick"
        @refresh="refreshTree"
      />

      <section class="dept-main">
        <div v-if="formVisible" class="dept-panel">
          <div class="dept-panel__header">
            <div class="dept-panel__heading">
              <div class="dept-panel__title-wrap">
                <h2 class="dept-panel__title">{{ panelTitle }}</h2>
                <BaseTag
                  v-if="deptForm.status"
                  :dict-code="DICT_KEYS.ENABLE_STATUS"
                  :value="deptForm.status"
                />
                <BaseTag
                  v-if="deptForm.deptType"
                  :dict-code="DICT_KEYS.DEPT_TYPE"
                  :value="deptForm.deptType"
                />
              </div>
              <p class="dept-panel__description">维护组织基础信息与归属关系</p>
            </div>
            <div class="dept-panel__actions">
              <BaseButton
                v-bind="actionButtonProps"
                type="primary"
                icon="el-icon-check"
                :tip="saveTooltip"
                :disabled="!formVisible || !canSave"
                :loading="saving"
                @click="submit"
              >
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
                v-permission="PERMS.SYS.DEPT.ADD"
                type="warning"
                icon="el-icon-folder-add"
                @click="startAddRoot"
              >
                新增根级
              </BaseButton>
              <BaseButton
                v-bind="actionButtonProps"
                v-permission="PERMS.SYS.DEPT.ADD"
                type="success"
                icon="el-icon-plus"
                :disabled="!canAddChild"
                @click="startAddChild"
              >
                新增下级
              </BaseButton>
              <BaseButton
                v-bind="actionButtonProps"
                v-permission="PERMS.SYS.DEPT.DELETE"
                type="danger"
                icon="el-icon-delete"
                :disabled="!formVisible || isNew"
                @click="handleDelete"
              >
                删除
              </BaseButton>
            </div>
          </div>

          <div class="dept-panel__body">
            <BaseForm
              ref="form"
              :model="deptForm"
              :fields="formFields"
              :rules="formRules"
              label-width="100px"
              size="small"
              :gutter="24"
              :disabled="!canEdit"
            />
          </div>
        </div>

        <div v-else class="dept-placeholder">
          <EmptyState description="请选择左侧部门或机构">
            <BaseButton v-permission="PERMS.SYS.DEPT.ADD" type="primary" icon="el-icon-plus" width="auto" @click="startAddRoot">
              新增根组织
            </BaseButton>
          </EmptyState>
        </div>
      </section>
    </div>
  </div>
</template>

<script>
import { deptApi, tenantApi } from '@/api/system'
import { listToTree } from '@/utils'
import { hasPermission } from '@/utils/permission'
import { ACTION_BUTTON_PRESETS } from '@/mixins/crudPage'
import {
  DICT_KEYS,
  ENABLE_STATUS,
  PERMS
} from '@/config'

const ROOT_PARENT_ID = '0'
const DEFAULT_SORT_NO = 0
const DEFAULT_DEPT_TYPE = '1'
const FORM_MODE = Object.freeze({ ADD: 'add', EDIT: 'edit' })
const ORG_LEVEL_FALLBACK_OPTIONS = Object.freeze(['1', '2', '3', '4', '5', '6'].map(value => ({
  dictValue: value,
  dictLabel: `${value}级`
})))

export default {
  name: 'SysDept',
  data() {
    return {
      actionButtonProps: ACTION_BUTTON_PRESETS.lg,
      treeData: [],
      treeCollapsed: false,
      selectedKey: '',
      selectedNode: null,
      formMode: '',
      isNew: true,
      deptForm: {},
      /** 进入面板时的表单快照，用于判断内容是否修改（编辑态） */
      originalForm: null,
      saving: false,
      tenantFilter: '',
      tenantOptions: [],
      /** 顶部工具行的树搜索关键词，驱动 TreePanel.filter */
      treeKeyword: '',
      allDepts: []
    }
  },
  computed: {
    isSuperAdmin() {
      return !!this.$store.getters.superAdmin
    },
    currentTenantId() {
      const profile = this.$store.getters.profile
      return (profile && profile.tenantId) || ''
    },
    formVisible() {
      return !!this.formMode
    },
    panelTitle() {
      if (!this.isNew) return '部门基本信息'
      return this.deptForm.parentId === ROOT_PARENT_ID ? '新增根组织' : '新增下级组织'
    },
    canAddChild() {
      return !this.isNew && !!this.selectedNode
    },
    canEdit() {
      return hasPermission(this.isNew ? PERMS.SYS.DEPT.ADD : PERMS.SYS.DEPT.EDIT)
    },
    /** 参与「是否修改」比较的字段列表 */
    comparedFields() {
      return ['parentId', 'tenantId', 'deptName', 'shortName', 'deptCode', 'deptType', 'orgLevel', 'areaCode', 'leader', 'phone', 'email', 'sortNo', 'status', 'remark']
    },
    /** 相对初始快照被修改过的字段名集合（编辑态） */
    dirtyFields() {
      if (!this.originalForm || !this.formMode || this.isNew) return []
      const norm = value => (value === null || value === undefined ? '' : String(value))
      return this.comparedFields.filter(field => norm(this.deptForm[field]) !== norm(this.originalForm[field]))
    },
    /** 表单相对初始快照是否有修改（编辑态判断；新增态由 canSave 单独放行） */
    isDirty() {
      return this.dirtyFields.length > 0
    },
    /** 保存按钮可用：有权限，且为新增态或内容有修改 */
    canSave() {
      if (!this.canEdit) return false
      return this.isNew || this.isDirty
    },
    /** 保存按钮悬浮提示：仅在按钮禁用时给出原因 */
    saveTooltip() {
      if (!this.formVisible) return '请先选择左侧部门或机构'
      if (!this.canEdit) return '当前为只读模式，暂无保存权限'
      if (!this.isNew && !this.isDirty) return '内容未修改，无需保存'
      return ''
    },
    canEditTenant() {
      return this.isSuperAdmin
        && this.isNew
        && this.deptForm.parentId === ROOT_PARENT_ID
    },
    parentOptions() {
      const excluded = new Set()
      if (this.deptForm.id) {
        excluded.add(this.deptForm.id)
        let grown = true
        while (grown) {
          grown = false
          this.allDepts.forEach(item => {
            if (item.parentId && excluded.has(item.parentId) && !excluded.has(item.id)) {
              excluded.add(item.id)
              grown = true
            }
          })
        }
      }
      const tenantId = this.canEditTenant ? '' : this.deptForm.tenantId
      const list = this.allDepts
        .filter(item => !excluded.has(item.id) && (!tenantId || item.tenantId === tenantId))
        .map(item => ({ ...item, label: item.deptName }))
      return [{
        id: ROOT_PARENT_ID,
        label: '根组织',
        children: listToTree(list)
      }]
    },
    formFields() {
      const fields = [
        {
          prop: 'parentId', label: '上级部门', span: 24, type: 'tree-select',
          treeData: this.parentOptions,
          nodeKey: 'id', labelKey: 'label', childrenKey: 'children',
          showPath: true,
          filterable: true,
          placeholder: '搜索并选择上级部门，或选择根组织',
          tooltip: '选择“根组织”表示无上级；其他节点显示从根组织开始的完整路径'
        },
        { prop: 'deptName', label: '部门名称', span: 12, required: true },
        { prop: 'shortName', label: '简称', span: 12 },
        { prop: 'deptCode', label: '部门编码', span: 12, required: true },
        {
          prop: 'deptType', label: '类型', span: 12, type: 'dict',
          dictCode: DICT_KEYS.DEPT_TYPE,
          tooltip: '机构用于树形汇总，部门用于人员归属'
        },
        {
          prop: 'orgLevel', label: '机构级别', span: 12, type: 'dict',
          dictCode: DICT_KEYS.ORG_LEVEL,
          fallbackOptions: ORG_LEVEL_FALLBACK_OPTIONS,
          tooltip: '机构管理层级，优先读取字典 sys_org_level，1-6 级由用户自行选择'
        },
        { prop: 'areaCode', label: '行政区划', span: 12 },
        { prop: 'leader', label: '负责人', span: 12 },
        { prop: 'phone', label: '联系电话', span: 12 },
        { prop: 'email', label: '邮箱', span: 12 },
        { prop: 'sortNo', label: '显示顺序', span: 12, type: 'number' },
        {
          prop: 'status', label: '状态', span: 12, type: 'dict',
          dictCode: DICT_KEYS.ENABLE_STATUS
        },
        { prop: 'remark', label: '备注', span: 24, type: 'textarea', rows: 2 }
      ]
      const list = this.isSuperAdmin
        ? [{
            prop: 'tenantId', label: '所属租户', span: 24, type: 'select',
            required: true, options: this.tenantOptions,
            disabled: !this.canEditTenant,
            placeholder: '请选择租户',
            tooltip: '仅超管新增根组织时可指定；子级继承父级，创建后不可修改'
          }, ...fields]
        : fields
      // 修改过的字段用主题色标识，便于保存前一眼看出改了哪些
      return list.map(field => ({
        ...field,
        itemClass: this.dirtyFields.includes(field.prop) ? 'is-changed' : ''
      }))
    },
    formRules() {
      return {
        deptName: [{ required: true, message: '请输入部门名称', trigger: 'blur' }],
        deptCode: [{ required: true, message: '请输入部门编码', trigger: 'blur' }]
      }
    }
  },
  watch: {
    'deptForm.parentId'(value) {
      if (!this.formMode) return
      if (value === null || value === undefined || value === '') {
        this.$set(this.deptForm, 'parentId', ROOT_PARENT_ID)
        return
      }
      if (!this.isSuperAdmin || !this.isNew || value === ROOT_PARENT_ID) return
      const parent = this.allDepts.find(item => item.id === value)
      if (parent && parent.tenantId) this.$set(this.deptForm, 'tenantId', parent.tenantId)
    }
  },
  mounted() {
    this.loadData()
    if (this.isSuperAdmin) this.loadTenantOptions()
  },
  methods: {
    loadData(preferredKey = '') {
      return deptApi.tree().then(res => {
        this.allDepts = (res.data || []).slice().sort((a, b) => {
          const diff = (Number(a.sortNo) || 0) - (Number(b.sortNo) || 0)
          return diff === 0 ? String(a.id || '').localeCompare(String(b.id || '')) : diff
        })
        this.applyTenantFilter(preferredKey)
      }).catch(() => {})
    },
    applyTenantFilter(preferredKey = this.selectedKey) {
      const list = this.tenantFilter
        ? this.allDepts.filter(item => item.tenantId === this.tenantFilter)
        : this.allDepts
      this.treeData = listToTree(list.map(this.toTreeNode))
      let node = preferredKey ? this.findNode(this.treeData, preferredKey) : null
      // 无表单打开时（首次加载 / 删除后刷新）：默认定位并打开树中第一条数据；
      // 新增/编辑中不自动覆盖，避免丢失正在填写的内容。
      if (!node && !this.formMode && this.treeData.length) node = this.findFirstNode(this.treeData)
      if (node) {
        this.selectedKey = node.id
        this.selectedNode = node
        if (!this.formMode) {
          this.formMode = FORM_MODE.EDIT
          this.isNew = false
          this.deptForm = { ...node.raw }
          this.originalForm = { ...node.raw }
        }
      } else if (preferredKey) {
        this.selectedKey = preferredKey
        this.selectedNode = null
        this.clearForm()
      }
    },
    handleTenantFilter() {
      this.applyTenantFilter(this.selectedKey)
    },
    /** 顶部搜索框驱动树过滤（TreePanel 内部 keyword 受控触发） */
    handleTreeSearch(value) {
      if (this.$refs.treePanel) this.$refs.treePanel.filter(value)
    },
    toTreeNode(item) {
      return {
        ...item,
        label: item.deptName,
        code: item.deptCode || '',
        raw: item
      }
    },
    findNode(nodes, key) {
      for (const node of nodes || []) {
        if (node.id === key) return node
        const found = this.findNode(node.children, key)
        if (found) return found
      }
      return null
    },
    /** 深度优先取树中第一个节点（与树的视觉顺序一致） */
    findFirstNode(nodes) {
      for (const node of nodes || []) {
        if (node.children && node.children.length) return this.findFirstNode(node.children)
        return node
      }
      return null
    },
    loadTenantOptions() {
      if (this.tenantOptions.length) return
      tenantApi.list({ status: ENABLE_STATUS.ENABLE }).then(res => {
        this.tenantOptions = (res.data || []).map(item => ({
          value: item.id,
          label: item.tenantCode
            ? `${item.tenantName}（${item.tenantCode}）`
            : item.tenantName
        }))
      }).catch(() => {})
    },
    handleNodeClick(node) {
      this.selectedKey = node.id
      this.selectedNode = node
      this.formMode = FORM_MODE.EDIT
      this.isNew = false
      this.deptForm = { ...node.raw }
      this.originalForm = { ...node.raw }
      this.clearValidate()
    },
    startAddRoot() {
      this.selectedKey = ''
      this.selectedNode = null
      this.formMode = FORM_MODE.ADD
      this.isNew = true
      this.deptForm = this.emptyForm(ROOT_PARENT_ID, this.tenantFilter || this.currentTenantId)
      this.originalForm = { ...this.deptForm }
      this.clearValidate()
    },
    startAddChild() {
      const parent = this.selectedNode
      if (!parent) return
      this.selectedKey = parent.id
      this.formMode = FORM_MODE.ADD
      this.isNew = true
      this.deptForm = this.emptyForm(parent.id, parent.tenantId || this.currentTenantId)
      this.originalForm = { ...this.deptForm }
      this.clearValidate()
    },
    emptyForm(parentId, tenantId) {
      return {
        parentId,
        tenantId,
        deptName: '',
        shortName: '',
        deptCode: '',
        deptType: DEFAULT_DEPT_TYPE,
        orgLevel: '',
        areaCode: '',
        leader: '',
        phone: '',
        email: '',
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
      this.deptForm = {}
      this.originalForm = null
    },
    clearValidate() {
      this.$nextTick(() => {
        this.$refs.form && this.$refs.form.clearValidate()
      })
    },
    /** 还原：放弃本次未保存的修改，恢复到打开/上次保存时的数据 */
    resetForm() {
      if (!this.originalForm || this.isNew) return
      this.deptForm = { ...this.originalForm }
      this.clearValidate()
      this.$message.info('已还原到修改前的数据')
    },
    submit() {
      const form = this.$refs.form
      if (!form) return
      form.validate(valid => {
        if (!valid) return
        // 保存前弹出确认提示，确认后才真正提交
        const name = this.deptForm.deptName || '当前组织'
        const message = this.isNew
          ? `确定新增组织「${name}」吗？`
          : `确定保存对「${name}」的修改吗？`
        this.$confirm(message, '保存确认', {
          type: 'warning',
          confirmButtonText: '保存',
          cancelButtonText: '取消'
        }).then(() => {
          this.doSave()
        }).catch(() => {})
      })
    },
    /** 实际提交保存（新增 / 更新） */
    doSave() {
      const payload = { ...this.deptForm }
      const request = this.isNew ? deptApi.add(payload) : deptApi.update(payload)
      this.saving = true
      request.then(res => {
        const saved = res.data || payload
        this.$message.success('保存成功')
        this.selectedKey = saved.id
        this.selectedNode = this.toTreeNode(saved)
        this.formMode = FORM_MODE.EDIT
        this.isNew = false
        this.deptForm = { ...saved }
        this.originalForm = { ...saved }
        return this.loadData(saved.id)
      }).catch(() => {}).finally(() => {
        this.saving = false
      })
    },
    handleDelete() {
      const row = this.deptForm
      if (!row || !row.id) return
      this.$confirm(`确定删除「${row.deptName}」吗？`, '提示', { type: 'warning' }).then(() => {
        return deptApi.delete(row.id).then(() => {
          this.$message.success('删除成功')
          this.clearForm()
          this.loadData()
        })
      }).catch(() => {})
    },
    refreshTree() {
      this.loadData(this.selectedKey)
    }
  }
}
</script>

<style lang="scss" scoped>
.dept-toolbar {
  display: flex;
  flex: none;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 14px;
  padding: 10px 14px;
  border-radius: var(--radius-base);
  background: var(--color-bg, #f5f7fa);

  &__filters {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 10px;
    min-width: 0;
  }

  &__label {
    color: var(--color-text);
    font-size: 13px;
    font-weight: 600;
  }

  &__search {
    width: 220px;
    max-width: 100%;
  }

}

/* 悬浮提示需要包一层 span 才能在禁用按钮上生效 */
.dept-panel__save-wrap {
  display: inline-flex;
}

.dept-tenant-filter {
  width: 240px;
  max-width: 100%;
}

.dept-layout {
  display: flex;
  flex: 1;
  min-height: 0;
  gap: 16px;
  transition: gap 0.25s ease;

  &.is-tree-collapsed {
    gap: 8px;
  }
}

.dept-main {
  display: flex;
  flex: 1;
  min-width: 0;
  min-height: 0;
}

.dept-panel {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
  min-height: 0;
  padding: 20px 24px 0;
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-base);
  background: var(--color-card-bg);
  box-shadow: var(--shadow-card);
  overflow: hidden;
}

.dept-panel__header {
  display: flex;
  flex: none;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 14px 20px;
  padding-bottom: 16px;
  margin-bottom: 20px;
  border-bottom: 1px solid var(--color-border-light);
}

.dept-panel__heading {
  min-width: 0;
}

.dept-panel__title-wrap {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  min-width: 0;
}

.dept-panel__title-wrap::before {
  content: '';
  flex: none;
  width: 3px;
  height: 16px;
  border-radius: 2px;
  background: var(--el-color-primary, #409eff);
}

.dept-panel__title {
  margin: 0;
  color: var(--color-text);
  font-size: 16px;
  font-weight: 600;
  line-height: 24px;
}

.dept-panel__description {
  margin: 6px 0 0;
  color: var(--color-text-secondary);
  font-size: 12px;
  line-height: 18px;
}

/* 头部操作按钮：与标题平级、靠右；等宽与间距由 BaseButton 内置处理 */
.dept-panel__actions {
  display: flex;
  flex: none;
  align-items: center;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 8px;
}

.dept-panel__body {
  flex: 1;
  min-height: 0;
  padding-right: 6px;
  overflow-y: auto;
  overflow-x: hidden;
  scrollbar-gutter: stable;

  ::v-deep .el-form-item {
    margin-bottom: 20px;
  }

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

/* 未选中节点时：给空状态套上和表单面板一致的卡片，避免右侧一片空白 */
.dept-placeholder {
  display: flex;
  flex: 1;
  align-items: center;
  justify-content: center;
  min-width: 0;
  min-height: 0;
  border: 1px solid var(--color-border-light);
  border-radius: var(--radius-base);
  background: var(--color-card-bg);
  box-shadow: var(--shadow-card);
}

@media (max-width: 1100px) {
  .dept-panel {
    padding-right: 16px;
    padding-left: 16px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .dept-layout {
    transition: none;
  }
}
</style>
