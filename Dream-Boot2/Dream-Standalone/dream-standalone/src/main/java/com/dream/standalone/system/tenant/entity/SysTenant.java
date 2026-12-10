package com.dream.standalone.system.tenant.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.dream.common.data.annotation.DataChangeField;
import com.dream.common.data.annotation.DataChangeRecord;
import com.dream.common.data.annotation.QueryCondition;
import com.dream.common.data.entity.BaseEntity;
import com.dream.common.data.enums.QueryType;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 租户（全局表，拦截器跳过）。
 *
 * @author dream
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_tenant")
@DataChangeRecord(tableName = "sys_tenant", tableDesc = "租户", persistent = true)
public class SysTenant extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 租户编码（唯一，登录时用） */
    @DataChangeField("租户编码")
    @QueryCondition(type = QueryType.LIKE)
    private String tenantCode;

    /** 租户名称 */
    @DataChangeField("租户名称")
    @QueryCondition(type = QueryType.LIKE)
    private String tenantName;

    /** 租户简称 */
    @DataChangeField("租户简称")
    private String shortName;

    /** Logo URL */
    @DataChangeField("Logo")
    private String logo;

    /** 联系人 */
    @DataChangeField("联系人")
    private String contactName;

    /** 联系电话 */
    @DataChangeField("联系电话")
    private String contactPhone;

    /** 联系邮箱 */
    @DataChangeField("联系邮箱")
    private String contactEmail;

    /** 地址 */
    @DataChangeField("地址")
    private String address;

    /** 所属行业 */
    @DataChangeField("所属行业")
    private String industry;

    /** 租户类型（1=企业,2=个人,3=服务商） */
    @DataChangeField("租户类型")
    private String tenantType;

    /** 过期时间（NULL=永久） */
    @DataChangeField("过期时间")
    private LocalDateTime expireTime;

    /** 显示顺序 */
    @DataChangeField("显示顺序")
    private Integer sortNo;

    /** 备注 */
    @DataChangeField("备注")
    private String remark;

    /** 状态（0=启用,1=停用） */
    @DataChangeField("状态")
    @QueryCondition
    private String status;

    /** 是否内置租户（0=否,1=是，内置不可删除） */
    @DataChangeField("是否内置")
    private String isBuiltin;
}
