package com.dream.standalone.system.dict;

/**
 * 业务侧字典编码常量（与 {@code sys_dict_type.dict_code} 对齐）。
 * <p>
 * 框架逻辑类型见 {@code DictTypes}，业务展示属性名见 {@link DictProperties}；
 * 本类只负责「字典编码」，三者职责互不重叠，避免注解与数据源各写魔法值。
 * </p>
 *
 * @author dream
 */
public final class DictKeys {

    /** 是 / 否 */
    public static final String YES_NO = "sys_yes_no";
    /** 菜单类型 */
    public static final String MENU_TYPE = "sys_menu_type";
    /** 按钮外观类型（el-button 的 type） */
    public static final String BTN_TYPE = "sys_btn_type";
    /** 按钮位置（操作列 / 页面头部 / 两者） */
    public static final String BUTTON_POSITION = "sys_button_position";
    /** 启用 / 停用状态 */
    public static final String ENABLE_STATUS = "sys_enable_status";
    /** 用户性别 */
    public static final String USER_GENDER = "sys_user_gender";
    /** 组织单元类型（机构 / 部门） */
    public static final String DEPT_TYPE = "sys_dept_type";
    /** 机构级别 */
    public static final String ORG_LEVEL = "sys_org_level";
    /** 列表单元格渲染类型 */
    public static final String COLUMN_SHOW_TYPE = "sys_column_show_type";
    /** 行政区划级别 */
    public static final String AREA_LEVEL = "sys_area_level";
    /** 文件存储类型（与 StorageType 枚举一一对应） */
    public static final String STORAGE_TYPE = "sys_storage_type";

    /** 常量类，禁止实例化。 */
    private DictKeys() {
    }
}
