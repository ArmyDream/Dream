/**
 * 通用业务常量：字典编码、菜单类型、弹窗模式等。
 * 与后端字典表 sys_dict_type / sys_menu 字段值一一对应，业务禁止直接写字符串。
 */

/** 字典编码（与后端 sys_dict_type.dict_code 对应） */
export const DICT_KEYS = Object.freeze({
  /** 启用/停用状态 */
  ENABLE_STATUS: 'sys_enable_status',
  /** 角色数据权限范围 */
  DATA_SCOPE: 'sys_data_scope',
  /** 用户性别 */
  USER_GENDER: 'sys_user_gender',
  /** 按钮类型（primary/success/warning/danger/info/text） */
  BTN_TYPE: 'sys_btn_type',
  /** 按钮位置（list/head/both） */
  BUTTON_POSITION: 'sys_button_position',
  /** 菜单类型（M/C/F） */
  MENU_TYPE: 'sys_menu_type',
  /** 部门类型（0=机构 / 1=部门） */
  DEPT_TYPE: 'sys_dept_type',
  /** 机构级别（1-6 级） */
  ORG_LEVEL: 'sys_org_level',
  /** 行政区划级别（1省 / 2市 / 3区县 / 4乡镇 / 5村） */
  AREA_LEVEL: 'sys_area_level',
  /** 通用是否（0/1） */
  YES_NO: 'sys_yes_no',
  /** 显示/隐藏（0 显示 / 1 隐藏） */
  VISIBLE: 'sys_visible',
  /** 列渲染方式（text/tag/switch/image） */
  COLUMN_SHOW_TYPE: 'sys_column_show_type',
  /** 登录/操作日志结果（0=成功 / 1=失败） */
  LOG_RESULT: 'sys_log_result',
  /** 操作类型（insert/update/delete/query…） */
  OPER_TYPE: 'sys_oper_type',
  /** 异常日志分类 */
  EXCEPTION_CATEGORY: 'sys_exception_category',
  /** 文件存储类型（与 StorageType 枚举一一对应） */
  STORAGE_TYPE: 'sys_storage_type',
  /** 通知公告类型（1=通知 2=公告） */
  NOTICE_TYPE: 'sys_notice_type'
})

/** 菜单类型（与后端 sys_menu.menu_type 对应） */
export const MENU_TYPES = Object.freeze({
  /** 目录 */
  DIR: 'M',
  /** 菜单（页面） */
  MENU: 'C',
  /** 按钮/权限点 */
  BUTTON: 'F'
})

/** 列表取数模式 */
export const CRUD_MODES = Object.freeze({
  PAGE: 'page',
  LIST: 'list'
})

/** 历史菜单配置中的按钮事件别名 */
export const ACTION_CLICK_ALIASES = Object.freeze({
  DELETE: 'delete',
  REMOVE: 'remove'
})

/** 弹窗业务模式：新增 / 编辑 / 只读查看 / 审核 / 审批；新增业务动作继续在此声明 */
export const DIALOG_MODES = Object.freeze({
  ADD: 'add',
  EDIT: 'edit',
  VIEW: 'view',
  AUDIT: 'audit',
  APPROVE: 'approve'
})

/** 系统内置角色编码 */
export const ROLE_CODES = Object.freeze({
  /** 平台超级管理员：全局唯一、跨租户 */
  SUPER_ADMIN: 'super_admin',
  /** 租户管理员：每个租户内置一个 */
  ADMIN: 'admin'
})

/** 按钮事件标识（与 sys_menu.click 对应） */
export const ACTION_CLICKS = Object.freeze({
  ADD: 'add',
  EDIT: 'edit',
  DEL: 'del',
  VIEW: 'view',
  RESET_PWD: 'resetPwd',
  /** 角色分配菜单权限 */
  ASSIGN_MENUS: 'assignMenus',
  /** 角色分配用户 */
  ASSIGN_USERS: 'assignUsers',
  /** 用户批量授权角色 */
  BATCH_ASSIGN_ROLES: 'batchAssignRoles',
  /** 清空当前租户登录日志 */
  CLEAN: 'clean'
})

/** 通用关闭/取消按钮文案 */
export const BUTTON_TEXTS = Object.freeze({
  CLOSE: '关 闭',
  CANCEL: '取 消'
})

