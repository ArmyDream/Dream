<template>
  <!-- 通用表格：columns 配置列，内置工具栏 / 分页 / 多选 / 序号，自定义列走具名插槽 -->
  <div class="base-table">
    <div v-if="$slots.toolbar || $slots['toolbar-right']" class="table-toolbar">
      <div class="left"><slot name="toolbar" /></div>
      <div class="right"><slot name="toolbar-right" /></div>
    </div>

    <el-table
      v-loading="loading"
      :data="data"
      border
      stripe
      :row-key="rowKey"
      :max-height="maxHeight"
      :empty-text="emptyText"
      @selection-change="$emit('selection-change', $event)"
    >
      <el-table-column v-if="showIndex" type="index" :label="indexLabel" :width="60" align="center" />
      <el-table-column v-if="selectable" type="selection" :width="45" align="center" />
      <el-table-column
        v-for="col in columns"
        :key="col.prop"
        :prop="col.prop"
        :label="col.label"
        :width="col.width || undefined"
        :min-width="col.minWidth || 100"
        :align="col.align || 'left'"
        :fixed="col.fixed || false"
        :sortable="col.sortable || false"
        :formatter="col.formatter"
        show-overflow-tooltip
      >
        <template slot-scope="scope">
          <slot :name="col.prop" :row="scope.row" :index="scope.$index">
            {{ scope.row[col.prop] }}
          </slot>
        </template>
      </el-table-column>
      <el-table-column
        v-if="$scopedSlots.actions"
        label="操作"
        :width="actionWidth"
        align="center"
        fixed="right"
      >
        <template slot-scope="scope">
          <slot name="actions" :row="scope.row" :index="scope.$index" />
        </template>
      </el-table-column>
    </el-table>

    <el-pagination
      v-if="pagination"
      class="pagination-container"
      background
      layout="total, sizes, prev, pager, next, jumper"
      :total="total"
      :current-page.sync="page.pageNum"
      :page-size.sync="page.pageSize"
      :page-sizes="[10, 20, 50, 100]"
      @current-change="$emit('page-change')"
      @size-change="$emit('size-change')"
    />
  </div>
</template>

<script>
/**
 * 配置式通用表格。
 * columns: [{ prop, label, width, minWidth, align, fixed, sortable, formatter }]
 * 自定义单元格渲染：<template #字段prop="{ row, index }">...</template>
 */
export default {
  name: 'BaseTable',
  props: {
    /** 列定义数组，见文件头说明 */
    columns: { type: Array, default: () => [] },
    /** 表格数据 */
    data: { type: Array, default: () => [] },
    /** 加载中（绑定 el-table 的 v-loading） */
    loading: { type: Boolean, default: false },
    /** 总条数（分页用） */
    total: { type: Number, default: 0 },
    /** 分页状态 { pageNum, pageSize }，与父级双向协作 */
    page: { type: Object, default: () => ({ pageNum: 1, pageSize: 20 }) },
    /** 是否显示多选列 */
    selectable: { type: Boolean, default: false },
    /** 是否显示底部分页 */
    pagination: { type: Boolean, default: true },
    /** 操作列宽度 */
    actionWidth: { type: [String, Number], default: 150 },
    /** 是否显示序号列 */
    showIndex: { type: Boolean, default: false },
    /** 序号列标题 */
    indexLabel: { type: String, default: '序号' },
    /** el-table 的 row-key */
    rowKey: { type: String, default: '' },
    /** el-table 的 max-height */
    maxHeight: { type: [Number, String], default: undefined },
    /** 空数据文案 */
    emptyText: { type: String, default: '' }
  }
}
</script>