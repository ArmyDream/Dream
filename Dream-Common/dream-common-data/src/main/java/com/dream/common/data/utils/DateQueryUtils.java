package com.dream.common.data.utils;

import com.dream.common.core.exception.BusinessException;
import com.dream.common.data.enums.DateQueryGranularity;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Year;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.temporal.ChronoField;
import java.time.temporal.TemporalAccessor;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 时间查询边界工具。
 * <p>
 * 将年、月、日或完整时间参数统一解析为查询边界：周期粒度返回左闭右开区间，
 * 完整时间返回精确时间点。工具只负责 Java 参数归一化，不生成数据库方言函数，
 * 也不拼接原始 SQL。
 * </p>
 *
 * <p>标准文本格式：</p>
 * <ul>
 *   <li>年：{@code yyyy}</li>
 *   <li>月：{@code yyyy-MM}、{@code yyyy/MM}、{@code yyyy.MM}</li>
 *   <li>日：{@code yyyy-MM-dd}、{@code yyyy/MM/dd}、{@code yyyy.MM.dd}</li>
 *   <li>完整时间：日期后接空格或 {@code T}，时间支持 {@code HH:mm}、{@code HH:mm:ss} 及小数秒</li>
 * </ul>
 *
 * <p>使用示例：</p>
 * <pre>{@code
 * DateQueryUtils.Boundary year = DateQueryUtils.parse("2026", DateQueryGranularity.YEAR);
 * year.getStart();        // 2026-01-01T00:00
 * year.getEndExclusive(); // 2027-01-01T00:00
 *
 * DateQueryUtils.Boundary rangeEnd = DateQueryUtils.parse("2026-01-05", DateQueryGranularity.DAY);
 * rangeEnd.getStart();        // 2026-01-05T00:00
 * rangeEnd.getEndExclusive(); // 2026-01-06T00:00
 * }</pre>
 *
 * @author dream
 * @since 2026-11-09
 * @see DateQueryGranularity
 */
public final class DateQueryUtils {

    private static final Map<String, DateTimeFormatter> RAW_FORMATTERS = new ConcurrentHashMap<>();
    private static final Map<String, DateTimeFormatter> DEFAULT_FORMATTERS = new ConcurrentHashMap<>();

    private static final Pattern YEAR_PATTERN = Pattern.compile("^(\\d{4})$");
    private static final Pattern MONTH_PATTERN = Pattern.compile("^(\\d{4})[-/.](\\d{1,2})$");
    private static final Pattern DAY_PATTERN = Pattern.compile("^(\\d{4})[-/.](\\d{1,2})[-/.](\\d{1,2})$");
    private static final Pattern DATE_TIME_PATTERN = Pattern.compile(
            "^(\\d{4})[-/.](\\d{1,2})[-/.](\\d{1,2})[ T](\\d{1,2}):(\\d{1,2})(?::(\\d{1,2})(?:[.,](\\d{1,9}))?)?$");

    private DateQueryUtils() {
    }

    /**
     * 按指定粒度解析时间查询参数。
     *
     * @param value       查询参数，支持字符串、{@link Year}、{@link YearMonth}、{@link LocalDate}、
     *                    {@link LocalDateTime}、JDBC 时间类型及 {@link java.util.Date}
     * @param granularity 查询粒度，不能为 {@link DateQueryGranularity#NONE}
     * @return 查询边界
     * @throws BusinessException 粒度未启用、参数为空或格式无法解析时抛出
     */
    public static Boundary parse(Object value, DateQueryGranularity granularity) {
        return parse(value, granularity, null);
    }

    /**
     * 按指定粒度和输入格式解析时间查询参数。
     *
     * @param value       查询参数
     * @param granularity 查询粒度；{@link DateQueryGranularity#AUTO} 时根据参数类型或格式识别
     * @param inputPattern 自定义字符串输入格式；为空时使用标准格式识别
     * @return 查询边界
     * @throws BusinessException 粒度未启用、参数为空、格式无法解析或不支持参数类型时抛出
     */
    public static Boundary parse(Object value, DateQueryGranularity granularity, String inputPattern) {
        if (granularity == null || granularity == DateQueryGranularity.NONE) {
            throw new BusinessException("时间查询粒度不能为 NONE");
        }
        if (value == null) {
            throw new BusinessException("时间查询参数不能为空");
        }

        String pattern = trimToNull(inputPattern);
        ParsedValue parsed;
        if (value instanceof CharSequence) {
            String text = trimToNull(value.toString());
            if (text == null) {
                throw new BusinessException("时间查询参数不能为空白字符串");
            }
            parsed = pattern == null ? parseFlexibleText(text) : parseWithPattern(text, pattern, granularity);
        } else {
            parsed = parseObject(value, granularity);
        }

        DateQueryGranularity effective = granularity == DateQueryGranularity.AUTO ? parsed.granularity : granularity;
        return toBoundary(parsed.dateTime, effective);
    }

