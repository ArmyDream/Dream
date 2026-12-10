package com.dream.standalone.system.notice.mapper;

import com.dream.common.data.mapper.CommonMapper;
import com.dream.standalone.system.notice.entity.SysNotice;
import org.apache.ibatis.annotations.Mapper;

/**
 * 通知公告 Mapper。
 *
 * @author dream
 * @since 2026-12-04
 */
@Mapper
public interface SysNoticeMapper extends CommonMapper<SysNotice> {
}
