package com.dream.standalone.system.dict.controller;

import com.dream.common.core.config.ControllerConfig;
import com.dream.common.core.utils.R;
import com.dream.common.data.controller.CommonController;
import com.dream.standalone.system.dict.entity.SysDictData;
import com.dream.standalone.system.dict.service.SysDictDataService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 字典数据管理（全局表，DreamTenantLineHandler 跳过）。
 * <p>
 * 通用 CRUD 由父类 {@link CommonController} 提供，权限前缀 {@code sys:dict}；
 * 业务特有：按字典编码批量查询（前端字典下拉渲染用）。
 * </p>
 *
 * @author dream
 */
@RestController
@RequestMapping("/system/dict/data")
public class SysDictDataController extends CommonController<SysDictDataService, SysDictData> {

    public SysDictDataController(SysDictDataService baseService) {
        super(baseService);
    }

    @Override
    protected ControllerConfig getControllerConfig() {
        return new ControllerConfig("sys:dict", "字典管理", true);
    }

    // ==================== 业务特有接口 ====================

    /** 按字典编码查全部数据项（前端字典下拉用） */
    @PostMapping("/listByDictCode")
    public R<List<SysDictData>> listByDictCode(@RequestBody SysDictData query) {
        requireBody(query);
        return R.ok(baseService.listByDictCode(query.getDictCode()));
    }
}
