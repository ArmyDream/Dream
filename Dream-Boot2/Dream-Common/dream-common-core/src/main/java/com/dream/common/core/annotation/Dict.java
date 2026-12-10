package com.dream.common.core.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 字典注解（复合数据源版）。
 * <p>
 * 把一个 ID / 编码值翻译成可展示名称，并可一次性从数据源取回<b>多个属性</b>、
 * 分别回填到实体的多个字段。数据源由 {@code DictSource} 注册、复合 Provider 按
 * {@code type + view} 路由；同一批结果中签名相同的注解只加载一次（{@code WHERE id IN (...)}），
 * 既不会 N+1，也不会每加一个属性就新增一个 Provider。
 * </p>
 *
 * <h2>用法</h2>
 * <pre>{@code
 * // 1. 只取名称（type 是框架逻辑类型，不含业务表名）
 * @Dict(type = DictTypes.AUDIT_USER, targetField = "createName")
 * private String createBy;
 *
 * // 2. 业务实体上按需声明多个属性：属性名由业务侧自定义常量提供，框架不预设
 * //    （例如业务侧定义 DictProperties.PHONE = "phone"）
 * @Dict(type = DictTypes.POST, targetField = "postName",
 *       fields = {
 *           @DictField(property = "postCode", target = "postCode"),
 *           @DictField(property = "leader",   target = "postLeader")
 *       })
 * private String postId;
 *
 * // 3. 机构/部门同表：view 只改变投影与上溯规则，不新增数据源、不新增查询
 * @Dict(type = DictTypes.ORG_UNIT, view = DictTypes.OrgUnitView.DEPT, targetField = "deptName")
 * @Dict(type = DictTypes.ORG_UNIT, view = DictTypes.OrgUnitView.ORG,  targetField = "orgName")
 * private String deptId;
 * }</pre>
 * <p>
 * 同一字段可重复标注（{@link Repeatable}），用于同一物理数据源的不同逻辑视图。
 * 框架按 {@code type|view} 合并预取，因此重复标注不会带来逐注解查询。
 * </p>
 *
 * @author dream
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Repeatable(Dict.List.class)
public @interface Dict {

    /**
     * 逻辑字典类型（用 {@code DictTypes} 常量，不含业务表名）。
     * <p>框架只声明语义，具体由哪个表/服务提供数据由业务注册的 DictSource 决定。</p>
     */
    String type() default "";

    /**
     * 逻辑视图：同一数据源的不同投影规则（如 {@code DictTypes.OrgUnitView.DEPT/ORG}）。
     * 空串表示默认视图；view 不改变物理查询次数，只由 DictSource 决定投影方式。
     */
    String view() default "";

    /**
     * 存放默认 label 的目标字段名；默认规则为「原字段名 + Label」（由 {@link #hump()} 决定大小写）。
     */
    String targetField() default "";

    /**
     * 额外属性映射：一次查询取回多个属性并回填到多个字段。
     * <p>为空时退化为「只取名称」的兼容行为。</p>
     */
    DictField[] fields() default {};

    /**
     * 是否开启转换。
     */
    boolean enable() default true;

    /**
     * 是否驼峰命名默认目标字段（仅影响 targetField 缺省生成）。
     */
    boolean hump() default true;

    /**
     * 多值分隔符：字段值按此拆分后逐个翻译，label 与 {@link #fields()} 的属性按<b>同一分隔符</b>
     * 拼回。默认逗号，例如 {@code userIds = "u1,u2"} → {@code userNames = "张三,李四"}，
     * 声明的多个属性同样按位置逐个拼接。查不到的项 label 回退原值、属性以空串占位。
     * 留空表示单值（不拆分）。
     */
    String separator() default ",";

    /**
     * 重复标注容器（机构 / 部门等同一物理源的多视图场景）。
     */
    @Target(ElementType.FIELD)
    @Retention(RetentionPolicy.RUNTIME)
    @Documented
    @interface List {
        /**
         * 同一字段上的全部 {@link Dict} 声明，由 {@link Repeatable} 机制合并。
         *
         * @return 按声明顺序排列的字典注解数组
         */
        Dict[] value();
    }
}
