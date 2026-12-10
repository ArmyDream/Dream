package com.dream.standalone.system.dict;

/**
 * 业务侧字典<b>展示属性名</b>常量。
 * <p>
 * 框架只约定默认 label 属性名（{@code DictSource.LABEL}），其余「一次查询带回哪些属性」
 * 属于业务决策，由本类集中定义：数据源的 {@code .attribute(...)} 与实体注解的
 * {@code @DictField(property = ...)} 都引用这里的常量，保证两侧一致。
 * </p>
 * <p>属性名同时也是数据源的白名单，避免把 password / salt 等敏感列带出。</p>
 *
 * @author dream
 */
public final class DictProperties {

    /** 用户：登录账号 */
    public static final String ACCOUNT = "account";
    /** 用户：真实姓名 */
    public static final String REAL_NAME = "realName";
    /** 用户：手机号 */
    public static final String PHONE = "phone";
    /** 用户：头像 URL */
    public static final String AVATAR = "avatar";
    /** 用户：所属部门 ID */
    public static final String DEPT_ID = "deptId";

    /** 组织单元：名称 */
    public static final String DEPT_NAME = "deptName";
    /** 组织单元：简称 */
    public static final String SHORT_NAME = "shortName";
    /** 组织单元：类型（0=机构、1=部门） */
    public static final String DEPT_TYPE = "deptType";
    /** 组织单元：机构级别 */
    public static final String ORG_LEVEL = "orgLevel";
    /** 组织单元：祖级 ID 链 */
    public static final String ANCESTORS = "ancestors";
    /** 组织单元：父级 ID */
    public static final String PARENT_ID = "parentId";

    /** 字典表：标签文本 */
    public static final String DICT_LABEL = "dictLabel";
    /** 字典表：标签颜色 */
    public static final String DICT_COLOR = "dictColor";
    /** 字典表：语义样式 */
    public static final String DICT_STYLE = "dictStyle";
    /** 字典表：显示顺序 */
    public static final String SORT_NO = "sortNo";
    /** 字典表：备注 */
    public static final String REMARK = "remark";

    /** 常量类，禁止实例化。 */
    private DictProperties() {
    }
}
