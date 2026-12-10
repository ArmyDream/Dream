package com.dream.standalone.system.notice.vo;

import com.dream.standalone.system.notice.entity.SysNotice;
import lombok.Data;

import java.util.List;

/**
 * 通知公告详情 VO。
 * <p>
 * 在公告实体基础上，把 ID 集合翻译为展示信息：
 * 机构/用户名称、附件文件（id + 原始文件名）与阅读人数，供详情弹窗直接渲染。
 * </p>
 *
 * @author dream
 * @since 2026-12-04
 */
@Data
public class NoticeDetailVo {

    /** 公告主体 */
    private SysNotice notice;

    /** 可见机构名称列表（与 targetOrgIds 顺序对应，未命中的保留原 ID） */
    private List<String> orgNames;

    /** 可见用户名称列表（与 targetUserIds 顺序对应，未命中的保留原 ID） */
    private List<String> userNames;

    /** 附件列表 */
    private List<Attachment> attachments;

    /** 已阅读人数 */
    private Long readCount;

    /**
     * 附件展示项。
     */
    @Data
    public static class Attachment {

        /** 文件ID */
        private String id;

        /** 原始文件名 */
        private String originalName;
    }
}
