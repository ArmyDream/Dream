package com.dream.standalone.system.role.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.dream.common.data.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 角色-菜单关联实体。
 *
 * @author dream
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_role_menu")
public class SysRoleMenu extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 角色ID */
    private String roleId;

    /** 菜单ID */
    private String menuId;
}
