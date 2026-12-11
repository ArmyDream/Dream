<template>
  <!--
    通用树面板：搜索、全部节点、展开/折叠全部、左右收缩、复选、懒加载与节点插槽。
    业务只负责数据、选中/勾选结果和刷新动作，树交互统一由本组件承接。
  -->
  <el-popover
    v-if="selection"
    v-model="selectionVisible"
    placement="bottom-start"
    trigger="click"
    :width="dropdownWidth"
    :disabled="selectionDisabled"
    popper-class="tree-panel-select-popper"
  >
    <!-- 保留递归面板实例，关闭下拉不销毁懒加载缓存；树逻辑仅维护一份。 -->
    <div class="tree-panel__dropdown" @keydown.esc.stop.prevent="closeSelection" @keydown.tab="closeSelection">
      <TreePanel
        ref="selectionPanel"
        v-bind="selectionPanelProps"
        v-on="selectionListeners"
        @node-click="selectNode"
        @node-expand="refreshSelectionLabel"
      >
        <template v-if="$scopedSlots.node" slot="node" slot-scope="scope"><slot name="node" v-bind="scope" /></template>
      </TreePanel>
    </div>
    <div slot="reference" class="tree-panel__reference" @keydown="handleSelectionKeydown">
      <el-input
        ref="selectionInput"
        :value="selectedLabel"
        :placeholder="placeholder"
        :disabled="selectionDisabled"
        readonly
        role="combobox"
        aria-haspopup="tree"
        :aria-expanded="String(selectionVisible)"
      >
        <!-- Element 的 readonly input 不渲染原生 clearable，显式提供可键盘操作的清空按钮。 -->
        <button
          v-if="clearable && hasSelection && !selectionDisabled"
          slot="suffix"
          type="button"
          class="tree-panel__clear"
          aria-label="清空选择"
          @click.stop="clearSelection"
        ><i class="el-icon-circle-close" /></button>
        <i v-else slot="suffix" class="el-input__icon el-icon-arrow-down" />
      </el-input>
    </div>
  </el-popover>
  <aside
    v-else
    class="tree-panel"
    :class="{ 'is-collapsed': panelCollapsed }"
    :style="panelStyle"
  >
    <!-- 收起态：右缘中部展开手柄，与展开态的 « 收起手柄同一位置 -->
    <el-tooltip v-if="panelCollapsed" content="展开树面板" placement="left">
      <button type="button" class="tree-panel__collapse-handle is-rail" @click="setCollapsed(false)">
        <i class="el-icon-d-arrow-right" />
      </button>
    </el-tooltip>

    <div class="tree-panel__content" :aria-hidden="String(panelCollapsed)" :inert="panelCollapsed ? '' : null">
      <!-- 标题栏：业务工具栏 + 刷新 + 全部展开/折叠（收起入口在树右缘 « 手柄，参考若依） -->
      <div v-if="showHeader" class="tree-panel__header">
        <span v-if="title || $slots.title" class="tree-panel__title">
          <slot name="title">{{ title }}</slot>
        </span>
        <div class="tree-panel__tools">
          <slot name="toolbar" :keyword="keyword" :selected-key="selectedKey" />
          <el-tooltip v-if="showRefresh" content="刷新" placement="top">
            <el-button type="text" icon="el-icon-refresh" @click="$emit('refresh')" />
          </el-tooltip>
          <el-tooltip v-if="showExpandAll" :content="expandToggleText" placement="top">
            <el-button type="text" :icon="expandToggleIcon" @click="toggleExpandAll" />
          </el-tooltip>
        </div>
      </div>

      <!-- 搜索与"全部"入口 -->
      <el-input
        v-if="showSearch"
        v-model="keyword"
        size="small"
        clearable
        prefix-icon="el-icon-search"
        :placeholder="filterPlaceholder"
        class="tree-panel__search"
      />

      <div
        v-if="showAll"
        class="tree-panel__all"
        :class="{ 'is-active': !selectedKey }"
        @click="handleAllClick"
      >
        {{ allText }}
      </div>

      <!-- el-tree 主体：未声明属性/事件原样透传，增强逻辑只拦节点点击、展开和勾选 -->
      <div class="tree-panel__tree-wrap" v-loading="loading">
        <el-tree
          ref="tree"
          class="tree-panel__tree"
          :class="{ 'is-node-caret-hidden': !showNodeCaret }"
          :data="data"
          :props="treeProps"
          :node-key="nodeKey"
          :current-node-key="selectedKey === '' || selectedKey === null ? null : selectedKey"
          :default-expand-all="actualDefaultExpandAll"
          :default-expanded-keys="defaultExpandedKeys"
          :default-checked-keys="defaultCheckedKeys"
          :show-checkbox="showCheckbox"
          :check-strictly="checkStrictly"
          :check-on-click-node="checkOnClickNode"
          :lazy="lazy"
          :load="load"
          :accordion="accordion"
          :expand-on-click-node="expandOnClickNode"
          :highlight-current="highlightCurrent"
          :draggable="draggable"
          :allow-drag="allowDrag"
          :allow-drop="allowDrop"
          :empty-text="emptyText"
          :filter-node-method="filterNode"
          v-bind="treeAttrs"
          v-on="treeListeners"
          @node-click="handleNodeClick"
          @node-expand="handleNodeExpand"
          @node-collapse="handleNodeCollapse"
          @check="handleCheck"
        >
          <template v-if="useNodeSlot" slot-scope="{ node, data }">
            <slot name="node" :node="node" :data="data">
              <span class="tree-panel__node">
                <i
                  v-if="nodeIcon(node, data)"
                  :class="[nodeIcon(node, data), 'tree-panel__node-icon', isLeafNodeData(data) ? 'is-document' : 'is-folder']"
                />
                <span>{{ data[nodeLabel] }}</span>
              </span>
            </slot>
          </template>
        </el-tree>
      </div>
    </div>

    <!-- 收起手柄：树右缘垂直居中的 «（参考若依），仍由 showCollapseButton 控制 -->
    <el-tooltip v-if="showCollapseButton && !panelCollapsed" content="收起树面板" placement="right">
      <button type="button" class="tree-panel__collapse-handle" @click="setCollapsed(true)">
        <i class="el-icon-d-arrow-left" />
      </button>
    </el-tooltip>
  </aside>
