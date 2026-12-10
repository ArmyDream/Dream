package com.dream.common.core.enums;

/**
 * 按钮位置：按钮在页面中的展示位置。
 *
 * <p>用途：菜单按钮配置 {@code sys_menu.button_position} 的取值来源。
 * 同一按钮可同时出现在操作列与页面头部（{@link #BOTH}）。</p>
 *
 * @author dream
 * @since 2026-11-20
 */
public enum ButtonPosition implements BaseEnum<String> {

    LIST("list", "操作列", "blue"),
    HEAD("head", "页面头部", "green"),
    BOTH("both", "两者", "purple");

    private final String value;

    private final String label;

    private final String color;

    ButtonPosition(String value, String label, String color) {
        this.value = value;
        this.label = label;
        this.color = color;
    }

    @Override
    public String getValue() {
        return value;
    }

    @Override
    public String getLabel() {
        return label;
    }

    @Override
    public String getColor() {
        return color;
    }

    /**
     * 解析按钮位置，未匹配或为空时返回默认位置 {@link #LIST}（操作列）。
     *
     * @param value 按钮位置值（如 {@code list}）
     * @return 匹配的枚举，无法匹配时返回 {@link #LIST}
     */
    public static ButtonPosition resolveOrDefault(String value) {
        return BaseEnum.fromValueOrDefault(ButtonPosition.class, value, LIST);
    }

    /**
     * 判断是否包含列表操作列位置。
     *
     * @return {@link #LIST} 或 {@link #BOTH} 时返回 {@code true}
     */
    public boolean inList() {
        return this == LIST || this == BOTH;
    }

    /**
     * 判断是否包含页面头部位置。
     *
     * @return {@link #HEAD} 或 {@link #BOTH} 时返回 {@code true}
     */
    public boolean inHead() {
        return this == HEAD || this == BOTH;
    }
}
