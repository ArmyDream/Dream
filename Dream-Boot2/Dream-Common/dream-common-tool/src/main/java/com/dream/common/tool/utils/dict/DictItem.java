package com.dream.common.tool.utils.dict;

import com.dream.common.core.annotation.Tree;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 字典项：字典体系<b>唯一</b>的数据载体。
 * <p>
 * 既承载传统的 {@code value → label}（含 icon / color / 树形字段，供前端选项与树形字典使用），
 * 也通过 {@link #attributes} 承载「一行多属性」，供 {@code @Dict(fields = ...)}
 * 一次查询、多字段回填。属性 key 是数据源侧的白名单名，禁止放入敏感列。
 * </p>
 *
 * @author dream
 */
@Data
@NoArgsConstructor
@Tree(id = "value", parentId = "parentValue", name = "label",
        children = "children", sort = "sort")
public class DictItem implements Serializable {

    /** 序列化版本号。 */
    private static final long serialVersionUID = 1L;

    /** 字典值（查询用的 ID / 编码） */
    private String value;

    /** 默认显示名称 */
    private String label;

    /** 前端选项图标（可空） */
    private String icon;

    /** 前端标签颜色（可空） */
    private String color;

    /** 是否不可选（前端下拉禁用） */
    private boolean disabled;

    /** 是否已停用 */
    private boolean stop;

    /** 树形父级值 */
    private String parentValue;

    /** 展示 / 树形排序号，越小越靠前 */
    private Integer sort;

    /** 额外扩展数据 */
    private Object extra;

    /** 树形子节点列表 */
    private List<DictItem> children;

    /** 一行多属性；数据源返回完整白名单属性包，由回填方按需取值 */
    private Map<String, Object> attributes = new HashMap<>();

    /**
     * 构造最简字典项（仅 value 与 label）。
     *
     * @param value 字典值
     * @param label 显示名称
     */
    public DictItem(String value, String label) {
        this.value = value;
        this.label = label;
    }

    /**
     * 构造含 UI 展示与树形字段的完整字典项。
     *
     * @param value       字典值
     * @param label       显示名称
     * @param icon        图标
     * @param color       颜色
     * @param disabled    是否不可选
     * @param stop        是否停用
     * @param parentValue 树形父级值
     * @param sort        排序号
     * @param extra       额外扩展数据
     */
    public DictItem(String value, String label, String icon, String color,
                    boolean disabled, boolean stop, String parentValue,
                    Integer sort, Object extra) {
        this.value = value;
        this.label = label;
        this.icon = icon;
        this.color = color;
        this.disabled = disabled;
        this.stop = stop;
        this.parentValue = parentValue;
        this.sort = sort;
        this.extra = extra;
    }

    /**
     * 是否配置了图标。
     *
     * @return 图标非空时返回 {@code true}
     */
    public boolean hasIcon() {
        return icon != null && !icon.isEmpty();
    }

    /**
     * 是否配置了颜色。
     *
     * @return 颜色非空时返回 {@code true}
     */
    public boolean hasColor() {
        return color != null && !color.isEmpty();
    }

    /**
     * 是否为有效字典项：value 非空且未禁用、未停用。
     *
     * @return 有效时返回 {@code true}
     */
    public boolean isValid() {
        return value != null && !disabled && !stop;
    }

    /** 取单个属性；不存在返回 {@code null} */
    public Object attribute(String property) {
        return attributes == null ? null : attributes.get(property);
    }

    /** 写入单个属性（链式） */
    public DictItem put(String property, Object value) {
        if (attributes == null) {
            attributes = new HashMap<>();
        }
        attributes.put(property, value);
        return this;
    }
}
