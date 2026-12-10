package com.dream.common.data.utils;

import java.util.regex.Pattern;

/**
 * 数据访问链路的 SQL 标识符白名单与限定列名拼接。
 * <p>
 * 用途：{@code @QueryCondition} 的 WHERE 列名、{@code CommonPageQuery.orderFields} 的 ORDER BY 列、
 * {@code CommonMapper} 的动态表名/字段名、列视图下发的 queryColumn，统一在这里判定与拼接，
 * 避免同一套校验在 Service、Mapper、工具类里各写一份正则。
 * </p>
 * <p>
 * 与 {@code com.dream.common.tool.utils.SqlUtils} 的分工：后者是通用字符串工具，保留其原有方法
 * 供非 ORM 场景使用；tool 不能反向依赖 data，因此两边各自持有正则，数据访问链路一律以本类为准。
 * </p>
 * <p>
 * 安全约定：只做标识符白名单校验，值全部走参数绑定；不依赖黑名单注入检测来放行 SQL。
 * </p>
 *
 * @author dream
 */
public final class SqlIdentifierUtils {

    /** 合法标识符：字母、数字、下划线，长度 1-64（与 CommonMapper 原有白名单一致） */
    public static final Pattern IDENTIFIER_PATTERN = Pattern.compile("^[a-zA-Z0-9_]{1,64}$");

    /** 合法限定列名：列名，或 别名.列名（只允许一个点号），用于 ORDER BY 等直接拼列名的位置 */
    public static final Pattern QUALIFIED_COLUMN_PATTERN =
            Pattern.compile("^[a-zA-Z_][a-zA-Z0-9_]*(\\.[a-zA-Z_][a-zA-Z0-9_]*)?$");

    private SqlIdentifierUtils() {
        throw new UnsupportedOperationException("SqlIdentifierUtils is a utility class");
    }

    /**
     * 标识符是否合法（表名 / 字段名 / 表别名）；null 或空返回 false。
     *
     * @param identifier 待校验标识符
     * @return true=合法
     */
    public static boolean isValidIdentifier(String identifier) {
        return identifier != null && IDENTIFIER_PATTERN.matcher(identifier).matches();
    }

    /**
     * 校验标识符，不合法时抛出带参数名的异常。
     *
     * @param identifier 待校验标识符
     * @param paramName  参数名，用于异常消息
     * @throws IllegalArgumentException 标识符不合法时抛出
     */
    public static void validateIdentifier(String identifier, String paramName) {
        if (!isValidIdentifier(identifier)) {
            throw new IllegalArgumentException(
                    "非法的数据库标识符 [" + paramName + "]: " + identifier
                            + "，仅允许字母、数字、下划线，长度 1-64");
        }
    }

    /**
     * 拼接「表别名.字段名」形式的限定列名，供 WHERE 条件与 ORDER BY 共用。
     * <p>
     * 规则：表别名为空（默认）时原样返回字段名，完全保持单表查询行为；
     * 字段名本身已带限定前缀（含点号，如 {@code u.user_name}）时不再叠加，避免出现 {@code u.u.user_name}；
     * 别名与字段名都按白名单校验，从源头阻断拼接型注入。
     * </p>
     *
     * @param tableAlias 表别名，可为 {@code null} / 空
     * @param column     表字段名（如 {@code user_name}），也允许已限定的 {@code u.user_name}
     * @return 限定列名
     * @throws IllegalArgumentException 字段名或别名非法时抛出
     */
    public static String qualifyColumn(String tableAlias, String column) {
        if (column == null || column.trim().isEmpty()) {
            throw new IllegalArgumentException("字段名不能为空");
        }
        String col = column.trim();
        if (col.contains(".")) {
            String[] parts = col.split("\\.", -1);
            if (parts.length != 2 || !isValidIdentifier(parts[0]) || !isValidIdentifier(parts[1])) {
                throw new IllegalArgumentException("非法限定列名: " + col);
            }
            return col;
        }
        if (!isValidIdentifier(col)) {
            throw new IllegalArgumentException("非法字段名: " + col);
        }
        String alias = tableAlias == null ? "" : tableAlias.trim();
        if (alias.isEmpty()) {
            return col;
        }
        if (!isValidIdentifier(alias)) {
            throw new IllegalArgumentException("非法表别名: " + alias);
        }
        return alias + "." + col;
    }

    /**
     * 校验直接拼进 ORDER BY 的列名（列名 或 别名.列名）。
     * <p>
     * MyBatis-Plus 对排序列不做参数化转义，必须在拼接前做白名单校验。
     * </p>
     *
     * @param column 原始列名
     * @return 校验通过的列名
     * @throws IllegalArgumentException 列名非法时抛出
     */
    public static String validateColumnName(String column) {
        if (column == null || column.isEmpty()) {
            throw new IllegalArgumentException("排序列名不能为空");
        }
        if (!QUALIFIED_COLUMN_PATTERN.matcher(column).matches()
                || column.contains("..") || column.endsWith(".")) {
            throw new IllegalArgumentException("非法的排序列名: " + column);
        }
        return column;
    }
}
