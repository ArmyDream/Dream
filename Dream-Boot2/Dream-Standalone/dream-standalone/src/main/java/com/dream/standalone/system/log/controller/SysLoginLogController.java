package com.dream.standalone.system.log.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dream.common.core.annotation.Log;
import com.dream.common.core.annotation.Permission;
import com.dream.common.core.config.ControllerConfig;
import com.dream.common.core.enums.OperationType;
import com.dream.common.core.enums.PermissionType;
import com.dream.common.core.utils.R;
import com.dream.common.data.controller.CommonController;
import com.dream.standalone.config.TenantContextHolder;
import com.dream.standalone.system.log.entity.SysLoginLog;
import com.dream.standalone.system.log.service.SysLoginLogService;
import org.springframework.web.bind.annotation.*;

/**
 * 登录日志。
 * <p>
 * {@code sys_login_log} 在 {@link com.dream.standalone.config.DreamTenantLineHandler} 的
 * IGNORE_TABLES 名单里，租户条件由登录业务侧手动写入，拦截器不给本表注入隔离条件；
 * 因此涉及本表的写/删都要自带 tenant_id 条件。
 * </p>
 * <p>
 * 通用 CRUD 由父类 {@link CommonController} 提供，权限前缀 {@code sys:log}。
 * 条件分页走标准 {@code POST /page}（{@code CommonPageQuery.params} 传实体，
 * account 模糊 / loginStatus 精确，排序传 orderFields 如 loginTime desc）。
 * 业务特有：清空当前租户日志。
 * </p>
 *
 * @author dream
 */
@RestController
@RequestMapping("/system/log/loginLog")
public class SysLoginLogController extends CommonController<SysLoginLogService, SysLoginLog> {

    public SysLoginLogController(SysLoginLogService baseService) {
        super(baseService);
    }

    @Override
    protected ControllerConfig getControllerConfig() {
        return new ControllerConfig("sys:log", "登录日志", true);
    }

    // ==================== 业务特有接口 ====================

    /**
     * 清空当前租户全部登录日志。
     * <p>
     * {@code sys_login_log} 在 {@link com.dream.standalone.config.DreamTenantLineHandler} 的
     * IGNORE_TABLES 里（日志改由业务侧手动补 tenant_id），拦截器不会给它加隔离条件，
     * 所以空 wrapper 的 remove 会清掉<b>所有租户</b>的日志，必须显式带 tenant_id。
     * </p>
     */
    @Permission(value = "remove", type = PermissionType.DELETE)
    @Log(title = "登录日志", operationType = OperationType.CLEAN)
    @PostMapping("/clean")
    public R<Void> clean() {
        baseService.remove(new LambdaQueryWrapper<SysLoginLog>()
                .eq(SysLoginLog::getTenantId, TenantContextHolder.get()));
        return R.ok("已清空当前租户登录日志");
    }
}
