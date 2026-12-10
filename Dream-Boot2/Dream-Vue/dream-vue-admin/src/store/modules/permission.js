/**
 * 权限/路由模块：登录后从后端菜单树（MenuVo）动态生成路由并注入 router。
 *
 * 字段严格对齐后端 sys_menu / MenuVo，前端不另造约定：
 *   menuType    M=目录（Layout 容器） / C=菜单（叶子路由） / F=按钮（不进路由）
 *   menuId      -> name（全局唯一，tagsView 的 keep-alive 缓存键）
 *   routePath   -> path；component -> views 下组件；redirect -> redirect
 *   menuName/icon -> meta.title / meta.icon
 *   visible     -> hidden（false 只是不显示在侧边栏，路由仍注册可访问）
 *   enabled     -> false 的菜单不注册（停用）
 *   external/blank -> 外链；keepAlive/perms/query/sortNo -> meta / 排序
 */
import router, { catchAllRoute, createRouter } from '@/router'
import { getUserMenus } from '@/api/menu'
import Layout from '@/layout/index.vue'

/**
 * 静态路由惰性读取（关键：不要在模块顶层使用 constantRoutes）。
 * <p>
 * 本模块经「布局/工具 → store → permission」被引用时，@/router 可能还处于初始化中，
 * 顶层读取 constantRoutes 会撞上 TDZ：Cannot access 'constantRoutes' before initialization。
 * 统一改为运行时（SET_ROUTES / 守卫）再取，此时 router 必定已初始化完成，
 * 任何模块都可以安全地顶层 import store，不会再触发该循环依赖白屏。
 * </p>
 */
const getConstantRoutes = () => require('@/router').constantRoutes

/** 组件路径 -> 异步组件（对应 src/views 下 .vue 文件） */
const loadView = view => () => import(`@/views/${view}.vue`)

/** 排序按表字段 sort_no（MenuVo.sortNo） */
const bySortNo = (a, b) => {
  const av = Number(a.sortNo) || 0
  const bv = Number(b.sortNo) || 0
  return av === bv ? String(a.menuId || '').localeCompare(String(b.menuId || '')) : av - bv
}

/** 解析表字段 query（JSON 字符串），解析失败不影响路由生成 */
function parseQuery(query) {
  if (!query) return undefined
  try {
    return typeof query === 'string' ? JSON.parse(query) : query
  } catch (e) {
    return undefined
  }
}

/**
 * MenuVo -> Vue Route。按 menuType 分派，F 类型返回 null 由调用方过滤。
 */
function toRoute(menu) {
  // 停用菜单不注册；visible 只影响侧边栏显隐（hidden），不参与是否注册
  if (!menu || menu.enabled === false || menu.menuType === 'F') {
    return null
  }

  const meta = {
    title: menu.menuName,
    icon: menu.icon,
    keepAlive: !!menu.keepAlive,
    perms: menu.perms || '',
    external: !!menu.external,
    blank: menu.blank !== false
  }
  const query = parseQuery(menu.query)
  if (query) meta.query = query

  const route = {
    path: menu.routePath || '',
    name: menu.routeName || menu.menuId,
    meta,
    hidden: menu.visible === false
  }

  // 外链：routePath 是完整 http(s) URL，含 :// / # 等字符，不能直接作为 vue-router 的 path
  // （path-to-regexp 会把 : 当参数、点击落到 404）。改用内部占位路径注册，
  // 进入时 window.open 目标地址并 next(false) 中止内部跳转；真实 URL 存在 meta 里。
  if (menu.external) {
    const target = menu.routePath
    const blank = menu.blank !== false
    route.path = `/external/${menu.menuId}`
    meta.externalUrl = target
    route.beforeEnter = (to, from, next) => {
      window.open(target, blank ? '_blank' : '_self')
      next(false)
    }
    return route
  }

  if (menu.redirect) {
    route.redirect = menu.redirect
  }

  if (menu.menuType === 'M') {
    // 目录：Layout 容器，子级按 sortNo 递归
    route.component = Layout
    const children = (menu.children || [])
      .slice()
      .sort(bySortNo)
      .map(toRoute)
      .filter(Boolean)
    if (children.length) route.children = children
    // 目录没配 redirect 时指向第一个可见子级，避免点击目录落到空白 Layout
    if (!route.redirect && children.length) {
      const first = children.find(c => !c.hidden) || children[0]
      route.redirect = joinPath(route.path, first.path)
    }
  } else {
    // 菜单（C）：叶子组件；component 为空时不生成路由，避免坏路由导致白屏
    if (!menu.component) return null
    route.component = loadView(menu.component)
  }
  return route
}

/** 拼接父子路径（子级为绝对 http 或 / 开头时直接返回） */
function joinPath(base, child) {
  if (!child) return base
  if (child.startsWith('/') || child.startsWith('http')) return child
  return `${base}/${child}`.replace(/\/+/g, '/')
}

/** 菜单树 -> 动态路由表（根级同样按 sort_no 排序） */
function buildRoutes(menus) {
  return (menus || [])
    .slice()
    .sort(bySortNo)
    .map(toRoute)
    .filter(Boolean)
}

const state = {
  // 初始为空，静态路由在 SET_ROUTES 时通过 getConstantRoutes() 合并（见上方说明）
  routes: [],
  addRoutes: [],
  /** 动态路由是否已注入，避免守卫在每次导航时重复 addRoutes */
  routesLoaded: false
}

const mutations = {
  SET_ROUTES(state, routes) {
    state.addRoutes = routes
    state.routes = getConstantRoutes().concat(routes)
    state.routesLoaded = true
  },
  RESET_ROUTES_LOADED(state) {
    state.routesLoaded = false
  },
  /** 菜单接口降级时仍注册 404 通配，避免未匹配路径白屏 */
  APPLY_CATCH_ALL() {
    router.addRoutes([catchAllRoute])
  }
}

const actions = {
  /** 拉取当前用户菜单树并生成动态路由（纯生成，不碰 router） */
  generateRoutes({ commit }) {
    return getUserMenus().then(res => {
      const routes = buildRoutes(res.data || [])
      commit('SET_ROUTES', routes)
      return routes
    })
  },
  /**
   * 生成并注入动态路由：vue-router 3 无 removeRoute，重建 matcher 清掉旧动态路由后再 addRoutes。
   * 404 通配必须放在最后，否则按注册顺序会先吞掉所有动态路径。
   * 守卫首帧调用一次；菜单管理增删改后再次调用即可让侧边栏立即跟着变。
   */
  applyRoutes({ dispatch }) {
    return dispatch('generateRoutes').then(routes => {
      router.matcher = createRouter().matcher
      router.addRoutes(routes.concat(catchAllRoute))
      return routes
    })
  }
}

export default {
  namespaced: true,
  state,
  mutations,
  actions
}
