package com.dream.standalone.system.log.controller;

import com.dream.common.core.config.ControllerConfig;
import com.dream.common.data.controller.CommonController;
import com.dream.standalone.system.log.entity.SysErrorLog;
import com.dream.standalone.system.log.handler.DbExceptionLogHandler;
import com.dream.standalone.system.log.service.SysErrorLogService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 异常日志 Controller（只读查询，禁止增删改）。
 * <p>
 * 日志写入由 {@link DbExceptionLogHandler}
 * 通过 {@code GlobalExceptionHandler} + {@code ExceptionHandlerDelegate} 自动异步落库，
 * 业务方不可手动新增。
 * </p>
 *
 * @author dream
 */
@RestController
@RequestMapping("/system/log/errorLog")
public class SysErrorLogController extends CommonController<SysErrorLogService, SysErrorLog> {

    public SysErrorLogController(SysErrorLogService baseService) {
        super(baseService);
    }

    @Override
    protected ControllerConfig getControllerConfig() {
        return new ControllerConfig("sys:errorlog", "异常日志", false);
    }
}
