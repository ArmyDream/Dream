package com.dream.standalone.system.menu.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.dream.common.core.annotation.Dict;
import com.dream.standalone.system.dict.DictKeys;
import com.dream.common.data.annotation.DataChangeField;
import com.dream.common.data.annotation.DataChangeRecord;
import com.dream.common.data.annotation.QueryCondition;
import com.dream.common.data.entity.BaseLogicEntity;
import com.dream.common.data.enums.QueryType;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 菜单/按钮/权限 实体。
 * <p>
 * menu_type 决定了记录的性质（见 {@link com.dream.common.core.enums.MenuType}）：
 *   M=目录、C=菜单、F=按钮/权限标识（此时 perms 必填）。
 * 权限不单独建表，而是通过 menu_type=F 的菜单行承载，与菜单共用 role_menu 关联表。
 * </p>
 *
 * @author dream
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_menu")
@DataChangeRecord(tableName = "sys_menu", tableDesc = "菜单", persistent = true)
public class SysMenu extends BaseLogicEntity {

    private static final long serialVersionUID = 1L;

    /** 父菜单ID（0=根） */
    @DataChangeField("上级菜单")
    private String parentId;

    /** 祖级列表，逗号分隔 */
    @DataChangeField("祖级列表")
    private String ancestors;

    /** 菜单类型（M=目录,C=菜单,F=按钮/权限） */
    @DataChangeField("菜单类型")
    @Dict(type = DictKeys.MENU_TYPE, targetField = "menuTypeLabel")
    private String menuType;

    /** 菜单类型显示名称（后端字典翻译回填，非持久化） */
    @TableField(exist = false)
    private String menuTypeLabel;

    /** 菜单名称 */
    @DataChangeField("菜单名称")
    @QueryCondition(type = QueryType.LIKE)
    private String menuName;

    /** 按钮短名（列表按钮显示用；为空时使用菜单名称） */
    @DataChangeField("按钮短名")
    private String buttonLabel;

    /**
     * 页面标识（仅 C 类菜单有值，与前端 pageKeys 常量、sys_column_define.page_key 对齐）。
     * <p>非 C 类菜单在保存/修改时由 Service 强制清空，C 类需保证唯一。</p>
     */
    @DataChangeField("页面标识")
    private String pageKey;
    /** 权限标识（按钮/权限类型必填，如 sys:user:list） */
    @DataChangeField("权限标识")
    private String perms;

    /** 按钮事件名称（为空表示纯权限标识，不渲染按钮） */
    @DataChangeField("按钮事件")
    private String click;

    /** 头部按钮名称（为空时前端使用菜单名称） */
    @DataChangeField("头部按钮名称")
    private String headLabel;

    /** 按钮外观类型（字典 sys_btn_type，透传 el-button 的 type） */
    @DataChangeField("按钮类型")
    @Dict(type = DictKeys.BTN_TYPE, targetField = "btnTypeLabel")
    private String btnType;

    /** 按钮外观类型显示名称（后端字典翻译回填，非持久化） */
    @TableField(exist = false)
    private String btnTypeLabel;

    /** 按钮位置（字典 sys_button_position，见 ButtonPosition 枚举） */
    @DataChangeField("按钮位置")
    @Dict(type = DictKeys.BUTTON_POSITION, targetField = "positionLabel")
    private String buttonPosition;

    /** 按钮位置显示名称（后端字典翻译回填，非持久化） */
    @TableField(exist = false)
    private String positionLabel;

    /** 图标 */
    @DataChangeField("图标")
    private String icon;

    /** 前端路由路径 */
    @DataChangeField("路由地址")
    private String route;

    /** 前端组件路径 */
    @DataChangeField("组件路径")
    private String component;

    /** 路由重定向 */
    @DataChangeField("重定向")
    private String redirect;

    /** 显示顺序 */
    @DataChangeField("显示顺序")
    private Integer sortNo;

    /** 是否外链（0=否,1=是） */
    @DataChangeField("是否外链")
    private String isExternal;

    /** 是否新窗口打开（0=否,1=是；仅外链有效，默认新窗口） */
    @DataChangeField("是否新窗口")
    private String isBlank;

    /** 是否显示（0=显示,1=隐藏） */
    @DataChangeField("是否显示")
    private String isVisible;

    /** 是否缓存（0=不缓存,1=缓存） */
    @DataChangeField("是否缓存")
    private String isCache;

    /** 备注 */
    @DataChangeField("备注")
    private String remark;

    /** 状态（0=启用,1=停用） */
    @DataChangeField("状态")
    @Dict(type = DictKeys.ENABLE_STATUS, targetField = "statusLabel")
    @QueryCondition
    private String status;

    /** 状态显示名称（后端字典翻译回填，非持久化） */
    @TableField(exist = false)
    private String statusLabel;

    /** 查询条件：角色 ID（listByRole 接口使用，非表字段） */
    @TableField(exist = false)
    private String roleId;

    /** 查询条件：角色 ID 列表（listPermsByRoles 接口使用，非表字段） */
    @TableField(exist = false)
    private List<String> roleIds;
}
