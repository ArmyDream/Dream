/**
 * 全局路由守卫：登录校验 + 档案拉取 + 页面标题
 */
import router, { whiteList } from './router'
import store from './store'
import { getToken } from './utils/auth'

router.beforeEach(async (to, from, next) => {
  document.title = to.meta && to.meta.title ? `${to.meta.title} - Dream Admin` : 'Dream Admin'
  const hasToken = getToken()

  if (hasToken) {
    if (to.path === '/login') {
      next({ path: '/' })
      return
    }
    // 每次页面刷新（新会话）都拉一次服务端最新档案：缓存 profile 只用于首帧渲染权限，
    // 不能代替服务端校验——字段重构后旧缓存、角色变更、权限调整都需要这里刷新。
    // store 是内存态，刷新后会重置该标志，因此会话内导航不会重复请求。
    if (!store.getters.profileLoaded) {
      try {
        await store.dispatch('user/getProfile')
      } catch (e) {
        await store.dispatch('user/resetToken')
        next(`/login?redirect=${encodeURIComponent(to.fullPath)}`)
        return
      }
    }
    // 首帧注入后端菜单树生成的动态路由。replace 重新进一次守卫，
    // 让 vue-router 用刚注册的路由表重新匹配目标地址，否则首次直达子页面会落到 404。
    if (!store.getters.routesLoaded) {
      try {
        await store.dispatch('permission/applyRoutes')
      } catch (e) {
        // 菜单接口不可用：标记已尝试（否则 replace 重进守卫会无限重试），
        // 用空动态路由 + 404 通配兜底，静态的首页/登录/404 仍可访问。
        store.commit('permission/SET_ROUTES', [])
        store.commit('permission/APPLY_CATCH_ALL')
      }
      next({ ...to, replace: true })
      return
    }
    next()
  } else {
    if (whiteList.indexOf(to.path) !== -1) {
      next()
    } else {
      next(`/login?redirect=${encodeURIComponent(to.fullPath)}`)
    }
  }
})
