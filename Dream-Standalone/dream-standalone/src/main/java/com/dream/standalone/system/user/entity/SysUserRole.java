package com.dream.standalone.system.user.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.dream.common.data.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 用户-角色关联实体。
 *
 * @author dream
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_user_role")
public class SysUserRole extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 用户ID */
    private String userId;

    /** 角色ID */
    private String roleId;
}
