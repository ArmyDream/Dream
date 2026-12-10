<template>
  <BaseDialog
    title="菜单权限"
    :visible.sync="dialogVisible"
    width="720px"
    custom-class="role-menu-permission-dialog"
    top="8vh"
    :minimizable="false"
    confirm-text="保 存"
    :confirm-loading="saving || loading || syncing"
    @confirm="submit"
  >
    <div class="role-menu-dialog">
      <div class="role-menu-dialog__summary">
        <strong>{{ role && role.roleName }}</strong>
        <span v-if="role && role.roleCode">{{ role.roleCode }}</span>
        <span>保存将覆盖原菜单权限</span>
      </div>
      <p class="role-menu-dialog__tip">
        {{ checkLinked
          ? '联动：勾选父级会联动子级，保存含半选父级；回显及切回时优先保留子级，单独父级不自动选子级。'
          : '独立：父子分别勾选，仅保存完整勾选节点（含单独父级），不补父级；切换时半选不转为全选。' }}
      </p>
      <TreePanel
        ref="tree"
        class="role-menu-dialog__tree"
        width="100%"
        title="菜单列表"
        :data="menuTree"
        node-key="id"
        node-label="label"
        :show-search="false"
        :show-all="false"
        :show-collapse-button="false"
        :highlight-current="false"
        :loading="loading || syncing || saving"
        show-checkbox
        :check-strictly="!checkLinked"
        empty-text="暂无菜单"
      >
        <template #toolbar>
          <div class="role-menu-dialog__toolbar">
            <BaseButton type="text" width="auto" :disabled="busy || !loaded" @click="selectAll">全选</BaseButton>
            <BaseButton type="text" width="auto" :disabled="busy || !loaded" @click="clearAll">全不选</BaseButton>
            <el-checkbox :value="checkLinked" :disabled="busy || !loaded" @change="changeCheckLinked">父子联动</el-checkbox>
          </div>
        </template>
      </TreePanel>
    </div>
  </BaseDialog>
</template>

<script>
import { menuApi, roleApi } from '@/api/system'
import { listToTree } from '@/utils'

