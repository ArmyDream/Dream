package com.dream.standalone.system.role.controller;

import com.dream.common.core.annotation.Log;
import com.dream.common.core.annotation.Permission;
import com.dream.common.core.config.ControllerConfig;
import com.dream.common.core.enums.OperationType;
import com.dream.common.core.enums.PermissionType;
import com.dream.common.core.utils.R;
import com.dream.common.data.controller.CommonController;
import com.dream.standalone.system.role.entity.SysRole;
import com.dream.standalone.system.role.service.SysRoleService;
import com.dream.standalone.system.user.entity.SysUser;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 角色管理。
 * <p>
 * 通用 CRUD 由父类 {@link CommonController} 提供；
 * 业务特有：分配菜单 / 查询已分配菜单ID。
 * </p>
 *
 * @author dream
 */
@RestController
@RequestMapping("/system/role")
public class SysRoleController extends CommonController<SysRoleService, SysRole> {

    public SysRoleController(SysRoleService baseService) {
        super(baseService);
    }

    @Override
    protected ControllerConfig getControllerConfig() {
        return new ControllerConfig("sys:role", "角色管理", true);
    }

    // ==================== 业务特有接口 ====================

    /** 查询角色已分配的菜单 ID（业务关联表查询） */
    @PostMapping("/listMenuIds")
    public R<List<String>> listMenuIds(@RequestBody SysRole query) {
        return R.ok(baseService.listMenuIdsByRoleId(requireBodyId(query)));
    }

    /** 分配菜单（业务关联表写操作） */
    @Permission(value = "grant", type = PermissionType.GRANT)
    @Log(title = "角色管理", operationType = OperationType.GRANT)
    @PostMapping("/assignMenus")
    public R<Void> assignMenus(@RequestBody AssignBody body) {
        requireBody(body);
        baseService.assignMenus(body.getRoleId(), body.getMenuIds());
        return R.ok("分配成功");
    }

    /** 查询角色已授权用户 */
    @PostMapping("/listUsers")
    public R<List<SysUser>> listUsers(@RequestBody SysRole query) {
        return R.ok(baseService.listUsersByRoleId(requireBodyId(query)));
    }

    /** 给角色追加用户授权 */
    @Permission(value = "grant", type = PermissionType.GRANT)
    @Log(title = "角色管理", operationType = OperationType.GRANT)
    @PostMapping("/addUsers")
    public R<Void> addUsers(@RequestBody AssignUsersBody body) {
        requireBody(body);
        baseService.addUsersToRole(body.getRoleId(), body.getUserIds());
        return R.ok("添加成功");
    }

    /** 批量取消角色用户授权 */
    @Permission(value = "grant", type = PermissionType.GRANT)
    @Log(title = "角色管理", operationType = OperationType.GRANT)
    @PostMapping("/removeUsers")
    public R<Void> removeUsers(@RequestBody AssignUsersBody body) {
        requireBody(body);
        baseService.removeUsersFromRole(body.getRoleId(), body.getUserIds());
        return R.ok("取消授权成功");
    }

    @lombok.Data
    public static class AssignBody {
        private String roleId;
        private List<String> menuIds;
    }

    @lombok.Data
    public static class AssignUsersBody {
        private String roleId;
        private List<String> userIds;
    }
}
