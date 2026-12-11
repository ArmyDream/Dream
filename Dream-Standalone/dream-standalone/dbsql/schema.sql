-- ==================== Dream Standalone 多租户数据库初始化脚本 ====================
-- MySQL 8.x  字符集: utf8mb4  排序: utf8mb4_unicode_ci
-- 主键采用雪花算法生成（Java 侧 ASSIGN_ID），不依赖数据库自增
-- 隔离模式: 共享库 + tenant_id 行级隔离
-- 表分类（TenantInterceptor IGNORE_TABLES 自动忽略以下表）:
--   全局表: sys_tenant / sys_dict_type / sys_dict_data / sys_menu / sys_area / sys_column_define
--   无 tenant_id 的关联表（靠 JOIN 父表传租户条件）:
--     sys_user_role / sys_user_post / sys_role_menu / sys_user_column
--   tenant-scoped 表（拦截器自动注入 tenant_id）:
--     sys_dept / sys_user / sys_role / sys_post
--   手动注入 tenant_id 表（拦截器 IGNORE_TABLES，业务侧自己补 tenant_id）:
--     sys_login_log / sys_oper_log / sys_error_log / sys_data_change_record

-- ==================== 租户（全局表） ====================
CREATE TABLE IF NOT EXISTS sys_tenant (
    id              VARCHAR(32)  NOT NULL                COMMENT '租户ID（雪花）',
    tenant_code     VARCHAR(64)  NOT NULL                COMMENT '租户编码（唯一，登录时用）',
    tenant_name     VARCHAR(128) NOT NULL                COMMENT '租户名称',
    short_name      VARCHAR(64)  DEFAULT NULL            COMMENT '租户简称',
    logo            VARCHAR(255) DEFAULT NULL            COMMENT '租户 Logo URL',
    contact_name    VARCHAR(64)  DEFAULT NULL            COMMENT '联系人',
    contact_phone   VARCHAR(32)  DEFAULT NULL            COMMENT '联系电话',
    contact_email   VARCHAR(128) DEFAULT NULL            COMMENT '联系邮箱',
    address         VARCHAR(255) DEFAULT NULL            COMMENT '地址',
    industry        VARCHAR(64)  DEFAULT NULL            COMMENT '所属行业',
    tenant_type     VARCHAR(2)   DEFAULT '1'             COMMENT '租户类型（1=企业,2=个人,3=服务商）',
    expire_time     DATETIME     DEFAULT NULL            COMMENT '过期时间（NULL=永久）',
    sort_no       INT          DEFAULT 0               COMMENT '显示顺序',
    remark          VARCHAR(255) DEFAULT NULL            COMMENT '备注',
    status          VARCHAR(2)   DEFAULT '0'             COMMENT '状态（0=启用,1=停用）',
    is_builtin      VARCHAR(2)   DEFAULT '0'             COMMENT '是否内置租户（0=否,1=是，内置租户不可删除）',
    create_by       VARCHAR(32)  DEFAULT NULL            COMMENT '创建人',
    create_time     DATETIME     DEFAULT NULL            COMMENT '创建时间',
    update_by       VARCHAR(32)  DEFAULT NULL            COMMENT '更新人',
    update_time     DATETIME     DEFAULT NULL            COMMENT '更新时间',
    deleted         TINYINT      DEFAULT 0               COMMENT '逻辑删除（0=正常,1=已删除）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_code (tenant_code)
) ENGINE=InnoDB COMMENT='租户（全局表）';

-- ==================== 部门/机构（租户内，单表合并：dept_type 区分机构与部门） ====================
-- 数据范围统一以 sys_role.data_scope 为准，sys_dept / sys_user 的 data_scope 已移除。
-- 存量库升级：ALTER TABLE sys_dept DROP COLUMN data_scope; ALTER TABLE sys_user DROP COLUMN data_scope;
CREATE TABLE IF NOT EXISTS sys_dept (
    id              VARCHAR(32)  NOT NULL                COMMENT '部门ID（雪花）',
    tenant_id       VARCHAR(32)  NOT NULL                COMMENT '租户ID',
    parent_id       VARCHAR(32)  DEFAULT '0'             COMMENT '父部门ID（0=根）',
    ancestors       VARCHAR(512) DEFAULT ''               COMMENT '祖级列表，逗号分隔（如 0,100,200）',
    dept_name       VARCHAR(128) NOT NULL                COMMENT '部门名称',
    short_name      VARCHAR(64)  DEFAULT NULL            COMMENT '部门简称',
    dept_code       VARCHAR(64)  DEFAULT NULL            COMMENT '部门编码（同租户内唯一）',
    dept_type       VARCHAR(2)   DEFAULT '1'             COMMENT '类型（0=机构,1=部门，字典 sys_dept_type）',
    org_level       VARCHAR(32)  DEFAULT NULL            COMMENT '机构级别（字典 sys_org_level：1-6 级，仅 dept_type=0 有意义）',
    area_code       VARCHAR(12)  DEFAULT NULL            COMMENT '行政区划代码（GB/T 2260，预留字段，可空）',
    leader          VARCHAR(64)  DEFAULT NULL            COMMENT '负责人',
    phone           VARCHAR(32)  DEFAULT NULL            COMMENT '联系电话',
    email           VARCHAR(128) DEFAULT NULL            COMMENT '邮箱',
    sort_no       INT          DEFAULT 0               COMMENT '显示顺序（越小越靠前）',
    status          VARCHAR(2)   DEFAULT '0'             COMMENT '状态（0=启用,1=停用）',
    create_by       VARCHAR(32)  DEFAULT NULL            COMMENT '创建人',
    create_time     DATETIME     DEFAULT NULL            COMMENT '创建时间',
    update_by       VARCHAR(32)  DEFAULT NULL            COMMENT '更新人',
    update_time     DATETIME     DEFAULT NULL            COMMENT '更新时间',
    deleted         TINYINT      DEFAULT 0               COMMENT '逻辑删除（0=正常,1=已删除）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_dept_code (tenant_id, dept_code),
    KEY idx_parent_id (tenant_id, parent_id),
    KEY idx_ancestors (tenant_id, ancestors(255))
) ENGINE=InnoDB COMMENT='部门/机构（租户内）';

