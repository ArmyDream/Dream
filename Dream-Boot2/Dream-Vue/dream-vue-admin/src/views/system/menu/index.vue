<template>
  <!-- 菜单管理：左侧菜单树，右侧内嵌完整属性表单 -->
  <div class="app-card list-page menu-page">
    <div class="menu-layout" :class="{ 'is-tree-collapsed': treeCollapsed }">
      <TreePanel
        ref="treePanel"
        :data="treeData"
        node-label="label"
        :filter-keys="['label', 'code']"
        title="菜单"
        :show-all="false"
        show-refresh
        icon-key="icon"
        :selected-key.sync="selectedKey"
        :collapsed.sync="treeCollapsed"
        @node-click="handleNodeClick"
        @refresh="refreshTree"
      />


      <section class="menu-main">
        <div v-if="formVisible" class="menu-panel">
          <div class="menu-panel__header">
            <div class="menu-panel__title-wrap">
              <span class="menu-panel__title">{{ panelTitle }}</span>
              <BaseTag
                v-if="menuForm.status"
                :dict-code="DICT_KEYS.ENABLE_STATUS"
                :value="menuForm.status"
              />
              <BaseTag
                v-if="menuForm.menuType"
                :dict-code="DICT_KEYS.MENU_TYPE"
                :value="menuForm.menuType"
              />
            </div>
            <div class="menu-panel__actions">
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
                v-permission="PERMS.SYS.MENU.ADD"
                type="warning"
                icon="el-icon-folder-add"
                @click="startAddRoot"
              >
                新增根级
              </BaseButton>
              <BaseButton
                v-if="canAddChild"
                v-bind="actionButtonProps"
                v-permission="PERMS.SYS.MENU.ADD"
                type="success"
                icon="el-icon-plus"
                @click="startAddChild"
              >
                新增子级
              </BaseButton>
              <BaseButton
                v-if="!isNew"
                v-bind="actionButtonProps"
                v-permission="PERMS.SYS.MENU.DELETE"
                type="danger"
                icon="el-icon-delete"
                @click="handleDelete"
              >
                删除
              </BaseButton>
            </div>
          </div>

          <div class="menu-panel__body">
            <BaseForm
              ref="form"
              :model="menuForm"
              :fields="formFields"
              :rules="formRules"
              label-width="120px"
              :gutter="20"
              :disabled="!canEdit"
            />
          </div>
        </div>

        <EmptyState v-else description="请选择左侧菜单">
          <BaseButton v-permission="PERMS.SYS.MENU.ADD" type="primary" icon="el-icon-plus" width="auto" @click="startAddRoot">
            新增根菜单
          </BaseButton>
        </EmptyState>
      </section>
    </div>
  </div>
</template>

<script>
import { menuApi } from '@/api/system'
import { listToTree } from '@/utils'
import { hasPermission } from '@/utils/permission'
import { ACTION_BUTTON_PRESETS } from '@/mixins/crudPage'
import {
  DICT_KEYS,
  ENABLE_STATUS,
  MENU_TYPES,
  YES_NO,
  VISIBLE_STATUS,
  BUTTON_TYPES,
  BUTTON_POSITIONS,
  PAGE_KEY_VALUES,
  PERMS
} from '@/config'

const ROOT_PARENT_ID = '0'
const DEFAULT_SORT_NO = 0
const FORM_MODE = Object.freeze({ ADD: 'add', EDIT: 'edit' })
const MENU_TYPE_FALLBACK_INDEX = { [MENU_TYPES.DIR]: MENU_TYPES.MENU, [MENU_TYPES.MENU]: MENU_TYPES.BUTTON }
const PAGE_KEY_OPTIONS = PAGE_KEY_VALUES.map(value => ({ label: value, value }))
const SORT_VALUE = 0

