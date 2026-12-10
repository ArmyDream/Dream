/**
 * v-permission 指令：超级管理员或 permissions 包含指定标识则放行，否则移除元素
 * 用法：v-permission="'sys:user:add'" 或 v-permission="['sys:user:add','sys:user:edit']"
 */
import Vue from 'vue'
import { hasPermission } from '@/utils/permission'

function checkPermission(el, binding) {
  if (hasPermission(binding.value)) return
  el.parentNode && el.parentNode.removeChild(el)
}

Vue.directive('permission', {
  inserted: checkPermission
})