-- ==================== 用户（租户内） ====================
-- 同一 account 可在不同租户下各有一条，唯一性靠 (tenant_id, account)
-- 字段语义：account=登录账号（认证用）、user_name=显示名称、real_name=真实姓名
-- 升级说明（存量库）：历史版本 sys_user 有 is_admin 列，现超管判定已改为
-- 「super_admin 角色 + 内置租户」，本脚本已删除该列。存量库升级顺序：
--   1) 先执行下面 INSERT，把仍依赖 is_admin=1 的旧超管账号补挂 super_admin 角色；
--   2) 再执行 ALTER TABLE sys_user DROP COLUMN is_admin;
-- INSERT INTO sys_user_role (user_id, role_id)
-- SELECT u.id, r.id FROM sys_user u
-- JOIN sys_role r ON r.role_code = 'super_admin' AND r.tenant_id = u.tenant_id
-- WHERE u.tenant_id = '1' AND u.is_admin = '1' AND u.deleted = 0
--   AND NOT EXISTS (SELECT 1 FROM sys_user_role ur WHERE ur.user_id = u.id AND ur.role_id = r.id);
-- ALTER TABLE sys_user DROP COLUMN is_admin;
CREATE TABLE IF NOT EXISTS sys_user (
    id              VARCHAR(32)  NOT NULL                COMMENT '用户ID（雪花）',
    tenant_id       VARCHAR(32)  NOT NULL                COMMENT '租户ID',
    dept_id         VARCHAR(32)  DEFAULT NULL            COMMENT '所属部门ID',
    account         VARCHAR(64)  NOT NULL                COMMENT '登录账号（同租户内唯一）',
    user_name       VARCHAR(64)  NOT NULL                COMMENT '显示名称（列表/审计人展示用，不用于登录）',
    real_name       VARCHAR(64)  DEFAULT NULL            COMMENT '真实姓名',
    password        VARCHAR(128) NOT NULL                COMMENT '密码（MD5(password + salt)）',
    salt            VARCHAR(32)  NOT NULL                COMMENT '密码盐',
    email           VARCHAR(128) DEFAULT NULL            COMMENT '邮箱',
    phone           VARCHAR(32)  DEFAULT NULL            COMMENT '手机号',
    avatar          VARCHAR(255) DEFAULT NULL            COMMENT '头像URL',
    gender          VARCHAR(2)   DEFAULT '0'             COMMENT '性别（0=男,1=女,2=保密）',
    login_ip        VARCHAR(64)  DEFAULT NULL            COMMENT '最后登录IP',
    login_time      DATETIME     DEFAULT NULL            COMMENT '最后登录时间',
    pwd_update_time DATETIME     DEFAULT NULL            COMMENT '密码最后修改时间',
    status          VARCHAR(2)   DEFAULT '0'             COMMENT '状态（0=启用,1=停用）',
    create_by       VARCHAR(32)  DEFAULT NULL            COMMENT '创建人',
    create_time     DATETIME     DEFAULT NULL            COMMENT '创建时间',
    update_by       VARCHAR(32)  DEFAULT NULL            COMMENT '更新人',
    update_time     DATETIME     DEFAULT NULL            COMMENT '更新时间',
    deleted         TINYINT      DEFAULT 0               COMMENT '逻辑删除（0=正常,1=已删除）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_account (tenant_id, account),
    KEY idx_dept_id (tenant_id, dept_id),
    KEY idx_phone (tenant_id, phone)
) ENGINE=InnoDB COMMENT='用户（租户内）';

-- ==================== 角色（租户内） ====================
CREATE TABLE IF NOT EXISTS sys_role (
    id              VARCHAR(32)  NOT NULL                COMMENT '角色ID（雪花）',
    tenant_id       VARCHAR(32)  NOT NULL                COMMENT '租户ID',
    role_code       VARCHAR(64)  NOT NULL                COMMENT '角色编码（同租户内唯一，用于权限判断）',
    role_name       VARCHAR(64)  NOT NULL                COMMENT '角色名称',
    sort_no       INT          DEFAULT 0               COMMENT '显示顺序',
    data_scope      VARCHAR(32)  DEFAULT 'ALL'            COMMENT '数据范围（唯一生效来源，见 com.dream.common.core.enums.DataScope）',
    remark          VARCHAR(255) DEFAULT NULL            COMMENT '备注',
    status          VARCHAR(2)   DEFAULT '0'             COMMENT '状态（0=启用,1=停用）',
    create_by       VARCHAR(32)  DEFAULT NULL            COMMENT '创建人',
    create_time     DATETIME     DEFAULT NULL            COMMENT '创建时间',
    update_by       VARCHAR(32)  DEFAULT NULL            COMMENT '更新人',
    update_time     DATETIME     DEFAULT NULL            COMMENT '更新时间',
    deleted         TINYINT      DEFAULT 0               COMMENT '逻辑删除（0=正常,1=已删除）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_role_code (tenant_id, role_code)
) ENGINE=InnoDB COMMENT='角色（租户内）';

