package com.dream.common.data.utils;

import com.dream.common.tool.utils.ReflectionUtils;

/**
 * MyBatis-Plus 工具类。
 * <p>
 * 只保留与 MyBatis-Plus 强相关的表名解析，以及数据层解析实体泛型的公共入口。
 * 原先的 IN 值列表拼接（toIn 系列）不依赖 MyBatis-Plus，已迁到
 * {@code com.dream.common.tool.utils.SqlUtils#toIn}；泛型参数解析统一委托
 * {@link ReflectionUtils#getSuperClassGenericType(Class, int)}，避免同一份反射逻辑多处实现。
 * </p>
 *
 * @author dream
 */
public class MybatisPlusUtils {

    /**
     * 私有构造方法，禁止实例化工具类
     */
    private MybatisPlusUtils() {
    }

    /**
     * 获取实体类对应的表名
     * <p>
     * 优先读取实体类上的 {@link com.baomidou.mybatisplus.annotation.TableName} 注解值，
     * 未标注注解时回退使用类的简单名称（{@link Class#getSimpleName()}）。
     * </p>
     *
     * @param entityClass 实体类
     * @return 表名；注解为空字符串时返回注解值，无注解时返回类简单名称
     */
    public static String getTableName(Class<?> entityClass) {
        com.baomidou.mybatisplus.annotation.TableName tableName =
                entityClass.getAnnotation(com.baomidou.mybatisplus.annotation.TableName.class);
        return tableName != null ? tableName.value() : entityClass.getSimpleName();
    }

    /**
     * 获得类声明的第 {@code index} 个泛型参数的类型。
     * <p>
     * 解析逻辑统一委托 tool 的 {@link ReflectionUtils}；无法解析时保持原有
     * {@link Object} 兜底语义（ReflectionUtils 在索引越界/无泛型时返回 null）。
     * </p>
     *
     * @param clazz 指定类
     * @param index 第几个泛型参数，从 0 开始
     * @return 泛型参数的 {@link Class}；无法解析时返回 {@code Object.class}
     */
    public static Class<?> getClassByType(Class<?> clazz, int index) {
        Class<?> type = ReflectionUtils.getSuperClassGenericType(clazz, index);
        return type != null ? type : Object.class;
    }
}
