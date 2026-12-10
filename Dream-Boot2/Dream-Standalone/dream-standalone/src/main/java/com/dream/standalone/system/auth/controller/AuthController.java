package com.dream.standalone.system.auth.controller;

import com.dream.common.core.annotation.Log;
import com.dream.common.core.enums.LoginType;
import com.dream.common.core.enums.OperationType;
import com.dream.common.core.exception.BusinessException;
import com.dream.common.core.utils.R;
import com.dream.common.core.vo.sys.LoginResultVo;
import com.dream.common.core.vo.sys.UserProfileVo;
import com.dream.common.data.utils.RequestBodyUtils;
import com.dream.common.framework.utils.IpUtils;
import com.dream.common.security.utils.SecurityUtils;
import com.dream.common.tool.utils.StringUtils;
import com.dream.common.tool.utils.http.UserAgentInfo;
import com.dream.common.tool.utils.http.UserAgentUtils;

import com.dream.standalone.config.TenantContextHolder;
import com.dream.standalone.system.log.entity.SysLoginLog;
import com.dream.standalone.system.log.service.SysLoginLogService;
import com.dream.standalone.system.tenant.entity.SysTenant;
import com.dream.standalone.system.tenant.service.SysTenantService;
import com.dream.standalone.system.user.entity.SysUser;
import com.dream.standalone.system.user.service.SysUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import java.util.Collections;

/**
 * 登录 / 登出 / 租户切换 / 会话管理。
 *
 * @author dream
 */
