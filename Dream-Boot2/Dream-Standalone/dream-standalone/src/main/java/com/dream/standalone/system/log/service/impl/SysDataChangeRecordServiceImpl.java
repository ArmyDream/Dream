package com.dream.standalone.system.log.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.dream.common.data.entity.CommonPageQuery;
import com.dream.common.data.entity.DataChangeRecordEntity;
import com.dream.common.data.service.impl.CommonServiceImpl;
import com.dream.standalone.system.log.mapper.SysDataChangeRecordMapper;
import com.dream.standalone.system.log.service.SysDataChangeRecordService;
import org.springframework.stereotype.Service;

/**
 * 数据变更记录 Service 实现。
 *
 * @author dream
 */
@Service
public class SysDataChangeRecordServiceImpl
        extends CommonServiceImpl<SysDataChangeRecordMapper, DataChangeRecordEntity>
        implements SysDataChangeRecordService {

    /**
     * 分页查询：未显式指定排序时默认按变更时间倒序，最新变更排在最前；
     * 用户显式排序（orderFields 非空）时以其为准，不覆盖。
     *
     * @param pageQuery 分页查询参数
     * @return 分页结果
     */
    @Override
    public IPage<DataChangeRecordEntity> findPage(CommonPageQuery<DataChangeRecordEntity> pageQuery) {
        if (pageQuery.getOrderFields() == null || pageQuery.getOrderFields().isEmpty()) {
            pageQuery.addOrder("create_time", false);
        }
        return super.findPage(pageQuery);
    }
}