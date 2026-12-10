/**
 * 页面标识（page-key）常量：与后端 sys_column_define.page_key 一一对应，
 * 同时对应 sys_menu 中 C 类型菜单的路由标识。
 * 仅用于 DynamicTable/列配置拉取，与按钮权限 PERMS 无值依赖（按钮权限见 ./permissions.js）。
 * 业务页面引用 PAGE_KEYS.SYS.USER，禁止魔法字符串。
 * 新增页面时需在此同步新增常量，并保证与后端列定义 page_key 一致。
 */
export const PAGE_KEYS = Object.freeze({
  SYS: Object.freeze({
    USER: 'sys:user',
    ROLE: 'sys:role',
    MENU: 'sys:menu',
    DEPT: 'sys:dept',
    POST: 'sys:post',
    DICT: 'sys:dict',
    TENANT: 'sys:tenant',
    AREA: 'sys:area',
    COLUMN: 'sys:column',
    LOGINLOG: 'sys:loginlog',
    OPERLOG: 'sys:operlog',
    ERRORLOG: 'sys:errorlog',
    DATACHANGE: 'sys:datachange',
    FILE: 'sys:file',
    NOTICE: 'sys:notice'
  })
})

/** 所有 pageKey 值，供校验/开发提示使用 */
export const PAGE_KEY_VALUES = Object.freeze(
    Object.values(PAGE_KEYS).flatMap(group => Object.values(group))
)

const PAGE_KEY_SET = new Set(PAGE_KEY_VALUES)

export function isPageKey(value) {
  return PAGE_KEY_SET.has(value)
}