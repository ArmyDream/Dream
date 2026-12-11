<template>
  <!-- 树形选择：外壳用 el-select，宽度/占位/多选标签与其它查询框一致，下拉里放 el-tree -->
  <el-select
    ref="select"
    :value="selectValue"
    :multiple="multiple"
    :clearable="item.clearable !== false"
    :disabled="disabled"
    :collapse-tags="!!item.collapseTags"
    :placeholder="item.placeholder || '全部'"
    :style="{ width }"
    @clear="handleClear"
    @change="handleSelectChange"
    @visible-change="handleVisible"
  >
    <!-- 多选时为每个已勾选节点补一个 option，标签才能显示名称而不是 key -->
    <el-option
      v-for="node in checkedNodes"
      :key="`tag-${node.key}`"
      :label="node.label"
      :value="node.key"
      class="tree-tag-option"
    />
    <el-option :value="TREE_OPTION" :label="treeOptionLabel" class="tree-panel-option">
      <div class="tree-panel" @click.stop>
        <el-input
          v-if="item.filterable"
          v-model="filterText"
          size="mini"
          clearable
          placeholder="输入关键字过滤"
          class="tree-filter"
        />
        <el-tree
          ref="tree"
          :data="data"
          :props="treeProps"
          :node-key="nodeKey"
          :show-checkbox="multiple"
          :check-strictly="!!item.checkStrictly"
          :check-on-click-node="!!item.checkOnClickNode"
          :accordion="!!item.accordion"
          :default-expand-all="item.defaultExpandAll !== false"
          :default-checked-keys="multiple ? checkedKeys : []"
          :highlight-current="!multiple"
          :current-node-key="multiple ? undefined : singleKey"
          :expand-on-click-node="false"
          :filter-node-method="filterNode"
          @node-click="handleNodeClick"
          @check="handleCheck"
        />
      </div>
    </el-option>
  </el-select>
</template>

<script>
/** 承载树面板的 option 哨兵值：永远不进查询值，多选时由 handleSelectChange 过滤掉 */
const TREE_OPTION = '__search_tree__'

export default {
  name: 'SearchTree',
  props: {
    /** 单选为 key，多选为 key 数组 */
    value: { type: [String, Number, Array], default: '' },
    data: { type: Array, default: () => [] },
    item: { type: Object, default: () => ({}) },
    disabled: { type: Boolean, default: false },
    width: { type: String, default: '180px' }
  },
  data() {
    return { TREE_OPTION, filterText: '' }
  },
  computed: {
    multiple() {
      return !!this.item.multiple
    },
    nodeKey() {
      return this.item.nodeKey || this.item.valueKey || 'id'
    },
    treeProps() {
      return {
        label: 'label',
        children: 'children',
        disabled: 'disabled',
        ...(this.item.treeProps || this.item.props || {})
      }
    },
    /** 扁平节点表：key → label，用于回显与多选标签 */
    flatNodes() {
      const out = []
      const childrenKey = this.treeProps.children
      const labelKey = this.treeProps.label
      const walk = list => (list || []).forEach(node => {
        out.push({ key: node[this.nodeKey], label: node[labelKey], node })
        walk(node[childrenKey])
      })
      walk(this.data)
      return out
    },
    checkedKeys() {
      if (this.multiple) return Array.isArray(this.value) ? this.value : []
      return this.value === '' || this.value === null || this.value === undefined ? [] : [this.value]
    },
    checkedNodes() {
      if (!this.multiple) return []
      return this.checkedKeys
        .map(key => this.flatNodes.find(n => n.key === key))
        .filter(Boolean)
    },
    singleKey() {
      return this.checkedKeys.length ? this.checkedKeys[0] : undefined
    },
    singleLabel() {
      const hit = this.flatNodes.find(n => n.key === this.singleKey)
      return hit ? hit.label : ''
    },
    /** 单选时借哨兵 option 回显名称：el-select 只认 option 的 label，真实 key 存在 value prop 里 */
    selectValue() {
      if (this.multiple) return this.checkedKeys
      return this.singleKey === undefined ? '' : TREE_OPTION
    },
    treeOptionLabel() {
      return this.multiple ? '' : this.singleLabel
    }
  },
  watch: {
    filterText(val) {
      this.$refs.tree && this.$refs.tree.filter(val)
    },
    /** 外部重置查询值后同步树的勾选态 */
    value() {
      this.$nextTick(() => {
        if (!this.$refs.tree) return
        if (this.multiple) this.$refs.tree.setCheckedKeys(this.checkedKeys)
        else this.$refs.tree.setCurrentKey(this.singleKey === undefined ? null : this.singleKey)
      })
    }
  },
  methods: {
    filterNode(value, data) {
      if (!value) return true
      const label = data[this.treeProps.label]
      return String(label == null ? '' : label).indexOf(value) !== -1
    },
    handleNodeClick(node) {
      if (this.multiple) return
      this.emitValue(node[this.nodeKey])
      this.closePanel()
    },
    handleCheck(node, state) {
      this.emitValue(state.checkedKeys)
    },
    /** 点 option 行也会触发 change：哨兵不是查询值，单选直接忽略，多选剔除 */
    handleSelectChange(val) {
      if (!this.multiple) {
        if (val !== TREE_OPTION) this.emitValue(val)
        return
      }
      this.emitValue((val || []).filter(v => v !== TREE_OPTION))
    },
    handleClear() {
      this.emitValue(this.multiple ? [] : '')
    },
    handleVisible(visible) {
      if (!visible) this.filterText = ''
    },
    closePanel() {
      this.$refs.select && this.$refs.select.blur()
    },
    emitValue(val) {
      this.$emit('input', val)
      this.$emit('change', val)
    }
  }
}
</script>

<style lang="scss" scoped>
/* 树面板所在 option 去掉默认行高与内边距，让树自己撑开 */
.tree-panel-option {
  height: auto;
  padding: 0;
  line-height: normal;
  cursor: default;
  background-color: transparent !important;
}
/* 多选标签占位 option 只用于回显，不出现在可点区域 */
.tree-tag-option {
  display: none;
}
.tree-panel {
  max-height: 260px;
  overflow: auto;
  padding: 4px 6px;
}
.tree-filter {
  margin-bottom: 4px;
}
</style>
