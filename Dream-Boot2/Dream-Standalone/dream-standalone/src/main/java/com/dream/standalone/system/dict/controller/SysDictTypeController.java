package com.dream.standalone.system.dict.controller;

import com.dream.common.core.config.ControllerConfig;
import com.dream.common.core.utils.R;
import com.dream.common.data.controller.CommonController;
import com.dream.standalone.system.dict.entity.SysDictType;
import com.dream.standalone.system.dict.service.SysDictTypeService;
import org.springframework.web.bind.annotation.*;

/**
 * 字典类型管理（全局表，DreamTenantLineHandler 跳过）。
 * <p>
 * 通用 CRUD 由父类 {@link CommonController} 提供，权限前缀 {@code sys:dict}。
 * </p>
 *
 * @author dream
 */
@RestController
@RequestMapping("/system/dict/type")
public class SysDictTypeController extends CommonController<SysDictTypeService, SysDictType> {

    public SysDictTypeController(SysDictTypeService baseService) {
        super(baseService);
    }

    @Override
    protected ControllerConfig getControllerConfig() {
        return new ControllerConfig("sys:dict", "字典管理", true);
    }

    // ==================== 业务特有接口 ====================

    /** 按字典编码查询（唯一性校验） */
    @PostMapping("/getByCode")
    public R<SysDictType> getByCode(@RequestBody SysDictType query) {
        requireBody(query);
        return R.ok(baseService.getByCode(query.getDictCode()));
    }
}
