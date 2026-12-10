package com.dream.standalone.system.role.entity;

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

/**
 * 角色实体。
 *
 * @author dream
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_role")
@DataChangeRecord(tableName = "sys_role", tableDesc = "角色", persistent = true)
public class SysRole extends BaseLogicEntity {

    private static final long serialVersionUID = 1L;

    /** 租户ID（TenantLineHandler 自动注入条件；超管可按租户筛选） */
    @QueryCondition
    private String tenantId;

    /** 角色编码（唯一，如 admin） */
    @DataChangeField("角色编码")
    @QueryCondition(type = QueryType.LIKE)
    private String roleCode;

    /** 角色名称 */
    @DataChangeField("角色名称")
    @QueryCondition(type = QueryType.LIKE)
    private String roleName;

    /** 显示顺序 */
    @DataChangeField("显示顺序")
    private Integer sortNo;

    /** 数据范围 */
    @DataChangeField("数据范围")
    private String dataScope;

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
}