@Slf4j
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    /** 本地回环登录地点 */
    private static final String LOGIN_LOCATION_LOCAL = "本机";

    /** 内网登录地点 */
    private static final String LOGIN_LOCATION_INTRANET = "内网";

    /** 外网登录地点（未接入 IP 归属地库时无法细分城市） */
    private static final String LOGIN_LOCATION_UNKNOWN = "未知";

    private final SysUserService userService;
    private final SysTenantService tenantService;
    private final SysLoginLogService loginLogService;
    private final HttpServletRequest request;

    /**
     * 登录（含租户上下文绑定 + 自动写登录日志 + 档案缓存与 Sa Session 同步）。
     * <p>
     * 成功路径：authenticate（内部绑定 TenantContextHolder）→ buildProfile →
     * {@link SecurityUtils#login}（StpUtil 登录 + 会话上下文同步 + 档案缓存写入，TTL 取 sa-token 全局配置）。
     * buildProfile 先于登录执行，其内部 SQL（sys_user/sys_dept/sys_role）
     * 不会被 DreamDataPermissionInterceptor 拦截（未登录 → resolveDataScopeContext 返回 null → 放行）。
     * </p>
     */
    @Log(title = "登录", operationType = OperationType.LOGIN,
            excludeParamNames = {"password"})
    @PostMapping("/login")
    public R<LoginResultVo> login(@RequestBody LoginBody body) {
        RequestBodyUtils.requireBody(body);
        SysUser user;
        UserProfileVo profile;
        String msg = "登录成功";
        try {
            user = userService.authenticate(body.getAccount(), body.getPassword());
            profile = userService.buildProfile(user.getId());
            SecurityUtils.login(profile);
        } catch (Exception e) {
            // 记录失败日志后再抛出业务异常（让 GlobalExceptionHandler 统一响应）
            recordLoginLog(body.getAccount(), "1", e.getMessage());
            throw e;
        }

        // 成功日志
        recordLoginLog(body.getAccount(), "0", msg);

        LoginResultVo vo = new LoginResultVo();
        vo.setAccessToken(SecurityUtils.getTokenValue());
        vo.setTokenName(SecurityUtils.getTokenName());
        vo.setTokenType("Bearer");
        vo.setLoginTime(System.currentTimeMillis());
        vo.setExtra(Collections.singletonMap("tenantId", user.getTenantId()));
        return R.ok(msg, vo);
    }

    /** 登出（SecurityUtils.logout 内部同步清理档案缓存） */
    @Log(title = "登录", operationType = OperationType.LOGOUT)
    @PostMapping("/logout")
    public R<Void> logout() {
        SecurityUtils.logout();
        TenantContextHolder.clear();
        return R.ok("已登出");
    }

    /** 当前登录用户档案（优先读缓存，miss 时重建并回填） */
    @GetMapping("/profile")
    public R<UserProfileVo> profile() {
        return R.ok(SecurityUtils.getLoginUser(
                () -> userService.buildProfile(SecurityUtils.getUserId())));
    }

    /** 是否登录 */
    @GetMapping("/isLogin")
    public R<Boolean> isLogin() {
        return R.ok(SecurityUtils.isLogin());
    }

    /**
     * 个人中心：更新当前用户基本资料（昵称/手机/邮箱/性别/头像）。
     * /auth/** 在 Sa 白名单内，需编程式校验登录。
     */
    @Log(title = "个人中心", operationType = OperationType.UPDATE)
    @PostMapping("/profile/update")
    public R<UserProfileVo> updateProfile(@RequestBody ProfileUpdateBody body) {
        RequestBodyUtils.requireBody(body);
        SecurityUtils.requireLogin();
        if (StringUtils.isObjectBlank(body.getUserName())) {
            throw new BusinessException("用户昵称不能为空");
        }
        SysUser patch = new SysUser();
        patch.setUserName(body.getUserName());
        patch.setPhone(body.getPhone());
        patch.setEmail(body.getEmail());
        patch.setGender(body.getGender());
        patch.setAvatar(body.getAvatar());
        return R.ok("资料已更新", userService.updateOwnProfile(patch));
    }

    /**
     * 个人中心：修改当前用户密码。成功后强制登出，要求用新密码重新登录。
     */
    @Log(title = "个人中心", operationType = OperationType.CHANGE_PASSWORD,
            excludeParamNames = {"oldPassword", "newPassword"})
    @PostMapping("/password/update")
    public R<Void> updatePassword(@RequestBody PasswordUpdateBody body) {
        RequestBodyUtils.requireBody(body);
        SecurityUtils.requireLogin();
        userService.changeOwnPassword(body.getOldPassword(), body.getNewPassword());
        SecurityUtils.logout();
        TenantContextHolder.clear();
        return R.ok("密码已修改，请重新登录");
    }

    /**
     * 切换当前会话的租户（超级管理员有权限跨租户操作时用）。
     * <p>
     * 切换后：Sa Session 里的 tenantId 更新 + TenantContextHolder 更新，
     * 后续请求的 SQL 拦截器就会按新租户隔离（token 级，不影响其他端）。
     * </p>
     */
    @Log(title = "登录", operationType = OperationType.SWITCH_TENANT)
    @PostMapping("/switchTenant")
    public R<Void> switchTenant(@RequestBody SwitchTenantBody body) {
        RequestBodyUtils.requireBody(body);
        // /auth/** 在 SaServletFilter 白名单内，需编程式校验登录（未登录抛 NotLoginException）
        SecurityUtils.requireLogin();
        // 跨租户操作是超管专属能力：此前只判登录，任何普通用户都能切进任意租户
        UserProfileVo me = SecurityUtils.getLoginUserQuietly();
        if (!SecurityUtils.isSuperAdmin(me)) {
            return R.fail("只有超级管理员可以切换租户");
        }
        SysTenant tenant = tenantService.getById(body.getTenantId());
        if (tenant == null) {
            return R.fail("租户不存在");
        }
        if ("1".equals(tenant.getStatus())) {
            return R.fail("目标租户已停用");
        }
        SecurityUtils.switchTenant(tenant.getId());
        TenantContextHolder.set(tenant.getId());
        return R.ok("租户切换成功");
    }

    // ==================== 内部辅助 ====================

    private void recordLoginLog(String account, String status, String message) {
        try {
            SysLoginLog ll = new SysLoginLog();
            ll.setTenantId(resolveLoginTenant());
            ll.setAccount(account);
            ll.setLoginStatus(status);
            ll.setLoginMessage(message);
            String loginIp = IpUtils.getIpAddress(request);
            ll.setLoginIp(loginIp);
            ll.setLoginTime(LocalDateTime.now());
            fillLoginClientInfo(ll, loginIp);
            loginLogService.save(ll);
        } catch (Exception e) {
            // 日志写入失败不阻塞主流程
            log.warn("[LoginLog] 登录日志写入失败: {}", e.getMessage());
        }
    }

    /**
     * 补齐登录日志客户端信息，已有值不覆盖。
     */
    private void fillLoginClientInfo(SysLoginLog loginLog, String loginIp) {
        UserAgentInfo agentInfo = UserAgentUtils.parse(IpUtils.getUserAgent(request));
        if (StringUtils.isObjectBlank(loginLog.getLoginBrowser())
                && StringUtils.isObjectNotBlank(agentInfo.getBrowser())) {
            loginLog.setLoginBrowser(agentInfo.getBrowser());
        }
        if (StringUtils.isObjectBlank(loginLog.getLoginOs())
                && StringUtils.isObjectNotBlank(agentInfo.getOs())) {
            loginLog.setLoginOs(agentInfo.getOs());
        }
        if (StringUtils.isObjectBlank(loginLog.getLoginPlatform())
                && StringUtils.isObjectNotBlank(agentInfo.getPlatform())) {
            loginLog.setLoginPlatform(agentInfo.getPlatform());
        }
        if (StringUtils.isObjectBlank(loginLog.getLoginType())) {
            loginLog.setLoginType(LoginType.PASSWORD.name());
        }
        if (StringUtils.isObjectBlank(loginLog.getLoginLocation())) {
            loginLog.setLoginLocation(resolveLoginLocation(loginIp));
        }
    }

    /**
     * 登录地点归类；外网精确城市需 IP 归属地库，未接入时返回“未知”。
     */
    private String resolveLoginLocation(String loginIp) {
        if (StringUtils.isObjectBlank(loginIp) || IpUtils.UNKNOWN.equalsIgnoreCase(loginIp)) {
            return null;
        }
        if (IpUtils.isLocalHost(loginIp)) {
            return LOGIN_LOCATION_LOCAL;
        }
        if (IpUtils.internalIp(loginIp)) {
            return LOGIN_LOCATION_INTRANET;
        }
        return LOGIN_LOCATION_UNKNOWN;
    }

    /**
     * 解析登录日志归属租户。
     * <p>
     * 登录失败时 {@code authenticate} 已经抛出、租户上下文还没绑定，直接调
     * {@link TenantContextHolder#get()} 会抛 {@code IllegalStateException} 并被上面的
     * catch 吞掉，导致失败登录一条日志都落不了库（爆破无从发现）。
     * 这里退化成全局租户标记 {@code 0}，先把事实记下来。
     * </p>
     */
    private String resolveLoginTenant() {
        if (TenantContextHolder.isSet() || SecurityUtils.getTenantId() != null) {
            return TenantContextHolder.get();
        }
        return TenantContextHolder.GLOBAL_TENANT_ID;
    }

    // ==================== Body ====================

    @lombok.Data
    public static class LoginBody {
        /** 登录账号（sys_user.account） */
        private String account;
        /** 原始密码 */
        private String password;
        /** 租户编码（可选：如果 account 在多租户间不唯一，需传此值辅助定位） */
        private String tenantCode;
    }

    @lombok.Data
    public static class SwitchTenantBody {
        private String tenantId;
    }

    /** 个人资料更新（仅本人基础字段） */
    @lombok.Data
    public static class ProfileUpdateBody {
        /** 用户昵称（显示名称） */
        private String userName;
        /** 手机号 */
        private String phone;
        /** 邮箱 */
        private String email;
        /** 性别（0=男 1=女 2=保密） */
        private String gender;
        /** 头像（文件存储路径或完整 URL） */
        private String avatar;
    }

    /** 修改密码 */
    @lombok.Data
    public static class PasswordUpdateBody {
        /** 当前密码 */
        private String oldPassword;
        /** 新密码 */
        private String newPassword;
    }
}
