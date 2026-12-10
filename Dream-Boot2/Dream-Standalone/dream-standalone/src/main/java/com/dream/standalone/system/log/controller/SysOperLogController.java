package com.dream.standalone.system.log.controller;

import com.dream.common.core.config.ControllerConfig;
import com.dream.common.data.controller.CommonController;
import com.dream.standalone.system.log.handler.DbOperationLogHandler;
import com.dream.standalone.system.log.entity.SysOperLog;
import com.dream.standalone.system.log.service.SysOperLogService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 操作日志 Controller（只读查询，禁止增删改）。
 * <p>
 * 日志写入由 {@link DbOperationLogHandler}
 * 通过 {@code @Log} 注解 + OperationLogAspect 自动落库，业务方不可手动新增。
 * </p>
 *
 * @author dream
 */
@RestController
@RequestMapping("/system/log/operLog")
public class SysOperLogController extends CommonController<SysOperLogService, SysOperLog> {

    public SysOperLogController(SysOperLogService baseService) {
        super(baseService);
    }

    @Override
    protected ControllerConfig getControllerConfig() {
        return new ControllerConfig("sys:operlog", "操作日志", false);
    }
}
