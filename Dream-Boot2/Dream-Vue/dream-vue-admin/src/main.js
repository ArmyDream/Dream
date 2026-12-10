/**
 * 应用入口：注册 Vue、Element UI、路由、状态、全局指令与过滤器
 */
import Vue from 'vue'
import ElementUI from 'element-ui'
import 'element-ui/lib/theme-chalk/index.css'

import App from './App.vue'
import router from './router'
import store from './store'

import '@/styles/index.scss'
import '@/icons'
import '@/permission'
import '@/directive/permission'
import { dictFilter } from '@/utils/dict'
import { registerConfigMixins } from '@/config'
import { registerComponents } from '@/components'

Vue.use(ElementUI, { size: 'small' })

// 全局字典过滤器：{{ value | dictLabel('sys_enable_status') }}
Vue.filter('dictLabel', dictFilter)

// 全局注册通用组件（含 SvgIcon / PageContainer / DictSelect 等全部组件）
registerComponents()

// 全局常量混入（PAGE_KEYS / PERMS）：模板直接使用，无需每页 import
registerConfigMixins()

Vue.config.productionTip = false

// 初始化主题（明暗模式 + 主色）
store.dispatch('theme/initTheme')

new Vue({
  router,
  store,
  render: h => h(App)
}).$mount('#app')