-- ==================== 菜单/按钮/权限（全局表） ====================
-- 菜单是全平台统一资源池，租户通过 role_menu 按需分配可见性
-- 不再用 tenant_id='0' 表示内置共享，而是整个表就是全局的
-- menu_type: M=目录, C=菜单, F=按钮/权限标识（见 MenuType 枚举）
-- 按钮渲染元数据（仅 F 类有意义）：
--   click 为空 = 纯权限标识（不渲染按钮）；click 非空 = 可渲染按钮
--   按钮通过 parent_id 关联到 C 类菜单，页面统一用 page_key 查询（不联 menu_id）
CREATE TABLE IF NOT EXISTS sys_menu (
    id              VARCHAR(32)  NOT NULL                COMMENT '菜单ID（雪花）',
    parent_id       VARCHAR(32)  DEFAULT '0'             COMMENT '父菜单ID（0=根）',
    ancestors       VARCHAR(512) DEFAULT ''               COMMENT '祖级列表，逗号分隔',
    menu_type       VARCHAR(2)   NOT NULL                COMMENT '菜单类型（M=目录,C=菜单,F=按钮/权限）',
    menu_name       VARCHAR(64)  NOT NULL                COMMENT '菜单名称',
    button_label    VARCHAR(32)  DEFAULT NULL            COMMENT '按钮短名（列表按钮显示用；为空则用菜单名称）',
    page_key        VARCHAR(100) DEFAULT NULL            COMMENT '页面标识（仅 C 类菜单有值，如 sys:user；与前端 pageKeys 常量、sys_column_define.page_key 对齐）',
    perms           VARCHAR(128) DEFAULT NULL            COMMENT '权限标识（如 sys:user:list，按钮/权限类型必填）',
    click           VARCHAR(64)  DEFAULT NULL            COMMENT '按钮事件名称（为空=纯权限标识，不渲染按钮）',
    head_label      VARCHAR(64)  DEFAULT NULL            COMMENT '头部按钮名称（为空时使用菜单名称）',
    btn_type        VARCHAR(16)  DEFAULT 'primary'       COMMENT '按钮外观类型（字典 sys_btn_type，透传 el-button 的 type）',
    button_position VARCHAR(16)  DEFAULT 'list'          COMMENT '按钮位置（字典 sys_button_position：list=操作列,head=头部,both=两者）',
    icon            VARCHAR(64)  DEFAULT NULL            COMMENT '图标（前端）',
    route           VARCHAR(128) DEFAULT NULL            COMMENT '前端路由路径',
    component       VARCHAR(128) DEFAULT NULL            COMMENT '前端组件路径（相对 views/）',
    redirect        VARCHAR(128) DEFAULT NULL            COMMENT '路由重定向',
    sort_no       INT          DEFAULT 0               COMMENT '显示顺序',
    is_external     VARCHAR(2)   DEFAULT '0'             COMMENT '是否外链（0=否,1=是）',
    is_blank        VARCHAR(2)   DEFAULT '1'             COMMENT '是否新窗口打开（0=否,1=是；仅外链有效，默认新窗口）',
    is_visible      VARCHAR(2)   DEFAULT '0'             COMMENT '菜单是否显示（0=显示,1=隐藏）',
    is_cache        VARCHAR(2)   DEFAULT '1'             COMMENT '是否缓存（0=不缓存,1=缓存）',
    remark          VARCHAR(255) DEFAULT NULL            COMMENT '备注',
    status          VARCHAR(2)   DEFAULT '0'             COMMENT '状态（0=启用,1=停用）',
    create_by       VARCHAR(32)  DEFAULT NULL            COMMENT '创建人',
    create_time     DATETIME     DEFAULT NULL            COMMENT '创建时间',
    update_by       VARCHAR(32)  DEFAULT NULL            COMMENT '更新人',
    update_time     DATETIME     DEFAULT NULL            COMMENT '更新时间',
    deleted         TINYINT      DEFAULT 0               COMMENT '逻辑删除（0=正常,1=已删除）',
    PRIMARY KEY (id),
    KEY idx_parent_id (parent_id),
    KEY idx_perms (perms),
    KEY idx_page_key (page_key)
) ENGINE=InnoDB COMMENT='菜单/按钮/权限（全局表，租户通过 role_menu 分配）';

-- ==================== 岗位（租户内） ====================
CREATE TABLE IF NOT EXISTS sys_post (
    id              VARCHAR(32)  NOT NULL                COMMENT '岗位ID（雪花）',
    tenant_id       VARCHAR(32)  NOT NULL                COMMENT '租户ID',
    post_code       VARCHAR(64)  NOT NULL                COMMENT '岗位编码（同租户内唯一）',
    post_name       VARCHAR(64)  NOT NULL                COMMENT '岗位名称',
    sort_no       INT          DEFAULT 0               COMMENT '显示顺序',
    remark          VARCHAR(255) DEFAULT NULL            COMMENT '备注',
    status          VARCHAR(2)   DEFAULT '0'             COMMENT '状态（0=启用,1=停用）',
    create_by       VARCHAR(32)  DEFAULT NULL            COMMENT '创建人',
    create_time     DATETIME     DEFAULT NULL            COMMENT '创建时间',
    update_by       VARCHAR(32)  DEFAULT NULL            COMMENT '更新人',
    update_time     DATETIME     DEFAULT NULL            COMMENT '更新时间',
    deleted         TINYINT      DEFAULT 0               COMMENT '逻辑删除（0=正常,1=已删除）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_post_code (tenant_id, post_code)
) ENGINE=InnoDB COMMENT='岗位（租户内）';

-- ==================== 用户-角色关联（无 tenant_id，靠 JOIN sys_user 传租户条件） ====================
-- 租户归属通过 user_id JOIN sys_user.tenant_id 推导，避免 tenant_id 语义混乱
CREATE TABLE IF NOT EXISTS sys_user_role (
    user_id         VARCHAR(32)  NOT NULL                COMMENT '用户ID',
    role_id         VARCHAR(32)  NOT NULL                COMMENT '角色ID',
    create_by       VARCHAR(32)  DEFAULT NULL            COMMENT '创建人',
    create_time     DATETIME     DEFAULT NULL            COMMENT '创建时间',
    PRIMARY KEY (user_id, role_id),
    KEY idx_role_id (role_id)
) ENGINE=InnoDB COMMENT='用户-角色关联（租户归属由 user 推导）';

-- ==================== 角色-菜单关联（无 tenant_id，靠 JOIN sys_role 传租户条件） ====================
-- menu 是全局表，role 是租户内表，租户归属通过 role_id JOIN sys_role.tenant_id 推导
CREATE TABLE IF NOT EXISTS sys_role_menu (
    role_id         VARCHAR(32)  NOT NULL                COMMENT '角色ID',
    menu_id         VARCHAR(32)  NOT NULL                COMMENT '菜单ID（全局表）',
    create_by       VARCHAR(32)  DEFAULT NULL            COMMENT '创建人',
    create_time     DATETIME     DEFAULT NULL            COMMENT '创建时间',
    PRIMARY KEY (role_id, menu_id),
    KEY idx_menu_id (menu_id)
) ENGINE=InnoDB COMMENT='角色-菜单关联（租户归属由 role 推导）';

