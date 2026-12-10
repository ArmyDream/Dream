<template>
  <!--
    配置式查询表单：响应式栅格 + 按行折叠。
    字段按容器尺寸自动分列（侧栏折叠、窗口缩放、全屏时实时重算），列数不因字段少而收紧。
    操作按钮默认（auto）交给同级 DynamicTable 的工具栏；页面没有表格时自动回退到底部一行。
  -->
  <div ref="wrap" class="search-form-wrap">
    <el-form :inline="true" :model="model" class="search-form" @submit.native.prevent="$emit('search')">
      <div class="search-grid" :style="gridStyle">
        <el-form-item v-for="item in groups.visible" :key="item.prop" :label="item.label">
          <!-- 自定义字段插槽 -->
          <slot v-if="item.slot" :name="item.slot" :item="item" :model="model" />
          <SearchField
            v-else
            fluid
            :item="item"
            :model="model"
            :options="optionsFor(item)"
            :loading="!!loadingMap[item.prop]"
            :default-width="width"
            :range-width="rangeWidth"
            @enter="$emit('search')"
            @change="handleFieldChange"
          />
        </el-form-item>
      </div>

      <!-- 折叠区：超出行数的字段，Grid 0fr->1fr 纯 CSS 过渡 -->
      <div v-if="groups.expandable" class="expand-area" :class="{ open: expanded }">
        <div class="expand-area-inner">
          <div class="search-grid" :style="gridStyle">
            <el-form-item v-for="item in groups.overflow" :key="item.prop" :label="item.label">
              <slot v-if="item.slot" :name="item.slot" :item="item" :model="model" />
              <SearchField
                v-else
                fluid
                :item="item"
                :model="model"
                :options="optionsFor(item)"
                :loading="!!loadingMap[item.prop]"
                :default-width="width"
                :range-width="rangeWidth"
                @enter="$emit('search')"
                @change="handleFieldChange"
              />
            </el-form-item>
          </div>
        </div>
      </div>

      <!-- 底部操作行（action-placement="bottom" / 无表格回退）：展开居中，查询重置靠右 -->
      <div
        v-if="showBottomActions && (showActions || (showToggle && groups.expandable))"
        class="search-actions"
      >
        <el-button
          v-if="showToggle && groups.expandable"
          type="text"
          class="toggle-btn"
          :class="expanded ? 'is-expanded' : 'is-collapsed'"
          @click="toggleExpand"
        >
          <span class="dream-chevron"><span class="chevron-mark"></span></span>
          {{ expanded ? '收起搜索条件' : '展开搜索条件' }}
        </el-button>
        <div v-if="showActions" class="search-actions-buttons">
          <el-button type="primary" icon="el-icon-search" @click="$emit('search')">查询</el-button>
          <el-button icon="el-icon-refresh" @click="handleReset">重置</el-button>
        </div>
      </div>
    </el-form>
  </div>
</template>

<script>
import SearchField from './SearchField.vue'
import {
  DEFAULT_WIDTH, buildInitialValues, buildSearchParams,
  cloneValue, emptyValue, splitItemsByRows
} from './fieldConfig'

