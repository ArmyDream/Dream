<template>
  <!--
    动态表格组件（核心）：
    - 根据 pageKey 拉取后端合并列视图，只渲染 visible=true 的列；不传 pageKey 则纯用 defaultColumns（不发请求）
    - 工具栏「列设置」弹窗：勾选 / 排序 / 列宽 / 固定，保存与重置都有
      列配置走「本地求快 + 服务器求稳」：接口下发的列按当前用户落库（localStorage 只作首屏缓存），
      接口没下发列（纯前端页 / page_key 未配置）时 localStorage 就是权威存储，重置即清掉
    - 操作列：show-actions / action-fixed 由业务定默认，业务展示时刷新右侧还有「操作列设置」入口
      内容可用 #actions 插槽，或用 actions 配置（平铺超 max-actions 自动收进「更多」）
    - 单元格：业务没写 #col-{field} 插槽时，按列定义的渲染元数据出内容（tag / switch / image、
      复制图标、蓝色可点击、值格式化）；写了插槽就以业务为准，配置项在该列不生效。
      交互只往外发事件，落库由业务实现：@cell-click(col, row)、@cell-switch(col, row, value)
    - 内置与后端 IPage 对接的分页条
  -->
  <div class="dynamic-table">
    <div v-if="showToolbar" class="table-toolbar">
      <div class="left">
        <slot name="toolbar" :selection="selection" />
      </div>
      <div class="right">
        <!-- 查询表单操作按钮：与全屏/刷新等图标同排，放在图标组左侧 -->
        <span v-if="showSearchActions && searchForm()" class="toolbar-search-actions">
          <el-button
            v-if="searchForm().showActions"
            type="primary"
            icon="el-icon-search"
            @click="handleToolbarSearch"
          >查询</el-button>
          <el-button
            v-if="searchForm().showActions"
            icon="el-icon-refresh"
            @click="handleToolbarReset"
          >重置</el-button>
          <el-button
            v-if="searchForm().showToggle && searchForm().groups.expandable"
            type="text"
            class="toolbar-toggle-btn"
            :class="searchForm().expanded ? 'is-expanded' : 'is-collapsed'"
            @click="handleToolbarToggle"
          >
            <span class="dream-chevron"><span class="chevron-mark"></span></span>
            {{ searchForm().expanded ? '收起' : '展开' }}
          </el-button>
        </span>
        <FullscreenToggle />
        <!-- 图标按钮的说明统一用 el-tooltip 气泡（原生 title 是系统样式，和项目主题不一致） -->
        <el-tooltip :content="searchVisible ? '隐藏查询' : '显示查询'" placement="bottom" :open-delay="300">
          <el-button icon="el-icon-search" circle @click="$emit('update:searchVisible', !searchVisible)" />
        </el-tooltip>
        <el-tooltip content="刷新" placement="bottom" :open-delay="300">
          <el-button icon="el-icon-refresh" circle @click="refresh" />
        </el-tooltip>
        <!-- 只要有列就能设置：后端列存用户配置接口，默认列存 localStorage -->
        <el-tooltip v-if="columns.length" :content="remoteColumns ? '列设置' : '列设置（保存在本地）'" placement="bottom" :open-delay="300">
          <el-button icon="el-icon-setting" circle @click="openColumnSetting" />
        </el-tooltip>
        <el-tooltip v-if="hasActions" content="操作列设置" placement="bottom" :open-delay="300">
          <el-button icon="el-icon-s-operation" circle @click="actionDialogVisible = true" />
        </el-tooltip>
      </div>
    </div>

    <!-- 表格区域：外层吃掉列表页剩余高度，el-table 固定高度后由表体自己滚动、表头不动 -->
    <div class="table-body">
      <!--
        列集合（显隐/顺序）变化时整表一次性重建：Element UI 2.x 的 el-table-column 在
        mounted 时按 hiddenColumns 的 DOM 顺序 insertColumn、destroyed 时 removeColumn，
        逐列换 key 会让新旧列组件交错销毁/创建，注册顺序错乱，末尾列只剩表头、单元格空白
        （只能 F5 重挂载才恢复）。把指纹放在表格上，新表从零注册全部列即可避免。
        只改列宽/固定时指纹不变，走响应式更新 + doLayout，不会重建表格。
      -->
      <el-table
        :key="columnsSign"
        ref="elTable"
        v-loading="loading"
        :height="tableHeight"
        :data="tableData"
        border
        stripe
        :row-key="rowKey"
        :default-expand-all="defaultExpandAll"
        :lazy="lazy"
        :load="load"
        :tree-props="treeProps"
        :header-cell-class-name="headerCellClassName"
        @selection-change="handleSelectionChange"
        @sort-change="handleSortChange"
      >
        <el-table-column
          v-if="showSelection"
          type="selection"
          width="45"
          align="center"
          :fixed="hasLeftFixed ? 'left' : false"
          :selectable="selectionSelectable"
        />
        <!-- 序号列：默认显示，业务可用 show-index 关闭，列设置弹窗里可临时开关/切换换页递增 -->
        <el-table-column
          v-if="indexSetting.visible"
          type="index"
          :label="indexLabel"
          :width="indexWidth"
          :index="indexMethod"
          align="center"
          :fixed="hasLeftFixed ? 'left' : false"
        />
        <el-table-column
          v-for="col in visibleColumns"
          :key="col.field"
          :prop="col.field"
          :label="col.label"
          :width="col.width || undefined"
          :min-width="col.minWidth || 100"
          :align="col.align || 'center'"
          :fixed="useFixed ? (col.fixed || false) : false"
          :sortable="col.sortable === true ? 'custom' : false"
          show-overflow-tooltip
        >
          <template slot-scope="scope">
            <slot :name="'col-' + col.field" :row="scope.row" :index="scope.$index">
              <!-- 业务没写插槽才走列定义的渲染配置；写了插槽就以业务为准，配置里的 show_type 等自然失效 -->
              <TableCell
                :col="col"
                :row="scope.row"
                @cell-click="(c, row) => $emit('cell-click', c, row)"
                @cell-switch="(c, row, value) => $emit('cell-switch', c, row, value)"
              />
            </slot>
          </template>
        </el-table-column>
        <!-- 操作列：业务用 show-actions / action-fixed 定默认，用户可在工具栏「操作列设置」里临时改 -->
        <el-table-column
          v-if="showActionColumn"
          label="操作"
          :width="actionSetting.width"
          align="center"
          :fixed="useFixed ? (actionSetting.fixed || false) : false"
        >
          <template slot-scope="scope">
            <slot name="actions" :row="scope.row" :index="scope.$index">
              <!-- 未用 #actions 插槽时走配置式：平铺超过上限的按钮自动收进「更多」 -->
              <TableActions :actions="actions" :row="scope.row" :max="actionSetting.max" />
            </slot>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 无数据时不显示分页条：树表（menu/dept/area）本就无分页，空列表统一只剩「暂无数据」才一致 -->
    <el-pagination
      v-if="pagination && total > 0"
      class="pagination-container"
      background
      layout="total, sizes, prev, pager, next, jumper"
      :total="total"
      :current-page.sync="page.pageNum"
      :page-size.sync="page.pageSize"
      :page-sizes="[10, 20, 30, 50, 100]"
      @current-change="fetchList"
      @size-change="handleSizeChange"
    />

    <!-- 列设置弹窗 -->
    <BaseDialog
      title="列设置"
      :visible.sync="columnDialogVisible"
      width="850px"
      :draggable="false"
      :maximizable="false"
      :minimizable="false"
    >
      <!-- 网络不通时展示的是本机缓存，说明清楚免得用户以为保存失败或被别人改了 -->
      <el-alert
        v-if="columnsStale"
        type="warning"
        show-icon
        :closable="false"
        title="列配置接口未连通，当前是本机上次保存的配置"
        style="margin-bottom: 10px"
      />
      <!-- 序号列是固定列，不参与动态列的排序/落库，在这里单独配置 -->
      <div class="index-setting">
        <span class="index-setting-title">序号列</span>
        <span class="index-option">
          <el-switch v-model="indexSetting.visible" />
          <span>显示</span>
        </span>
        <span class="index-option">
          <el-switch v-model="indexSetting.continuous" :disabled="!indexSetting.visible" />
          <span>换页递增</span>
        </span>
        <span class="setting-tip">关闭「换页递增」时每页从 1 开始；此处设置仅当前会话有效，不影响后端列配置</span>
      </div>
      <!-- 不设 max-height：交给 BaseDialog 内容区统一滚动，避免弹窗与表格各出一条滚动条 -->
      <el-table :data="settingColumns" size="mini" border>
        <el-table-column label="显示" width="60" align="center">
          <template slot-scope="scope">
            <el-checkbox
              v-model="scope.row._visible"
              :disabled="scope.row.mustShow === true"
            />
          </template>
        </el-table-column>
        <el-table-column prop="label" label="列名" min-width="120" />
        <el-table-column prop="field" label="字段" min-width="100" />
        <el-table-column label="显示顺序" width="110" align="center">
          <template slot-scope="scope">
            <el-button
              icon="el-icon-top"
              size="mini"
              circle
              :disabled="scope.$index === 0"
              @click="moveColumn(scope.$index, -1)"
            />
            <el-button
              icon="el-icon-bottom"
              size="mini"
              circle
              :disabled="scope.$index === settingColumns.length - 1"
              @click="moveColumn(scope.$index, 1)"
            />
          </template>
        </el-table-column>
        <el-table-column label="宽度" width="150" align="center">
          <template slot-scope="scope">
            <el-input-number
              v-model="scope.row.width"
              size="mini"
              :min="0"
              :max="800"
              controls-position="right"
              style="width: 90px"
            />
          </template>
        </el-table-column>
        <el-table-column label="固定" width="110" align="center">
          <template slot-scope="scope">
            <el-select v-model="scope.row.fixed" size="mini" clearable placeholder="无">
              <el-option label="左" value="left" />
              <el-option label="右" value="right" />
            </el-select>
          </template>
        </el-table-column>
      </el-table>
      <template #footer>
        <!-- 列没进后端配置时说明清楚存哪儿，免得用户以为换个浏览器也能看到 -->
        <span v-if="!remoteColumns" class="setting-tip">本页列未走后端配置，设置只保存在当前浏览器</span>
        <el-button @click="handleResetColumns">重置默认</el-button>
        <el-button @click="columnDialogVisible = false">{{ BUTTON_TEXTS.CANCEL }}</el-button>
        <el-button type="primary" :loading="saving" @click="handleSaveColumns">确 定</el-button>
      </template>
    </BaseDialog>

    <!-- 操作列设置：改动即时生效、只影响当前会话（操作列不是后端列配置的一行，不落库） -->
    <BaseDialog
      title="操作列设置"
      :visible.sync="actionDialogVisible"
      width="440px"
      :draggable="false"
      :maximizable="false"
      :minimizable="false"
    >
      <el-form label-width="90px" size="small">
        <el-form-item label="显示操作列">
          <el-switch v-model="actionSetting.visible" />
        </el-form-item>
        <el-form-item label="固定位置">
          <el-radio-group v-model="actionSetting.fixed" :disabled="!actionSetting.visible">
            <el-radio-button label="left">左固定</el-radio-button>
            <el-radio-button label="right">右固定</el-radio-button>
            <el-radio-button label="">不固定</el-radio-button>
          </el-radio-group>
          <div class="setting-tip">列总宽未超出容器时会自动取消固定，否则固定层会压住最后一列</div>
        </el-form-item>
        <el-form-item label="列宽">
          <el-input-number
            v-model="actionSetting.width"
            :min="80"
            :max="400"
            :step="10"
            controls-position="right"
            :disabled="!actionSetting.visible"
          />
          <span class="setting-tip">px，按钮多时适当加宽</span>
        </el-form-item>
        <el-form-item v-if="!$scopedSlots.actions" label="平铺上限">
          <el-input-number v-model="actionSetting.max" :min="0" :max="8" controls-position="right" />
          <span class="setting-tip">0 = 全平铺，超出部分收进「更多」</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="resetActionSetting">恢复默认</el-button>
        <el-button type="primary" @click="actionDialogVisible = false">完 成</el-button>
      </template>
    </BaseDialog>
  </div>
