package com.dream.standalone.system.notice.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.dream.common.data.annotation.DataChangeField;
import com.dream.common.data.annotation.DataChangeRecord;
import com.dream.common.data.annotation.QueryCondition;
import com.dream.common.data.entity.BaseLogicEntity;
import com.dream.common.data.enums.QueryType;
import com.dream.standalone.config.TenantOptional;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 通知公告（tenant_id 手动管理）。
 * <p>
 * {@code tenantId} 语义：NULL=所有租户所有用户可见（仅超管可发布）；非空=仅该租户可见。
 * 非超管发布时由 Service 显式赋当前租户（实现 {@link TenantOptional} 跳过自动填充）。
 * 可见范围由 {@code targetOrgIds / targetUserIds} 控制，两者均为空表示全部用户可见，
 * 任一非空则机构（sys_dept）或用户命中即可见（并集）。
 * </p>
 * <p>
 * 继承 {@link BaseLogicEntity}，删除为逻辑删除；表在 {@code DreamTenantLineHandler.IGNORE_TABLES}
 * 名单里，租户条件由 Service 手动拼接。
 * </p>
 *
 * @author dream
 * @since 2026-12-04
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_notice")
@DataChangeRecord(tableName = "sys_notice", tableDesc = "通知公告", persistent = true)
public class SysNotice extends BaseLogicEntity implements TenantOptional {

    private static final long serialVersionUID = 1L;

    /** 租户ID（NULL=所有租户可见，仅超管可发布；非空=仅该租户可见） */
    @QueryCondition
    private String tenantId;

    /** 公告标题 */
    @QueryCondition(type = QueryType.LIKE)
    @DataChangeField("公告标题")
    private String title;

    /** 公告类型（1=通知 2=公告，字典 sys_notice_type） */
    @QueryCondition(type = QueryType.EQ)
    @DataChangeField("公告类型")
    private String noticeType;

    /** 公告正文 */
    @DataChangeField("公告正文")
    private String content;

    /** 备注 */
    @DataChangeField("备注")
    private String remark;

    /** 可见机构ID（sys_dept.id 逗号分隔，空=全部机构可见） */
    @DataChangeField("可见机构")
    private String targetOrgIds;

    /** 可见用户ID（sys_user.id 逗号分隔，空=全部用户可见） */
    @DataChangeField("可见用户")
    private String targetUserIds;

    /** 附件文件ID（sys_file.id，逗号分隔） */
    @DataChangeField("附件")
    private String attachmentIds;

    /** 状态（0=启用 1=停用，字典 sys_enable_status） */
    @QueryCondition(type = QueryType.EQ)
    @DataChangeField("状态")
    private String status;
}
