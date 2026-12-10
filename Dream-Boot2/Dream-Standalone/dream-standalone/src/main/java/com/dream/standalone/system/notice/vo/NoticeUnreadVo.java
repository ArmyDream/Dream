package com.dream.standalone.system.notice.vo;

import com.dream.standalone.system.notice.entity.SysNotice;
import lombok.Data;

import java.util.List;

/**
 * 未读通知 VO（顶栏消息铃铛）。
 *
 * @author dream
 * @since 2026-12-04
 */
@Data
public class NoticeUnreadVo {

    /** 未读总数 */
    private int count;

    /** 未读公告列表（按发布时间倒序，前端取前 N 条展示） */
    private List<SysNotice> notices;
}