</template>

<script>
/**
 * 通用树面板。
 *
 * 数据与节点：
 *   data / nodeKey / nodeLabel / childrenKey / disabledKey / iconKey
 *   showNodeIcon / showNodeCaret / folderIcon / folderExpandedIcon / leafIcon
 *   （父级按展开状态使用文件夹图标，末级默认文档；默认显示自绘三角展开箭头）
 *   selectedKey(.sync) / checkedKeys(.sync) / defaultCheckedKeys
 *   filterKeys / filterMethod(value, data) / filterNodeMethod(value, data) 自定义搜索
 *
 * 交互与展示：
 *   showAll / showSearch / showExpandAll / showCollapseButton / showRefresh
 *   defaultExpandAll / defaultExpandedKeys / accordion / expandOnClickNode
 *   showCheckbox / checkStrictly / checkOnClickNode / highlightCurrent
 *   lazy / load / leafKey / loading
 *   collapsed(.sync) / width / collapsedWidth
 *   selection 开启单选下拉；value(v-model) / input / change / clear
 *   showPath / pathSeparator / labelResolver(value) / filterable / showSearch
 *   disabled / clearable / placeholder / dropdownWidth；字段映射沿用 nodeLabel 等面板配置
 *   draggable / allowDrag / allowDrop
 *
 * 事件：
 *   node-click / node-expand / node-collapse / check / current-change
 *   node-contextmenu / node-drag-start / node-drag-enter / node-drag-over
 *   node-drag-end / node-drop
 *   all-click / refresh / collapse-change / update:collapsed
 *   update:selectedKey / update:checkedKeys
 *
 * 插槽：
 *   title / toolbar / node="{ node, data }"
 *
 * 方法：
 *   filter / expandAll / collapseAll / setSelected / clearCurrent
 *   getSelectedNode / getNode / getSubtreeKeys / getSelectedSubtreeKeys
 *   getCheckedNodes / getCheckedKeys / getHalfCheckedNodes / getHalfCheckedKeys
 *   setCheckedNodes / setCheckedKeys / setChecked / clearChecked
 *   getCurrentNode / getCurrentKey / setCurrentNode / setCurrentKey
 *   updateKeyChildren / append / remove / insertBefore / insertAfter / setCollapsed
 *   其余 el-tree 方法可通过 getTree() 直接调用
 *
 * 兼容性：
 *   未声明的 el-tree 属性自动透传；current-change / check-change / 右键与拖拽事件原样转发。
 */
