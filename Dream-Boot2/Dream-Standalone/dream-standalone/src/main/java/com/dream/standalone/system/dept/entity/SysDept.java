package com.dream.standalone.system.dept.entity;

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
 * 部门/机构实体。
 *
 * @author dream
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_dept")
@DataChangeRecord(tableName = "sys_dept", tableDesc = "部门/机构", persistent = true)
public class SysDept extends BaseLogicEntity {

    private static final long serialVersionUID = 1L;

    /** 租户ID（TenantLineHandler 自动注入条件；超管可按租户筛选） */
    @QueryCondition
    private String tenantId;

    /** 父部门ID（0=根） */
    @DataChangeField("上级组织")
    private String parentId;

    /** 祖级列表，逗号分隔（如 0,100,200） */
    @DataChangeField("祖级列表")
    private String ancestors;

    /** 部门名称 */
    @DataChangeField("组织名称")
    @QueryCondition(type = QueryType.LIKE)
    private String deptName;

    /** 部门简称（列表/选人组件等紧凑场景展示用） */
    @DataChangeField("组织简称")
    private String shortName;

    /** 部门编码（唯一，用于外部对接） */
    @DataChangeField("组织编码")
    private String deptCode;

    /** 类型（0=机构,1=部门，字典 sys_dept_type） */
    @DataChangeField("类型")
    @Dict(type = DictKeys.DEPT_TYPE, targetField = "deptTypeLabel")
    private String deptType;

    /** 组织单元类型显示名称（后端字典翻译回填，非持久化） */
    @TableField(exist = false)
    private String deptTypeLabel;

    /** 机构级别（字典 sys_org_level：1-6 级，仅 dept_type=0 有意义） */
    @DataChangeField("机构级别")
    @Dict(type = DictKeys.ORG_LEVEL, targetField = "orgLevelLabel")
    private String orgLevel;

    /** 机构级别显示名称（后端字典翻译回填，非持久化） */
    @TableField(exist = false)
    private String orgLevelLabel;

    /** 行政区划代码（GB/T 2260，预留字段） */
    @DataChangeField("行政区划")
    private String areaCode;

    /** 负责人 */
    @DataChangeField("负责人")
    private String leader;

    /** 联系电话 */
    @DataChangeField("联系电话")
    private String phone;

    /** 邮箱 */
    @DataChangeField("邮箱")
    private String email;

    /** 显示顺序 */
    @DataChangeField("显示顺序")
    private Integer sortNo;

    /** 状态（0=启用,1=停用） */
    @DataChangeField("状态")
    @Dict(type = DictKeys.ENABLE_STATUS, targetField = "statusLabel")
    @QueryCondition
    private String status;

    /** 状态显示名称（后端字典翻译回填，非持久化） */
    @TableField(exist = false)
    private String statusLabel;
}
