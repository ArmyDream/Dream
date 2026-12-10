package com.dream.standalone.system.notice.service.impl;

import com.dream.common.data.service.impl.CommonServiceImpl;
import com.dream.standalone.system.notice.entity.SysNoticeReadLog;
import com.dream.standalone.system.notice.mapper.SysNoticeReadLogMapper;
import com.dream.standalone.system.notice.service.SysNoticeReadLogService;
import org.springframework.stereotype.Service;

/**
 * 通知公告阅读日志 Service 实现。
 *
 * @author dream
 * @since 2026-12-04
 */
@Service
public class SysNoticeReadLogServiceImpl
        extends CommonServiceImpl<SysNoticeReadLogMapper, SysNoticeReadLog>
        implements SysNoticeReadLogService {
}
