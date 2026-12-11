package com.dream.common.tool.utils.dict;

import java.util.Collection;
import java.util.Map;
import java.util.Set;

/**
 * 字典数据提供者：框架查询链路唯一入口。
 * <p>
 * 由框架自动装配一个复合实现，按 {@code dictType} 路由到注册的 {@link DictSource}。
 * 业务侧通常不需要实现或注册本接口。
 * </p>
 *
 * @author dream
 */
public interface DictProvider {

    /**
     * 按本批出现的值加载字典项。
     *
     * @param dictType   逻辑字典类型
     * @param values     本批出现的字典值（已拆分、去重）
     * @param properties 本次 {@code fields[]} 声明的属性白名单
     * @param view       逻辑视图，空串表示默认视图
     * @return {@code value → DictItem}；不含未命中的值，不为 {@code null}
     */
    Map<String, DictItem> getDictItems(String dictType, Collection<String> values,
                                       Set<String> properties, String view);

    /** 是否支持该字典类型；复合实现按注册表判断。 */
    default boolean supports(String dictType) {
        return true;
    }
}
