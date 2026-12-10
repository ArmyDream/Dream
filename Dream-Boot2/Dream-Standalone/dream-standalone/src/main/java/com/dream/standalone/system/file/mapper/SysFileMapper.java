package com.dream.standalone.system.file.mapper;

import com.dream.common.data.mapper.CommonMapper;
import com.dream.standalone.system.file.entity.SysFile;
import org.apache.ibatis.annotations.Mapper;

/**
 * 文件信息 Mapper。
 *
 * @author dream
 * @since 2026-12-02
 */
@Mapper
public interface SysFileMapper extends CommonMapper<SysFile> {
}
