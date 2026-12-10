package com.dream.common.framework.dict;

import com.dream.common.tool.utils.dict.DictItem;
import com.dream.common.tool.utils.dict.DictProvider;
import com.dream.common.tool.utils.dict.DictSource;
import com.dream.common.tool.utils.dict.DictUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 复合字典 Provider：框架自动装配的唯一字典入口。
 * <p>
 * 收集容器中所有 {@link DictSource}（业务表 / 枚举 / 静态常量 / 字典表），按
 * 「精确 {@code type()} 优先，通配 {@code supports()} 兜底」路由。业务侧只注册数据源，
 * 不再编写 Provider、配置类或缓存代码。
 * </p>
 * <p>
 * <b>框架不做任何跨请求缓存</b>：数据库源默认每批实时查询，是否缓存由业务源自行包装决定。
 * 同一批里框架已按 {@code type|view} 合并取值，因此每个签名只调用本类一次。
 * </p>
 *
 * @author dream
 */
@Slf4j
public class CompositeDictProvider implements DictProvider {

    /** 容器中按 {@code @Order} 收集到的全部数据源。 */
    private final List<DictSource> sources;

    /** {@code type → 精确数据源} 注册表；重复类型以后注册者覆盖并记 WARN。 */
    private final Map<String, DictSource> exactRegistry = new LinkedHashMap<>();

    /**
     * 装配复合入口，并把自身注册到 {@link DictUtils#setProvider}。
     * <p>构造期即完成注册，保证框架主查询链路首次调用时字典入口可用。</p>
     *
     * @param sourceProvider 数据源可选依赖；没有任何数据源时也能安全启动
     */
    public CompositeDictProvider(ObjectProvider<DictSource> sourceProvider) {
        this.sources = sourceProvider.orderedStream().collect(Collectors.toList());
        for (DictSource source : sources) {
            DictSource previous = exactRegistry.put(source.type(), source);
            if (previous != null) {
                log.warn("[CompositeDictProvider] 字典类型重复，后者覆盖前者 | type={}", source.type());
            }
        }
        DictUtils.setProvider(this);
        log.info("[CompositeDictProvider] 已装配 {} 个字典数据源（精确 {} 种）",
                sources.size(), exactRegistry.size());
    }

    /**
     * 判断是否存在能处理该字典类型的数据源。
     *
     * @param dictType 逻辑字典类型
     * @return 存在精确源或通配兜底源时返回 {@code true}
     */
    @Override
    public boolean supports(String dictType) {
        return findSource(dictType) != null;
    }

    /**
     * 按本批值加载字典项：先校验属性白名单，再交给命中的数据源一次批量加载。
     *
     * @param dictType   逻辑字典类型
     * @param values     本批出现的字典值（已拆分、去重）
     * @param properties 本次 {@code fields[]} 声明的属性白名单
     * @param view       逻辑视图，空串表示默认视图
     * @return {@code value → DictItem}；无数据源或无值时返回空 Map
     */
    @Override
    public Map<String, DictItem> getDictItems(String dictType, Collection<String> values,
                                             Set<String> properties, String view) {
        DictSource source = findSource(dictType);
        if (source == null || values == null || values.isEmpty()) {
            return Collections.emptyMap();
        }
        for (String property : properties) {
            if (!source.supportedProperties().contains(property)) {
                log.warn("[CompositeDictProvider] 数据源不支持该属性 | type={}, property={}",
                        dictType, property);
            }
        }
        return source.load(dictType, values, view);
    }

    /**
     * 精确源优先；没有精确源时遍历 {@code supports()} 找通配兜底源。
     *
     * @param dictType 逻辑字典类型
     * @return 命中的数据源；未命中返回 {@code null}
     */
    private DictSource findSource(String dictType) {
        if (dictType == null || dictType.isEmpty()) {
            return null;
        }
        DictSource exact = exactRegistry.get(dictType);
        if (exact != null) {
            return exact;
        }
        for (DictSource source : sources) {
            if (source.supports(dictType)) {
                return source;
            }
        }
        return null;
    }
}