</template>

<script>
import { getUserColumns, saveUserColumns, resetUserColumns } from '@/api/column'
import FullscreenToggle from '@/components/FullscreenToggle/index.vue'
import TableActions from '@/components/TableActions/index.vue'
import TableCell from './TableCell.vue'

/** 勾选列宽度，与模板里 type=selection 列的 width 保持一致，参与是否溢出的计算 */
const SELECTION_WIDTH = 45
/** 列设置本地存储前缀（键 = 前缀 + pageKey，无 pageKey 的纯前端页用路由 path） */
// v2 使用统一 sortNo 结构；旧 key 自然停用，不迁移或删除用户旧缓存。
const COLUMN_STORAGE_PREFIX = 'dream-columns:v2:'
/** 本地列设置语义：接口下发的列以服务器为准，这份只是覆盖项，只记这些键 */
const LOCAL_COLUMN_KEYS = ['field', 'visible', 'width', 'fixed', 'sortNo']
/** 首屏缓存有效期（天）：超期就当没缓存，后端列定义改过别再用旧形状渲染 */
const COLUMN_CACHE_DAYS = 7

export default {
  name: 'DynamicTable',
  components: { FullscreenToggle, TableActions, TableCell },
  props: {
    /** 页面标识（如 sys:user）。留空则不发列配置请求，直接使用 defaultColumns（纯前端页面用） */
    pageKey: {
      type: String,
      default: ''
    },
    /** 分页取数函数：(pageQuery) => Promise<R<IPage>> */
    fetchData: {
      type: Function,
      required: true
    },
    /** 操作列宽度（业务默认值，工具栏「操作列设置」可临时调整） */
    actionWidth: {
      type: [String, Number],
      default: 180
    },
    /** 是否显示工具栏（刷新、列设置等；嵌入式弹窗可关闭） */
    showToolbar: {
      type: Boolean,
      default: true
    },
    /** 是否显示勾选列（默认显示；只读弹窗可关闭） */
    showSelection: {
      type: Boolean,
      default: true
    },
    /** 行是否可勾选：(row, index) => Boolean */
    selectionSelectable: {
      type: Function,
      default: () => true
    },
    /** 是否显示序号列（位于勾选列右侧，默认显示；只读页/树表可关掉） */
    showIndex: {
      type: Boolean,
      default: true
    },
    /** 序号列表头文字 */
    indexLabel: {
      type: String,
      default: '序号'
    },
    /** 序号列宽度 */
    indexWidth: {
      type: [String, Number],
      default: 60
    },
    /** 业务是否展示操作列：false 时整列与其设置入口都不出现（只读页、按状态切换的页面） */
    showActions: {
      type: Boolean,
      default: true
    },
    /** 操作列固定位置的默认值：'left' | 'right' | '' 不固定（列未溢出容器时组件会强制不固定，见 useFixed） */
    actionFixed: {
      type: String,
      default: 'right'
    },
    /**
     * 配置式行内操作，与 #actions 插槽二选一（插槽优先）：
     * [{ label, key, icon, danger, permission, show(row), disabled(row), onClick(row) }]
     */
    actions: {
      type: Array,
      default: () => []
    },
    /** 配置式按钮平铺上限的默认值，超出的收进「更多」下拉；0 = 不折叠 */
    maxActions: {
      type: Number,
      default: 3
    },
    /** 查询区是否显示（配合 .sync 使用，工具栏放大镜按钮切换） */
    searchVisible: {
      type: Boolean,
      default: true
    },
    /**
     * 前端默认列配置：动态列接口无数据（page_key 未配置）时兜底显示。
     * [{ field, label, minWidth, width, align, fixed, sortable }]
     */
    defaultColumns: {
      type: Array,
      default: () => []
    },
    /** 是否分页（树表等全量查询页面设为 false，隐藏分页条） */
    pagination: {
      type: Boolean,
      default: true
    },
    /** 初始每页条数 */
    defaultPageSize: {
      type: Number,
      default: 20
    },
    /** 行唯一键（树表必须，默认 id） */
    rowKey: {
      type: String,
      default: 'id'
    },
    /** 树表懒加载：lazy=true 时生效，(row, treeNode, resolve) => void */
    load: {
      type: Function,
      default: null
    },
    /** 树表懒加载开关 */
    lazy: {
      type: Boolean,
      default: false
    },
    /** 树表默认展开全部 */
    defaultExpandAll: {
      type: Boolean,
      default: false
    },
    /** 树表 children/hasChildren 字段映射 */
    treeProps: {
      type: Object,
      default: () => ({ children: 'children' })
    },
    /** 是否在工具栏接管同级 SearchForm 的「查询 / 重置 / 展开」按钮 */
    showSearchActions: {
      type: Boolean,
      default: true
    },
    /** 序号是否跨页递增：false（默认）每页从 1 开始，true 按页码偏移累加 */
    continuousIndex: {
      type: Boolean,
      default: false
    },
    /**
     * 是否允许多列组合排序：默认 false = 单列排序（保持原行为，点新列替换旧排序）。
     * true 时点击顺序即 ORDER BY 优先级，先点的列优先级更高；需要多列排序的页面显式传 multiSort 开启。
     */
    multiSort: {
      type: Boolean,
      default: false
    },
    /** 多列模式下最多保留几个排序项，超出时挤掉最早加入的列；0 = 不限制（优先级徽标最多显示 9 列） */
    maxSortColumns: {
      type: Number,
      default: 0
    }
  },
  data() {
    return {
      loading: false,
      /** 序号列设置：初值取 props，列设置弹窗里可临时覆盖（仅当前会话） */
      indexSetting: {
        visible: this.showIndex,
        continuous: this.continuousIndex
      },
      saving: false,
      tableData: [],
      total: 0,
      page: {
        pageNum: 1,
        pageSize: this.defaultPageSize
      },
      queryParams: {},
      /**
       * 表头排序状态：数组顺序就是 ORDER BY 优先级，元素 { prop, order }。
       * multiSort=false（默认）时数组最多 1 项，行为与原来的单列排序完全一致。
       */
      sortStates: [],
      selection: [],
      columns: [],
      /**
       * 当前列是否来自后端接口 → 保存/重置走「按当前用户」的列配置接口（userId 由后端从 token 取，前端不传）；
       * false 时（无 pageKey、或接口没下发列）列设置只能落 localStorage
       */
      remoteColumns: false,
      /** 列接口没通、当前渲染的是本地缓存：界面要给一行提示，别让用户以为配置丢了 */
      columnsStale: false,
      columnDialogVisible: false,
      settingColumns: [],
      actionDialogVisible: false,
      /**
       * 操作列当前设置：初值取业务 props（props 先于 data 初始化），
       * 工具栏「操作列设置」临时覆盖，「恢复默认」再回到 props
       */
      actionSetting: {
        visible: true,
        fixed: this.actionFixed || '',
        width: parseInt(this.actionWidth, 10) || 150,
        max: this.maxActions
      },
      wrapperWidth: 0,
      /** 列表页（根容器带 .list-page）才给表格固定高度，非列表页维持自然高度 */
      fillHeight: false
    }
  },
  computed: {
    /** 兼容单列视角：外部若读 $refs.table.sortState 仍拿到当前优先级最高的排序列 */
    sortState() {
      return this.sortStates[0] || { prop: '', order: '' }
    },
    /** 固定为容器高度后 Element 才会固定表头、把滚动收进表体内部 */
    tableHeight() {
      return this.fillHeight ? '100%' : undefined
    },
    visibleColumns() {
      return this.columns
        .filter(c => c.visible)
        .sort((a, b) => (a.sortNo || 0) - (b.sortNo || 0))
    },
    /**
     * 可见列顺序指纹，作为整个 el-table 的 key。
     * el-table 的列顺序取的是 el-table-column 的注册顺序（created 里 insertColumn 只会 push），
     * 顺序或显隐集合一变就整表重建，让新列按新顺序一次性注册，列设置里的上下移才真正生效；
     * 只改列宽/固定时指纹不变，走响应式更新 + doLayout，不必重建表格。
     * 逐列把指纹拼进 key 会触发 Element UI 2.x 的列交错销毁/注册，导致末尾列单元格空白，已废弃。
     */
    columnsSign() {
      return this.visibleColumns.map(c => c.field).join('|')
    },
    /** 业务是否给了操作列内容：决定列本身与设置入口是否可能出现 */
    hasActions() {
      return this.showActions && (!!this.$scopedSlots.actions || this.actions.length > 0)
    },
    /** 实际渲染：业务展示 + 用户没在设置里临时关掉 */
    showActionColumn() {
      return this.hasActions && this.actionSetting.visible
    },
    /**
     * 仅当列总宽真正超出容器（会出现横向滚动）才启用固定列。
     * 无横向滚动时 Element 会把 min-width 列拉伸填满容器，而固定列克隆层仍按拉伸前的宽度定位，
     * 结果右侧「操作」层压在最后一列上，看起来两列合并。
     */
    useFixed() {
      if (!this.wrapperWidth) return false
      const total = this.visibleColumns.reduce((sum, c) => sum + (c.width || c.minWidth || 100), 0)
      const action = this.showActionColumn ? this.actionSetting.width : 0
      const index = this.indexSetting.visible ? (Number(this.indexWidth) || 60) : 0
      const selection = this.showSelection ? SELECTION_WIDTH : 0
      return selection + index + total + action > this.wrapperWidth
    },
    /**
     * 是否存在左固定列：有则勾选列、序号列一并左固定，
     * 否则固定层会盖住它们，横向滚动后序号列不在首位。
     */
    hasLeftFixed() {
      if (!this.useFixed) return false
      return this.actionSetting.fixed === 'left' ||
        this.visibleColumns.some(col => col.fixed === 'left')
    }
  },
  watch: {
    /** 改宽/改固定/改显隐后都要重排，否则固定列克隆层仍按旧宽度定位导致错位 */
    'actionSetting.width': 'relayout',
    'actionSetting.fixed': 'relayout',
    'actionSetting.visible': 'relayout',
    'indexSetting.visible': 'relayout',
    /** 勾选列/序号列随左固定状态切换后需重排 */
    hasLeftFixed: 'relayout',
    /** props 变化时同步到会话级设置 */
    showIndex(value) { this.indexSetting.visible = value },
    continuousIndex(value) { this.indexSetting.continuous = value },
    /** 列集合被整体替换（隐藏列 / 后端列定义刷新 / 列重建）时剔除失效排序，并回填表头点亮 */
    columns() {
      this.pruneSortStates()
      this.$nextTick(() => this.syncTableHeaderSort())
    }
  },
  mounted() {
    this.detectListPage()
    this.resolveSearchForm()
    this.init()
    this.observeWidth()
  },
  /** keep-alive 页面重新插入 DOM 后再确认一次父容器与查询表单 */
  activated() {
    this.detectListPage()
    this.resolveSearchForm()
  },
  beforeDestroy() {
    if (this.resizeObserver) this.resizeObserver.disconnect()
    if (this._searchForm && this._searchForm.setToolbarOwner) this._searchForm.setToolbarOwner(false)
  },
  methods: {
    /** 展开 / 折叠全部树节点（仅树形数据生效），供页面工具栏调用 */
    toggleExpandAll(expanded) {
      const walk = rows => {
        (rows || []).forEach(row => {
          if (row.children && row.children.length) {
            this.$refs.elTable && this.$refs.elTable.toggleRowExpansion(row, expanded)
            walk(row.children)
          }
        })
      }
      walk(this.tableData)
    },
    /**
     * 找到同页面的 SearchForm（列表页里它常被 CollapseTransition 包一层，不是直接兄弟）。
     * 实例存在非响应式属性上，避免把整个组件实例放进 data 被 Vue 深度观测。
     * 找到后通知表单「按钮已由工具栏接管」，表单据此收起自己的底部按钮行；
     * 页面没有表格、或表格关闭接管时，表单会自动回退到底部渲染，按钮不会丢失。
     */
    resolveSearchForm() {
      const walk = vm => {
        const children = (vm && vm.$children) || []
        for (const child of children) {
          const placement = child.actionPlacement
          if (child.$options.name === 'SearchForm' && (placement === 'auto' || placement === 'toolbar')) return child
          const found = walk(child)
          if (found) return found
        }
        return null
      }
      const form = this.showSearchActions ? walk(this.$parent) : null
      if (this._searchForm !== form) {
        if (this._searchForm && this._searchForm.setToolbarOwner) this._searchForm.setToolbarOwner(false)
        this._searchForm = form
        if (form && form.setToolbarOwner) form.setToolbarOwner(true)
        this.$forceUpdate()
      }
    },
    /** 模板里通过方法取实例，保证每次渲染都读到查询表单的最新状态 */
    searchForm() {
      return this._searchForm || null
    },
    /** 工具栏查询：复用页面 @search 回调，参数组装逻辑仍由页面负责 */
    handleToolbarSearch() {
      const form = this.searchForm()
      if (form) form.submit()
    },
    /** 工具栏重置：先清掉表头排序点亮与排序参数，再让 SearchForm 写回默认值并 emit reset，页面监听后自行重查 */
    handleToolbarReset() {
      this.clearSort()
      const form = this.searchForm()
      if (form) form.reset()
    },
    handleToolbarToggle() {
      const form = this.searchForm()
      if (form) form.toggleExpand()
    },
    /** 只有列表页才启用表内滚动，组件示例页等仍用表格自然高度 */
    detectListPage() {
      this.fillHeight = !!(this.$el.closest && this.$el.closest('.app-card.list-page'))
    },
    /** 监听容器尺寸：宽度决定固定列是否溢出，高度变化让 Element 重算表体高度 */
    observeWidth() {
      this.wrapperWidth = this.$el.clientWidth
      if (typeof ResizeObserver === 'undefined') return
      this.resizeObserver = new ResizeObserver(() => {
        this.wrapperWidth = this.$el.clientWidth
        if (this.fillHeight) this.relayout()
      })
      this.resizeObserver.observe(this.$el)
    },
    /** 初始化：列配置与数据并行请求，数据不必等列接口（列先按缓存渲染，服务器视图回来后重排） */
    init() {
      this.loadColumns()
      this.fetchList()
    },
    /** 固定列（操作列 fixed=right）在列集合或数据异步变化后必须重新布局，否则与相邻列错位重叠 */
    relayout() {
      this.$nextTick(() => {
        const table = this.$refs.elTable
        if (table) table.doLayout()
      })
    },
    /** 操作列设置回到业务传入的默认值 */
    resetActionSetting() {
      this.actionSetting = {
        visible: true,
        fixed: this.actionFixed || '',
        width: parseInt(this.actionWidth, 10) || 150,
        max: this.maxActions
      }
    },
    /**
     * 取列配置：本地求快，服务器求稳。
     * 1. 命中上次的服务器视图缓存就先渲染，不等接口；
     * 2. 接口是权威：有列则整份替换并刷新缓存（后端删掉的列在这里自然剔除）；
     * 3. 接口没下发列 → 这页的权威存储退化成 localStorage，套默认列 + 本地覆盖；
     * 4. 接口异常 → 有缓存继续用缓存，没缓存才回退前端默认列。
     */
    async loadColumns({ applyCache = true } = {}) {
      if (!this.pageKey) {
        this.remoteColumns = false
        this.applyDefaultColumns()
        return
      }
      const cached = this.readCache('remote')
      // 保存/重置后的回读不能再回填旧缓存，否则界面会先跳回保存前的列集合、多重建一次表格
      if (applyCache && cached) this.columns = cached
      this.columnsStale = false
      try {
        const res = await getUserColumns(this.pageKey)
        const cols = (res.data || []).map(c => ({
          ...c,
          visible: !!c.visible
        }))
        this.remoteColumns = cols.length > 0
        if (this.remoteColumns) {
          this.columns = cols
          this.writeCache('remote', cols)
        } else {
          // 缓存里的服务器视图已作废，原地换成 mode=local 保住用户在这页的本地列设置
          this.writeCache('local', this.getLocalColumns())
          this.applyDefaultColumns()
        }
      } catch (e) {
        // 接口挂了：命中过缓存说明这页本就是后端列，保存仍走用户列接口；
        // 保存/重置后的回读失败时保留用户刚选的配置，别打回前端默认列
        const remote = !!cached || this.remoteColumns
        this.remoteColumns = remote
        this.columnsStale = remote
        if (applyCache && !cached) this.applyDefaultColumns()
      }
      this.relayout()
    },
    /**
     * 用前端 defaultColumns 渲染，并套用本地列设置（本地覆盖项按 field 匹配，
     * 默认列里新增的列仍会出现，本地记录里已消失的列自然被丢弃）
     */
    applyDefaultColumns() {
      const saved = {}
      this.getLocalColumns().forEach(c => { saved[c.field] = c })
      const list = this.defaultColumns.map((c, idx) => {
        const s = saved[c.field] || {}
        return {
          ...c,
          visible: typeof s.visible === 'boolean' ? s.visible : c.visible !== false,
          width: s.width || c.width,
          fixed: s.fixed || c.fixed,
          sortNo: typeof s.sortNo === 'number' ? s.sortNo : (typeof c.sortNo === 'number' ? c.sortNo : idx + 1)
        }
      })
      // 有本地记录的列按保存顺序在前，默认列里新增的列保持原顺序接在后面
      const remembered = list.filter(c => saved[c.field]).sort((a, b) => a.sortNo - b.sortNo)
      this.columns = remembered.concat(list.filter(c => !saved[c.field]))
      this.relayout()
    },
    /** 本地列存储的键：优先 pageKey，纯前端页面退回当前路由 path */
    localColumnKey() {
      const scope = this.pageKey || (this.$route && this.$route.path) || 'default'
      return `${COLUMN_STORAGE_PREFIX}${scope}`
    },
    /**
     * 读本地存储，Envelope 结构 { mode, updatedAt, columns }；模式不符、JSON 损坏、
     * 超过 COLUMN_CACHE_DAYS 都当没存过（列定义早改过了，别拿旧形状渲染）
     */
    readCache(mode) {
      try {
        const raw = JSON.parse(localStorage.getItem(this.localColumnKey()) || '')
        if (!raw || raw.mode !== mode || !Array.isArray(raw.columns)) return null
        if (!raw.updatedAt || Date.now() - raw.updatedAt > COLUMN_CACHE_DAYS * 86400000) return null
        return raw.columns
      } catch (e) {
        return null
      }
    },
    /** 写本地存储；隐私模式/配额写满只是丢了加速，不该影响页面 */
    writeCache(mode, columns) {
      try {
        const payload = { mode, updatedAt: Date.now(), columns: columns || [] }
        localStorage.setItem(this.localColumnKey(), JSON.stringify(payload))
      } catch (e) {
        console.warn('[DynamicTable] 列配置本地存储写入失败', e)
      }
    },
    /** 整份作废（重置、或列的来源从服务器切回本地时） */
    clearColumnCache() {
      localStorage.removeItem(this.localColumnKey())
    },
    /** 本地列覆盖项（接口没下发列时这份就是权威配置） */
    getLocalColumns() {
      return this.readCache('local') || []
    },
    /** 弹窗编辑态 → 行结构：渲染要用的 label/minWidth 等原样留下，另补 columnId 与规范化后的显隐/宽/固定/顺序 */
    buildColumnPayload() {
      return this.settingColumns.map((c, index) => ({
        ...c,
        columnId: c.id,
        sortNo: index + 1,
        width: c.width || null,
        fixed: c.fixed || null,
        visible: c._visible !== false
      }))
    },
    /** 本地存储只留覆盖项需要的键，避免把 label/minWidth 这些渲染字段冻进配置 */
    projectLocalRows(rows) {
      return rows.map(row => {
        const picked = {}
        LOCAL_COLUMN_KEYS.forEach(key => { picked[key] = row[key] })
        return picked
      })
    },
    /**
     * 保存（本地求快 + 异步落库）：
     * - 列来自接口：先按编辑结果渲染并等「按当前用户」的列配置接口返回，成功后刷新缓存；
     *   失败则回到服务器上的配置，界面不会假装已经改好
     * - 列来自前端默认配置：本地就是权威，直接落 localStorage
     */
    async handleSaveColumns() {
      this.saving = true
      const rows = this.buildColumnPayload()
      // 本地求快：先按编辑结果渲染，落库/回读只是校正，界面不等接口
      this.columns = rows
      this.relayout()
      try {
        if (this.remoteColumns) {
          const payload = rows
            .filter(c => c.visible)
            .map(({ columnId, sortNo, width, fixed }) => ({ columnId, sortNo, width, fixed }))
          await saveUserColumns(this.pageKey, payload)
          // 回读权威列视图，但别再把旧缓存回填一遍造成界面回跳 / 表格二次重建
          await this.loadColumns({ applyCache: false })
        } else {
          this.writeCache('local', this.projectLocalRows(rows))
        }
        // 列变了就带着数据一起刷新：表体按新列重新渲染，也避免以后后端按列裁剪时缺字段
        this.fetchList()
        this.$message.success('列配置已保存')
        this.columnDialogVisible = false
      } catch (e) {
        // 接口错误提示由请求拦截器处理，这里只负责把界面回退到服务器上的配置
        if (this.remoteColumns) this.loadColumns({ applyCache: false })
      } finally {
        this.saving = false
      }
    },
    /**
     * 序号：列设置里开「换页递增」时按页码偏移累加，否则（或不分页的树表）每页从 1 开始。
     * 始终传同一个函数给 el-table-column，函数内读响应式状态，切换开关能立即重算。
     */
    indexMethod(index) {
      if (!this.indexSetting.continuous || !this.pagination) return index + 1
      return (this.page.pageNum - 1) * this.page.pageSize + index + 1
    },
    /** 重置：后端列调接口重置（缓存先作废，避免重置失败仍渲染旧缓存），序号设置也回到 props 默认 */
    handleResetColumns() {
      const tip = this.remoteColumns ? '确定重置为默认列配置吗？' : '确定清除本地列设置、恢复默认列吗？'
      this.$confirm(tip, '提示', { type: 'warning' }).then(async () => {
        this.clearColumnCache()
        if (this.remoteColumns) {
          await resetUserColumns(this.pageKey)
          await this.loadColumns({ applyCache: false })
        } else {
          this.applyDefaultColumns()
        }
        this.fetchList()
        this.indexSetting.visible = this.showIndex
        this.indexSetting.continuous = this.continuousIndex
        this.$message.success('已重置为默认配置')
        this.columnDialogVisible = false
      }).catch(() => {})
    },
    /** 查询数据：分页模式返回 IPage，非分页模式（树表）直接返回数组 */
    fetchList() {
      this.loading = true
      const request = this.pagination
        ? this.fetchData({
          pageNum: this.page.pageNum,
          pageSize: this.page.pageSize,
          params: this.queryParams,
          orderFields: this.buildOrderFields()
        })
        : this.fetchData(this.queryParams)
      request.then(res => {
        if (this.pagination) {
          const data = res.data || {}
          this.tableData = data.records || []
          this.total = Number(data.total) || 0
        } else {
          this.tableData = res.data || []
        }
      }).catch(() => {}).finally(() => {
        this.loading = false
        this.relayout()
      })
    },
    handleSelectionChange(selection) {
      this.selection = selection
      this.$emit('selection-change', selection)
    },
    getSelection() {
      return this.selection || []
    },
    clearSelection() {
      if (this.$refs.elTable) this.$refs.elTable.clearSelection()
      this.selection = []
      this.$emit('selection-change', [])
    },
    /** 设置查询参数并回到第一页查询 */
    search(params) {
      this.queryParams = params || {}
      this.page.pageNum = 1
      this.fetchList()
    },
    refresh(params) {
      if (params !== undefined) this.queryParams = params || {}
      this.fetchList()
    },
    handleSizeChange() {
      this.page.pageNum = 1
      this.fetchList()
    },
    /**
     * 表头排序：sortable='custom' 时 Element 只发事件、不做前端排序，这里记下排序列与方向后回到第一页重查。
     * 默认单列排序（multiSort=false）：点新列替换旧排序，与 Element 原生一致；第三次点 order=null 清空。
     * 多列模式（multiSort=true）：点击顺序即 ORDER BY 优先级，先点的列优先级更高；
     * 再点已排序列只切方向、不改优先级位置，第三次点只把该列移出排序。
     * 树表等不分页页面请求里本就不带 orderFields，排序参数不生效，行为与原来一致。
     */
    handleSortChange({ prop, order }) {
      if (!this.multiSort) {
        this.sortStates = order ? [{ prop, order }] : []
      } else {
        const states = this.sortStates.slice()
        const index = states.findIndex(s => s.prop === prop)
        if (!order) {
          if (index >= 0) states.splice(index, 1)
        } else if (index >= 0) {
          states[index] = { prop, order }
        } else {
          states.push({ prop, order })
        }
        const limit = this.maxSortColumns > 0 ? this.maxSortColumns : 0
        // 超出上限挤掉最早加入的列，保留最近点击的列
        this.sortStates = limit && states.length > limit ? states.slice(states.length - limit) : states
      }
      this.syncTableHeaderSort()
      this.page.pageNum = 1
      this.fetchList()
    },
    /** 组装后端排序参数：无排序时返回空数组（日志等页面据此走后端默认时间倒序）；数组顺序即优先级 */
    buildOrderFields() {
      return this.sortStates
        .filter(s => s.prop && s.order)
        .map(s => ({ column: this.resolveSortColumn(s.prop), asc: s.order === 'ascending' }))
    },
    /**
     * 排序列名解析：优先用后端列视图的 queryColumn（已含表别名，如 u.user_name），
     * 其次 columnName（裸库字段），纯前端兜底列再退回 field。不再传 tableAlias，
     * 避免后端 qualifyColumn 对已带别名的列二次加前缀。
     */
    resolveSortColumn(prop) {
      const col = this.columns.find(c => c.field === prop)
      if (!col) return prop
      return col.queryColumn || col.columnName || col.field || prop
    },
    /**
     * 多列模式的表头 class：按 sortStates 给参与排序的表头补底色与优先级序号（2 列以上才显示序号）。
     * 函数内读了响应式的 sortStates，排序一变 el-table 就会重渲染表头，class 与序号随之刷新。
     */
    headerCellClassName({ column }) {
      if (!this.multiSort) return ''
      const index = this.sortStates.findIndex(s => s.prop === column.property)
      if (index < 0) return ''
      if (this.sortStates.length < 2 || index >= 9) return 'is-dynamic-sort'
      return `is-dynamic-sort is-dynamic-sort-priority-${index + 1}`
    },
    /**
     * 把 Element 内部的列排序态对齐到 sortStates：store.states.columns[].order 决定表头箭头点亮，
     * 而 updateSort 每次只保留最后一个列，所以多列模式下要在 sort-change / 列重建后逐列回填。
     * 只改列配置对象、不调 store.commit，不会再触发 sort-change。
     */
    syncTableHeaderSort() {
      if (!this.multiSort) return
      this.$nextTick(() => {
        const table = this.$refs.elTable
        const columns = (table && table.store && table.store.states && table.store.states.columns) || []
        columns.forEach(col => {
          const state = this.sortStates.find(s => s.prop === col.property)
          const order = state ? state.order : null
          if (col.order !== order) col.order = order
        })
      })
    },
    /** 列被隐藏、或后端列定义刷新后，已不在可见列里的排序项要作废，否则 SQL 仍按隐藏列排序 */
    pruneSortStates() {
      if (!this.sortStates.length) return
      const visible = this.visibleColumns.map(c => c.field)
      const next = this.sortStates.filter(s => visible.indexOf(s.prop) >= 0)
      if (next.length === this.sortStates.length) return
      this.sortStates = next
      this.fetchList()
    },
    /** 清空排序点亮与排序参数（重置时调用）；clearSort 内部 silent，不会再触发 sort-change */
    clearSort() {
      this.sortStates = []
      const table = this.$refs.elTable
      if (table && table.clearSort) table.clearSort()
      this.syncTableHeaderSort()
    },
    /** 打开列设置弹窗：拷贝当前配置 */
    openColumnSetting() {
      this.settingColumns = this.columns
        .slice()
        .sort((a, b) => (a.sortNo || 0) - (b.sortNo || 0))
        .map(c => ({
          ...c,
          _visible: c.visible,
          fixed: c.fixed || ''
        }))
      this.columnDialogVisible = true
    },
    /** 上移 / 下移 */
    moveColumn(index, offset) {
      const target = index + offset
      if (target < 0 || target >= this.settingColumns.length) return
      const arr = this.settingColumns
      const temp = arr[index]
      this.$set(arr, index, arr[target])
      this.$set(arr, target, temp)
    }
  }
}
</script>
