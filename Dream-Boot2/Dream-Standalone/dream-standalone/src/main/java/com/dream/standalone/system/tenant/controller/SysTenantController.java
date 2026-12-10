package com.dream.standalone.system.tenant.controller;

import com.dream.common.core.annotation.Log;
import com.dream.common.core.annotation.Permission;
import com.dream.common.core.config.ControllerConfig;
import com.dream.common.core.enums.OperationType;
import com.dream.common.core.enums.PermissionType;
import com.dream.common.core.exception.BusinessException;
import com.dream.common.core.utils.R;
import com.dream.common.data.controller.CommonController;
import com.dream.standalone.system.tenant.entity.SysTenant;
import com.dream.standalone.system.tenant.service.SysTenantService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 租户管理（全局表，DreamTenantLineHandler 跳过）。
 * <p>
 * 通用 CRUD 由父类 {@link CommonController} 提供；
 * 业务特有：按编码查询 / 创建并自动初始化（rootDept / adminRole / adminUser / 菜单分配）。
 * </p>
 *
 * @author dream
 */
@RestController
@RequestMapping("/system/tenant")
public class SysTenantController extends CommonController<SysTenantService, SysTenant> {

    public SysTenantController(SysTenantService baseService) {
        super(baseService);
    }

    @Override
    protected ControllerConfig getControllerConfig() {
        return new ControllerConfig("sys:tenant", "租户管理", true);
    }

    // ==================== 业务特有接口 ====================

    /** 按租户编码查询（唯一性校验 / 登录辅助） */
    @Permission(value = "list", type = PermissionType.LIST)
    @PostMapping("/getByCode")
    public R<SysTenant> getByCode(@RequestBody SysTenant query) {
        requireBody(query);
        return R.ok(baseService.getByCode(query.getTenantCode()));
    }

    /**
     * 创建租户并自动初始化 rootDept / adminRole / adminUser / 默认岗位 / 菜单分配。
     */
    @Permission(value = "add", type = PermissionType.ADD)
    @Log(title = "租户管理", operationType = OperationType.INSERT)
    @PostMapping("/addWithInit")
    public R<SysTenant> addWithInit(@RequestBody SysTenant entity) {
        return R.ok("租户创建并初始化成功", baseService.createWithInit(requireBody(entity)));
    }

    /**
     * 删除（覆盖父类 deleteBatch：内置租户 is_builtin=1 不可删）。
     * <p>
     * 路径同时声明父类的 {@code /delete/batch} 与历史别名 {@code /deleteBatch}：
     * 通用 crud.js 走的是父类路径，只写别名会让那条口绕过内置租户校验。
     * 父类的 {@code @Permission} 不随覆写继承，这里必须自己补齐。
     * </p>
     */
    @Permission(value = "delete", type = PermissionType.DELETE)
    @Log(title = "租户管理", operationType = OperationType.DELETE)
    @Override
    @PostMapping({ "/delete/batch", "/deleteBatch" })
    public R<Boolean> deleteBatch(@RequestBody List<String> ids) {
        requireBody(ids);
        if (ids.isEmpty()) {
            throw new BusinessException("ID列表不能为空");
        }
        for (String id : ids) {
            SysTenant t = baseService.findById(id);
            if (t != null && "1".equals(t.getIsBuiltin())) {
                throw new BusinessException("内置租户不可删除: " + t.getTenantName());
            }
        }
        return super.deleteBatch(ids);
    }
}
