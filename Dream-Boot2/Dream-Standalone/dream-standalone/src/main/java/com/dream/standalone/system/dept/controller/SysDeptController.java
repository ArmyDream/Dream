package com.dream.standalone.system.dept.controller;

import com.dream.common.core.config.ControllerConfig;
import com.dream.common.core.utils.R;
import com.dream.common.data.controller.CommonController;
import com.dream.standalone.system.dept.entity.SysDept;
import com.dream.standalone.system.dept.service.SysDeptService;
import org.springframework.web.bind.annotation.*;

/**
 * 部门管理。
 * <p>
 * 通用 CRUD 由父类 {@link CommonController} 提供；
 * 业务特有：部门树（前端下拉选择用，按 ancestors 排序即为树结构）。
 * </p>
 *
 * @author dream
 */
@RestController
@RequestMapping("/system/dept")
public class SysDeptController extends CommonController<SysDeptService, SysDept> {

    public SysDeptController(SysDeptService baseService) {
        super(baseService);
    }

    @Override
    protected ControllerConfig getControllerConfig() {
        return new ControllerConfig("sys:dept", "部门管理", true);
    }

    // ==================== 业务特有接口 ====================

    /** 部门树（管理员全量，普通用户仅自身部门及上级，前端按 parentId 组装） */
    @GetMapping("/tree")
    public R<java.util.List<SysDept>> tree() {
        return R.ok(baseService.listTreeForCurrentUser());
    }
}
