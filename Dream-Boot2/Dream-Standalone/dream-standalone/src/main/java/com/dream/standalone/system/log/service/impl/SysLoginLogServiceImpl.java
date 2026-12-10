package com.dream.standalone.system.log.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.dream.common.data.entity.CommonPageQuery;
import com.dream.common.data.service.impl.CommonServiceImpl;
import com.dream.standalone.system.log.entity.SysLoginLog;
import com.dream.standalone.system.log.mapper.SysLoginLogMapper;
import com.dream.standalone.system.log.service.SysLoginLogService;
import org.springframework.stereotype.Service;

/**
 * 登录日志 Service 实现。无业务特有方法，全部走通用能力。
 *
 * @author dream
 */
@Service
public class SysLoginLogServiceImpl
        extends CommonServiceImpl<SysLoginLogMapper, SysLoginLog>
        implements SysLoginLogService {

    /**
     * 分页查询：未显式指定排序时默认按登录时间倒序，最新登录排在最前；
     * 登录日志无 create_time，时间列为 login_time。用户显式排序时以其为准，不覆盖。
     *
     * @param pageQuery 分页查询参数
     * @return 分页结果
     */
    @Override
    public IPage<SysLoginLog> findPage(CommonPageQuery<SysLoginLog> pageQuery) {
        if (pageQuery.getOrderFields() == null || pageQuery.getOrderFields().isEmpty()) {
            pageQuery.addOrder("login_time", false);
        }
        return super.findPage(pageQuery);
    }
}