-- ==================== 用户-岗位关联（无 tenant_id，靠 JOIN sys_user 传租户条件） ====================
-- 租户归属通过 user_id JOIN sys_user.tenant_id 推导，避免 tenant_id 语义混乱
CREATE TABLE IF NOT EXISTS sys_user_post (
    user_id         VARCHAR(32)  NOT NULL                COMMENT '用户ID',
    post_id         VARCHAR(32)  NOT NULL                COMMENT '岗位ID',
    create_by       VARCHAR(32)  DEFAULT NULL            COMMENT '创建人',
    create_time     DATETIME     DEFAULT NULL            COMMENT '创建时间',
    PRIMARY KEY (user_id, post_id),
    KEY idx_post_id (post_id)
) ENGINE=InnoDB COMMENT='用户-岗位关联（租户归属由 user 推导）';

-- ==================== 字典类型（全局表） ====================
CREATE TABLE IF NOT EXISTS sys_dict_type (
    id              VARCHAR(32)  NOT NULL                COMMENT '字典类型ID（雪花）',
    dict_code       VARCHAR(64)  NOT NULL                COMMENT '字典编码（唯一，如 sys_enable_status）',
    dict_name       VARCHAR(64)  NOT NULL                COMMENT '字典名称',
    remark          VARCHAR(255) DEFAULT NULL            COMMENT '备注',
    status          VARCHAR(2)   DEFAULT '0'             COMMENT '状态（0=启用,1=停用）',
    create_by       VARCHAR(32)  DEFAULT NULL            COMMENT '创建人',
    create_time     DATETIME     DEFAULT NULL            COMMENT '创建时间',
    update_by       VARCHAR(32)  DEFAULT NULL            COMMENT '更新人',
    update_time     DATETIME     DEFAULT NULL            COMMENT '更新时间',
    deleted         TINYINT      DEFAULT 0               COMMENT '逻辑删除（0=正常,1=已删除）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_dict_code (dict_code)
) ENGINE=InnoDB COMMENT='字典类型（全局表）';

-- ==================== 字典数据（全局表） ====================
CREATE TABLE IF NOT EXISTS sys_dict_data (
    id              VARCHAR(32)  NOT NULL                COMMENT '字典数据ID（雪花）',
    dict_code       VARCHAR(64)  NOT NULL                COMMENT '所属字典编码',
    dict_value      VARCHAR(64)  NOT NULL                COMMENT '字典值（枚举 code）',
    dict_label      VARCHAR(128) NOT NULL                COMMENT '字典标签（显示文本）',
    sort_no       INT          DEFAULT 0               COMMENT '显示顺序',
    dict_color      VARCHAR(32)  DEFAULT NULL            COMMENT '自定义底色（统一 #RRGGBB，前端兼容历史颜色名）',
    dict_style      VARCHAR(20)  DEFAULT NULL            COMMENT '语义样式（primary/success/info/warning/danger/text，供标签或按钮 type 使用）',
    remark          VARCHAR(255) DEFAULT NULL            COMMENT '备注',
    status          VARCHAR(2)   DEFAULT '0'             COMMENT '状态（0=启用,1=停用）',
    create_by       VARCHAR(32)  DEFAULT NULL            COMMENT '创建人',
    create_time     DATETIME     DEFAULT NULL            COMMENT '创建时间',
    update_by       VARCHAR(32)  DEFAULT NULL            COMMENT '更新人',
    update_time     DATETIME     DEFAULT NULL            COMMENT '更新时间',
    deleted         TINYINT      DEFAULT 0               COMMENT '逻辑删除（0=正常,1=已删除）',
    PRIMARY KEY (id),
    KEY idx_dict_code (dict_code)
) ENGINE=InnoDB COMMENT='字典数据（全局表）';

-- ==================== 登录日志（租户内，tenant-scoped） ====================
-- 拦截器自动注入 WHERE tenant_id = 'X'
CREATE TABLE IF NOT EXISTS sys_login_log (
    id              VARCHAR(32)  NOT NULL                COMMENT '日志ID（雪花）',
    tenant_id       VARCHAR(32)  NOT NULL                COMMENT '租户ID',
    account         VARCHAR(64)  NOT NULL                COMMENT '登录账号（sys_user.account）',
    login_status    VARCHAR(2)   NOT NULL                COMMENT '登录状态（0=成功,1=失败，字典 sys_log_result）',
    login_message   VARCHAR(255) DEFAULT NULL            COMMENT '登录消息（失败原因等）',
    login_ip        VARCHAR(64)  DEFAULT NULL            COMMENT '登录IP',
    login_location  VARCHAR(128) DEFAULT NULL            COMMENT '登录地点（城市/机房）',
    login_browser   VARCHAR(128) DEFAULT NULL            COMMENT '浏览器（名称+版本）',
    login_os        VARCHAR(128) DEFAULT NULL            COMMENT '操作系统',
    login_platform  VARCHAR(32)  DEFAULT NULL            COMMENT '登录平台（PC/APP/H5/MINI）',
    login_type      VARCHAR(32)  DEFAULT 'PASSWORD'      COMMENT '登录方式（PASSWORD/SMS/QR_CODE/SSO）',
    login_time      DATETIME     NOT NULL                COMMENT '登录时间',
    PRIMARY KEY (id),
    KEY idx_account_time (tenant_id, account, login_time),
    KEY idx_login_time (tenant_id, login_time)
) ENGINE=InnoDB COMMENT='登录日志（租户内，拦截器自动注入 tenant_id）';

