package com.dream.common.core.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/**
 * 复合数据源字段映射：声明「数据源的哪个属性 → 实体的哪个目标字段」。
 * <p>
 * 只能作为 {@link Dict#fields()} 的成员使用，由框架在查询后处理阶段按批预取、
 * 一次性回填多个字段，避免「每加一个属性就多一个 Provider、多一次查询」。
 * {@code property} 是数据源侧的<b>属性白名单名</b>（由 DictSource 声明），不是 SQL 列名；
 * 留空表示该字段取字典项的默认 label。
 * </p>
 *
 * @author dream
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
public @interface DictField {

    /**
     * 数据源属性名（白名单，见 DictSource#supportedProperties）；为空取 label。
     */
    String property() default "";

    /**
     * 实体上的目标字段名（须存在且可写，通常为 {@code @TableField(exist = false)} 的非持久化字段）。
     */
    String target();
}
