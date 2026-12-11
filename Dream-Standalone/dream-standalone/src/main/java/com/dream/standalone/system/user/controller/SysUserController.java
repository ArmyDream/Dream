package com.dream.standalone.system.user.controller;

import com.dream.common.core.annotation.Log;
import com.dream.common.core.annotation.Permission;
import com.dream.common.core.enums.OperationType;
import com.dream.common.core.enums.PermissionType;
import com.dream.common.core.utils.R;
import com.dream.common.data.controller.CommonController;
import com.dream.standalone.system.user.entity.SysUser;
import com.dream.standalone.system.user.service.SysUserService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 用户管理。
 * <p>
 * 通用 CRUD（分页/列表/查询/新增/修改/删除）由父类 {@link CommonController} 提供，
 * 自动继承 {@code @Permission} 权限校验（前缀通过 {@code getControllerConfig()} 统一补全）
 * 与 {@code @Log} 操作日志。
 * <p>
 * <b>注意</b>：{@code @Permission} 只认目标方法自身的注解，子类 {@code @Override} 父类端点时
 * 不会继承过来，必须在本类重新声明（见 {@link #add}）。
 * </p>
 * </p>
 * <p>
 * 业务特有接口：分配角色 / 重置密码 / 按登录账号查询 / 查询角色ID。
 * </p>
 *
 * @author dream
 */
@RestController
@RequestMapping("/system/user")
public class SysUserController extends CommonController<SysUserService, SysUser> {

    public SysUserController(SysUserService baseService) {
        super(baseService);
    }

    @Override
    protected com.dream.common.core.config.ControllerConfig getControllerConfig() {
        return new com.dream.common.core.config.ControllerConfig("sys:user", "用户管理", true);
    }

    // ==================== 业务特有接口 ====================

    /**
     * 根据登录账号查询（唯一性校验辅助）。
     * <p>返回完整实体，密码/盐已由实体上的 Jackson 注解挡住；未加权限校验时任何登录用户
     * 都能枚举账号，所以补 {@code sys:user:list}。</p>
     */
    @Permission(value = "list", type = PermissionType.LIST)
    @PostMapping("/getByAccount")
    public R<SysUser> getByAccount(@RequestBody SysUser query) {
        requireBody(query);
        return R.ok(baseService.getByAccount(query.getAccount()));
    }

    /** 查询用户拥有的角色 ID（业务关联表查询） */
    @Permission(value = "list", type = PermissionType.LIST)
    @PostMapping("/listRoleIds")
    public R<List<String>> listRoleIds(@RequestBody SysUser query) {
        return R.ok(baseService.listRoleIdsByUserId(requireBodyId(query)));
    }

    /** 重置密码（业务写操作） */
    @Permission(value = "edit", type = PermissionType.EDIT)
    @Log(title = "用户管理", operationType = OperationType.UPDATE, excludeParamNames = {"newPwd"})
    @PostMapping("/resetPwd")
    public R<Void> resetPwd(@RequestBody ResetPwdBody body) {
        requireBody(body);
        baseService.resetPassword(body.getUserId(), body.getNewPwd());
        return R.ok("密码重置成功");
    }

    /** 分配角色（业务关联表写操作） */
    @Permission(value = "edit", type = PermissionType.EDIT)
    @Log(title = "用户管理", operationType = OperationType.GRANT)
    @PostMapping("/assignRoles")
    public R<Void> assignRoles(@RequestBody AssignBody body) {
        requireBody(body);
        baseService.assignRoles(body.getUserId(), body.getRoleIds());
        return R.ok("分配成功");
    }

    /** 批量追加角色授权 */
    @Permission(value = "grant", type = PermissionType.GRANT)
    @Log(title = "用户管理", operationType = OperationType.GRANT)
    @PostMapping("/assignRolesBatch")
    public R<Void> assignRolesBatch(@RequestBody BatchAssignBody body) {
        requireBody(body);
        baseService.assignRolesBatch(body.getUserIds(), body.getRoleIds());
        return R.ok("批量授权成功");
    }

    /**
     * 新增（覆盖父类：需手动加密密码，不可直接用 MP save）。
     * <p>父类 {@code /add} 上的 {@code @Permission} 不会随覆写自动继承——
     * {@code PermissionAspect} 切的是目标方法自身的注解，覆写时必须重新声明，否则权限校验形同被删。</p>
     */
    @Permission(value = "add", type = PermissionType.ADD)
    @Log(title = "用户管理", operationType = OperationType.INSERT)
    @PostMapping("/add")
    @Override
    public R<SysUser> add(@RequestBody SysUser entity) {
        requireBody(entity);
        // 默认密码 admin123，加密后再调用父类 addEntity
        String rawPwd = entity.getPassword() != null ? entity.getPassword() : "admin123";
        entity.setSalt(baseService.generateSalt());
        entity.setPassword(baseService.encryptPassword(rawPwd, entity.getSalt()));
        return R.ok("新增成功", baseService.addEntity(entity));
    }

    @lombok.Data
    public static class ResetPwdBody {
        private String userId;
        private String newPwd;
    }

    @lombok.Data
    public static class AssignBody {
        private String userId;
        private List<String> roleIds;
    }

    @lombok.Data
    public static class BatchAssignBody {
        private List<String> userIds;
        private List<String> roleIds;
    }
}
