package com.dream.standalone.system.notice.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.dream.common.data.entity.CommonPageQuery;
import com.dream.common.data.service.CommonService;
import com.dream.standalone.system.notice.entity.SysNotice;
import com.dream.standalone.system.notice.entity.SysNoticeReadLog;
import com.dream.standalone.system.notice.vo.NoticeDetailVo;
import com.dream.standalone.system.notice.vo.NoticeUnreadVo;

/**
 * 通知公告 Service。
 * <p>
 * 在通用 CRUD 之上提供：
 * <ul>
 *   <li>列表可见范围过滤 —— 非管理员仅能看到「全空=全部可见」或机构/用户命中的公告</li>
 *   <li>详情聚合 —— 机构/用户名称与附件文件名翻译、阅读人数</li>
 *   <li>阅读日志 —— 打开详情时幂等记录（一人一公告一条）</li>
 *   <li>阅读用户分页</li>
 * </ul>
 * </p>
 *
 * @author dream
 * @since 2026-12-04
 */
public interface SysNoticeService extends CommonService<SysNotice> {

    /**
     * 分页查询（非管理员自动叠加可见范围过滤）。
     *
     * @param pageQuery 分页查询参数
     * @return 分页结果
     */
    @Override
    IPage<SysNotice> findPage(CommonPageQuery<SysNotice> pageQuery);

    /**
     * 详情聚合：机构/用户名称、附件文件名、阅读人数。
     *
     * @param id 公告ID
     * @return 详情 VO
     */
    NoticeDetailVo detail(String id);

    /**
     * 标记当前用户已阅读该公告（幂等：重复调用不重复记录）。
     *
     * @param id 公告ID
     * @return true 表示本次为首次阅读并已记录；false 表示此前已阅读过
     */
    boolean recordRead(String id);

    /**
     * 分页查询公告的阅读用户（按阅读时间倒序）。
     *
     * @param pageQuery 分页查询参数（params.noticeId 为公告ID）
     * @return 阅读日志分页
     */
    IPage<SysNoticeReadLog> findReaders(CommonPageQuery<SysNoticeReadLog> pageQuery);

    /**
     * 当前用户未读公告（顶栏消息铃铛）：
     * 启用状态 + 在可见范围内（租户 NULL=全局 / 租户命中 / 机构或用户命中）+ 本人未读过。
     *
     * @return 未读总数 + 未读列表（按发布时间倒序）
     */
    NoticeUnreadVo unread();

    /**
     * 标记当前用户全部未读公告为已读（批量写入阅读日志，幂等）。
     *
     * @return 本次实际标记条数
     */
    int readAll();
}