/**
 * 配置式查询表单：响应式栅格 + 折叠动画 + 默认值/联动/统一宽度。
 *
 * 折叠原理：
 *   ResizeObserver 观察容器宽度 → 按「单列最小宽度」算出每行列数 →
 *   收起态可见数 = 列数 × showRows，多余项放入折叠区；
 *   折叠区用 grid-template-rows: 0fr -> 1fr 过渡，收起后 visibility 隐藏防止 Tab 聚焦。
 *   列数只由尺寸决定，字段少时也不会被拉成半行宽。
 *
 * props:
 *   items: [{
 *     prop, label,
 *     type: 'input'(默认) | 'select' | 'dict' | 'cascader' | 'tree' | 'number' | 'switch'
 *         | 'year' | 'month' | 'date' | 'datetime'
 *         | 'yearrange' | 'monthrange' | 'daterange' | 'datetimerange',
 *         注：yearrange 由两个年份选择器拼成（Element UI 2.x 无 yearrange 面板），值仍是 [起年, 止年]
 *     defaultValue:  默认值（重置回到它；未配则取挂载时 model 里的现值）。
 *                    时间字段可写预设 'today'/'yesterday'/'last7days'/'last30days'/'thisMonth'/
 *                    'lastMonth'/'thisYear'/'lastYear'/'now'，或 { preset }、(now)=>值、显式值；
 *                    多选字段可写逗号串（如 'fe,be'），自动拆成数组回显
 *     disabled:      布尔或 (model) => boolean，禁用整个控件
 *     readonly:      文本框只读（可选不可改，区别于 disabled）
 *     editable:      时间框是否允许手输，false = 只能选（默认 true）
 *     hidden:        布尔或 (model) => boolean，不渲染也不占可见名额，值仍参与查询
 *     width:         单个宽度，数字按 px；配了就用固定宽度，否则撑满所在栅格列
 *     options:       数组，或 (model) => Promise<数组 | { data: 数组 }>（远程/联动）
 *     deps:          联动父字段 prop 数组，父值变化时清空本字段并重载 options
 *     keepValue:     联动重载时保留本字段原值（默认清空）
 *     shortcuts:     时间快捷选择，默认不开；true 用内置预设，也可传 [{ text, value }]
 *     multiple:      select / dict / tree 多选；cascader 多选写在 props.multiple
 *     separator:     多选参数拼接分隔符，默认逗号
 *     joinMultiple:  多选参数是否拼成串，默认 true；false 改发数组
 *     checkStrictly: 树多选父子不关联（选上级不连带下级、选满下级也不连带上级）
 *     checkOnClickNode / accordion: 树点节点即勾选 / 手风琴展开
 *     lazyLoad:      cascader 逐级懒加载，可用 @/utils/cascader 的 cascaderLazyLoad(fetchChildren,{leafLevel}) 适配接口
 *     startProp / endProp: 范围值拆成两个后端字段（GE + LE）；不配则原样发数组（BETWEEN）
 *     slot:          自定义插槽名
 *   }]
 *   model:            查询条件对象（必填）
 *   showRows:         收起态最多显示几行（默认 1；需要默认两行可传 2）
 *   showActions:      是否显示「查询 / 重置」按钮（默认 true）
 *   showToggle:       是否显示「展开 / 收起」按钮（默认 true；false 时所有字段常显、不再折叠）
 *   actionPlacement:  按钮渲染位置。'auto'(默认) 有同级 DynamicTable 时交给工具栏、没有表格自动回退到底部；
 *                     'toolbar' 强制交给表格工具栏；'bottom' 固定底部一行；
 *                     'none' 不渲染任何按钮（此时也不折叠，字段全部常显）
 *   width:            未配 width 的字段在固定宽度场景下的默认值（默认 180px）
 *   rangeWidth:       全局范围框宽度（默认按类型：日期 260px、日期时间 360px）
 *
 * events:
 *   @search: 点击查询 / 回车（工具栏按钮也走这个回调）
 *   @reset:  点击重置（组件已把默认值写回 model，页面只需再查一次）
 *
 * methods（供工具栏按钮调用）:
 *   getParams():   按 items 规则组装后端查询参数
 *   submit():      触发一次查询，复用页面 @search 回调
 *   reset():       写回默认值并通知页面重查
 *   toggleExpand(): 切换折叠区
 */