-- ==================== 操作日志（租户内，IGNORE_TABLES，业务侧手动注入 tenant_id） ====================
-- 由 @Log 注解 + OperationLogAspect 采集，DbOperationLogHandler 落库
-- 加入 IGNORE_TABLES 是为了避免切面与拦截器执行顺序问题（切面先跑，此时线程里 tenant_id 可能还没准备好）
CREATE TABLE IF NOT EXISTS sys_oper_log (
    id              VARCHAR(32)  NOT NULL                COMMENT '日志ID（雪花）',
    tenant_id       VARCHAR(32)  NOT NULL                COMMENT '租户ID（业务侧 DbOperationLogHandler 手动注入）',
    trace_id        VARCHAR(64)  DEFAULT NULL            COMMENT '链路追踪ID（MDC 传递）',
    title           VARCHAR(128) NOT NULL                COMMENT '模块标题（如 用户管理）',
    operation_type  VARCHAR(32)  DEFAULT 'other'         COMMENT '操作类型（存储 OperationType.getValue() 小写值：insert/update/delete/query/export/login/other，字典 sys_oper_type）',
    log_type        VARCHAR(32)  DEFAULT 'operation'     COMMENT '日志类型（存储 LogType.getValue() 小写值：operation/login/system/exception，字典 sys_log_type）',
    class_name      VARCHAR(255) DEFAULT NULL            COMMENT '目标类全限定名',
    method_name     VARCHAR(128) DEFAULT NULL            COMMENT '目标方法名',
    request_uri     VARCHAR(512) DEFAULT NULL            COMMENT '请求URI（含脱敏查询串）',
    http_method     VARCHAR(16)  DEFAULT NULL            COMMENT 'HTTP方法（GET/POST等）',
    params          MEDIUMTEXT   DEFAULT NULL            COMMENT '请求参数JSON（已脱敏+截断）',
    response_data   MEDIUMTEXT   DEFAULT NULL            COMMENT '响应数据JSON（已截断）',
    success         VARCHAR(2)   DEFAULT '0'             COMMENT '操作结果（0=成功,1=失败，字典 sys_log_result）',
    error_msg       VARCHAR(2000) DEFAULT NULL           COMMENT '异常信息（类名+消息）',
    cost_time       INT          DEFAULT NULL            COMMENT '执行耗时（毫秒）',
    oper_ip         VARCHAR(64)  DEFAULT NULL            COMMENT '操作IP',
    oper_id         VARCHAR(32)  DEFAULT NULL            COMMENT '操作人ID（业务侧 DbOperationLogHandler 从 Sa-Token 补齐，未登录为 system）',
    oper_name       VARCHAR(64)  DEFAULT NULL            COMMENT '操作人昵称（档案缓存缺失时退到登录账号，未登录为 system）',
    create_time     DATETIME     NOT NULL                COMMENT '操作时间',
    PRIMARY KEY (id),
    KEY idx_tenant_time (tenant_id, create_time),
    KEY idx_title_success (tenant_id, title, success)
) ENGINE=InnoDB COMMENT='操作日志（租户内，IGNORE_TABLES，业务侧注入 tenant_id）';

-- ==================== 异常日志（租户内，IGNORE_TABLES，业务侧手动注入 tenant_id） ====================
-- 由 GlobalExceptionHandler + ExceptionHandlerDelegate.onException 采集，
-- DbExceptionLogHandler 捕获调用线程上下文后通过 ThreadPoolUtils 异步落库
CREATE TABLE IF NOT EXISTS sys_error_log (
    id                 VARCHAR(32)  NOT NULL                COMMENT '日志ID（雪花）',
    tenant_id          VARCHAR(32)  NOT NULL                COMMENT '租户ID（业务侧 DbExceptionLogHandler 手动注入）',
    trace_id           VARCHAR(64)  DEFAULT NULL            COMMENT '链路追踪ID（MDC 传递）',
    exception_category VARCHAR(32)  DEFAULT 'UNKNOWN'       COMMENT '异常分类（BUSINESS/VALIDATION/SERVLET/UNKNOWN，字典 sys_exception_category）',
    exception_type     VARCHAR(255) DEFAULT NULL            COMMENT '异常类全限定名',
    exception_msg      VARCHAR(2000) DEFAULT NULL           COMMENT '异常消息（已截断）',
    stack_trace        MEDIUMTEXT   DEFAULT NULL            COMMENT '异常堆栈（已截断）',
    request_uri        VARCHAR(512) DEFAULT NULL            COMMENT '请求URI（含脱敏查询串）',
    http_method        VARCHAR(16)  DEFAULT NULL            COMMENT 'HTTP方法（GET/POST等）',
    oper_ip            VARCHAR(64)  DEFAULT NULL            COMMENT '操作IP',
    oper_id            VARCHAR(32)  DEFAULT NULL            COMMENT '操作人ID（业务侧 DbExceptionLogHandler 从 Sa-Token 补齐，未登录为 system）',
    oper_name          VARCHAR(64)  DEFAULT NULL            COMMENT '操作人昵称（档案缓存缺失时退到登录账号，未登录为 system）',
    create_time        DATETIME     NOT NULL                COMMENT '异常发生时间',
    PRIMARY KEY (id),
    KEY idx_tenant_time (tenant_id, create_time),
    KEY idx_tenant_category_time (tenant_id, exception_category, create_time)
) ENGINE=InnoDB COMMENT='异常日志（租户内，IGNORE_TABLES，业务侧注入 tenant_id，异步落库）';

-- ==================== 数据变更记录（租户内，IGNORE_TABLES，业务侧手动注入 tenant_id） ====================
-- 由 @DataChangeRecord 注解 + CommonServiceImpl 采集字段级前后值，
-- DbDataChangeRecordHandler 捕获调用线程上下文后通过 ThreadPoolUtils 异步批量落库
CREATE TABLE IF NOT EXISTS sys_data_change_record (
    id             VARCHAR(32)   NOT NULL                COMMENT '记录ID（雪花）',
    tenant_id      VARCHAR(32)   NOT NULL                COMMENT '租户ID（业务侧 DbDataChangeRecordHandler 手动注入）',
    table_name     VARCHAR(128)  NOT NULL                COMMENT '表名',
    table_desc     VARCHAR(128)  DEFAULT NULL            COMMENT '表描述',
    data_id        VARCHAR(64)   DEFAULT NULL            COMMENT '数据ID（业务主键）',
    operation_type VARCHAR(16)   NOT NULL                COMMENT '操作类型（insert/update/delete，存储 OperationType.getValue()，字典 sys_oper_type）',
    field_name     VARCHAR(128)  DEFAULT NULL            COMMENT '字段名（实体属性名）',
    field_desc     VARCHAR(128)  DEFAULT NULL            COMMENT '字段描述',
    field_key      VARCHAR(128)  DEFAULT NULL            COMMENT '字段key（用于标识）',
    old_value      VARCHAR(2000) DEFAULT NULL            COMMENT '修改前值（已截断）',
    new_value      VARCHAR(2000) DEFAULT NULL            COMMENT '修改后值（已截断）',
    create_by      VARCHAR(64)   DEFAULT NULL            COMMENT '创建人（业务侧 Handler 同步捕获操作人）',
    create_time    DATETIME      NOT NULL                COMMENT '创建时间',
    update_by      VARCHAR(64)   DEFAULT NULL            COMMENT '更新人',
    update_time    DATETIME      DEFAULT NULL            COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_tenant_table_data (tenant_id, table_name, data_id),
    KEY idx_tenant_time (tenant_id, create_time)
) ENGINE=InnoDB COMMENT='数据变更记录（租户内，IGNORE_TABLES，业务侧注入 tenant_id，异步落库）';