    /**
     * 将时间点和明确粒度转换为查询边界。
     *
     * @param dateTime    已解析的时间点
     * @param granularity 明确粒度，只能为 {@code YEAR / MONTH / DAY / DATE_TIME}
     * @return 查询边界
     * @throws BusinessException 时间点为空或粒度不是明确周期时抛出
     */
    public static Boundary toBoundary(LocalDateTime dateTime, DateQueryGranularity granularity) {
        if (dateTime == null) {
            throw new BusinessException("时间查询边界不能为空");
        }
        if (granularity == null || granularity == DateQueryGranularity.NONE || granularity == DateQueryGranularity.AUTO) {
            throw new BusinessException("时间查询边界粒度必须为 YEAR、MONTH、DAY 或 DATE_TIME");
        }

        switch (granularity) {
            case YEAR:
                Year year = Year.of(dateTime.getYear());
                return new Boundary(granularity, year.atDay(1).atStartOfDay(), year.plusYears(1).atDay(1).atStartOfDay());
            case MONTH:
                YearMonth yearMonth = YearMonth.of(dateTime.getYear(), dateTime.getMonthValue());
                return new Boundary(granularity, yearMonth.atDay(1).atStartOfDay(),
                        yearMonth.plusMonths(1).atDay(1).atStartOfDay());
            case DAY:
                LocalDate date = dateTime.toLocalDate();
                return new Boundary(granularity, date.atStartOfDay(), date.plusDays(1).atStartOfDay());
            case DATE_TIME:
            default:
                return new Boundary(granularity, dateTime, null);
        }
    }

    /**
     * 按指定模式将时间点格式化为字符串，用于字符串存储列的查询参数绑定。
     *
     * @param dateTime 时间点，不能为 {@code null}
     * @param pattern  格式化模式，不能为空白，且所有字段都要能从 {@link LocalDateTime} 取到
     * @return 格式化后的字符串
     * @throws BusinessException 时间点为空、模式为空白或模式不合法时抛出
     */
    public static String format(LocalDateTime dateTime, String pattern) {
        if (dateTime == null) {
            throw new BusinessException("时间查询格式化目标不能为空");
        }
        String text = trimToNull(pattern);
        if (text == null) {
            throw new BusinessException("时间查询格式化模式不能为空");
        }
        try {
            return rawFormatter(text).format(dateTime);
        } catch (DateTimeException | IllegalArgumentException e) {
            throw new BusinessException("时间查询格式化失败 | pattern=" + text, e);
        }
    }

