package com.dream.standalone.system.dict.service;

import com.dream.common.data.service.CommonService;
import com.dream.standalone.system.dict.entity.SysDictType;

/**
 * 字典类型 Service。
 *
 * @author dream
 */
public interface SysDictTypeService extends CommonService<SysDictType> {

    SysDictType getByCode(String dictCode);
}