-- ==================== 行政区划（全局表，无 tenant_id） ====================
-- 双码制：area_code 补0完整码（GB/T 2260 六位县级码，可扩展 9 位乡镇级 / 12 位村级）；
--         short_code 去尾0简码（11=北京市）、short_parent_code 父级简码（1101），
--         均由实体 setAreaCode/setParentCode 自动计算，便于父级匹配与 LIKE 前缀查询。
-- 其余属性对齐业内行政区划数据标准（民政部区划 + 统计用区划代码）：
--         简称 / 拼音 / 简拼 / 首字母 / 电话区号 / 邮编 / 中心经纬度 / 合并名称。
CREATE TABLE IF NOT EXISTS sys_area (
    id                VARCHAR(32)   NOT NULL                 COMMENT '主键ID（种子数据取补0码，新增走雪花）',
    area_code         VARCHAR(12)   NOT NULL                 COMMENT '行政区划代码（补0完整码，如 110000/110101001000）',
    short_code        VARCHAR(12)   NOT NULL                 COMMENT '去尾0简码（如 11/1101/110101001），自动计算',
    short_parent_code VARCHAR(12)   NOT NULL DEFAULT '0'     COMMENT '父级去尾0简码（根为 0），自动计算',
    area_name         VARCHAR(64)   NOT NULL                 COMMENT '名称（如 北京市/东城区）',
    short_name        VARCHAR(64)   DEFAULT NULL             COMMENT '简称（如 北京/内蒙古/广西）',
    alias             VARCHAR(32)   DEFAULT NULL             COMMENT '别称/单字简称（如 京/鄂/川,蜀，多个逗号分隔，用于车牌前缀、公文代字等场景）',
    pinyin            VARCHAR(128)  DEFAULT NULL             COMMENT '全拼（小写，如 beijing）',
    jian_pin          VARCHAR(64)   DEFAULT NULL             COMMENT '简拼（首字母组合，如 bj）',
    first_letter      VARCHAR(2)    DEFAULT NULL             COMMENT '首字母（大写，如 B）',
    parent_code       VARCHAR(12)   NOT NULL DEFAULT '0'     COMMENT '父级补0码（根为 0）',
    area_level        VARCHAR(2)    NOT NULL DEFAULT '3'     COMMENT '级别（字典 sys_area_level：1省/2市/3区县/4乡镇/5村）',
    is_direct         VARCHAR(1)    NOT NULL DEFAULT '0'     COMMENT '是否直辖（0=否,1=是；直辖市/省直辖县级行政单位）',
    city_code         VARCHAR(16)   DEFAULT NULL             COMMENT '电话区号（如 010，仅地市级以上维护）',
    zip_code          VARCHAR(8)    DEFAULT NULL             COMMENT '邮政编码（如 100000）',
    lng               DECIMAL(10,6) DEFAULT NULL             COMMENT '中心点经度（WGS84）',
    lat               DECIMAL(10,6) DEFAULT NULL             COMMENT '中心点纬度（WGS84）',
    merger_name       VARCHAR(255)  DEFAULT NULL             COMMENT '合并名称/全路径（如 北京,北京市,东城区）',
    sort_no          INT           NOT NULL DEFAULT 0       COMMENT '显示顺序',
    status            VARCHAR(1)    NOT NULL DEFAULT '0'     COMMENT '状态（0正常 1停用）',
    remark            VARCHAR(500)  DEFAULT NULL             COMMENT '备注',
    create_by         VARCHAR(64)   DEFAULT NULL             COMMENT '创建人',
    create_time       DATETIME      DEFAULT NULL             COMMENT '创建时间',
    update_by         VARCHAR(64)   DEFAULT NULL             COMMENT '更新人',
    update_time       DATETIME      DEFAULT NULL             COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_area_code (area_code),
    KEY idx_short_code (short_code),
    KEY idx_parent_code (parent_code)
) ENGINE=InnoDB COMMENT='行政区划（全局表，IGNORE_TABLES，无 tenant_id）';

