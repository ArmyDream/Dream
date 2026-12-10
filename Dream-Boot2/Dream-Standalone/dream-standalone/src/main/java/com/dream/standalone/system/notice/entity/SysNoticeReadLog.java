package com.dream.standalone.system.notice.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.dream.common.data.annotation.QueryCondition;
import com.dream.common.data.entity.BaseLogicEntity;
import com.dream.common.data.enums.QueryType;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 通知公告阅读日志（无 tenant_id）。
 * <p>
 * 用户打开公告详情时写入，一人一公告仅一条（uk_notice_user 幂等）；
 * {@code userName} 为阅读时快照，用户改名不影响历史记录。
 * 按用户维度读写，不设租户字段（设计冗余）。
 * </p>
 *
 * @author dream
 * @since 2026-12-04
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_notice_read_log")
public class SysNoticeReadLog extends BaseLogicEntity {

    private static final long serialVersionUID = 1L;

    /** 公告ID（关联 sys_notice.id） */
    @QueryCondition(type = QueryType.EQ)
    private String noticeId;

    /** 阅读用户ID（关联 sys_user.id） */
    private String userId;

    /** 阅读人名称（阅读时快照） */
    private String userName;

    /** 首次阅读时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime readTime;
}
