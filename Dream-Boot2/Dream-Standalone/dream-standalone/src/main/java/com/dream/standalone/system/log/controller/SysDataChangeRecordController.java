package com.dream.standalone.system.log.controller;

import com.dream.common.core.config.ControllerConfig;
import com.dream.common.data.controller.CommonController;
import com.dream.common.data.entity.DataChangeRecordEntity;
import com.dream.standalone.system.log.handler.DbDataChangeRecordHandler;
import com.dream.standalone.system.log.service.SysDataChangeRecordService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 数据变更记录 Controller（只读查询，禁止增删改）。
 * <p>
 * 记录写入由实体类上的 {@code @DataChangeRecord} 注解 + {@code CommonServiceImpl} 自动采集，
 * {@link DbDataChangeRecordHandler} 异步批量落库，业务方不可手动新增。
 * </p>
 *
 * @author dream
 */
@RestController
@RequestMapping("/system/log/dataChangeRecord")
public class SysDataChangeRecordController extends CommonController<SysDataChangeRecordService, DataChangeRecordEntity> {

    public SysDataChangeRecordController(SysDataChangeRecordService baseService) {
        super(baseService);
    }

    @Override
    protected ControllerConfig getControllerConfig() {
        return new ControllerConfig("sys:datachange", "数据变更记录", false);
    }
}
