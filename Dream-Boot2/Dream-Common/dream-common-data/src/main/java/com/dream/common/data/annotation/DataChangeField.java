package com.dream.common.data.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 字段级数据变更描述。
 * <p>
 * 标注在参与 {@link DataChangeRecord} 采集的实体字段上，用于填充
 * {@code sys_data_change_record.field_desc}。
 * </p>
 * <p>
 * 默认只采集标注了本注解的字段；实体声明 {@code @DataChangeRecord(forceAllFields = true)}
 * 时会采集全部业务字段，未标注的字段描述回退 Java 字段名。
 * </p>
 *
 * <pre>{@code
 * @DataChangeField("用户名称")
 * private String userName;
 * }</pre>
 *
 * @author dream
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface DataChangeField {

    /** 中文业务描述 */
    String value();
}