-- ==================== 列表列定义（全局表，无 tenant_id） ====================
-- 动态展示列：page_key 标识列表页面（与权限前缀一致，如 sys:user）；
-- column_name 为表实际字段名（如 user_name），field 为别名（AS xx，响应属性名/前端 prop，如 userName），二者分离；
-- table_alias 为多表联查时的表别名，默认 NULL=单表、查询与排序字段保持裸字段名；
--   配了别名后统一按「别名.表字段名」拼接（如 u.user_name），列视图下发 query_column 供前端排序/查询使用；
-- (page_key, field) 唯一约束保证 field 在页面内去重；
-- must_show='1'（必须展示）的列无论用户是否自定义都强制可见，前端配置面板禁止取消勾选；
-- 用户无自定义记录时，按 default_visible 决定各列默认可见性
-- 渲染属性分两类，互不冲突可叠加：
--   互斥的渲染方式 show_type（text/tag/switch/image），tag 靠 dict_code 拿标签与颜色、switch 靠 active_value/inactive_value 认开关；
--   正交的能力开关 copyable/clickable/change_confirm 与 format，任何 show_type 都能叠加（如 tag + 可复制）。
-- 新增渲染方式只加字典项 sys_column_show_type，不再加列；前端遇到未知 show_type 一律按 text 渲染。
-- 已有库升级：ALTER TABLE sys_column_define ADD COLUMN table_alias VARCHAR(32) DEFAULT NULL COMMENT '表别名' AFTER column_name;
-- 启用示例：UPDATE sys_column_define SET table_alias = 'u' WHERE page_key = 'sys:user';
CREATE TABLE IF NOT EXISTS sys_column_define (
    id              VARCHAR(32)  NOT NULL                COMMENT '列定义ID（雪花）',
    page_key        VARCHAR(100) NOT NULL                COMMENT '页面标识（与权限前缀一致，如 sys:user）',
    column_name     VARCHAR(64)  NOT NULL                COMMENT '表实际字段名（如 user_name）',
    table_alias     VARCHAR(64)  DEFAULT NULL            COMMENT '表别名（多表联查时按 别名.字段名 拼查询/排序；NULL/空=不加前缀）',
    field           VARCHAR(64)  NOT NULL                COMMENT '别名（AS xx，响应属性名/前端 prop，如 userName）',
    label           VARCHAR(50)  NOT NULL                COMMENT '列标题（前端显示文本）',
    must_show       VARCHAR(1)   DEFAULT '0'             COMMENT '必须展示（0=否,1=是，字典 sys_yes_no；必须展示列强制可见）',
    default_visible VARCHAR(1)   DEFAULT '1'             COMMENT '默认是否显示（0=否,1=是，字典 sys_yes_no；用户未自定义时生效）',
    show_type       VARCHAR(20)  DEFAULT 'text'          COMMENT '单元格渲染类型（字典 sys_column_show_type：text/tag/switch/image）',
    dict_code       VARCHAR(64)  DEFAULT NULL            COMMENT '关联字典编码（show_type=tag 时取标签与颜色，如 sys_enable_status）',
    copyable        VARCHAR(1)   DEFAULT '0'             COMMENT '是否可复制（0=否,1=是；单元格显示复制图标）',
    clickable       VARCHAR(1)   DEFAULT '0'             COMMENT '是否可点击（0=否,1=是；文字变蓝，点击事件由业务实现）',
    active_value    VARCHAR(50)  DEFAULT NULL            COMMENT '开关开启值（show_type=switch 生效，如 0）',
    inactive_value  VARCHAR(50)  DEFAULT NULL            COMMENT '开关关闭值（show_type=switch 生效，如 1）',
    change_confirm  VARCHAR(1)   DEFAULT '0'             COMMENT '变更前需二次确认（0=否,1=是；仅 switch 生效，点击列不改值、不弹确认）',
    format          VARCHAR(50)  DEFAULT NULL            COMMENT '值格式化（前端模式：日期 YYYY-MM-DD HH:mm:ss / 数字 #,##0.00，NULL=原样输出）',
    width           INT          DEFAULT NULL            COMMENT '列宽（px，NULL=自适应）',
    min_width       INT          DEFAULT NULL            COMMENT '最小列宽（px）',
    align           VARCHAR(10)  DEFAULT 'center'        COMMENT '对齐方式（left/center/right，默认居中）',
    fixed           VARCHAR(10)  DEFAULT NULL            COMMENT '固定列（left/right，NULL=不固定）',
    sortable        VARCHAR(1)   DEFAULT '0'             COMMENT '是否可排序（0=否,1=是，字典 sys_yes_no）',
    sort_no      INT          DEFAULT 0               COMMENT '显示顺序（越小越靠前）',
    status          VARCHAR(1)   DEFAULT '0'             COMMENT '状态（0=启用,1=停用）',
    remark          VARCHAR(500) DEFAULT NULL            COMMENT '备注',
    create_by       VARCHAR(32)  DEFAULT NULL            COMMENT '创建人',
    create_time     DATETIME     DEFAULT NULL            COMMENT '创建时间',
    update_by       VARCHAR(32)  DEFAULT NULL            COMMENT '更新人',
    update_time     DATETIME     DEFAULT NULL            COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_page_field (page_key, field)
) ENGINE=InnoDB COMMENT='列表列定义（全局表，IGNORE_TABLES，无 tenant_id）';

-- ==================== 用户自定义列（关联表，无 tenant_id，归属由 user_id 推导） ====================
-- 用户级覆盖配置：仅存用户显式选择的可见列及个性化属性（排序/列宽/固定），
-- 未保存任何记录时表示该用户未自定义，读取侧回退到列定义默认可见性；
-- 覆盖式保存（先按 user_id+page_key 整页删除再批量插入），重置即清空该页记录
CREATE TABLE IF NOT EXISTS sys_user_column (
    id          VARCHAR(32)  NOT NULL                COMMENT '主键ID（雪花）',
    user_id     VARCHAR(32)  NOT NULL                COMMENT '用户ID',
    page_key    VARCHAR(100) NOT NULL                COMMENT '页面标识（冗余，便于整页删除）',
    column_id   VARCHAR(32)  NOT NULL                COMMENT '列定义ID（关联 sys_column_define.id）',
    sort_no  INT          DEFAULT NULL            COMMENT '显示顺序（NULL=随定义）',
    width       INT          DEFAULT NULL            COMMENT '列宽（NULL=随定义）',
    fixed       VARCHAR(10)  DEFAULT NULL            COMMENT '固定列（left/right，NULL=随定义）',
    create_by   VARCHAR(32)  DEFAULT NULL            COMMENT '创建人',
    create_time DATETIME     DEFAULT NULL            COMMENT '创建时间',
    update_by   VARCHAR(32)  DEFAULT NULL            COMMENT '更新人',
    update_time DATETIME     DEFAULT NULL            COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_page_column (user_id, page_key, column_id),
    KEY idx_column_id (column_id)
) ENGINE=InnoDB COMMENT='用户自定义列（关联表，IGNORE_TABLES，无 tenant_id）';

