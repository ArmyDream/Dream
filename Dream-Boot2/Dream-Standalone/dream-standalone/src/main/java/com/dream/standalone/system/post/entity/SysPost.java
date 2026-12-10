package com.dream.standalone.system.post.entity;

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
 * 岗位实体。
 *
 * @author dream
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_post")
@DataChangeRecord(tableName = "sys_post", tableDesc = "岗位", persistent = true)
public class SysPost extends BaseLogicEntity {

    private static final long serialVersionUID = 1L;

    /** 租户ID（TenantLineHandler 自动注入条件；超管可按租户筛选） */
    @QueryCondition
    private String tenantId;

    /** 岗位编码（唯一，用于外部对接） */
    @DataChangeField("岗位编码")
    @QueryCondition(type = QueryType.LIKE)
    private String postCode;

    /** 岗位名称 */
    @DataChangeField("岗位名称")
    @QueryCondition(type = QueryType.LIKE)
    private String postName;

    /** 显示顺序 */
    @DataChangeField("显示顺序")
    private Integer sortNo;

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