    private static ParsedValue parseFlexibleText(String text) {
        Matcher matcher = DATE_TIME_PATTERN.matcher(text);
        if (matcher.matches()) {
            int year = Integer.parseInt(matcher.group(1));
            int month = Integer.parseInt(matcher.group(2));
            int day = Integer.parseInt(matcher.group(3));
            int hour = Integer.parseInt(matcher.group(4));
            int minute = Integer.parseInt(matcher.group(5));
            int second = matcher.group(6) == null ? 0 : Integer.parseInt(matcher.group(6));
            int nano = parseNano(matcher.group(7));
            try {
                return new ParsedValue(DateQueryGranularity.DATE_TIME,
                        LocalDateTime.of(year, month, day, hour, minute, second, nano));
            } catch (DateTimeException e) {
                throw new BusinessException("时间查询参数不合法: " + text, e);
            }
        }

        matcher = DAY_PATTERN.matcher(text);
        if (matcher.matches()) {
            int year = Integer.parseInt(matcher.group(1));
            int month = Integer.parseInt(matcher.group(2));
            int day = Integer.parseInt(matcher.group(3));
            try {
                return new ParsedValue(DateQueryGranularity.DAY, LocalDate.of(year, month, day).atStartOfDay());
            } catch (DateTimeException e) {
                throw new BusinessException("时间查询参数不合法: " + text, e);
            }
        }

        matcher = MONTH_PATTERN.matcher(text);
        if (matcher.matches()) {
            int year = Integer.parseInt(matcher.group(1));
            int month = Integer.parseInt(matcher.group(2));
            try {
                return new ParsedValue(DateQueryGranularity.MONTH, YearMonth.of(year, month).atDay(1).atStartOfDay());
            } catch (DateTimeException e) {
                throw new BusinessException("时间查询参数不合法: " + text, e);
            }
        }

        matcher = YEAR_PATTERN.matcher(text);
        if (matcher.matches()) {
            int year = Integer.parseInt(matcher.group(1));
            try {
                return new ParsedValue(DateQueryGranularity.YEAR, Year.of(year).atDay(1).atStartOfDay());
            } catch (DateTimeException e) {
                throw new BusinessException("时间查询参数不合法: " + text, e);
            }
        }

        throw new BusinessException("无法识别的时间查询参数: " + text);
    }

    private static ParsedValue parseWithPattern(String text, String pattern, DateQueryGranularity requested) {
        try {
            LocalDateTime dateTime = LocalDateTime.from(defaultFormatter(pattern).parse(text));
            DateQueryGranularity source = requested == DateQueryGranularity.AUTO
                    ? inferPatternGranularity(pattern, text)
                    : requested;
            return new ParsedValue(source, dateTime);
        } catch (BusinessException e) {
            throw e;
        } catch (DateTimeException | IllegalArgumentException e) {
            throw new BusinessException("时间查询参数不符合格式 | pattern=" + pattern + " | value=" + text, e);
        }
    }

    private static DateQueryGranularity inferPatternGranularity(String pattern, String text) {
        TemporalAccessor parsed = rawFormatter(pattern).parse(text);
        if (supportsTimeField(parsed)) {
            return DateQueryGranularity.DATE_TIME;
        }
        if (parsed.isSupported(ChronoField.DAY_OF_MONTH)) {
            return DateQueryGranularity.DAY;
        }
        if (parsed.isSupported(ChronoField.MONTH_OF_YEAR)) {
            return DateQueryGranularity.MONTH;
        }
        if (parsed.isSupported(ChronoField.YEAR) || parsed.isSupported(ChronoField.YEAR_OF_ERA)) {
            return DateQueryGranularity.YEAR;
        }
        throw new BusinessException("无法从时间格式识别查询粒度 | pattern=" + pattern + " | value=" + text);
    }

    private static boolean supportsTimeField(TemporalAccessor parsed) {
        return parsed.isSupported(ChronoField.HOUR_OF_DAY)
                || parsed.isSupported(ChronoField.HOUR_OF_AMPM)
                || parsed.isSupported(ChronoField.AMPM_OF_DAY)
                || parsed.isSupported(ChronoField.MINUTE_OF_HOUR)
                || parsed.isSupported(ChronoField.SECOND_OF_MINUTE)
                || parsed.isSupported(ChronoField.NANO_OF_SECOND);
    }

    private static ParsedValue parseObject(Object value, DateQueryGranularity requested) {
        if (value instanceof Year) {
            Year year = (Year) value;
            return new ParsedValue(DateQueryGranularity.YEAR, year.atDay(1).atStartOfDay());
        }
        if (value instanceof YearMonth) {
            YearMonth yearMonth = (YearMonth) value;
            return new ParsedValue(DateQueryGranularity.MONTH, yearMonth.atDay(1).atStartOfDay());
        }
        if (value instanceof LocalDateTime) {
            return new ParsedValue(DateQueryGranularity.DATE_TIME, (LocalDateTime) value);
        }
        if (value instanceof LocalDate) {
            return new ParsedValue(DateQueryGranularity.DAY, ((LocalDate) value).atStartOfDay());
        }
        if (value instanceof java.sql.Timestamp) {
            return new ParsedValue(DateQueryGranularity.DATE_TIME, ((java.sql.Timestamp) value).toLocalDateTime());
        }
        if (value instanceof java.sql.Date) {
            return new ParsedValue(DateQueryGranularity.DAY, ((java.sql.Date) value).toLocalDate().atStartOfDay());
        }
        if (value instanceof java.util.Date) {
            LocalDateTime dateTime = LocalDateTime.ofInstant(((java.util.Date) value).toInstant(), ZoneId.systemDefault());
            return new ParsedValue(DateQueryGranularity.DATE_TIME, dateTime);
        }
        if (value instanceof Number) {
            if (requested != DateQueryGranularity.YEAR) {
                throw new BusinessException("数字时间查询参数需显式指定 YEAR 粒度: " + value);
            }
            int year = ((Number) value).intValue();
            try {
                return new ParsedValue(DateQueryGranularity.YEAR, Year.of(year).atDay(1).atStartOfDay());
            } catch (DateTimeException e) {
                throw new BusinessException("时间查询年份不合法: " + value, e);
            }
        }
        throw new BusinessException("不支持的时间查询参数类型: " + value.getClass().getName());
    }