export default {
  name: 'RoleMenuDialog',
  props: {
    visible: { type: Boolean, default: false },
    role: { type: Object, default: null }
  },
  data() {
    return {
      loading: false,
      saving: false,
      syncing: false,
      loaded: false,
      checkLinked: true,
      loadVersion: 0,
      menus: [],
      menuTree: []
    }
  },
  computed: {
    busy() {
      return this.loading || this.saving || this.syncing
    },
    dialogVisible: {
      get() {
        return this.visible
      },
      set(value) {
        this.$emit('update:visible', value)
      }
    }
  },
  watch: {
    visible: {
      immediate: true,
      handler(value) {
        if (value) this.loadData()
        else this.loadVersion++
      }
    }
  },
  methods: {
    async loadData() {
      const version = ++this.loadVersion
      this.checkLinked = true
      this.loaded = false
      this.syncing = false
      this.menus = []
      this.menuTree = []
      if (!this.role || !this.role.id) return
      this.loading = true
      try {
        const [menuRes, checkedRes] = await Promise.all([
          menuApi.list({}),
          roleApi.listMenuIds(this.role.id)
        ])
        if (version !== this.loadVersion) return
        this.menus = menuRes.data || []
        this.menuTree = listToTree(this.menus.map(item => ({
          ...item,
          label: item.menuName
        })))
        await this.applyCheckedKeys(checkedRes.data || [], version)
        if (version === this.loadVersion) this.loaded = true
      } catch (_) {
        // 请求错误由统一拦截器提示；加载失败时禁止保存，避免覆盖原权限。
      } finally {
        if (version === this.loadVersion) this.loading = false
      }
    },
    /** 去掉已有选中后代的祖先，避免祖先回显时联动扩权；无选中后代的父级仍保留。 */
    projectCheckedKeys(keys) {
      const selected = new Set(keys.map(String))
      const visit = nodes => {
        const result = []
        nodes.forEach(node => {
          const descendants = visit(node.children || [])
          if (descendants.length) result.push(...descendants)
          else if (selected.has(String(node.id))) result.push(node.id)
        })
        return result
      }
      return visit(this.menuTree)
    },
    async applyCheckedKeys(keys, version = this.loadVersion) {
      // 先等数据、checkStrictly 透传到 el-tree，再调用 TreePanel 的异步代理。
      await this.$nextTick()
      if (version !== this.loadVersion || !this.$refs.tree) return
      const tree = this.$refs.tree
      const selected = this.checkLinked ? this.projectCheckedKeys(keys) : keys
      const standaloneParents = this.checkLinked
        ? selected.filter(id => {
          const node = tree.getNode(id)
          return node && !node.isLeaf
        })
        : []
      const parents = new Set(standaloneParents)
      tree.setCheckedKeys(selected.filter(id => !parents.has(id)))
      // TreePanel.setCheckedKeys 内部还有一层 nextTick，必须等它执行完。
      await this.$nextTick()
      if (version !== this.loadVersion) return
      // 单独授权的非叶子只勾自身，不隐式授权其子级；后续用户点击父级仍正常联动。
      standaloneParents.forEach(id => tree.setChecked(id, true, false))
    },
    async changeCheckLinked(value) {
      if (this.busy || !this.loaded) return
      const tree = this.$refs.tree
      if (!tree) return
      // 只快照完整勾选节点；半选祖先绝不能在独立模式变为完整授权。
      const checked = tree.getCheckedKeys()
      this.syncing = true
      this.checkLinked = value
      try {
        await this.applyCheckedKeys(checked)
      } finally {
        this.syncing = false
      }
    },
    async setAllChecked(keys) {
      if (this.busy || !this.loaded || !this.$refs.tree) return
      this.syncing = true
      try {
        this.$refs.tree.setCheckedKeys(keys)
        await this.$nextTick()
      } finally {
        this.syncing = false
      }
    },
    selectAll() {
      return this.setAllChecked(this.menus.map(item => item.id))
    },
    clearAll() {
      return this.setAllChecked([])
    },
    submit() {
      const tree = this.$refs.tree
      if (this.busy || !this.loaded || !tree || !this.role || !this.role.id) return
      const ids = new Set(tree.getCheckedKeys())
      if (this.checkLinked) tree.getHalfCheckedKeys().forEach(id => ids.add(id))
      this.saving = true
      roleApi.assignMenus(this.role.id, Array.from(ids)).then(() => {
        this.$message.success('菜单权限已保存')
        this.dialogVisible = false
        this.$emit('success')
      }).catch(() => {}).finally(() => {
        this.saving = false
      })
    }
  }
}
</script>

<style lang="scss">
.dream-dialog.role-menu-permission-dialog {
  height: min(680px, calc(100vh - var(--dream-dialog-top, 8vh) - 30px));

  &.is-fullscreen {
    height: 100%;
  }

  .el-dialog__body {
    display: flex;
    overflow: hidden;
  }
}
</style>

<style lang="scss" scoped>
.role-menu-dialog {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
  min-height: 0;
}

.role-menu-dialog__summary,
.role-menu-dialog__tip {
  flex: none;
}

.role-menu-dialog__summary {
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 8px 12px;

  span {
    color: var(--color-text-secondary);
    font-size: 13px;
  }
}

.role-menu-dialog__tip {
  margin: 8px 0 12px;
  color: var(--color-text-secondary);
  font-size: 13px;
  line-height: 1.6;
}

.role-menu-dialog__toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-right: 10px;

  ::v-deep .el-button {
    margin-left: 0;
    font-size: 13px;
  }
}

.role-menu-dialog__tree {
  flex: 1;
  min-height: 0;
  padding-right: 0;
  border-right: 0;
}
</style>
