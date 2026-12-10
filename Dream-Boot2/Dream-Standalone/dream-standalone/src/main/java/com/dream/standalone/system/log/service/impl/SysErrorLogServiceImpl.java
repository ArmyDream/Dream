package com.dream.standalone.system.log.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.dream.common.data.entity.CommonPageQuery;
import com.dream.common.data.service.impl.CommonServiceImpl;
import com.dream.standalone.system.log.entity.SysErrorLog;
import com.dream.standalone.system.log.mapper.SysErrorLogMapper;
import com.dream.standalone.system.log.service.SysErrorLogService;
import org.springframework.stereotype.Service;

/**
 * 异常日志 Service 实现。
 *
 * @author dream
 */
@Service
public class SysErrorLogServiceImpl
        extends CommonServiceImpl<SysErrorLogMapper, SysErrorLog>
        implements SysErrorLogService {

    /**
     * 分页查询：未显式指定排序时默认按异常发生时间倒序，最新异常排在最前；
     * 用户显式排序（orderFields 非空）时以其为准，不覆盖。
     *
     * @param pageQuery 分页查询参数
     * @return 分页结果
     */
    @Override
    public IPage<SysErrorLog> findPage(CommonPageQuery<SysErrorLog> pageQuery) {
        if (pageQuery.getOrderFields() == null || pageQuery.getOrderFields().isEmpty()) {
            pageQuery.addOrder("create_time", false);
        }
        return super.findPage(pageQuery);
    }
}