export default {
  name: 'SysMenu',
  data() {
    return {
      actionButtonProps: ACTION_BUTTON_PRESETS.lg,
      treeData: [],
      allMenus: [],
      treeCollapsed: false,
      selectedKey: '',
      selectedNode: null,
      formMode: '',
      isNew: true,
      menuForm: {},
      originalForm: null,
      saving: false
    }
  },
  computed: {
    formVisible() {
      return !!this.formMode
    },
    panelTitle() {
      if (!this.isNew) return '菜单基本信息'
      return this.menuForm.parentId === ROOT_PARENT_ID ? '新增根菜单' : '新增子级菜单'
    },
    canAddChild() {
      return !this.isNew && !!this.selectedNode && this.selectedNode.menuType !== MENU_TYPES.BUTTON
    },
    /** 参与「是否修改」比较的字段（覆盖全部表单字段，避免隐藏字段残留值误判） */
    comparedFields() {
      return ['parentId', 'menuType', 'menuName', 'icon', 'sortNo', 'isVisible', 'status', 'remark', 'route', 'redirect', 'component', 'pageKey', 'perms', 'isCache', 'isExternal', 'isBlank', 'buttonLabel', 'headLabel', 'click', 'btnType', 'buttonPosition']
    },
    /** 相对初始快照被修改过的字段名集合 */
    dirtyFields() {
      if (!this.originalForm || !this.formMode || this.isNew) return []
      const norm = value => (value === null || value === undefined ? '' : String(value))
      return this.comparedFields.filter(field => norm(this.menuForm[field]) !== norm(this.originalForm[field]))
    },
    isDirty() {
      return this.dirtyFields.length > 0
    },
    /** 表单可否编辑：只看权限，避免「未修改 -> 禁用 -> 永远无法输入」的死锁 */
    canEdit() {
      return hasPermission(this.isNew ? PERMS.SYS.MENU.ADD : PERMS.SYS.MENU.EDIT)
    },
    canSave() {
      return this.canEdit && (this.isNew || this.isDirty)
    },
    parentOptions() {
      const excluded = new Set()
      if (this.menuForm.id) {
        excluded.add(this.menuForm.id)
        let grown = true
        while (grown) {
          grown = false
          this.allMenus.forEach(item => {
            if (item.parentId && excluded.has(item.parentId) && !excluded.has(item.id)) {
              excluded.add(item.id)
              grown = true
            }
          })
        }
      }
      const parentMustBeMenu = this.menuForm.menuType === MENU_TYPES.BUTTON
      const list = this.allMenus
        .filter(item => !excluded.has(item.id) && item.menuType !== MENU_TYPES.BUTTON
          && (!parentMustBeMenu || item.menuType === MENU_TYPES.MENU))
        .map(item => ({ ...item, label: item.menuName }))
      const tree = listToTree(list)
      return parentMustBeMenu ? tree : [{
        id: ROOT_PARENT_ID,
        label: '根菜单',
        children: tree
      }]
    },
    formFields() {
      const isButton = this.menuForm.menuType === MENU_TYPES.BUTTON
      const isMenu = this.menuForm.menuType === MENU_TYPES.MENU
      const isExternal = isMenu && this.menuForm.isExternal === YES_NO.YES
      const fields = [
        {
          prop: 'parentId', label: '上级菜单', span: 24, type: 'tree-select',
          treeData: this.parentOptions,
          nodeKey: 'id', labelKey: 'label', childrenKey: 'children',
          placeholder: '请选择上级菜单',
          tooltip: '选择上级目录/菜单；按钮必须挂在菜单下'
        },
        {
          prop: 'menuType', label: '菜单类型', span: 12, type: 'dict',
          dictCode: DICT_KEYS.MENU_TYPE,
          tooltip: '目录用于分组，菜单对应页面，按钮是页面操作权限'
        },
        { prop: 'menuName', label: '菜单名称', span: 12, required: true },
        {
          prop: 'icon', label: '图标', span: 12, type: 'icon',
          tooltip: '存 Element UI 图标 class，如 el-icon-user'
        },
        { prop: 'sortNo', label: '显示顺序', span: 12, type: 'number' },
        {
          prop: 'isVisible', label: '是否显示', span: 12, type: 'dict',
          dictCode: DICT_KEYS.VISIBLE
        },
        {
          prop: 'status', label: '状态', span: 12, type: 'dict',
          dictCode: DICT_KEYS.ENABLE_STATUS
        },
        { prop: 'remark', label: '备注', span: 24, type: 'textarea', rows: 2 },

        {
          prop: 'route', label: '路由路径', span: 12,
          hidden: () => isButton, placeholder: '如 system/menu',
          tooltip: '前端路由地址，如 system/menu'
        },
        {
          prop: 'redirect', label: '路由重定向', span: 12,
          hidden: () => isButton, placeholder: '如 /system/menu',
          tooltip: '访问该路由时自动跳转的目标地址'
        },
        {
          prop: 'component', label: '组件路径', span: 12,
          hidden: () => isButton || isExternal,
          placeholder: '如 system/menu/index',
          tooltip: '页面组件路径，相对于 views 目录'
        },
        {
          prop: 'pageKey', label: '页面标识', span: 12, type: 'select',
          hidden: () => !isMenu || isExternal,
          options: PAGE_KEY_OPTIONS,
          attrs: { filterable: true, allowCreate: true },
          placeholder: '如 sys:menu',
          tooltip: '需与后端列定义 page_key 一致，用于动态列与按钮下发'
        },
        {
          prop: 'perms', label: '权限标识', span: 12,
          required: isButton, placeholder: '如 sys:menu:list',
          tooltip: '控制器/接口权限标识，如 sys:menu:list'
        },
        {
          prop: 'isCache', label: '是否缓存', span: 12, type: 'dict',
          dictCode: DICT_KEYS.YES_NO, hidden: () => isButton,
          tooltip: '页面是否被 keep-alive 缓存，切换标签后保留查询条件'
        },
        {
          prop: 'isExternal', label: '是否外链', span: 12, type: 'dict',
          dictCode: DICT_KEYS.YES_NO, hidden: () => !isMenu,
          tooltip: '外链走新窗口打开，不需要内部组件和页面标识'
        },
        {
          prop: 'isBlank', label: '新窗口打开', span: 12, type: 'dict',
          dictCode: DICT_KEYS.YES_NO, hidden: () => !isExternal
        },

        {
          prop: 'buttonLabel', label: '按钮短名', span: 12,
          hidden: () => !isButton, placeholder: '留空用菜单名称',
          tooltip: '列表操作列显示的按钮文字，留空用菜单名称'
        },
        {
          prop: 'headLabel', label: '头部按钮名称', span: 12,
          hidden: () => !isButton, placeholder: '留空取按钮短名'
        },
        {
          prop: 'click', label: '事件名称', span: 12,
          hidden: () => !isButton, placeholder: '如 add/edit/del/view',
          tooltip: '按钮点击事件名；留空表示纯权限点，不渲染按钮'
        },
        {
          prop: 'btnType', label: '按钮类型', span: 12, type: 'dict',
          dictCode: DICT_KEYS.BTN_TYPE, hidden: () => !isButton
        },
        {
          prop: 'buttonPosition', label: '按钮位置', span: 12, type: 'dict',
          dictCode: DICT_KEYS.BUTTON_POSITION, hidden: () => !isButton,
          tooltip: '按钮显示在列表操作列、页面头部，或两者同时显示'
        }
      ]
      // 修改过的字段用主题色标识
      return fields.map(field => ({
        ...field,
        itemClass: this.dirtyFields.includes(field.prop) ? 'is-changed' : ''
      }))
    },
    formRules() {
      const rules = {
        menuName: [{ required: true, message: '请输入菜单名称', trigger: 'blur' }],
        menuType: [{ required: true, message: '请选择菜单类型', trigger: 'change' }]
      }
      if (this.menuForm.menuType === MENU_TYPES.MENU
        && this.menuForm.isExternal !== YES_NO.YES) {
        rules.pageKey = [{ required: true, message: '请输入页面标识', trigger: 'blur' }]
      }
      if (this.menuForm.menuType === MENU_TYPES.BUTTON) {
        rules.perms = [{ required: true, message: '请输入权限标识', trigger: 'blur' }]
        rules.parentId = [{
          validator: (rule, value, callback) => {
            if (!value || value === ROOT_PARENT_ID) callback(new Error('按钮必须挂在菜单下'))
            else callback()
          },
          trigger: 'change'
        }]
      }
      return rules
    }
  },
  watch: {
    'menuForm.parentId'(value) {
      if (this.formMode && (value === null || value === undefined || value === '')) {
        this.$set(this.menuForm, 'parentId', ROOT_PARENT_ID)
      }
    }
  },
  mounted() {
    this.loadData()
  },
  methods: {
    loadData(preferredKey = '') {
      return menuApi.list({}).then(res => {
        const sorted = (res.data || []).slice().sort((a, b) => {
          const diff = (Number(a.sortNo) || SORT_VALUE) - (Number(b.sortNo) || SORT_VALUE)
          return diff === 0 ? String(a.id || '').localeCompare(String(b.id || '')) : diff
        })
        this.allMenus = sorted
        this.treeData = listToTree(sorted.map(this.toTreeNode))
        if (preferredKey) {
          this.selectedKey = preferredKey
          const node = this.findNode(this.treeData, preferredKey)
          if (node) this.selectedNode = node
        } else if (!this.selectedKey && this.treeData.length) {
          // 首次打开默认展示第一条，右侧表单不再空白
          this.handleNodeClick(this.treeData[0])
        }
      }).catch(() => {})
    },
    toTreeNode(item) {
      return {
        ...item,
        label: item.menuName,
        code: item.perms || item.route || '',
        icon: item.icon || '',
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
    handleNodeClick(node) {
      this.selectedKey = node.id
      this.selectedNode = node
      this.formMode = FORM_MODE.EDIT
      this.isNew = false
      this.menuForm = { ...node.raw }
      this.syncOriginal()
      this.clearValidate()
    },
    startAddRoot() {
      this.selectedKey = ''
      this.selectedNode = null
      this.formMode = FORM_MODE.ADD
      this.isNew = true
      this.menuForm = this.emptyForm(ROOT_PARENT_ID, MENU_TYPES.DIR)
      this.syncOriginal()
      this.clearValidate()
    },
    startAddChild() {
      const parent = this.selectedNode
      if (!parent || parent.menuType === MENU_TYPES.BUTTON) return
      this.selectedKey = parent.id
      this.formMode = FORM_MODE.ADD
      this.isNew = true
      this.menuForm = this.emptyForm(
        parent.id,
        MENU_TYPE_FALLBACK_INDEX[parent.menuType] || MENU_TYPES.MENU
      )
      this.syncOriginal()
      this.clearValidate()
    },
    emptyForm(parentId, menuType) {
      return {
        parentId,
        menuType,
        menuName: '',
        icon: '',
        sortNo: DEFAULT_SORT_NO,
        isVisible: VISIBLE_STATUS.SHOW,
        status: ENABLE_STATUS.ENABLE,
        isExternal: YES_NO.NO,
        isBlank: YES_NO.YES,
        isCache: YES_NO.YES,
        btnType: BUTTON_TYPES.PRIMARY,
        buttonPosition: BUTTON_POSITIONS.LIST,
        route: '',
        redirect: '',
        component: '',
        pageKey: '',
        perms: '',
        buttonLabel: '',
        headLabel: '',
        click: '',
        remark: ''
      }
    },
    clearForm() {
      this.selectedKey = ''
      this.selectedNode = null
      this.formMode = ''
      this.isNew = true
      this.menuForm = {}
      this.originalForm = null
    },
    clearValidate() {
      this.$nextTick(() => {
        this.$refs.form && this.$refs.form.clearValidate()
      })
    },
    /** 记录表单初始快照：延后到下一帧，等数值控件完成规范化后再取 */
    syncOriginal() {
      this.originalForm = null
      this.$nextTick(() => {
        this.originalForm = { ...this.menuForm }
      })
    },
    /** 还原：放弃本次未保存的修改，恢复到打开/上次保存时的数据 */
    resetForm() {
      if (!this.originalForm || this.isNew) return
      this.menuForm = { ...this.originalForm }
      this.clearValidate()
      this.$message.info('已还原到修改前的数据')
    },
    normalizePayload(payload) {
      if (payload.menuType !== MENU_TYPES.MENU) {
        payload.pageKey = null
        payload.component = null
        payload.redirect = null
        payload.isExternal = null
        payload.isBlank = null
        payload.isCache = null
      } else if (payload.isExternal === YES_NO.YES) {
        payload.pageKey = null
        payload.component = null
        payload.redirect = null
      } else {
        payload.isBlank = YES_NO.YES
      }
      if (payload.menuType !== MENU_TYPES.BUTTON) {
        payload.buttonLabel = null
        payload.headLabel = null
        payload.click = null
        payload.btnType = null
        payload.buttonPosition = null
      }
      return payload
    },
    submit() {
      const form = this.$refs.form
      if (!form) return
      form.validate(valid => {
        if (!valid) return
        const payload = this.normalizePayload({ ...this.menuForm })
        const request = this.isNew ? menuApi.add(payload) : menuApi.update(payload)
        this.saving = true
        request.then(res => {
          const saved = res.data || payload
          this.$message.success('保存成功')
          this.selectedKey = saved.id
          this.selectedNode = this.toTreeNode(saved)
          this.formMode = FORM_MODE.EDIT
          this.isNew = false
          this.menuForm = { ...saved }
          this.syncOriginal()
          return this.loadData(saved.id)
        }).then(() => this.rebuildRoutes())
          .catch(() => {}).finally(() => { this.saving = false })
      })
    },
    handleDelete() {
      const row = this.menuForm
      if (!row || !row.id) return
      this.$confirm(`确定删除菜单「${row.menuName}」吗？`, '提示', { type: 'warning' }).then(() => {
        return menuApi.delete(row.id).then(() => {
          this.$message.success('删除成功')
          this.clearForm()
          this.loadData()
          this.rebuildRoutes()
        })
      }).catch(() => {})
    },
    refreshTree() {
      this.loadData(this.selectedKey)
    },
    /** 菜单变更后重建动态路由；当前页失效时回首页 */
    rebuildRoutes() {
      const fullPath = this.$route.fullPath
      return this.$store.dispatch('permission/applyRoutes').then(routes => {
        const matched = this.$router.match(fullPath).matched || []
        const onlyCatchAll = matched.length === 0 || matched.every(r => r.path === '*')
        if (onlyCatchAll && fullPath !== '/') {
          this.$router.replace('/').catch(() => {})
        }
        return routes
      }).catch(() => {})
    }
  }
}
</script>

<style lang="scss" scoped>
.menu-layout {
  display: flex;
  flex: 1;
  min-height: 0;
  gap: 12px;
  transition: gap 0.28s ease;

  &.is-tree-collapsed { gap: 0; }
  @media (prefers-reduced-motion: reduce) { transition: none; }
}

.menu-main {
  display: flex;
  flex: 1;
  min-width: 0;
  min-height: 0;
}

.menu-panel {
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

.menu-panel__header {
  display: flex;
  flex: none;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 16px;
  margin-bottom: 20px;
  border-bottom: 1px solid var(--color-border-light);
}

.menu-panel__title-wrap {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.menu-panel__title {
  color: var(--color-text);
  font-size: 16px;
  font-weight: 600;
}

.menu-panel__actions {
  display: flex;
  flex: none;
  align-items: center;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 8px;
}

.menu-panel__body {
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
