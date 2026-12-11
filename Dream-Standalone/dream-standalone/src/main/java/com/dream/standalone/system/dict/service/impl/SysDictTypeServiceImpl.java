package com.dream.standalone.system.dict.service.impl;

import com.dream.common.data.service.impl.CommonServiceImpl;
import com.dream.standalone.system.dict.entity.SysDictType;
import com.dream.standalone.system.dict.mapper.SysDictTypeMapper;
import com.dream.standalone.system.dict.service.SysDictTypeService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 字典类型 Service 实现。
 *
 * @author dream
 */
@Service
public class SysDictTypeServiceImpl
        extends CommonServiceImpl<SysDictTypeMapper, SysDictType>
        implements SysDictTypeService {

    @Override
    public SysDictType getByCode(String dictCode) {
        // 取首行，等价于原先写死在 SQL 里的 LIMIT 1，但不带数据库方言
        List<SysDictType> list = baseMapper.selectByCode(dictCode);
        return list.isEmpty() ? null : list.get(0);
    }
}
