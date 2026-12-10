package com.dream.common.core.constant;

/**
 * 框架级字典<b>逻辑类型</b>契约。
 * <p>
 * 注解与数据源都引用这里的常量，避免框架实体写死业务表名（如 {@code sys_user}）：
 * 框架只声明「这个字段是审计人 / 组织单元 / 岗位…」，具体由哪张表、哪个服务提供数据，
 * 由业务侧注册 {@code DictSource} 时决定。
 * </p>
 * <p>
 * <b>职责边界</b>：本类只定义「类型」与「视图」；字典项的<b>展示属性名</b>属于业务，
 * 由业务侧自行定义常量（框架仅保留 {@link com.dream.common.tool.utils.dict.DictSource#LABEL}
 * 作为默认 label 属性名）。未注册精确数据源的类型由通配兜底源处理。
 * </p>
 * <p>所有常量均为编译期常量，可直接用于注解属性。</p>
 *
 * @author dream
 */
public final class DictTypes {

    /** 审计人：{@code createBy}/{@code updateBy} 存用户 ID，展示名称由业务源提供 */
    public static final String AUDIT_USER = "auditUser";

    /** 组织单元：部门与机构同表，靠 {@link OrgUnitView} 区分投影 */
    public static final String ORG_UNIT = "orgUnit";

    /** 岗位：ID → 岗位名称（业务侧按需注册数据源） */
    public static final String POST = "post";

    /** 角色：ID → 角色名称（业务侧按需注册数据源） */
    public static final String ROLE = "role";

    /** 菜单：ID → 菜单名称（业务侧按需注册数据源） */
    public static final String MENU = "menu";

    /** 行政区划：编码 → 区域名称（业务侧按需注册数据源） */
    public static final String AREA = "area";

    /** 租户：ID → 租户名称（业务侧按需注册数据源） */
    public static final String TENANT = "tenant";

    /** 数据库字典表通配兜底：未精确注册的类型按 dictCode 查 {@code sys_dict_data} */
    public static final String DICT_DATA = "dictData";

    /**
     * 组织单元的逻辑视图：同一物理表、不同投影规则。
     */
    public static final class OrgUnitView {

        /** 取本行：部门名、简称等 */
        public static final String DEPT = "DEPT";

        /** 沿 ancestors 上溯最近的机构节点，返回机构名 */
        public static final String ORG = "ORG";

        private OrgUnitView() {
        }
    }

    /** 常量类，禁止实例化。 */
    private DictTypes() {
    }
}
