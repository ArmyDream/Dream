package com.dream.common.tool.utils.dict;

import lombok.extern.slf4j.Slf4j;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 字典源模板基类：收敛所有实现类共有的样板逻辑。
 * <p>
 * 子类只需实现 {@link #query}（按本批值一次取回字典项）；空值判断、异常收敛、
 * 结果去重与 Map 组装、类型/属性白名单都由基类负责。字典翻译是展示增强，
 * 源出问题只记 WARN 并返回空，绝不打断主业务查询。
 * </p>
 *
 * @author dream
 */
@Slf4j
public abstract class AbstractDictSource implements DictSource {

    /** 逻辑字典类型，构造后不可变。 */
    private final String type;

    /** 展示属性白名单（不可变），由构造器从实现类传入。 */
    private final Set<String> properties;

    /**
     * 构造数据源。
     *
     * @param type       逻辑字典类型，不可为 {@code null}
     * @param properties 展示属性白名单；为 {@code null} 时按空集合处理
     */
    protected AbstractDictSource(String type, Set<String> properties) {
        this.type = Objects.requireNonNull(type, "dict type must not be null");
        this.properties = properties == null
                ? Collections.emptySet()
                : Collections.unmodifiableSet(new LinkedHashSet<>(properties));
    }

    /**
     * 返回构造时登记的逻辑字典类型。
     *
     * @return 字典类型
     */
    @Override
    public final String type() {
        return type;
    }

    /** 默认精确匹配；通配兜底源可重写。 */
    @Override
    public boolean supports(String dictType) {
        return type.equals(dictType);
    }

    /**
     * 返回不可变的展示属性白名单。
     *
     * @return 属性名集合
     */
    @Override
    public final Set<String> supportedProperties() {
        return properties;
    }

    /**
     * 按本批值加载字典项：空值直接返回空 Map；调用 {@link #query} 后按 value 去重；
     * 任何异常只记 WARN 并返回空 Map，保证主业务查询不被字典翻译打断。
     *
     * @param dictType 本次请求的字典类型
     * @param ids      本批出现的字典值（已拆分、去重）
     * @param view     逻辑视图
     * @return {@code value → DictItem}，不为 {@code null}
     */
    @Override
    public final Map<String, DictItem> load(String dictType, Collection<String> ids, String view) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyMap();
        }
        try {
            List<DictItem> rows = query(dictType, ids, view);
            Map<String, DictItem> result = new LinkedHashMap<>();
            if (rows != null) {
                for (DictItem item : rows) {
                    if (item != null && item.getValue() != null) {
                        result.putIfAbsent(item.getValue(), item);
                    }
                }
            }
            return result;
        } catch (Exception e) {
            log.warn("[DictSource] 加载失败 | type={}, view={}, err={}", type, view, e.getMessage());
            return Collections.emptyMap();
        }
    }

    /**
     * 按本批值一次取回字典项。
     *
     * @param dictType 本次请求的字典类型（通配源据此区分 dictCode）
     * @param ids      本批出现的字典值（已拆分、去重）
     * @param view     逻辑视图
     * @return 命中的字典项；可为 {@code null}，基类会转为空 Map
     */
    protected abstract List<DictItem> query(String dictType, Collection<String> ids, String view);
}
