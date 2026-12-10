<template>
  <!-- 通用分页：统一布局与默认值，通过 v-model / 事件与父组件双向协作 -->
  <el-pagination
    class="pagination-container"
    background
    layout="total, sizes, prev, pager, next, jumper"
    :total="total"
    :current-page="pageNum"
    :page-size="pageSize"
    :page-sizes="pageSizes"
    :disabled="disabled"
    @current-change="handleCurrentChange"
    @size-change="handleSizeChange"
  />
</template>

<script>
/**
 * 通用分页组件。父组件用法：
 *   <Pagination :total="total" :page-num.sync="page.pageNum" :page-size.sync="page.pageSize"
 *               @page-change="fetchList" @size-change="fetchList" />
 */
export default {
  name: 'Pagination',
  props: {
    /** 总条数 */
    total: { type: Number, default: 0 },
    /** 当前页码（.sync） */
    pageNum: { type: Number, default: 1 },
    /** 每页条数（.sync） */
    pageSize: { type: Number, default: 10 },
    /** 每页条数选项 */
    pageSizes: { type: Array, default: () => [10, 20, 50, 100] },
    /** 是否禁用 */
    disabled: { type: Boolean, default: false }
  },
  methods: {
    /**
     * 页码变化：同步 .sync 的 pageNum 并 emit page-change。
     *
     * @param {Number} page 新页码
     */
    handleCurrentChange(page) {
      this.$emit('update:pageNum', page)
      this.$emit('page-change', page)
    },
    /**
     * 每页条数变化：同步 .sync 的 pageSize 并 emit size-change。
     *
     * @param {Number} size 新的每页条数
     */
    handleSizeChange(size) {
      this.$emit('update:pageSize', size)
      this.$emit('size-change', size)
    }
  }
}
</script>