import { ROLE_CODES } from '@/config'
import store from '@/store'

const PROTECTED_ROLE_CODES = new Set([ROLE_CODES.SUPER_ADMIN, ROLE_CODES.ADMIN])

/** 将角色对象的编码统一为小写，空角色或缺失编码返回空字符串。 */
function roleCodeOf(role) {
  return String((role && role.roleCode) || '').toLowerCase()
}

/** 判断角色是否为内置受保护角色（超管或管理员），空角色返回 false。 */
export function isProtectedRole(role) {
  return PROTECTED_ROLE_CODES.has(roleCodeOf(role))
}

/** 按大小写无关的编码判断超级管理员角色，空角色返回 false。 */
export function isSuperAdminRole(role) {
  return roleCodeOf(role) === ROLE_CODES.SUPER_ADMIN
}

/** 按大小写无关的编码判断内置管理员角色，空角色返回 false。 */
export function isAdminRole(role) {
  return roleCodeOf(role) === ROLE_CODES.ADMIN
}

/** 根据调用方的超管授权资格过滤角色选项，保留顺序及角色对象，不修改输入数组。 */
export function filterAssignableRoles(roles, allowSuperAdmin) {
  return roles.filter(role => allowSuperAdmin || !isSuperAdminRole(role))
}

// ==================== 当前登录用户级（与后端 SecurityUtils 对齐，全局复用入口） ====================

/**
 * 获取当前登录用户档案（没登录返回 null）。
 * 所有前端权限判断统一从此取，避免散落 store.getters.profile 或 superAdmin。
 */
export function currentProfile() {
  return store.getters.profile || null
}

/**
 * 档案显示名：userName 优先，回退 account，最后给中性兜底。
 * Navbar / 个人中心等需要展示「当前用户名」的地方统一使用。
 */
export function displayNameOf(profile) {
  return (profile && (profile.userName || profile.account)) || '用户'
}

/** 当前登录用户是否有指定角色编码（大小写无关）。未登录返回 false。 */
export function hasRole(code) {
  if (!code) return false
  const roles = (currentProfile() && currentProfile().roles) || []
  return roles.some(r => roleCodeOf(r) === String(code).toLowerCase())
}

/** 当前登录用户是否有任意一个角色（任一命中即 true）。未登录返回 false。 */
export function hasAnyRole(...codes) {
  if (!codes.length) return false
  const lower = codes.map(c => String(c).toLowerCase())
  const roles = (currentProfile() && currentProfile().roles) || []
  return roles.some(r => lower.includes(roleCodeOf(r)))
}

/** 当前登录用户是否平台超级管理员（与后端 SecurityUtils.isSuperAdmin 一致）。 */export function isCurrentSuperAdmin() {
  const p = currentProfile()
  if (!p) return false
  // 平台超管标记为 true 时直接放行（后端 SecurityUtils 还会校验 BUILTIN_TENANT_ID，
  // 前端档案里已回填为 superAdmin=true，保持口径一致即可）
  return !!p.superAdmin
}

/** 当前登录用户是否租户管理员（拥有 admin 角色、但不是平台超管）。 */
export function isCurrentAdmin() {
  const p = currentProfile()
  if (!p) return false
  return !p.superAdmin && hasRole(ROLE_CODES.ADMIN)
}

/**
 * 当前登录用户是否 privileged——超级管理员 or 租户管理员。
 * <p>后端 SecurityUtils.isPrivileged() 的前端等价物。
 * 涉及文件删除、文件替换等破坏性操作统一用这个判断。</p>
 */
export function isCurrentPrivileged() {
  const p = currentProfile()
  if (!p) return false
  if (p.superAdmin) return true
  return hasRole(ROLE_CODES.ADMIN)
}