export default {
  name: 'SearchForm',
  components: { SearchField },
  props: {
    items: { type: Array, default: () => [] },
    model: { type: Object, required: true },
    showRows: { type: Number, default: 1 },
    showActions: { type: Boolean, default: true },
    showToggle: { type: Boolean, default: true },
    actionPlacement: { type: String, default: 'auto' },
    width: { type: [String, Number], default: DEFAULT_WIDTH },
    rangeWidth: { type: [String, Number], default: '' }
  },
  data() {
    return {
      expanded: false,
      formWidth: 0,
      /** 是否已被同级 DynamicTable 工具栏接管按钮（由表格在 mounted 时设置） */
      toolbarOwner: false,
      initialValues: {},
      resolvedOptions: {},
      loadingMap: {},
      /* 请求序号：快速切换父级时丢弃过期响应，避免旧选项覆盖新选项 */
      loadSeq: {},
      depSnapshot: {}
    }
  },
  computed: {
    /** 按容器宽度与行数分组；关闭展开按钮、或完全不渲染按钮时都不折叠 */
    groups() {
      return splitItemsByRows(this.items, {
        formWidth: this.formWidth,
        showRows: this.showRows,
        collapsible: this.showToggle && this.actionPlacement !== 'none'
      }, this.model)
    },
    /** 底部按钮行：只有真的被表格工具栏接管才隐藏，页面没有表格时一律回退，按钮不丢失 */
    showBottomActions() {
      if (this.actionPlacement === 'bottom') return true
      if (this.actionPlacement === 'none') return false
      return !this.toolbarOwner
    },
    /** 常显区与折叠区共用同一套列数，展开后两行仍然对齐 */
    gridStyle() {
      return { gridTemplateColumns: `repeat(${this.groups.columns}, minmax(0, 1fr))` }
    },
    /** 配了 deps 的联动字段 */
    linkedItems() {
      return this.items.filter(item => item && item.prop && Array.isArray(item.deps) && item.deps.length)
    }
  },
  watch: {
    model: {
      deep: true,
      handler() {
        this.syncLinked()
      }
    }
  },
  created() {
    this.initialValues = buildInitialValues(this.items, this.model)
    Object.keys(this.initialValues).forEach(prop => {
      if (this.model[prop] === undefined) this.$set(this.model, prop, cloneValue(this.initialValues[prop]))
    })
    /* 函数式 options 首次加载；后续只在 deps 变化时重载，避免每敲一个字就打一次接口 */
    this.items.forEach(item => {
      if (item && item.prop && typeof this.optionSource(item) === 'function' && !item.deps) {
        this.loadOptions(item)
      }
    })
    this.syncLinked(true)
  },
  mounted() {
    this.observeWidth()
  },
  beforeDestroy() {
    if (this.resizeObserver) this.resizeObserver.disconnect()
    window.removeEventListener('resize', this.measureWidth)
  },
  methods: {
    /** 容器宽度：侧栏折叠、窗口缩放、内容区全屏都会改变它 */
    measureWidth() {
      const width = this.$el && this.$el.clientWidth
      if (width && Math.abs(width - this.formWidth) > 1) this.formWidth = width
    },
    observeWidth() {
      this.measureWidth()
      if (typeof ResizeObserver !== 'undefined') {
        this.resizeObserver = new ResizeObserver(this.measureWidth)
        this.resizeObserver.observe(this.$el)
      } else {
        window.addEventListener('resize', this.measureWidth)
      }
    },
    /** 由 DynamicTable 调用：按钮已交给工具栏时收起自己的底部按钮行 */
    setToolbarOwner(value) {
      this.toolbarOwner = !!value
    },
    optionSource(item) {
      return item.options !== undefined ? item.options : item.data
    },
    optionsFor(item) {
      if (Object.prototype.hasOwnProperty.call(this.resolvedOptions, item.prop)) {
        return this.resolvedOptions[item.prop]
      }
      const source = this.optionSource(item)
      return Array.isArray(source) ? source : []
    },
    /** 远程/函数选项：兼容直接返回数组与返回接口响应 { data: [] } */
    async loadOptions(item) {
      const source = this.optionSource(item)
      if (typeof source !== 'function') {
        this.$set(this.resolvedOptions, item.prop, Array.isArray(source) ? source : [])
        return
      }
      const seq = (this.loadSeq[item.prop] || 0) + 1
      this.loadSeq[item.prop] = seq
      this.$set(this.loadingMap, item.prop, true)
      try {
        const result = await source(this.model)
        const list = Array.isArray(result) ? result : ((result && Array.isArray(result.data)) ? result.data : [])
        if (this.loadSeq[item.prop] === seq) this.$set(this.resolvedOptions, item.prop, list)
      } catch (e) {
        if (this.loadSeq[item.prop] === seq) this.$set(this.resolvedOptions, item.prop, [])
      } finally {
        if (this.loadSeq[item.prop] === seq) this.$set(this.loadingMap, item.prop, false)
      }
    },
    /** 父字段变化 → 清空子字段并重载选项；首次只加载不清值 */
    syncLinked(first) {
      this.linkedItems.forEach(item => {
        const signature = JSON.stringify(item.deps.map(dep => this.model[dep]))
        const prev = this.depSnapshot[item.prop]
        this.depSnapshot[item.prop] = signature
        if (prev === undefined) {
          this.loadOptions(item)
          return
        }
        if (prev !== signature) {
          if (!first && !item.keepValue) this.$set(this.model, item.prop, emptyValue(item))
          this.loadOptions(item)
        }
      })
    },
    handleFieldChange({ prop }) {
      this.$emit('field-change', { prop, model: this.model })
    },
    /** 重置：写回默认值快照，再通知页面重新查询 */
    handleReset() {
      Object.keys(this.initialValues).forEach(key => {
        this.$set(this.model, key, cloneValue(this.initialValues[key]))
      })
      this.$emit('reset', cloneValue(this.initialValues))
    },
    /** 供工具栏按钮调用：触发一次查询（沿用页面 @search 回调，不重复组装参数） */
    submit() {
      this.$emit('search')
    },
    /** 供工具栏按钮调用：重置条件（页面监听 @reset 后自行重查） */
    reset() {
      this.handleReset()
    },
    /** 供工具栏按钮调用：切换折叠区 */
    toggleExpand() {
      this.expanded = !this.expanded
    },
    /** 供页面取参：this.$refs.search.getParams() */
    getParams() {
      return buildSearchParams(this.model, this.items)
    }
  }
}
</script>