export default {
  name: 'TreePanel',
  inheritAttrs: false,
  inject: { elForm: { default: null } },
  props: {
    // 单选下拉模式；默认 false，不改变普通树面板的属性、事件及方法。
    selection: { type: Boolean, default: false },
    value: { type: [String, Number], default: '' },
    labelResolver: { type: Function, default: null },
    showPath: { type: Boolean, default: false },
    pathSeparator: { type: String, default: ' / ' },
    filterable: { type: Boolean, default: false },
    placeholder: { type: String, default: '请选择' },
    disabled: { type: Boolean, default: false },
    clearable: { type: Boolean, default: true },
    dropdownWidth: { type: Number, default: 280 },
    // ===== 数据与节点字段映射 =====
    /** 树形数据数组 */
    data: { type: Array, default: () => [] },
    /** 节点唯一键字段名 */
    nodeKey: { type: String, default: 'id' },
    /** 节点显示文案字段名 */
    nodeLabel: { type: String, default: 'name' },
    /** 子节点字段名 */
    childrenKey: { type: String, default: 'children' },
    /** 禁用标识字段名（映射到 el-tree 的 props.disabled） */
    disabledKey: { type: String, default: 'disabled' },
    /** 自定义图标字段名；为空时按父/子/展开状态自动选图标 */
    iconKey: { type: String, default: '' },
    // ===== 节点图标 =====
    /** 是否显示节点图标 */
    showNodeIcon: { type: Boolean, default: true },
    /** 是否显示展开/收起三角箭头（默认显示，自绘实心小三角；false 整体隐藏，配合点击节点展开） */
    showNodeCaret: { type: Boolean, default: true },
    /** 父节点（折叠态）图标 */
    folderIcon: { type: String, default: 'el-icon-folder' },
    /** 父节点（展开态）图标 */
    folderExpandedIcon: { type: String, default: 'el-icon-folder-opened' },
    /** 末级节点图标 */
    leafIcon: { type: String, default: 'el-icon-document' },
    // ===== 搜索 =====
    /** 默认搜索匹配的字段列表 */
    filterKeys: { type: Array, default: () => ['name'] },
    /** 自定义搜索判定 (value, data) => Boolean，优先于 filterKeys */
    filterMethod: { type: Function, default: null },
    /** el-tree 原生 filter-node-method，优先级最高 */
    filterNodeMethod: { type: Function, default: null },
    /** 搜索时是否自动展开命中节点的父级 */
    autoExpandFiltered: { type: Boolean, default: true },
    // ===== 选中与勾选 =====
    /** 当前选中节点 key（.sync） */
    selectedKey: { type: [String, Number], default: '' },
    /** 勾选节点 key 数组（.sync，受控） */
    checkedKeys: { type: Array, default: null },
    /** 默认勾选节点 key 数组（非受控） */
    defaultCheckedKeys: { type: Array, default: () => [] },
    /** 是否显示复选框 */
    showCheckbox: { type: Boolean, default: false },
    /** 父子勾选是否独立（true 表示不联动） */
    checkStrictly: { type: Boolean, default: false },
    /** 点击节点是否同时切换勾选态 */
    checkOnClickNode: { type: Boolean, default: false },
    // ===== 标题、文案与工具栏 =====
    /** 面板标题 */
    title: { type: String, default: '' },
    /** 「全部」入口文案 */
    allText: { type: String, default: '全部' },
    /** 搜索框占位文案 */
    filterPlaceholder: { type: String, default: '搜索' },
    /** 空数据文案 */
    emptyText: { type: String, default: '暂无数据' },
    /** 是否显示「全部」入口 */
    showAll: { type: Boolean, default: true },
    /** 是否显示搜索框 */
    showSearch: { type: Boolean, default: true },
    /** 是否显示展开/折叠全部按钮 */
    showExpandAll: { type: Boolean, default: true },
    /** 是否显示收起面板按钮 */
    showCollapseButton: { type: Boolean, default: true },
    /** 是否显示刷新按钮 */
    showRefresh: { type: Boolean, default: false },
    // ===== 展开、懒加载与交互 =====
    /** 是否默认展开全部（懒加载时强制关闭） */
    defaultExpandAll: { type: Boolean, default: true },
    /** 默认展开的节点 key 数组 */
    defaultExpandedKeys: { type: Array, default: () => [] },
    /** 是否懒加载子节点 */
    lazy: { type: Boolean, default: false },
    /** 懒加载函数 (node, resolve) => void */
    load: { type: Function, default: null },
    /** 懒加载时判断叶子节点的字段名 */
    leafKey: { type: String, default: 'leaf' },
    /** 树区域 loading 状态 */
    loading: { type: Boolean, default: false },
    /** 是否手风琴模式（同时只展开一个节点） */
    accordion: { type: Boolean, default: false },
    /** 点击节点是否触发展开/折叠 */
    expandOnClickNode: { type: Boolean, default: true },
    /** 是否高亮当前节点 */
    highlightCurrent: { type: Boolean, default: true },
    /** 是否允许拖拽 */
    draggable: { type: Boolean, default: false },
    /** 判断节点是否可拖 (node) => Boolean */
    allowDrag: { type: Function, default: null },
    /** 判断拖拽是否可放置 (draggingNode, dropNode, type) => Boolean */
    allowDrop: { type: Function, default: null },
    // ===== 面板布局：受控折叠、展开/收起宽度 =====
    /** 面板折叠状态（.sync，不传时用内部状态） */
    collapsed: { type: Boolean, default: undefined },
    /** 展开时面板宽度 */
    width: { type: [String, Number], default: 230 },
    /** 收起后面板宽度（仅留展开按钮） */
    collapsedWidth: { type: [String, Number], default: 24 }
  },
  data() {
    return {
      /** 非受控模式下的折叠状态 */
      innerCollapsed: false,
      selectionVisible: false,
      resolvedLabel: '',
      selectionLabel: '',
      labelRequest: 0,
      /** 当前搜索关键词 */
      keyword: '',
      /** 是否全部展开（驱动展开/折叠按钮的图标与文案） */
      allExpanded: !this.lazy && this.defaultExpandAll && !this.defaultExpandedKeys.length
    }
  },
  computed: {
    selectionDisabled() {
      return this.disabled || !!(this.elForm && this.elForm.disabled)
    },
    hasSelection() {
      return this.value !== '' && this.value !== null && this.value !== undefined
    },
    selectedLabel() {
      if (!this.hasSelection) return ''
      const path = this.findSelectionPath(this.data, this.value)
      return path.length ? this.formatSelectionPath(path) : this.selectionLabel || this.resolvedLabel
    },
    selectionPanelProps() {
      const props = { ...this.$props, ...this.$attrs }
      // 选择模式仅提供下拉外壳，树主体继续使用普通面板与完整属性代理。
      return {
        ...props, selection: false, width: '100%', collapsed: false,
        showCollapseButton: false, showAll: false, showRefresh: false,
        showCheckbox: false, selectedKey: this.value,
        showSearch: this.$options.propsData.showSearch === undefined ? this.filterable : this.showSearch,
        filterKeys: this.$options.propsData.filterKeys === undefined ? [this.nodeLabel] : this.filterKeys,
        expandOnClickNode: false,
        load: this.load ? (node, resolve) => this.load(node, children => {
          resolve(children)
          this.refreshSelectionLabel()
        }) : null
      }
    },
    selectionListeners() {
      const listeners = { ...this.$listeners }
      ;['input', 'change', 'node-click', 'node-expand'].forEach(event => delete listeners[event])
      return listeners
    },
    /** 折叠状态：受控时取 props.collapsed，否则取内部状态 */
    panelCollapsed() {
      return this.collapsed === undefined ? this.innerCollapsed : this.collapsed
    },
    /** 未声明的 el-tree 属性原样透传（indent / render-content / icon-class 等） */
    treeAttrs() {
      const attrs = { ...this.$attrs }
      delete attrs.class
      delete attrs.style
      return attrs
    },
    /** 自定义 node 插槽优先；只传 render-content 时交回 el-tree 原生渲染 */
    useNodeSlot() {
      const hasRenderContent = !!(this.$attrs['render-content'] || this.$attrs.renderContent)
      return !!this.$scopedSlots.node || !hasRenderContent
    },
    /** 已由本组件增强处理的树事件不走直传，其余 el-tree 事件原样透传 */
    treeListeners() {
      const nativeEvents = [
        'node-contextmenu', 'check-change', 'current-change',
        'node-drag-start', 'node-drag-enter', 'node-drag-leave',
        'node-drag-over', 'node-drag-end', 'node-drop'
      ]
      return nativeEvents.reduce((listeners, event) => {
        if (this.$listeners[event]) listeners[event] = this.$listeners[event]
        return listeners
      }, {})
    },
    /** el-tree 的 props 配置：label / children，按需补 disabled 与懒加载的 isLeaf */
    treeProps() {
      const props = {
        label: this.nodeLabel,
        children: this.childrenKey
      }
      if (this.disabledKey) props.disabled = this.disabledKey
      if (this.lazy) props.isLeaf = this.leafKey
      return props
    },
    /** 懒加载下不允许默认展开全部（节点尚未加载） */
    actualDefaultExpandAll() {
      return this.lazy ? false : this.defaultExpandAll
    },
    /** 标题/工具栏/按钮任一存在即渲染头部 */
    showHeader() {
      return !!(this.title || this.$slots.title || this.$slots.toolbar ||
        this.showRefresh || this.showExpandAll || this.showCollapseButton)
    },
    /** 展开/折叠按钮图标（全部展开时显示折叠图标） */
    expandToggleIcon() {
      return this.allExpanded ? 'el-icon-folder-add' : 'el-icon-folder-remove'
    },
    /** 展开/折叠按钮 tooltip 文案 */
    expandToggleText() {
      return this.allExpanded ? '折叠全部' : '展开全部'
    },
    /** 面板宽度样式：按折叠状态取 collapsedWidth 或 width，数字自动补 px */
    panelStyle() {
      const value = this.panelCollapsed ? this.collapsedWidth : this.width
      return {
        width: typeof value === 'number' ? `${value}px` : value,
        '--tree-panel-content-width': typeof this.width === 'number' ? `${this.width}px` : this.width
      }
    }
  },
  watch: {
    value: {
      immediate: true,
      handler() {
        this.selectionLabel = ''
        this.resolveSelectionLabel()
        if (this.selection) this.refreshSelectionLabel()
      }
    },
    labelResolver() { this.resolveSelectionLabel() },
    showPath() { this.refreshSelectionLabel(); this.resolveSelectionLabel() },
    selectionDisabled(value) { if (value) this.selectionVisible = false },
    selectionVisible(value) {
      if (value) this.$nextTick(() => this.refreshSelectionLabel())
    },
    /** 关键词变化：触发 el-tree 过滤并自动展开命中节点 */
    keyword(value) {
      this.applyFilter(value)
    },
    /** 外部选中 key 变化：同步 el-tree 高亮 */
    selectedKey(value) {
      this.syncCurrentKey(value)
    },
    /** 外部勾选变化：同步到 el-tree（深监听以捕获数组内部变动） */
    checkedKeys: {
      deep: true,
      handler(value) {
        if (Array.isArray(value)) this.setCheckedKeys(value)
      }
    },
    /** 数据变化：下一帧按默认展开/选中/勾选状态重新初始化树 */
    data() {
      this.$nextTick(() => {
        if (this.actualDefaultExpandAll) this.expandAll(true)
        this.syncCurrentKey(this.selectedKey)
        const checked = Array.isArray(this.checkedKeys) ? this.checkedKeys : this.defaultCheckedKeys
        if (checked && checked.length) this.setCheckedKeys(checked)
        this.syncExpandState()
      })
    }
  },
  /** 初次挂载：同步选中/勾选状态，并校正展开/折叠按钮状态 */
  mounted() {
    this.syncCurrentKey(this.selectedKey)
    if (Array.isArray(this.checkedKeys)) this.setCheckedKeys(this.checkedKeys)
    this.$nextTick(() => this.syncExpandState())
  },
  methods: {
    findSelectionPath(nodes, key, parents = []) {
      for (const data of nodes || []) {
        const path = parents.concat(data)
        if (String(data[this.nodeKey]) === String(key)) return path
        const found = this.findSelectionPath(data[this.childrenKey], key, path)
        if (found.length) return found
      }
      return []
    },
    formatSelectionPath(path) {
      const nodes = this.showPath ? path : path.slice(-1)
      return nodes.map(data => data[this.nodeLabel]).filter(label => label !== undefined && label !== null).join(this.pathSeparator)
    },
    async resolveSelectionLabel() {
      const request = ++this.labelRequest
      this.resolvedLabel = ''
      if (!this.selection || !this.hasSelection || !this.labelResolver) return
      try {
        // 序号同时覆盖 A→B→A 与 resolver 切换，旧请求不能覆盖新值。
        const label = await this.labelResolver(this.value)
        if (request === this.labelRequest) this.resolvedLabel = label || ''
      } catch (_) { /* 回显失败不影响继续选择 */ }
    },
    refreshSelectionLabel() {
      this.$nextTick(() => {
        const panel = this.$refs.selectionPanel
        const node = panel && panel.getNode(this.value)
        if (!node) return
        const path = []
        for (let current = node; current && current.level > 0; current = current.parent) path.unshift(current.data)
        this.selectionLabel = this.formatSelectionPath(path)
      })
    },
    selectNode(data, node, component) {
      const panel = this.$refs.selectionPanel
      const target = node || (panel && panel.getNode(data[this.nodeKey]))
      if (this.selectionDisabled || (target ? target.disabled : data[this.disabledKey])) {
        if (panel) panel.syncCurrentKey(this.value)
        return
      }
      ++this.labelRequest
      this.selectionLabel = ''
      this.$emit('input', data[this.nodeKey])
      this.$emit('change', data[this.nodeKey])
      this.$emit('node-click', data, target, component)
      this.selectionVisible = false
      this.refreshSelectionLabel()
    },
    clearSelection() {
      ++this.labelRequest
      this.resolvedLabel = ''
      this.selectionLabel = ''
      this.$emit('input', '')
      this.$emit('change', '')
      this.$emit('clear')
      this.selectionVisible = false
    },
    closeSelection() {
      this.selectionVisible = false
      if (this.$refs.selectionInput) this.$refs.selectionInput.focus()
    },
    handleSelectionKeydown(event) {
      if (this.selectionDisabled) return
      if (event.key === 'Escape' || event.key === 'Tab') {
        this.selectionVisible = false
        return
      }
      if (['ArrowDown', 'Enter', ' '].includes(event.key) && event.target.tagName !== 'BUTTON') {
        event.preventDefault()
        this.selectionVisible = true
        this.$nextTick(() => {
          const panel = this.$refs.selectionPanel
          const target = panel && panel.$el.querySelector('.el-tree-node.is-current, .el-tree-node')
          if (target) target.focus()
        })
      }
    },
    /** 面板左右收起/展开；collapsed 受控时同步 update:collapsed */
    setCollapsed(value) {
      this.innerCollapsed = value
      if (this.collapsed !== undefined) this.$emit('update:collapsed', value)
      this.$emit('collapse-change', value)
    },
    /** 节点选中：同步 selectedKey，并通知业务加载右侧内容 */
    handleNodeClick(node, treeNode, component) {
      this.$emit('update:selectedKey', node[this.nodeKey])
      this.$emit('node-click', node, treeNode, component)
    },
    /** “全部”入口：清空选中但保留树数据 */
    handleAllClick() {
      this.$emit('update:selectedKey', '')
      this.$emit('all-click')
    },
    /** 单节点展开：业务可监听后按父级查询子集，同时刷新单图标状态 */
    handleNodeExpand(node) {
      this.$emit('node-expand', node)
      this.syncExpandState()
    },
    /** 单节点折叠：刷新单图标状态 */
    handleNodeCollapse(node) {
      this.$emit('node-collapse', node)
      this.syncExpandState()
    },
    /** 复选变化：同步 checkedKeys，按钮/标签等业务可直接消费 */
    handleCheck(data, state) {
      this.$emit('check', data, state)
      this.$emit('update:checkedKeys', state.checkedKeys)
    },
    /** 有子节点，或懒加载明确不是叶子时按父节点展示 */
    isLeafNodeData(data) {
      const children = data ? data[this.childrenKey] : null
      if (Array.isArray(children) && children.length) return false
      if (this.lazy) return data && data[this.leafKey] === true
      return true
    },
    /** 节点图标：自定义 iconKey 优先，否则父级按展开状态切换文件夹，末级显示文档 */
    nodeIcon(node, data) {
      if (!data) return ''
      if (this.iconKey && data[this.iconKey]) return data[this.iconKey]
      if (!this.showNodeIcon) return ''
      if (this.isLeafNodeData(data)) return this.leafIcon
      return node && node.expanded ? this.folderExpandedIcon : this.folderIcon
    },
    filterNode(value, data) {
      if (!value) return true
      if (typeof this.filterNodeMethod === 'function') return this.filterNodeMethod(value, data)
      if (typeof this.filterMethod === 'function') return this.filterMethod(value, data)
      const keyword = String(value).trim().toLowerCase()
      return this.filterKeys.some(key =>
        String(data[key] === undefined || data[key] === null ? '' : data[key]).toLowerCase().includes(keyword)
      )
    },
    /** 展开/折叠全部；使用节点方法以兼容懒加载触发 */
    expandAll(expanded) {
      const tree = this.getTree()
      if (!tree || !tree.store) return
      tree.store._getAllNodes().forEach(node => {
        if (!node.isLeaf) {
          if (expanded) node.expand()
          else node.collapse()
        }
      })
      this.allExpanded = expanded
    },
    /** 折叠全部节点 */
    collapseAll() {
      this.expandAll(false)
    },
    /** 切换展开/折叠全部 */
    toggleExpandAll() {
      this.expandAll(!this.allExpanded)
    },
    /** 节点逐个展开/折叠后，按可展开节点刷新单图标状态 */
    syncExpandState() {
      this.$nextTick(() => {
        const tree = this.getTree()
        if (!tree || !tree.store) return
        const expandable = tree.store._getAllNodes().filter(node => !node.isLeaf)
        this.allExpanded = expandable.length > 0 && expandable.every(node => node.expanded)
      })
    },
    /**
     * 业务主动过滤树节点（设置关键词，由 watch 触发实际过滤）。
     *
     * @param {String} value 搜索关键词
     */
    filter(value) {
      this.keyword = value
    },
    /** 实际执行 el-tree 过滤，并在有关键词时展开命中节点的父级 */
    applyFilter(value) {
      const tree = this.getTree()
      if (!tree) return
      tree.filter(value)
      if (!value || !this.autoExpandFiltered) return
      // 搜索时展开命中节点及其父级，避免结果藏在折叠节点里
      this.$nextTick(() => {
        tree.store._getAllNodes().forEach(node => {
          if (node.visible && !node.isLeaf) node.expanded = true
        })
        this.syncExpandState()
      })
    },
    /** 设置当前选中节点 */
    setSelected(key) {
      this.$emit('update:selectedKey', key === null ? '' : key)
      this.syncCurrentKey(key === null ? '' : key)
    },
    /** 清空当前选中节点 */
    clearCurrent() {
      this.setSelected('')
    },
    /** 获取当前选中节点数据 */
    getSelectedNode() {
      const node = this.getNode(this.selectedKey)
      return node ? node.data : null
    },
    /** 直接取 el-tree 实例，未封装的方法也可完整使用 */
    getTree() {
      const panel = this.$refs.selectionPanel
      return this.selection ? (panel ? panel.getTree() : null) : this.$refs.tree || null
    },
    /** 按 key 获取 Element 节点（含展开/加载状态） */
    getNode(key) {
      const tree = this.getTree()
      if (!tree || key === '' || key === null || key === undefined) return null
      return tree.getNode(key) || null
    },
    /** 获取勾选节点主键 */
    getCheckedKeys(leafOnly = false) {
      const tree = this.getTree()
      return tree ? tree.getCheckedKeys(leafOnly) : []
    },
    /** 设置勾选节点主键 */
    setCheckedKeys(keys) {
      this.$nextTick(() => {
        const tree = this.getTree()
        if (tree) tree.setCheckedKeys(keys || [])
      })
    },
    // ===== 以下为常用 el-tree 方法代理，完整实例仍可通过 getTree() 获取 =====
    getCheckedNodes(leafOnly = false, includeHalfChecked = false) {
      const tree = this.getTree()
      return tree ? tree.getCheckedNodes(leafOnly, includeHalfChecked) : []
    },
    getHalfCheckedNodes() {
      const tree = this.getTree()
      return tree ? tree.getHalfCheckedNodes() : []
    },
    getHalfCheckedKeys() {
      const tree = this.getTree()
      return tree ? tree.getHalfCheckedKeys() : []
    },
    setCheckedNodes(nodes) {
      this.$nextTick(() => {
        const tree = this.getTree()
        if (tree) tree.setCheckedNodes(nodes || [])
      })
    },
    setChecked(key, checked, deep = true) {
      const tree = this.getTree()
      if (tree) tree.setChecked(key, checked, deep)
    },
    clearChecked() {
      this.setCheckedKeys([])
      this.$emit('update:checkedKeys', [])
    },
    getCurrentKey() {
      const tree = this.getTree()
      return tree ? tree.getCurrentKey() : ''
    },
    getCurrentNode() {
      const tree = this.getTree()
      return tree ? tree.getCurrentNode() : null
    },
    setCurrentKey(key) {
      const value = key === null || key === undefined ? '' : key
      this.syncCurrentKey(value)
      this.$emit('update:selectedKey', value)
    },
    setCurrentNode(node) {
      const tree = this.getTree()
      if (tree) tree.setCurrentNode(node)
    },
    updateKeyChildren(key, children) {
      const tree = this.getTree()
      if (tree) tree.updateKeyChildren(key, children)
    },
    append(data, parentNode) {
      const tree = this.getTree()
      if (tree) tree.append(data, parentNode)
    },
    remove(nodeData) {
      const tree = this.getTree()
      if (tree) tree.remove(nodeData)
    },
    insertBefore(data, refNode) {
      const tree = this.getTree()
      if (tree) tree.insertBefore(data, refNode)
    },
    insertAfter(data, refNode) {
      const tree = this.getTree()
      if (tree) tree.insertAfter(data, refNode)
    },
    /** 按 key 或节点取某棵子树的主键集合，用于父级筛选包含子集 */
    getSubtreeKeys(nodeOrKey, includeSelf = true) {
      if (nodeOrKey === '' || nodeOrKey === null || nodeOrKey === undefined) return []
      const target = typeof nodeOrKey === 'object'
        ? nodeOrKey
        : this.findNode(this.data, nodeOrKey)
      if (!target) return []
      const keys = []
      const walk = (node, root) => {
        if (!node) return
        if (includeSelf || !root) keys.push(node[this.nodeKey])
        ;(node[this.childrenKey] || []).forEach(child => walk(child, false))
      }
      walk(target, true)
      return keys
    },
    /** 当前选中节点及其全部子节点主键 */
    getSelectedSubtreeKeys(includeSelf = true) {
      return this.getSubtreeKeys(this.selectedKey, includeSelf)
    },
    /**
     * 按 key 递归查找节点数据（用于 getSelectedNode / getSubtreeKeys）。
     *
     * @param {Array} nodes 树节点数组
     * @param {*}     key   节点 key
     * @returns {Object|null} 节点数据
     */
    findNode(nodes, key) {
      for (const node of nodes || []) {
        if (node[this.nodeKey] === key) return node
        const found = this.findNode(node[this.childrenKey], key)
        if (found) return found
      }
      return null
    },
    /** 同步 el-tree 当前高亮节点（空值传 null 清除高亮） */
    syncCurrentKey(value) {
      this.$nextTick(() => {
        const tree = this.getTree()
        if (tree) tree.setCurrentKey(value === '' || value === null ? null : value)
      })
    }
  }
}
</script>

