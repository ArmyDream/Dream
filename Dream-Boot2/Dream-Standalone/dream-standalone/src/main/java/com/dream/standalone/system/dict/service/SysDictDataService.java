package com.dream.standalone.system.dict.service;

import com.dream.common.data.service.CommonService;
import com.dream.standalone.system.dict.entity.SysDictData;

import java.util.List;

/**
 * 字典数据 Service。
 *
 * @author dream
 */
public interface SysDictDataService extends CommonService<SysDictData> {

    /** 按字典编码查询全部数据项（按 sort 排序） */
    List<SysDictData> listByDictCode(String dictCode);
}
