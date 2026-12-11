package com.dream.common.core.vo.sys;

import java.io.Serializable;

/**
 * 菜单按钮 VO：按页面标识（page_key）下发给前端渲染的按钮元数据。
 *
 * <p>数据来源为 {@code sys_menu} 中 {@code menu_type='F'} 且 {@code click} 非空的记录，
 * 通过 {@code parent_id} 关联到 C 类菜单的 {@code page_key}。
 * 纯权限标识按钮（{@code click} 为空）不会出现在返回结果中。</p>
 *
 * <h2>字段说明</h2>
 * <ul>
 *   <li>{@code id} —— 按钮 ID（前端列表 key）</li>
 *   <li>{@code menuName} —— 菜单名称（兜底展示名）</li>
 *   <li>{@code buttonLabel} —— 按钮短名（列表按钮展示名，为空回退 {@code menuName}）</li>
 *   <li>{@code headLabel} —— 头部按钮名称（为空回退 {@code buttonLabel}，再回退 {@code menuName}）</li>
 *   <li>{@code headText} —— 头部按钮最终展示名，后端已按 headLabel → buttonLabel → menuName 解析</li>
 *   <li>{@code listText} —— 列表按钮最终展示名，后端已按 buttonLabel → menuName 解析</li>
 *   <li>{@code click} —— 事件名称（前端 registry 派发，非空才会返回）</li>
 *   <li>{@code btnType} —— el-button 的 type（取值见 {@link com.dream.common.core.enums.ButtonType}）</li>
 *   <li>{@code buttonPosition} —— 位置（取值见 {@link com.dream.common.core.enums.ButtonPosition}）</li>
 *   <li>{@code icon} —— el-button 的 icon（如 {@code el-icon-search}）</li>
 *   <li>{@code perms} —— 权限标识（前端可用于二次校验）</li>
 *   <li>{@code sortNo} —— 排序（数值越小越靠前）</li>
 * </ul>
 *
 * @author dream
 * @since 2026-11-20
 */
public class MenuButtonVo implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 按钮 ID */
    private String id;

    /** 菜单名称 */
    private String menuName;

    /** 按钮短名（列表按钮展示名，为空时使用菜单名称） */
    private String buttonLabel;

    /** 头部按钮名称（为空时取按钮短名，再取菜单名称） */
    private String headLabel;

    /** 头部按钮最终展示名（后端解析：headLabel → buttonLabel → menuName） */
    private String headText;

    /** 列表按钮最终展示名（后端解析：buttonLabel → menuName） */
    private String listText;

    /** 权限标识 */
    private String perms;

    /** el-button 图标（如 el-icon-search） */
    private String icon;

    /** 事件名称（前端 registry 派发） */
    private String click;

    /** 按钮外观类型（el-button 的 type，见 ButtonType 枚举） */
    private String btnType;

    /** 按钮位置（见 ButtonPosition 枚举） */
    private String buttonPosition;

    /** 排序（数值越小越靠前） */
    private Integer sortNo;

    // ==================== Getter / Setter ====================

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getMenuName() {
        return menuName;
    }

    public void setMenuName(String menuName) {
        this.menuName = menuName;
    }

    public String getButtonLabel() {
        return buttonLabel;
    }

    public void setButtonLabel(String buttonLabel) {
        this.buttonLabel = buttonLabel;
    }

    public String getHeadText() {
        return headText;
    }

    public void setHeadText(String headText) {
        this.headText = headText;
    }

    public String getListText() {
        return listText;
    }

    public void setListText(String listText) {
        this.listText = listText;
    }

    public String getHeadLabel() {
        return headLabel;
    }

    public void setHeadLabel(String headLabel) {
        this.headLabel = headLabel;
    }

    public String getPerms() {
        return perms;
    }

    public void setPerms(String perms) {
        this.perms = perms;
    }

    public String getIcon() {
        return icon;
    }

    public void setIcon(String icon) {
        this.icon = icon;
    }

    public String getClick() {
        return click;
    }

    public void setClick(String click) {
        this.click = click;
    }

    public String getBtnType() {
        return btnType;
    }

    public void setBtnType(String btnType) {
        this.btnType = btnType;
    }

    public String getButtonPosition() {
        return buttonPosition;
    }

    public void setButtonPosition(String buttonPosition) {
        this.buttonPosition = buttonPosition;
    }

    public Integer getSortNo() {
        return sortNo;
    }

    public void setSortNo(Integer sortNo) {
        this.sortNo = sortNo;
    }
}
