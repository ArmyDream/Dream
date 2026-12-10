/**
 * 路由配置：静态路由 + meta { title, icon, affix }
 */
import Vue from 'vue'
import VueRouter from 'vue-router'
import Layout from '@/layout/index.vue'

Vue.use(VueRouter)

/** 白名单（无需登录可访问）：登录 / 注册 / 404 错误页 */
export const whiteList = ['/login', '/register', '/404']

export const constantRoutes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/login/index.vue'),
    meta: { title: '登录' },
    hidden: true
  },
  {
    path: '/register',
    name: 'Register',
    component: () => import('@/views/register/index.vue'),
    meta: { title: '注册' },
    hidden: true
  },
  {
    path: '/404',
    name: 'NotFound',
    component: () => import('@/views/error/404.vue'),
    meta: { title: '404' },
    hidden: true
  },
  {
    path: '/',
    component: Layout,
    redirect: '/home',
    children: [
      {
        path: 'home',
        name: 'Home',
        component: () => import('@/views/home/index.vue'),
        meta: { title: '首页', icon: 'el-icon-s-home', affix: true }
      },
      {
        path: 'profile',
        name: 'Profile',
        component: () => import('@/views/profile/index.vue'),
        meta: { title: '个人中心', icon: 'el-icon-user' },
        hidden: true
      }
    ]
  },
  {
    path: '/redirect/:path(.*)',
    name: 'Redirect',
    component: () => import('@/views/redirect/index.vue'),
    meta: { title: '中转刷新' },
    hidden: true
  }
]

/**
 * 404 通配：必须等动态路由全部注册完再追加。
 * vue-router 3 按注册顺序匹配，若它排在静态里，后 addRoutes 的动态菜单会被它先吞掉。
 */
export const catchAllRoute = { path: '*', redirect: '/404', hidden: true }

/** 重置 router.matcher 时用：vue-router 3 没有 removeRoute，重建 matcher 才能清掉旧动态路由 */
export const createRouter = () => new VueRouter({
  scrollBehavior: () => ({ y: 0 }),
  routes: constantRoutes
})

const router = createRouter()

export default router
