<template>
  <!-- 字典下拉：根据 dictCode 自动加载字典数据，支持 v-model 与多选 -->
  <el-select
    :value="value"
    :multiple="multiple"
    :collapse-tags="collapseTags"
    :clearable="clearable"
    :placeholder="placeholder"
    :disabled="disabled"
    :size="size"
    @input="$emit('input', $event)"
    @change="$emit('change', $event)"
  >
    <el-option
      v-for="item in options"
      :key="item.dictValue"
      :label="item.dictLabel"
      :value="item.dictValue"
    />
  </el-select>
</template>

<script>
/**
 * 字典下拉。用法：
 *   <DictSelect v-model="form.status" dict-code="sys_enable_status" />
 *   <DictSelect v-model="form.statusList" dict-code="sys_enable_status" multiple />
 * 多选时 v-model 为数组；SearchForm 会按逗号拼接发后端、并把逗号串默认值拆回数组回显。
 */
export default {
  name: 'DictSelect',
  props: {
    /** 选中值（v-model），多选时为数组 */
    value: { type: [String, Number, Array], default: '' },
    /** 字典编码（如 sys_enable_status） */
    dictCode: { type: String, required: true },
    /** 是否多选 */
    multiple: { type: Boolean, default: false },
    /** 多选时是否折叠标签 */
    collapseTags: { type: Boolean, default: false },
    /** 是否可清空 */
    clearable: { type: Boolean, default: true },
    /** 占位文案 */
    placeholder: { type: String, default: '请选择' },
    /** 是否禁用 */
    disabled: { type: Boolean, default: false },
    /** el-select 尺寸 */
    size: { type: String, default: '' },
    /** 字典接口无数据时的兜底选项（元素含 dictValue / dictLabel） */
    fallbackOptions: { type: Array, default: () => [] }
  },
  data() {
    return {
      /** 字典选项列表（从 dict store 加载） */
      options: []
    }
  },
  watch: {
    /** 字典编码变化时重新加载选项 */
    dictCode: {
      immediate: true,
      handler() { this.load() }
    }
  },
  methods: {
    /** 加载字典选项（走 dict/loadDict，自带缓存） */
    async load() {
      this.options = []
      const rows = await this.$store.dispatch('dict/loadDict', this.dictCode)
      this.options = rows && rows.length ? rows : this.fallbackOptions
    }
  }
}
</script>

<style scoped>
.el-select {
  width: 100%;
}
</style>