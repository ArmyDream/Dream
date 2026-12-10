package com.dream.common.tool.utils.dict;

import com.dream.common.core.enums.BaseEnum;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 内存查表字典源：代码枚举、静态常量、配置、外部系统预加载结果统一走这里。
 * <p>
 * 初始化时把数据展开成 {@code value → DictItem} 常驻内存，查询期零 IO。
 * 通过静态工厂创建，业务侧不需要为每个枚举/常量再写一个实现类。
 * </p>
 * <p>
 * 枚举源附带的 {@link #DESCRIPTION} / {@link #COLOR} / {@link #ICON} / {@link #ORDER}
 * 是 {@link BaseEnum} 的固有元数据属性名，由本实现类自己声明；业务若要其它展示属性，
 * 请在业务侧自定义属性名并自行构造 {@link DictItem}。
 * </p>
 *
 * @author dream
 */
public class LookupDictSource extends AbstractDictSource {

    /** 枚举描述（{@code BaseEnum#getDescription()}） */
    public static final String DESCRIPTION = "description";
    /** 枚举颜色（{@code BaseEnum#getColor()}） */
    public static final String COLOR = "color";
    /** 枚举图标（{@code BaseEnum#getIcon()}） */
    public static final String ICON = "icon";
    /** 枚举顺序（{@code BaseEnum#getOrder()}） */
    public static final String ORDER = "order";

    /** 常驻内存的 {@code value → DictItem} 表（不可变）。 */
    private final Map<String, DictItem> items;

    /** 是否为通配兜底源。 */
    private final boolean wildcard;

    /**
     * 构造内存查表源，属性白名单由字典项的 attributes 反推。
     *
     * @param type     字典逻辑类型
     * @param items    预构建的字典项表
     * @param wildcard 是否作为通配兜底源
     */
    private LookupDictSource(String type, Map<String, DictItem> items, boolean wildcard) {
        super(type, deriveProperties(items));
        this.items = Collections.unmodifiableMap(new LinkedHashMap<>(items));
        this.wildcard = wildcard;
    }

    /**
     * 静态常量 / 配置：{@code value → label}。
     *
     * @param type   字典逻辑类型
     * @param labels 值到显示名的映射（保持插入顺序）
     * @return 精确匹配的内存字典源
     */
    public static LookupDictSource ofLabels(String type, Map<String, String> labels) {
        Map<String, DictItem> items = new LinkedHashMap<>();
        if (labels != null) {
            for (Map.Entry<String, String> entry : labels.entrySet()) {
                if (entry.getKey() == null) {
                    continue;
                }
                items.put(entry.getKey(), item(entry.getKey(), entry.getValue()));
            }
        }
        return new LookupDictSource(type, items, false);
    }

    /**
     * 代码枚举：展开任意 {@link BaseEnum} 实现类，value 用 {@code String.valueOf} 归一化
     * （兼容 Integer 枚举），并把枚举固有元数据写入属性包供 {@code @DictField} 取用。
     *
     * @param type      字典逻辑类型
     * @param enumClass 实现 {@link BaseEnum} 的枚举类
     * @return 精确匹配的内存字典源
     */
    public static LookupDictSource ofEnum(String type, Class<? extends Enum<?>> enumClass) {
        Map<String, DictItem> items = new LinkedHashMap<>();
        Object[] constants = enumClass == null ? null : enumClass.getEnumConstants();
        if (constants != null) {
            for (Object constant : constants) {
                if (!(constant instanceof BaseEnum)) {
                    continue;
                }
                BaseEnum<?> e = (BaseEnum<?>) constant;
                String value = String.valueOf(e.getValue());
                DictItem item = item(value, e.getLabel());
                item.put(DESCRIPTION, e.getDescription())
                        .put(COLOR, e.getColor())
                        .put(ICON, e.getIcon())
                        .put(ORDER, e.getOrder());
                items.putIfAbsent(value, item);
            }
        }
        return new LookupDictSource(type, items, false);
    }

    /**
     * 需要按 dictType 动态兜底时使用（如数据库字典表通配源）。
     *
     * @param type  通配源标识
     * @param items 预构建的字典项表
     * @return 对任意非空 dictType 返回支持的内存源
     */
    public static LookupDictSource wildcard(String type, Map<String, DictItem> items) {
        return new LookupDictSource(type, items, true);
    }

    /**
     * 通配源对任意非空 dictType 返回支持；精确源沿用基类比较。
     *
     * @param dictType 本次请求的字典类型
     * @return 是否由本源处理
     */
    @Override
    public boolean supports(String dictType) {
        return wildcard ? dictType != null && !dictType.isEmpty() : super.supports(dictType);
    }

    /**
     * 零 IO 查表：按本批值从内存表取出命中的字典项。
     *
     * @param dictType 本次请求的字典类型（本实现不使用）
     * @param ids      本批出现的字典值
     * @param view     逻辑视图（本实现不使用）
     * @return 命中的字典项列表
     */
    @Override
    protected List<DictItem> query(String dictType, Collection<String> ids, String view) {
        List<DictItem> result = new ArrayList<>();
        for (String id : ids) {
            DictItem item = items.get(id);
            if (item != null) {
                result.add(item);
            }
        }
        return result;
    }

    /**
     * 构造字典项，并同时写入框架约定的 {@link DictSource#LABEL} 属性。
     *
     * @param value 字典值
     * @param label 显示名称
     * @return 新的字典项
     */
    private static DictItem item(String value, String label) {
        return new DictItem(value, label).put(DictSource.LABEL, label);
    }

    /**
     * 由所有字典项的 attributes 反推属性白名单，并加入默认 label。
     *
     * @param items 预构建的字典项表
     * @return 属性名集合
     */
    private static Set<String> deriveProperties(Map<String, DictItem> items) {
        Set<String> properties = new LinkedHashSet<>();
        properties.add(DictSource.LABEL);
        for (DictItem item : items.values()) {
            if (item.getAttributes() != null) {
                properties.addAll(item.getAttributes().keySet());
            }
        }
        return properties;
    }
}
