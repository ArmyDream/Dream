package com.dream.standalone.system.column.controller;

import com.dream.common.core.config.ControllerConfig;
import com.dream.common.data.controller.CommonController;
import com.dream.standalone.system.column.entity.SysColumnDefine;
import com.dream.standalone.system.column.service.SysColumnDefineService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 列表列定义 Controller（全局表）。
 * <p>
 * 通用 CRUD 与条件分页由父类 {@link CommonController} 提供，
 * 权限前缀 {@code sys:column:define}（如 {@code sys:column:define:list}）。
 * </p>
 * <p>
 * 删除列定义时由 Service 级联清理用户自定义记录；{@code (page_key, field)} 唯一，
 * 同一页面内别名不可重复。
 * </p>
 *
 * @author dream
 */
@RestController
@RequestMapping("/system/column/define")
public class SysColumnDefineController extends CommonController<SysColumnDefineService, SysColumnDefine> {

    public SysColumnDefineController(SysColumnDefineService baseService) {
        super(baseService);
    }

    @Override
    protected ControllerConfig getControllerConfig() {
        return new ControllerConfig("sys:column", "列表列定义", true);
    }
}
