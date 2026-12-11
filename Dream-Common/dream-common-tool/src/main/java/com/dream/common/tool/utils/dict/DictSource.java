package com.dream.common.tool.utils.dict;

import java.util.Collection;
import java.util.Map;
import java.util.Set;

/**
 * 字典数据源 SPI。
 * <p>
 * 框架只定义契约；来源可以是数据库表、代码枚举、静态常量或外部服务，
 * 由复合 Provider 按 {@code dictType + view} 路由。新增一种数据只需注册一个
 * {@code DictSource} Bean，不需要新增 Provider 或改动查询管线。
 * </p>
 * <p>
 * 建议直接复用 {@link AbstractDictSource} 及其派生实现
 * （{@link BeanDictSource} / {@link LookupDictSource}），只有投影规则特殊时才写实现类。
 * <b>缓存由业务源自行决定</b>：框架不做任何跨请求缓存，数据库源默认每次按批实时查询。
 * </p>
 *
 * @author dream
 */
public interface DictSource {

    /**
     * 默认 label 属性名。
     * <p>这是框架保留的<b>唯一</b>属性名约定（{@code @DictField.property} 留空时取 label）；
     * 其它展示属性名一律由业务侧自行定义，框架不预设。</p>
     */
    String LABEL = "label";

    /** 数据源标识，与 {@code @Dict(type = ...)} 对应；推荐使用 {@code DictTypes} 常量。 */
    String type();

    /** 是否支持该字典类型；默认精确匹配，通配兜底源可重写。 */
    default boolean supports(String dictType) {
        return type().equals(dictType);
    }

    /** 支持的展示属性白名单（{@code @DictField.property} 只能取这里的值）。 */
    Set<String> supportedProperties();

    /**
     * 按本批出现的值一次加载字典项。
     *
     * @param dictType 本次请求的字典类型（通配源据此区分 dictCode）
     * @param values   本批出现的字典值（已拆分、去重，非空）
     * @param view     逻辑视图，空串表示默认视图
     * @return {@code value → DictItem}；不含未命中的值，不为 {@code null}
     */
    Map<String, DictItem> load(String dictType, Collection<String> values, String view);
}
