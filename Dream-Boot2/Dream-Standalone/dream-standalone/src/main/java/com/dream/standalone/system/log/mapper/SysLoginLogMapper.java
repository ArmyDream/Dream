package com.dream.standalone.system.log.mapper;

import com.dream.common.data.mapper.CommonMapper;
import com.dream.standalone.system.log.entity.SysLoginLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 登录日志 Mapper。
 *
 * @author dream
 */
@Mapper
public interface SysLoginLogMapper extends CommonMapper<SysLoginLog> {
}
