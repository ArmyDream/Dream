/**
 * 按钮/接口权限标识常量：与后端 sys_menu.perms（F 类型按钮）一一对应。
 * 来源：Dream-Standalone/dream-standalone/dbsql/data.sql 按钮种子数据。
 * 与 PAGE_KEYS 无值依赖，仅保持 SYS 分组层级命名一致。
 * 业务引用 PERMS.SYS.USER.ADD，禁止魔法字符串。
 * 使用说明：
 *   - QUERY（详情）权限由后端接口校验，前端一般不用它控制按钮显隐；
 *   - 日志三页面（loginlog/operlog/errorlog）删除按钮统一用 LOG.DELETE；
 *     sys:log:remove 用于登录日志页的「清空日志」按钮与后端清空接口；
 *   - 新增按钮时需在此同步新增常量，并保证与 sys_menu.perms 一致。
 */
export const PERMS = Object.freeze({
  SYS: Object.freeze({
    USER: Object.freeze({
      LIST: 'sys:user:list',
      ADD: 'sys:user:add',
      EDIT: 'sys:user:edit',
      DELETE: 'sys:user:delete',
      QUERY: 'sys:user:query',
      RESET_PWD: 'sys:user:reset-pwd',
      GRANT: 'sys:user:grant'
    }),
    ROLE: Object.freeze({
      LIST: 'sys:role:list',
      ADD: 'sys:role:add',
      EDIT: 'sys:role:edit',
      DELETE: 'sys:role:delete',
      QUERY: 'sys:role:query',
      GRANT: 'sys:role:grant'
    }),
    MENU: Object.freeze({
      LIST: 'sys:menu:list',
      ADD: 'sys:menu:add',
      EDIT: 'sys:menu:edit',
      DELETE: 'sys:menu:delete',
      QUERY: 'sys:menu:query'
    }),
    DEPT: Object.freeze({
      LIST: 'sys:dept:list',
      ADD: 'sys:dept:add',
      EDIT: 'sys:dept:edit',
      DELETE: 'sys:dept:delete',
      QUERY: 'sys:dept:query'
    }),
    POST: Object.freeze({
      LIST: 'sys:post:list',
      ADD: 'sys:post:add',
      EDIT: 'sys:post:edit',
      DELETE: 'sys:post:delete',
      QUERY: 'sys:post:query'
    }),
    DICT: Object.freeze({
      LIST: 'sys:dict:list',
      ADD: 'sys:dict:add',
      EDIT: 'sys:dict:edit',
      DELETE: 'sys:dict:delete',
      QUERY: 'sys:dict:query'
    }),
    TENANT: Object.freeze({
      LIST: 'sys:tenant:list',
      ADD: 'sys:tenant:add',
      EDIT: 'sys:tenant:edit',
      DELETE: 'sys:tenant:delete',
      QUERY: 'sys:tenant:query'
    }),
    AREA: Object.freeze({
      LIST: 'sys:area:list',
      ADD: 'sys:area:add',
      EDIT: 'sys:area:edit',
      DELETE: 'sys:area:delete',
      QUERY: 'sys:area:query'
    }),
    COLUMN: Object.freeze({
      LIST: 'sys:column:list',
      ADD: 'sys:column:add',
      EDIT: 'sys:column:edit',
      DELETE: 'sys:column:delete',
      QUERY: 'sys:column:query'
    }),
    LOG: Object.freeze({
      LIST: 'sys:log:list',
      QUERY: 'sys:log:query',
      DELETE: 'sys:log:delete',
      REMOVE: 'sys:log:remove'
    }),
    OPERLOG: Object.freeze({
      LIST: 'sys:operlog:list',
      QUERY: 'sys:operlog:query',
      DELETE: 'sys:operlog:delete'
    }),
    ERRORLOG: Object.freeze({
      LIST: 'sys:errorlog:list',
      QUERY: 'sys:errorlog:query',
      DELETE: 'sys:errorlog:delete'
    }),
    DATACHANGE: Object.freeze({
      LIST: 'sys:datachange:list',
      QUERY: 'sys:datachange:query',
      DELETE: 'sys:datachange:delete'
    }),
    FILE: Object.freeze({
      LIST: 'sys:file:list',
      QUERY: 'sys:file:query',
      UPLOAD: 'sys:file:upload',
      PREVIEW: 'sys:file:preview',
      DOWNLOAD: 'sys:file:download',
      EDIT: 'sys:file:edit',
      DELETE: 'sys:file:delete'
    }),
    NOTICE: Object.freeze({
      LIST: 'sys:notice:list',
      ADD: 'sys:notice:add',
      EDIT: 'sys:notice:edit',
      DELETE: 'sys:notice:delete',
      QUERY: 'sys:notice:query',
      READERS: 'sys:notice:readers'
    })
  })
})

/** 所有权限码（三层结构扁平化），供权限 store 初始化、CI 校验、开发提示使用 */
export const PERMISSION_VALUES = Object.freeze(
    Object.values(PERMS).flatMap(group =>
        Object.values(group).flatMap(modulePerms => Object.values(modulePerms))
    )
)

const PERMISSION_SET = new Set(PERMISSION_VALUES)

/** 校验权限码是否为已知常量（CI/开发期使用，运行时不依赖） */
export function isKnownPermission(code) {
  return PERMISSION_SET.has(code)
}
