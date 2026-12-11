package com.dream.common.data.enums;

/**
 * 时间查询列的存储类型枚举，决定绑定到 SQL 占位参数的 Java 类型。
 * <p>
 * 边界计算统一在 Java 侧按 {@link java.time.LocalDateTime} 完成，本枚举只负责把边界值转换成
 * 与数据库列匹配的绑定类型：时间列绑 {@link java.time.LocalDateTime}，日期列绑
 * {@link java.time.LocalDate}，字符串列绑格式化后的 {@link String}。
 * </p>
 *
 * <p>使用示例：</p>
 * <pre>{@code
 * // DATETIME 列
 * @QueryCondition(dateGranularity = DateQueryGranularity.AUTO)
 * private String createTime;
 *
 * // DATE 列
 * @QueryCondition(dateGranularity = DateQueryGranularity.DAY, dateColumnType = DateQueryColumnType.DATE)
 * private String birthday;
 *
 * // VARCHAR 列，存储格式 yyyy-MM-dd
 * @QueryCondition(dateGranularity = DateQueryGranularity.AUTO,
 *                 dateColumnType = DateQueryColumnType.STRING,
 *                 dateStoragePattern = "yyyy-MM-dd")
 * private String statDate;
 * }</pre>
 *
 * @author dream
 * @since 2026-11-09
 * @see DateQueryGranularity
 */
public enum DateQueryColumnType {
    /**
     * 时间列（DATETIME / TIMESTAMP），绑定 {@link java.time.LocalDateTime}
     */
    DATETIME,
    /**
     * 日期列（DATE），绑定 {@link java.time.LocalDate}，边界值的时间部分会被舍弃
     */
    DATE,
    /**
     * 字符串列（VARCHAR / CHAR），绑定格式化后的字符串。
     * <p>仅当存储格式定长补零、字典序与时间序一致时才可用；
     * 格式由 {@code QueryCondition#dateStoragePattern()} 指定，未指定时按查询粒度取默认格式。</p>
     */
    STRING
}