    private static DateTimeFormatter rawFormatter(String pattern) {
        return RAW_FORMATTERS.computeIfAbsent(pattern, key -> DateTimeFormatter.ofPattern(key, Locale.ROOT));
    }

    private static DateTimeFormatter defaultFormatter(String pattern) {
        return DEFAULT_FORMATTERS.computeIfAbsent(pattern, key -> new DateTimeFormatterBuilder()
                .appendPattern(key)
                .parseDefaulting(ChronoField.MONTH_OF_YEAR, 1)
                .parseDefaulting(ChronoField.DAY_OF_MONTH, 1)
                .parseDefaulting(ChronoField.HOUR_OF_DAY, 0)
                .parseDefaulting(ChronoField.MINUTE_OF_HOUR, 0)
                .parseDefaulting(ChronoField.SECOND_OF_MINUTE, 0)
                .parseDefaulting(ChronoField.NANO_OF_SECOND, 0)
                .toFormatter(Locale.ROOT));
    }

    private static int parseNano(String fraction) {
        if (fraction == null || fraction.isEmpty()) {
            return 0;
        }
        StringBuilder builder = new StringBuilder(fraction.length() > 9 ? fraction.substring(0, 9) : fraction);
        while (builder.length() < 9) {
            builder.append('0');
        }
        return Integer.parseInt(builder.toString());
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static final class ParsedValue {
        private final DateQueryGranularity granularity;
        private final LocalDateTime dateTime;

        private ParsedValue(DateQueryGranularity granularity, LocalDateTime dateTime) {
            this.granularity = granularity;
            this.dateTime = dateTime;
        }
    }

    /**
     * 时间查询边界。
     * <p>
     * 年、月、日粒度使用 {@code start <= value < endExclusive}；完整时间的
     * {@link #getEndExclusive()} 为 {@code null}，表示精确时间点。
     * </p>
     */
    public static final class Boundary {
        private final DateQueryGranularity granularity;
        private final LocalDateTime start;
        private final LocalDateTime endExclusive;

        private Boundary(DateQueryGranularity granularity, LocalDateTime start, LocalDateTime endExclusive) {
            this.granularity = granularity;
            this.start = start;
            this.endExclusive = endExclusive;
        }

        /**
         * 获取识别或配置后的明确粒度。
         *
         * @return {@code YEAR / MONTH / DAY / DATE_TIME} 之一
         */
        public DateQueryGranularity getGranularity() {
            return granularity;
        }

        /**
         * 获取查询下边界。
         *
         * @return 周期开始时间或精确时间点，不会为 {@code null}
         */
        public LocalDateTime getStart() {
            return start;
        }

        /**
         * 获取查询排除上边界。
         *
         * @return 年、月、日粒度的下一周期开始时间；完整时间点返回 {@code null}
         */
        public LocalDateTime getEndExclusive() {
            return endExclusive;
        }

        /**
         * 是否为完整时间点。
         *
         * @return {@link #getEndExclusive()} 为 {@code null} 时返回 {@code true}
         */
        public boolean isExact() {
            return endExclusive == null;
        }

        @Override
        public String toString() {
            return "DateQueryBoundary{granularity=" + granularity
                    + ", start=" + start
                    + ", endExclusive=" + endExclusive + '}';
        }
    }
}
