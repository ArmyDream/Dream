package com.dream.common.tool.utils.dict;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * 声明式 Bean 字典源：把「查一批实体 → 转字典项」变成配置，业务侧无需编写实现类。
 * <p>
 * 典型用法（业务配置类里一个 {@code @Bean} 即可）：
 * </p>
 * <pre>{@code
 * BeanDictSource.<SysUser>builder(DictTypes.AUDIT_USER)
 *     .loader(ids -> userMapper.selectAttrsByIds(ids))
 *     .id(SysUser::getId)
 *     .label(u -> StringUtils.isNotBlank(u.getUserName()) ? u.getUserName() : u.getAccount())
 *     .attribute("phone", SysUser::getPhone)
 *     .constant("system", "系统")
 *     .build();
 * }</pre>
 * <p>
 * 基类负责空值、异常兜底与去重；本类负责批量加载与字段映射。
 * {@link Builder#typeLoader} 用于「按 dictType 动态查」的通配源（如字典表）。
 * </p>
 *
 * @param <T> 源实体类型
 * @author dream
 */
public class BeanDictSource<T> extends AbstractDictSource {

    /** 批量加载函数：入参为 dictType 与本批待查 ID，返回源实体列表。 */
    private final BiFunction<String, Collection<String>, List<T>> loader;

    /** 从源实体提取字典值（通常是主键 ID）。 */
    private final Function<T, String> idOf;

    /** 从源实体提取默认显示名称（label）。 */
    private final Function<T, String> labelOf;

    /** 展示属性名 → 提取函数；key 集合同时构成该源的属性白名单。 */
    private final Map<String, Function<T, Object>> attributes;

    /** 不落库的固定字典项（如 {@code system → 系统}），命中时不进批量查询。 */
    private final Map<String, String> constants;

    /** 是否为通配兜底源：为 true 时对任意非空 dictType 返回支持。 */
    private final boolean wildcard;

    /**
     * 由 Builder 构造不可变快照：拷贝属性/常量映射，并把属性名集合交给基类作白名单。
     *
     * @param b 已通过 {@link Builder#build()} 校验的构建器
     */
    private BeanDictSource(Builder<T> b) {
        super(b.type, properties(b));
        this.loader = b.loader;
        this.idOf = b.idOf;
        this.labelOf = b.labelOf;
        this.attributes = new LinkedHashMap<>(b.attributes);
        this.constants = new LinkedHashMap<>(b.constants);
        this.wildcard = b.wildcard;
    }

    /**
     * 创建构建器。
     *
     * @param type 字典逻辑类型，建议使用 {@code DictTypes} 常量
     * @param <T>  源实体类型
     * @return 新的构建器
     */
    public static <T> Builder<T> builder(String type) {
        return new Builder<>(type);
    }

    /**
     * 通配源对任意非空 dictType 返回支持；精确源沿用基类的 {@code type()} 比较。
     *
     * @param dictType 本次请求的字典类型
     * @return 是否由本源处理
     */
    @Override
    public boolean supports(String dictType) {
        return wildcard ? dictType != null && !dictType.isEmpty() : super.supports(dictType);
    }

    /**
     * 按本批值生成字典项：先命中固定常量项，剩余值一次批量加载；
     * 通配源按 dictType 查回整份数据时，只保留本批请求的值。
     *
     * @param dictType 本次请求的字典类型
     * @param ids      本批出现的字典值（已拆分、去重）
     * @param view     逻辑视图（本实现不使用，保留给子类扩展）
     * @return 命中的字典项列表，不为 {@code null}
     */
    @Override
    protected List<DictItem> query(String dictType, Collection<String> ids, String view) {
        List<DictItem> result = new ArrayList<>();
        List<String> pending = new ArrayList<>();
        for (String id : ids) {
            if (id == null || id.isEmpty()) {
                continue;
            }
            // 「system」这类不落库的固定值，直接生成字典项，不进 SQL
            String fixed = constants.get(id);
            if (fixed != null) {
                DictItem item = new DictItem(id, fixed);
                item.put(DictSource.LABEL, fixed);
                result.add(item);
            } else {
                pending.add(id);
            }
        }
        if (pending.isEmpty()) {
            return result;
        }
        List<T> rows = loader.apply(dictType, pending);
        if (rows == null) {
            return result;
        }
        // 通配源按 dictType 查的是整份字典，这里只保留本批请求的值
        Set<String> wanted = new HashSet<>(pending);
        for (T row : rows) {
            if (row == null) {
                continue;
            }
            String value = idOf.apply(row);
            if (value == null || !wanted.contains(value)) {
                continue;
            }
            String label = labelOf.apply(row);
            DictItem item = new DictItem(value, label);
            item.put(DictSource.LABEL, label);
            attributes.forEach((property, extractor) -> item.put(property, extractor.apply(row)));
            result.add(item);
        }
        return result;
    }

    /**
     * 由 Builder 声明的属性名推导白名单，并加入框架约定的默认 label 属性。
     *
     * @param b 构建器
     * @param <T> 源实体类型
     * @return 不可变前的属性名集合
     */
    private static <T> Set<String> properties(Builder<T> b) {
        Set<String> properties = new LinkedHashSet<>();
        properties.add(DictSource.LABEL);
        properties.addAll(b.attributes.keySet());
        return properties;
    }

    /**
     * {@link BeanDictSource} 的链式构建器。
     * <p>
     * 必填项为 {@code loader}（或 {@code typeLoader}）、{@code id}、{@code label}；
     * {@code typeLoader() + wildcard()} 组合用于「按 dictType 动态查」的通配兜底源。
     * </p>
     *
     * @param <T> 源实体类型
     */
    public static class Builder<T> {

        /** 字典逻辑类型，构造后不可变。 */
        private final String type;

        /** 批量加载函数，由 {@code loader} 或 {@code typeLoader} 设置。 */
        private BiFunction<String, Collection<String>, List<T>> loader;

        /** 字典值提取函数，{@link #build()} 校验必填。 */
        private Function<T, String> idOf;

        /** 默认 label 提取函数，{@link #build()} 校验必填。 */
        private Function<T, String> labelOf;

        /** 展示属性名 → 提取函数，同时构成属性白名单。 */
        private final Map<String, Function<T, Object>> attributes = new LinkedHashMap<>();

        /** 不查库的固定字典项。 */
        private final Map<String, String> constants = new LinkedHashMap<>();

        /** 是否标记为通配兜底源，默认 {@code false}。 */
        private boolean wildcard = false;

        /**
         * 仅由 {@link BeanDictSource#builder(String)} 调用。
         *
         * @param type 字典逻辑类型
         */
        private Builder(String type) {
            this.type = type;
        }

        /**
         * 设置精确源的加载函数（只接收本批 ID）。
         *
         * @param loader 按 ID 集合批量查询的函数
         * @return 当前构建器
         */
        public Builder<T> loader(Function<Collection<String>, List<T>> loader) {
            this.loader = (dictType, ids) -> loader.apply(ids);
            return this;
        }

        /**
         * 设置通配源的加载函数（额外接收 dictType，如按 dictCode 查字典表）。
         *
         * @param loader 接收 dictType 与 ID 集合的批量查询函数
         * @return 当前构建器
         */
        public Builder<T> typeLoader(BiFunction<String, Collection<String>, List<T>> loader) {
            this.loader = loader;
            return this;
        }

        /**
         * 设置字典值提取函数。
         *
         * @param idOf 从源实体提取 value 的函数
         * @return 当前构建器
         */
        public Builder<T> id(Function<T, String> idOf) {
            this.idOf = idOf;
            return this;
        }

        /**
         * 设置默认显示名称提取函数。
         *
         * @param labelOf 从源实体提取 label 的函数
         * @return 当前构建器
         */
        public Builder<T> label(Function<T, String> labelOf) {
            this.labelOf = labelOf;
            return this;
        }

        /**
         * 声明一个可回填的展示属性（属性名同时进入白名单）。
         *
         * @param property  属性名，建议使用业务侧常量
         * @param extractor 从源实体提取该属性的函数
         * @return 当前构建器
         */
        public Builder<T> attribute(String property, Function<T, Object> extractor) {
            attributes.put(property, extractor);
            return this;
        }

        /**
         * 声明一个不查库的固定字典项。
         *
         * @param value 字典值
         * @param label 显示名称
         * @return 当前构建器
         */
        public Builder<T> constant(String value, String label) {
            constants.put(value, label);
            return this;
        }

        /**
         * 标记为通配兜底源（精确源优先仍由复合 Provider 保证）。
         *
         * @return 当前构建器
         */
        public Builder<T> wildcard() {
            this.wildcard = true;
            return this;
        }

        /**
         * 构建不可变的数据源。
         *
         * @return 新的 {@link BeanDictSource} 实例
         * @throws IllegalStateException 缺少 loader / id / label 任一必填映射时抛出
         */
        public BeanDictSource<T> build() {
            if (loader == null || idOf == null || labelOf == null) {
                throw new IllegalStateException("BeanDictSource 需要 loader / id / label 三个映射");
            }
            return new BeanDictSource<>(this);
        }
    }
}