<style lang="scss" scoped>
.search-form-wrap {
  /* 外层 .app-card 已提供卡片背景与内边距，这里不再叠一层 */
  padding: 0;
  background: transparent;
}

.search-form {
  .search-grid {
    display: grid;
    /* 兜底列数，运行时由 :style="gridStyle" 覆盖 */
    grid-template-columns: repeat(3, minmax(0, 1fr));
    column-gap: 12px;
  }

  /* inline 表单项改成栅格单元：label 按内容定宽不折行，控件吃满该列剩余宽度 */
  &.el-form--inline .el-form-item {
    display: flex;
    align-items: center;
    min-width: 0;
    margin-right: 0;
    margin-bottom: 8px;
    /* Element 用 display:table 伪元素清浮动，在 flex 里会变成多余的 flex item */
    &::before,
    &::after { display: none; }
  }
  /* label / content 是 el-form-item 的内部结构，必须穿透 scoped 才能命中，
     否则 content 会把 label 压成竖排，控件也吃不满列宽 */
  .search-grid ::v-deep .el-form-item__label {
    flex: 0 0 auto;
    white-space: nowrap;
  }
  .search-grid ::v-deep .el-form-item__content {
    flex: 1;
    min-width: 0;
  }
  /* 自定义 slot 控件也撑满列（排除开关，避免拉伸轨道） */
  .search-grid ::v-deep .el-form-item__content > :not(.search-field):not(.el-switch) {
    width: 100% !important;
    max-width: 100%;
  }
  .search-grid .search-field {
    width: 100%;
  }

  /* 独立底部操作行：三列栅格让展开按钮居中、查询/重置靠右 */
  .search-actions {
    display: grid;
    grid-template-columns: 1fr auto 1fr;
    align-items: center;
    width: 100%;
    min-height: 32px;
  }
  .search-actions .search-actions-buttons {
    grid-column: 3;
    justify-self: end;
    display: inline-flex;
    align-items: center;
    gap: 8px;
  }
  /* 展开入口跟随主题主色：--el-color-primary / --el-color-primary-rgb 由 utils/theme.js 注入到 html，
     切换主题色时文字、箭头和 hover 态一起变；箭头样式见全局 .dream-chevron */
  .toggle-btn {
    display: inline-flex;
    align-items: center;
    grid-column: 2;
    justify-self: center;
    padding: 0 4px;
    font-size: 12px;
    color: var(--el-color-primary, #409eff);
    &:hover,
    &:focus {
      color: rgba(var(--el-color-primary-rgb, 64, 158, 255), 0.8);
    }
  }

  /* 折叠区：Grid 0fr/1fr 过渡 */
  .expand-area {
    display: grid;
    grid-template-rows: 0fr;
    opacity: 0;
    visibility: hidden;
    transition: grid-template-rows 0.28s cubic-bezier(0.4, 0, 0.2, 1),
      opacity 0.28s cubic-bezier(0.4, 0, 0.2, 1), visibility 0s 0.28s;

    &.open {
      grid-template-rows: 1fr;
      opacity: 1;
      visibility: visible;
      transition: grid-template-rows 0.28s cubic-bezier(0.4, 0, 0.2, 1),
        opacity 0.28s cubic-bezier(0.4, 0, 0.2, 1);
    }
    .expand-area-inner {
      min-height: 0;
      overflow: hidden;
    }
  }
}
</style>