<style lang="scss" scoped>
.tree-panel {
  display: flex;
  flex: none;
  flex-direction: column;
  box-sizing: border-box;
  min-height: 0;
  position: relative;
  border-right: 1px solid var(--color-border-light);
  overflow: hidden;
  transition: width 0.28s ease;

  &.is-collapsed .tree-panel__content {
    opacity: 0;
    visibility: hidden;
    pointer-events: none;
    transition: opacity 0.18s ease, visibility 0s 0.28s;
  }
}

.tree-panel__content {
  display: flex;
  flex: 1;
  flex-direction: column;
  box-sizing: border-box;
  width: calc(var(--tree-panel-content-width) - 1px);
  padding-right: 10px;
  min-height: 0;
  transition: opacity 0.22s ease, visibility 0s;
}

.tree-panel__reference { width: 100%; }
.tree-panel__clear {
  padding: 0 4px;
  border: 0;
  background: transparent;
  color: inherit;
  cursor: pointer;
}
.tree-panel__dropdown {
  .tree-panel {
    border: 0;
    height: 320px;
  }
  .tree-panel__content { width: 100%; padding-right: 0; }
}

@media (prefers-reduced-motion: reduce) {
  .tree-panel,
  .tree-panel .tree-panel__content { transition: none; }
}