/** 按钮类型（与字典 sys_btn_type / 后端 ButtonType 枚举对应） */
export const BUTTON_TYPES = Object.freeze({
  PRIMARY: 'primary',
  SUCCESS: 'success',
  WARNING: 'warning',
  DANGER: 'danger',
  INFO: 'info',
  TEXT: 'text'
})

/** 按钮位置（与字典 sys_button_position / 后端 ButtonPosition 枚举对应） */
export const BUTTON_POSITIONS = Object.freeze({
  /** 仅列表操作列 */
  LIST: 'list',
  /** 仅页面头部 */
  HEAD: 'head',
  /** 头部与操作列同时显示 */
  BOTH: 'both'
})

/** 启用状态（字典 sys_enable_status：0 启用 / 1 停用） */
export const ENABLE_STATUS = Object.freeze({
  ENABLE: '0',
  DISABLE: '1'
})

/** 通知公告类型（字典 sys_notice_type：1 通知 / 2 公告） */
export const NOTICE_TYPES = Object.freeze({
  /** 通知 */
  NOTICE: '1',
  /** 公告 */
  ANNOUNCEMENT: '2'
})

/** 通知公告类型展示文本（顶栏铃铛等轻量场景直接映射；完整字典渲染仍走 DictTag/BaseTag） */
export const NOTICE_TYPE_LABELS = Object.freeze({
  [NOTICE_TYPES.NOTICE]: '通知',
  [NOTICE_TYPES.ANNOUNCEMENT]: '公告'
})

/** 通知公告类型标签色（参考若依：通知黄、公告绿） */
export const NOTICE_TYPE_TAG_TYPES = Object.freeze({
  [NOTICE_TYPES.NOTICE]: 'warning',
  [NOTICE_TYPES.ANNOUNCEMENT]: 'success'
})

/** 租户类型（sys_tenant.tenant_type） */
export const TENANT_TYPES = Object.freeze({
  ENTERPRISE: '1',
  PERSONAL: '2',
  PROVIDER: '3'
})

/** 行政区划级别（字典 sys_area_level） */
export const AREA_LEVELS = Object.freeze({
  PROVINCE: '1',
  CITY: '2',
  COUNTY: '3',
  TOWN: '4',
  VILLAGE: '5'
})

/** 用户性别（字典 sys_user_gender） */
export const USER_GENDER = Object.freeze({
  MALE: '0',
  FEMALE: '1',
  SECRET: '2'
})

/** 通用是否（字典 sys_yes_no：1 是 / 0 否） */
export const YES_NO = Object.freeze({
  YES: '1',
  NO: '0'
})

/** 显示状态（字典 sys_visible：0 显示 / 1 隐藏） */
export const VISIBLE_STATUS = Object.freeze({
  SHOW: '0',
  HIDE: '1'
})

/** 列必须展示标识（字典 sys_yes_no：1 是 / 0 否） */
export const MUST_SHOW = Object.freeze({
  YES: '1',
  NO: '0'
})

/** 列可排序标识（字典 sys_yes_no：1 可排序 / 0 不可排序） */
export const COLUMN_SORTABLE = Object.freeze({
  SORTABLE: '1',
  UNSORTABLE: '0'
})

/** 列能力开关（0 否 / 1 是，字典 sys_yes_no） */
export const COLUMN_FLAGS = Object.freeze({
  ON: '1',
  OFF: '0'
})

/** 列渲染方式（字典 sys_column_show_type） */
export const COLUMN_SHOW_TYPES = Object.freeze({
  TEXT: 'text',
  TAG: 'tag',
  SWITCH: 'switch',
  IMAGE: 'image'
})

/** 列对齐方式 */
export const COLUMN_ALIGNS = Object.freeze({
  LEFT: 'left',
  CENTER: 'center',
  RIGHT: 'right'
})

/** 列固定位置 */
export const COLUMN_FIXED = Object.freeze({
  LEFT: 'left',
  RIGHT: 'right'
})

/** 列宽上限（px） */
export const COLUMN_MAX_WIDTH = 800
/** 默认显示顺序（对应数据库 sort_no） */
export const DEFAULT_SORT_NO = 0

