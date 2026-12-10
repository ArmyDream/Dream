package com.dream.common.data.enums;

/**
 * 时间查询粒度枚举。
 * <p>
 * 用于将年、月、日或完整时间参数归一化为查询边界：年、月、日生成左闭右开区间，
 * 完整时间保留精确时间点。{@link #NONE} 表示不启用时间查询归一化，保持原始值透传。
 * </p>
 *
 * <p>使用示例：</p>
 * <pre>{@code
 * DateQueryUtils.Boundary day = DateQueryUtils.parse("2026-01-05", DateQueryGranularity.DAY);
 * day.getStart();        // 2026-01-05T00:00
 * day.getEndExclusive(); // 2026-01-06T00:00
 *
 * DateQueryUtils.Boundary exact = DateQueryUtils.parse("2026-01-05 10:20:30", DateQueryGranularity.DATE_TIME);
 * exact.getStart();        // 2026-01-05T10:20:30
 * exact.getEndExclusive(); // null
 * }</pre>
 *
 * @author dream
 * @since 2026-11-09
 * @see com.dream.common.data.utils.DateQueryUtils
 */
public enum DateQueryGranularity {
    /**
     * 不启用时间查询归一化，查询值按原有逻辑透传
     */
    NONE,
    /**
     * 根据参数类型或标准文本格式自动识别查询粒度
     */
    AUTO,
    /**
     * 按年查询，例如 {@code 2026}
     */
    YEAR,
    /**
     * 按月查询，例如 {@code 2026-01}
     */
    MONTH,
    /**
     * 按日查询，例如 {@code 2026-01-05}
     */
    DAY,
    /**
     * 完整时间查询，例如 {@code 2026-01-05 10:20:30}
     */
    DATE_TIME
}