-- ==================== 文件信息（租户内，tenant-scoped） ====================
-- 上传成功且持久化时写入；persist=false（只读取文件信息）不入库。
-- 文件内容不落库，按 storage_type + storage_path 从 local / fast 等存储读取；
-- 删除记录前会先删除存储文件（文件不存在或删除失败不阻断逻辑删除）。
CREATE TABLE IF NOT EXISTS sys_file (
    id                VARCHAR(32)   NOT NULL                COMMENT '文件ID（雪花）',
    tenant_id         VARCHAR(32)   NOT NULL                COMMENT '租户ID',
    business_type     VARCHAR(64)   NOT NULL                COMMENT '业务类型（业务模块自定义标识，如 user_avatar）',
    original_name     VARCHAR(512)  NOT NULL                COMMENT '原始文件名',
    stored_name       VARCHAR(255)  NOT NULL                COMMENT '存储文件名',
    extension         VARCHAR(32)   DEFAULT NULL            COMMENT '文件后缀（小写，不含点号）',
    mime_type         VARCHAR(128)  DEFAULT NULL            COMMENT 'MIME类型',
    file_size         BIGINT        DEFAULT 0               COMMENT '文件大小（字节）',
    storage_type      VARCHAR(32)   NOT NULL                COMMENT '存储类型（local/minio/fast等，对应 StorageType.value）',
    bucket            VARCHAR(128)  DEFAULT NULL            COMMENT '桶名/分组（与存储路径第一段一致）',
    storage_path      VARCHAR(512)  DEFAULT NULL            COMMENT '存储路径（/桶名/yyyy/MM/dd/文件名）',
    access_url        VARCHAR(1024) DEFAULT NULL            COMMENT '访问地址（配置访问前缀时才有值）',
    md5               VARCHAR(64)   DEFAULT NULL            COMMENT '文件MD5',
    last_preview_time DATETIME      DEFAULT NULL            COMMENT '最后预览时间（查询/预览/下载时更新）',
    preview_count     INT           DEFAULT 0               COMMENT '预览次数（查询/预览/下载时原子+1）',
    remark            VARCHAR(500)  DEFAULT NULL            COMMENT '备注',
    create_by         VARCHAR(32)   DEFAULT NULL            COMMENT '创建人',
    create_time       DATETIME      DEFAULT NULL            COMMENT '创建时间',
    update_by         VARCHAR(32)   DEFAULT NULL            COMMENT '更新人',
    update_time       DATETIME      DEFAULT NULL            COMMENT '更新时间',
    deleted           TINYINT       DEFAULT 0               COMMENT '逻辑删除（0=正常,1=已删除）',
    PRIMARY KEY (id),
    KEY idx_tenant_biz_time (tenant_id, business_type, create_time),
    KEY idx_tenant_path (tenant_id, storage_path(191))
) ENGINE=InnoDB COMMENT='文件信息（租户内，拦截器自动注入 tenant_id）';

-- ==================== 通知公告（tenant_id 手动管理） ====================
-- 本表在 DreamTenantLineHandler.IGNORE_TABLES 里，租户条件由业务侧手动写入。
-- tenant_id 语义：NULL=所有租户所有用户可见（仅超管可发布）；非空=仅该租户可见，
-- 非超管发布时由 Service 显式赋当前租户（TenantOptional 标记跳过自动填充）。
-- 可见范围：target_org_ids / target_user_ids 均为空 = 全部用户可见；
-- 任一非空 = 机构（sys_dept）或用户命中的用户可见，两者并集。
-- 附件为 sys_file 的 id 集合，逗号分隔。
CREATE TABLE IF NOT EXISTS sys_notice (
    id              VARCHAR(32)   NOT NULL                COMMENT '主键ID（雪花）',
    tenant_id       VARCHAR(32)   DEFAULT NULL            COMMENT '租户ID（NULL=所有租户可见，仅超管可发布；非空=仅该租户可见）',
    title           VARCHAR(200)  NOT NULL                COMMENT '公告标题',
    notice_type     VARCHAR(1)    NOT NULL DEFAULT '1'    COMMENT '公告类型（1=通知 2=公告，字典 sys_notice_type）',
    content         TEXT          DEFAULT NULL            COMMENT '公告正文',
    remark          VARCHAR(500)  DEFAULT NULL            COMMENT '备注',
    target_org_ids  VARCHAR(1000) DEFAULT NULL            COMMENT '可见机构ID（sys_dept.id 逗号分隔，空=全部机构可见）',
    target_user_ids VARCHAR(2000) DEFAULT NULL            COMMENT '可见用户ID（sys_user.id 逗号分隔，空=全部用户可见）',
    attachment_ids  VARCHAR(2000) DEFAULT NULL            COMMENT '附件文件ID（sys_file.id，逗号分隔）',
    status          VARCHAR(1)    NOT NULL DEFAULT '0'    COMMENT '状态（0=启用 1=停用，字典 sys_enable_status）',
    create_by       VARCHAR(32)   DEFAULT NULL            COMMENT '创建人',
    create_time     DATETIME      DEFAULT NULL            COMMENT '创建时间',
    update_by       VARCHAR(32)   DEFAULT NULL            COMMENT '更新人',
    update_time     DATETIME      DEFAULT NULL            COMMENT '更新时间',
    deleted         TINYINT       DEFAULT 0               COMMENT '逻辑删除（0=正常,1=已删除）',
    PRIMARY KEY (id),
    KEY idx_tenant_status_time (tenant_id, status, create_time)
) ENGINE=InnoDB COMMENT='通知公告（tenant_id 手动管理，NULL=全局）';

-- ==================== 通知公告阅读日志（无 tenant_id，设计冗余） ====================
-- 用户打开公告详情时写入，一人一公告仅一条（uk_notice_user 幂等）；
-- user_name 为阅读时快照，用户改名不影响历史记录。
-- 不设 tenant_id：按 user_id 维度读写，公告本身已带租户语义。
CREATE TABLE IF NOT EXISTS sys_notice_read_log (
    id          VARCHAR(32)  NOT NULL                COMMENT '主键ID（雪花）',
    notice_id   VARCHAR(32)  NOT NULL                COMMENT '公告ID（关联 sys_notice.id）',
    user_id     VARCHAR(32)  NOT NULL                COMMENT '阅读用户ID（关联 sys_user.id）',
    user_name   VARCHAR(64)  DEFAULT NULL            COMMENT '阅读人名称（阅读时快照）',
    read_time   DATETIME     DEFAULT NULL            COMMENT '首次阅读时间',
    create_by   VARCHAR(32)  DEFAULT NULL            COMMENT '创建人',
    create_time DATETIME     DEFAULT NULL            COMMENT '创建时间',
    update_by   VARCHAR(32)  DEFAULT NULL            COMMENT '更新人',
    update_time DATETIME     DEFAULT NULL            COMMENT '更新时间',
    deleted     TINYINT      DEFAULT 0               COMMENT '逻辑删除（0=正常,1=已删除）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_notice_user (notice_id, user_id),
    KEY idx_notice_read_time (notice_id, read_time)
) ENGINE=InnoDB COMMENT='通知公告阅读日志（无 tenant_id，按 user_id 读写）';