.tree-panel__header {
  display: flex;
  flex: none;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  min-width: 0;
  margin-bottom: 8px;
}

.tree-panel__title {
  color: var(--color-text);
  font-weight: 600;
  white-space: nowrap;
}

.tree-panel__tools {
  display: inline-flex;
  flex: none;
  align-items: center;
  gap: 2px;

  ::v-deep .el-button {
    padding: 2px;
    font-size: 15px;
  }
}

.tree-panel__search {
  flex: none;
  margin-bottom: 8px;
}

.tree-panel__all {
  flex: none;
  margin-bottom: 4px;
  padding: 6px 8px;
  border-radius: 4px;
  color: var(--el-color-primary, #409eff);
  font-size: 13px;
  cursor: pointer;

  &:hover,
  &.is-active {
    background: rgba(var(--el-color-primary-rgb, 64, 158, 255), 0.12);
  }
}

.tree-panel__tree-wrap {
  position: relative;
  flex: 1;
  min-height: 0;
}

.tree-panel__tree {
  height: 100%;
  overflow: auto;

  /* 节点悬浮用主色浅底；当前选中沿用侧栏菜单的主题选中色 */
  ::v-deep .el-tree-node__content {
    border-radius: 4px;
    transition: background-color 0.2s, color 0.2s;
  }

  ::v-deep .el-tree-node__content:hover {
    background-color: rgba(var(--el-color-primary-rgb, 64, 158, 255), 0.12);
    color: var(--el-color-primary, #409eff);
  }

  /* 当前选中沿用侧栏菜单的主题选中色（实底 + 高亮文字） */
  ::v-deep .el-tree-node.is-current > .el-tree-node__content {
    background-color: var(--color-menu-active-bg, var(--el-color-primary, #409eff));
    color: var(--color-menu-active-text, #fff);
  }

  ::v-deep .el-tree-node__content:hover .tree-panel__node-icon {
    color: var(--el-color-primary, #409eff);
  }

  ::v-deep .el-tree-node.is-current > .el-tree-node__content .tree-panel__node-icon {
    color: currentColor;
  }

  &.is-node-caret-hidden ::v-deep .el-tree-node__expand-icon {
    display: none;
  }

  /* 自绘实心小三角（参考若依 caret）：收起朝右 ▶，展开旋转朝下 ▼ */
  ::v-deep .el-tree-node__expand-icon {
    position: relative;
    width: 14px;
    height: 14px;
    color: transparent;
    transform: none;
    transition: none;

    &::before {
      content: '';
      position: absolute;
      top: 3px;
      left: 3px;
      width: 0;
      height: 0;
      border-top: 4px solid transparent;
      border-bottom: 4px solid transparent;
      /* border-left 三角天然朝右 ▶：收起态不旋转，展开态转 90° 朝下 ▼ */
      border-left: 6px solid var(--color-text-secondary, #909399);
      transform: none;
      transition: transform 0.18s ease;
    }

    &.expanded {
      transform: none;

      &::before {
        transform: rotate(90deg);
      }
    }

    &.is-leaf::before {
      display: none;
    }

    &.is-loading {
      color: var(--color-text-secondary, #909399);

      &::before {
        display: none;
      }
    }
  }

  ::v-deep .el-tree-node__content:hover .el-tree-node__expand-icon::before {
    border-left-color: var(--el-color-primary, #409eff);
  }

  ::v-deep .el-tree-node.is-current > .el-tree-node__content .el-tree-node__expand-icon::before {
    border-left-color: currentColor;
  }
}

.tree-panel__node {
  display: inline-flex;
  align-items: center;
  min-width: 0;
}

.tree-panel__node-icon {
  flex: none;
  margin-right: 4px;
  color: var(--color-text-secondary, #909399);

  /* 文件夹跟随主题主色 */
  &.is-folder {
    color: var(--el-color-primary, #409eff);
  }
}

/* 树右缘垂直居中的收起/展开手柄（« / ›），颜色跟随主题主色 */
.tree-panel__collapse-handle {
  position: absolute;
  top: 50%;
  right: 0;
  z-index: 2;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 18px;
  height: 34px;
  padding: 0;
  border: 1px solid var(--color-border-light);
  border-right: none;
  border-radius: 12px 0 0 12px;
  background: var(--color-card-bg, #fff);
  color: var(--el-color-primary, #409eff);
  font-size: 13px;
  cursor: pointer;
  transform: translateY(-50%);
  transition: width 0.28s ease;

  &:hover {
    width: 22px;
  }
}
</style>
