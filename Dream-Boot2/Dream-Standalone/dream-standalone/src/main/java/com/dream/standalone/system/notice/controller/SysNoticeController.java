package com.dream.standalone.system.notice.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.dream.common.core.annotation.Log;
import com.dream.common.core.annotation.Permission;
import com.dream.common.core.config.ControllerConfig;
import com.dream.common.core.enums.OperationType;
import com.dream.common.core.enums.PermissionType;
import com.dream.common.core.utils.R;
import com.dream.common.data.controller.CommonController;
import com.dream.common.data.entity.CommonPageQuery;
import com.dream.standalone.system.notice.entity.SysNotice;
import com.dream.standalone.system.notice.entity.SysNoticeReadLog;
import com.dream.standalone.system.notice.service.SysNoticeService;
import com.dream.standalone.system.notice.vo.NoticeDetailVo;
import com.dream.standalone.system.notice.vo.NoticeUnreadVo;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 通知公告。
 * <p>
 * 通用分页/列表/详情/删除由父类 {@link CommonController} 提供，权限前缀 {@code sys:notice}。
 * 业务特有接口：
 * </p>
 * <ul>
 *   <li>{@code POST /system/notice/detail} —— 详情聚合（机构/用户名称、附件、阅读人数）；
 *       不做权限注解：顶栏铃铛对所有登录用户开放，非管理员的可见范围在 Service 校验</li>
 *   <li>{@code POST /system/notice/read}   —— 标记当前用户已阅读（幂等），同上放开</li>
 *   <li>{@code POST /system/notice/readers} —— 阅读用户分页（sys:notice:readers）</li>
 * </ul>
 *
 * @author dream
 * @since 2026-12-04
 */
@RestController
@RequestMapping("/system/notice")
public class SysNoticeController extends CommonController<SysNoticeService, SysNotice> {

    public SysNoticeController(SysNoticeService baseService) {
        super(baseService);
    }

    @Override
    protected ControllerConfig getControllerConfig() {
        return new ControllerConfig("sys:notice", "通知公告", true);
    }

    /** 详情聚合：机构/用户名称、附件文件名、阅读人数（body 携带 id；登录即可，可见范围 Service 校验） */
    @Log(operationType = OperationType.VIEW)
    @PostMapping("/detail")
    public R<NoticeDetailVo> detail(@RequestBody SysNotice query) {
        return R.ok(baseService.detail(requireBodyId(query)));
    }

    /** 标记当前用户已阅读公告（幂等，body 携带 id；登录即可） */
    @PostMapping("/read")
    public R<Boolean> read(@RequestBody SysNotice query) {
        return R.ok(baseService.recordRead(requireBodyId(query)));
    }

    /** 分页查询公告的阅读用户（params.noticeId 为公告ID） */
    @Permission("readers")
    @Log(operationType = OperationType.QUERY)
    @PostMapping("/readers")
    public R<IPage<SysNoticeReadLog>> readers(@RequestBody CommonPageQuery<SysNoticeReadLog> pageQuery) {
        return R.ok(baseService.findReaders(pageQuery));
    }

    /**
     * 当前用户未读公告（顶栏消息铃铛，所有登录用户可用）。
     *
     * @return 未读总数 + 未读列表
     */
    @PostMapping("/unread")
    public R<NoticeUnreadVo> unread() {
        return R.ok(baseService.unread());
    }

    /**
     * 标记当前用户全部未读公告为已读（幂等）。
     *
     * @return 本次实际标记条数
     */
    @Log(operationType = OperationType.UPDATE)
    @PostMapping("/readAll")
    public R<Integer> readAll() {
        return R.ok(baseService.readAll());
    }
}
