package com.dream.standalone.system.dict.mapper;

import com.dream.common.data.mapper.CommonMapper;
import com.dream.standalone.system.dict.entity.SysDictType;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 字典类型 Mapper。
 *
 * @author dream
 */
@Mapper
public interface SysDictTypeMapper extends CommonMapper<SysDictType> {

    /**
     * 根据字典编码查询。
     * <p>
     * 返回 List 而不是单条：SQL 里不写 {@code LIMIT 1} 这类数据库方言，
     * 命中多行时由调用方取首行，语义与原 {@code LIMIT 1} 一致。
     * </p>
     *
     * @param dictCode 字典编码
     * @return 命中的字典类型（通常 0 或 1 行）
     */
    List<SysDictType> selectByCode(@Param("dictCode") String dictCode);
}
