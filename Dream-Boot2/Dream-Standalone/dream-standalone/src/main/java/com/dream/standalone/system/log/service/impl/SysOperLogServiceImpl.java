package com.dream.standalone.system.log.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.dream.common.data.entity.CommonPageQuery;
import com.dream.common.data.service.impl.CommonServiceImpl;
import com.dream.standalone.system.log.entity.SysOperLog;
import com.dream.standalone.system.log.mapper.SysOperLogMapper;
import com.dream.standalone.system.log.service.SysOperLogService;
import org.springframework.stereotype.Service;

/**
 * 操作日志 Service 实现。
 *
 * @author dream
 */
@Service
public class SysOperLogServiceImpl
        extends CommonServiceImpl<SysOperLogMapper, SysOperLog>
        implements SysOperLogService {

    /**
     * 分页查询：未显式指定排序时默认按操作时间倒序，最新日志排在最前；
     * 用户点了表头排序（orderFields 非空）则以其为准，不覆盖。
     *
     * @param pageQuery 分页查询参数
     * @return 分页结果
     */
    @Override
    public IPage<SysOperLog> findPage(CommonPageQuery<SysOperLog> pageQuery) {
        if (pageQuery.getOrderFields() == null || pageQuery.getOrderFields().isEmpty()) {
            pageQuery.addOrder("create_time", false);
        }
        return super.findPage(pageQuery);
    }
}