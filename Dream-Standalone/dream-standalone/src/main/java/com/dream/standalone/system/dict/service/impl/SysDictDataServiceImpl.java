package com.dream.standalone.system.dict.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.dream.common.data.entity.CommonPageQuery;
import com.dream.common.data.service.impl.CommonServiceImpl;
import com.dream.standalone.system.dict.entity.SysDictData;
import com.dream.standalone.system.dict.mapper.SysDictDataMapper;
import com.dream.standalone.system.dict.service.SysDictDataService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 字典数据 Service 实现。
 *
 * @author dream
 */
@Service
public class SysDictDataServiceImpl
        extends CommonServiceImpl<SysDictDataMapper, SysDictData>
        implements SysDictDataService {

    @Override
    public IPage<SysDictData> findPage(CommonPageQuery<SysDictData> pageQuery) {
        if (pageQuery.getOrderFields() == null || pageQuery.getOrderFields().isEmpty()) {
            pageQuery.addOrder("sort_no", true);
            pageQuery.addOrder("id", true);
        }
        return super.findPage(pageQuery);
    }

    @Override
    public List<SysDictData> listByDictCode(String dictCode) {
        // 与 SysMenuMapper.selectAllEnabled 的口径一致：下拉取的是「启用的」字典项，
        // 停用的（status=1）不能再出现在前端选项里
        return baseMapper.selectList(new LambdaQueryWrapper<SysDictData>()
                .eq(SysDictData::getDictCode, dictCode)
                .eq(SysDictData::getStatus, "0")
                .orderByAsc(SysDictData::getSortNo));
    }
}
