package com.dream.standalone.config;

import com.dream.common.security.utils.SecurityUtils;
import lombok.extern.slf4j.Slf4j;

/**
 * 当前线程租户上下文（ThreadLocal）。
 * <p>
 * 每个 HTTP 请求进入 Filter 链时初始化，请求结束时清理；
 * {@link DreamTenantLineHandler} 从本类读取租户 ID，自动改写 SQL 注入行级隔离条件。
 * </p>
 * <h3>生命周期</h3>
 * <pre>
 *   TenantContextHolder.set("tenantId")     ← 登录成功 / 从 Sa-Token 会话取 tenantId
 *     → DreamTenantLineHandler 读取当前租户改写 SQL
 *     → TenantContextHolder.clear()         ← 请求结束 finally
 * </pre>
 *
 * @author dream
 */
@Slf4j
public final class TenantContextHolder {

    /** ThreadLocal 存储当前租户 ID */
    private static final ThreadLocal<String> HOLDER = new ThreadLocal<>();

    /** 全局内置数据标记租户（内置菜单等全局共享数据固定为 0，见 DreamTenantLineHandler.IGNORE_TABLES） */
    public static final String GLOBAL_TENANT_ID = "0";

    /** 是否跳过租户条件：平台超级管理员由 TenantContextFilter 每请求预计算，避免拦截器内查库 */
    private static final ThreadLocal<Boolean> SKIP = new ThreadLocal<>();

    /** 设置 / 清除「跳过租户条件」标记 */
    public static void setSkipTenant(boolean skip) {
        if (skip) {
            SKIP.set(Boolean.TRUE);
        } else {
            SKIP.remove();
        }
    }

    /** 当前线程是否跳过租户条件 */
    public static boolean isSkipTenant() {
        return Boolean.TRUE.equals(SKIP.get());
    }

    /** 构造器：禁止实例化 */
    private TenantContextHolder() {
    }

    /**
     * 设置当前线程租户 ID。
     *
     * @param tenantId 租户 ID（null 或空视为清除）
     */
    public static void set(String tenantId) {
        if (tenantId == null || tenantId.isEmpty()) {
            HOLDER.remove();
            return;
        }
        HOLDER.set(tenantId);
    }

    /**
     * 获取当前线程租户 ID。
     * <p>
     * 优先读 ThreadLocal，为空时尝试从 Sa-Token 会话读取（兼容定时任务 / 启动期）。
     * 两者都为空时抛 {@link IllegalStateException}，调用方必须显式兜底。
     * </p>
     *
     * @return 当前租户 ID
     * @throws IllegalStateException 上下文未设置
     */
    public static String get() {
        String tid = HOLDER.get();
        if (tid != null) {
            return tid;
        }
        // 兜底：从 Sa Session 里取 tenantId（SecurityUtils 封装，无上下文时返回 null）
        String sessionTid = SecurityUtils.getTenantId();
        if (sessionTid != null) {
            return sessionTid;
        }
        throw new IllegalStateException("TenantContext 尚未初始化，请确认请求已经过 TenantFilter 或手动 set()");
    }

    /**
     * 判断当前线程是否已设置租户。
     *
     * @return true=已设置
     */
    public static boolean isSet() {
        return HOLDER.get() != null;
    }

    /**
     * 当前登录人是否可操作指定租户。
     * <p>平台超级管理员跨租户直通；其他用户必须与当前租户上下文一致。</p>
     *
     * @param tenantId 目标数据租户
     * @return true=允许
     */
    public static boolean canAccessTenant(String tenantId) {
        return SecurityUtils.isSuperAdmin() || (tenantId != null && tenantId.equals(get()));
    }

    /**
     * 清理当前线程租户上下文，防止线程池复用导致租户串号。
     */
    public static void clear() {
        HOLDER.remove();
        // 放行标记必须一起清，否则 Tomcat 线程池复用时下一个普通用户会继承「全表放行」
        SKIP.remove();
    }
}
