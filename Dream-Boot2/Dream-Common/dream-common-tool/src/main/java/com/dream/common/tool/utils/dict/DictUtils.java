package com.dream.common.tool.utils.dict;

import com.dream.common.core.annotation.Dict;
import com.dream.common.tool.utils.StringUtils;
import lombok.extern.slf4j.Slf4j;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Set;

/**
 * 字典工具类：注册复合 Provider、按批取字典项、生成回填目标字段名。
 * <p>
 * 本类<b>不含任何缓存</b>；是否缓存由业务 {@link DictSource} 自行决定。
 * </p>
 *
 * @author dream
 */
@Slf4j
public final class DictUtils {

    /** 工具类，禁止实例化。 */
    private DictUtils() {
        throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
    }

    /** 全局唯一的复合字典入口（非缓存），由框架自动装配时注入。 */
    private static DictProvider dictProvider;

    /**
     * 设置字典数据提供者；由 {@code CompositeDictProvider} 构造时调用，重复调用以最后一次为准。
     *
     * @param provider 复合 Provider 实例
     */
    public static void setProvider(DictProvider provider) {
        dictProvider = provider;
        log.info("DictUtils 已初始化，使用 DictProvider: {}", provider.getClass().getSimpleName());
    }

    /**
     * 判断字典入口是否已完成初始化。
     * <p>未初始化时 {@link #getDictItems} 只记 WARN 并静默返回空 Map，不影响主查询。</p>
     *
     * @return 已初始化返回 {@code true}
     */
    public static boolean isInitialized() {
        return dictProvider != null;
    }

    /**
     * 按本批出现的值加载字典项（主入口）。
     * <p>
     * 由复合 Provider 按 {@code type + view} 路由到 DictSource，一次查询取回多属性。
     * </p>
     *
     * @param dict       字典注解配置
     * @param values     本批出现的字典值（多值字段已拆分、已去重）
     * @param properties 本次 {@code fields[]} 声明的属性白名单
     * @param view       逻辑视图，空串表示默认视图
     * @return {@code value → DictItem}，不为 {@code null}
     */
    public static Map<String, DictItem> getDictItems(Dict dict, Collection<String> values,
                                                     Set<String> properties, String view) {
        if (dict == null || !dict.enable() || values == null || values.isEmpty()) {
            return Collections.emptyMap();
        }
        if (StringUtils.isBlank(dict.type())) {
            return Collections.emptyMap();
        }
        if (dictProvider == null) {
            log.warn("DictProvider 未初始化，请调用 DictUtils.setProvider() 进行初始化");
            return Collections.emptyMap();
        }
        if (!dictProvider.supports(dict.type())) {
            return Collections.emptyMap();
        }
        return dictProvider.getDictItems(dict.type(), values, properties, view);
    }

    /**
     * 生成 label 的回填目标字段名：显式 targetField 优先，否则按 hump 生成「字段名 + Label/label」。
     *
     * @param dict      字典注解配置
     * @param fieldName 带 {@link Dict} 注解的字段名
     * @return 回填目标字段名
     */
    public static String getTargetField(Dict dict, String fieldName) {
        if (dict == null || StringUtils.isBlank(fieldName)) {
            return fieldName;
        }
        if (StringUtils.isNotBlank(dict.targetField())) {
            return dict.targetField();
        }
        return dict.hump() ? fieldName + "Label" : fieldName + "label";
    }
}
