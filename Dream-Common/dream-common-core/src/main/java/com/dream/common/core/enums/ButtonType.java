package com.dream.common.core.enums;

/**
 * 按钮外观类型：与 Element UI {@code el-button} 的 {@code type} 属性取值一一对应。
 *
 * <p>用途：菜单按钮配置 {@code sys_menu.btn_type} 的取值来源，
 * 前端渲染时直接透传给 {@code el-button} 的 {@code type} 属性。</p>
 *
 * <p>{@code color} 供字典标签着色、后台列表展示使用，与 el-button 的语义色保持一致。</p>
 *
 * @author dream
 * @since 2026-11-20
 */
public enum ButtonType implements BaseEnum<String> {

    PRIMARY("primary", "主要", "blue"),
    SUCCESS("success", "成功", "green"),
    WARNING("warning", "警告", "orange"),
    DANGER("danger", "危险", "red"),
    INFO("info", "信息", "gray"),
    TEXT("text", "文字", "default");

    private final String value;

    private final String label;

    private final String color;

    ButtonType(String value, String label, String color) {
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
     * 解析按钮类型，未匹配或为空时返回默认类型 {@link #PRIMARY}。
     *
     * @param value 按钮类型值（如 {@code primary}）
     * @return 匹配的枚举，无法匹配时返回 {@link #PRIMARY}
     */
    public static ButtonType resolveOrDefault(String value) {
        return BaseEnum.fromValueOrDefault(ButtonType.class, value, PRIMARY);
    }
}
