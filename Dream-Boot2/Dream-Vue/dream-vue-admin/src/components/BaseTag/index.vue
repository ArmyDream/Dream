<template>
  <!--
    通用标签：
    - 字典模式：传 dict-code + value，文案与颜色都来自字典（内部复用 DictTag）
    - 静态模式：传 type + label，直接渲染 el-tag
  -->
  <DictTag
    v-if="dictCode"
    :value="value"
    :dict-code="dictCode"
    :size="size"
    :effect="effect"
  />
  <el-tag
    v-else
    :type="type"
    :size="size"
    :effect="effect"
    :disable-transitions="true"
  >{{ label }}</el-tag>
</template>

<script>
/**
 * 标签统一出口，避免各页面手写
 *   <BaseTag :type="row.status === ENABLE_STATUS.ENABLE ? 'success' : 'danger'" :label="..." />
 * 字典驱动的直接交给字典：
 *   <BaseTag dict-code="sys_enable_status" :value="row.status" />
 */
export default {
  name: 'BaseTag',
  props: {
    /** 字典编码：传了就走字典翻译与颜色 */
    dictCode: { type: String, default: '' },
    /** 字典值 */
    value: { type: [String, Number], default: '' },
    /** 静态模式文案 */
    label: { type: String, default: '' },
    /** 静态模式 el-tag type */
    type: { type: String, default: '' },
    /** el-tag 尺寸 */
    size: { type: String, default: 'small' },
    /** el-tag 主题（light / dark / plain） */
    effect: { type: String, default: 'light' }
  }
}
</script>
