package com.dream.standalone.config;

import com.dream.common.security.utils.SecurityUtils;
import com.dream.common.core.constant.OrderValue;
import com.dream.common.core.constant.Security;
import com.dream.common.core.vo.sys.UserProfileVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * 租户上下文初始化 Filter（每个 HTTP 请求入口初始化 TenantContextHolder）。
 * <p>
 * 生命周期：请求进入 → 从 Sa-Token 会话取 tenantId → ThreadLocal.set() →
 * 过滤器链放行 → DreamTenantLineHandler 自动改写 SQL 注入租户隔离条件 →
 * finally 中 ThreadLocal.clear()（防止线程池复用导致租户串号）。
 * </p>
 * <h3>Filter 链顺序</h3>
 * <pre>
 *   TraceIdFilter(-200) → SaTokenContextFilter(-104) → CorsFilter(-103)
 *     → SaServletFilter(-102, 登录校验)
 *     → <b>TenantContextFilter(-101)</b>  ← 本类
 *     → SecurityHeaderFilter(-101) → AccessLogFilter(-100) → 业务
 * </pre>
 * <p>
 * 本 Filter 必须排在 {@code SaTokenContextFilter}（Sa-Token 自带）
 * 之后——需要 Sa-Token 上下文已初始化（{@code SecurityUtils} 底层依赖）。
 * </p>
 * <h3>初始化策略</h3>
 * <ol>
 *   <li>已登录：从 {@code SecurityUtils.getTenantId()} 取（SecurityUtils.login 时同步写入 Sa Session）</li>
 *   <li>未登录：跳过（登录接口本身无租户，TenantContextHolder 保持空）</li>
 * </ol>
 *
 * @author dream
 */
@Slf4j
@Configuration
public class TenantContextConfig {

    /**
     * 租户上下文初始化 Filter 注册（order = SECURITY_HEADER_FILTER，与安全响应头同级）。
     */
    @Bean
    public FilterRegistrationBean<TenantContextFilter> tenantContextFilterRegistration() {
        FilterRegistrationBean<TenantContextFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new TenantContextFilter());
        registration.addUrlPatterns("/*");
        registration.setOrder(OrderValue.SECURITY_HEADER_FILTER);
        registration.setName("tenantContextFilter");
        return registration;
    }

    /**
     * 内部 Filter 实现（单独类方便测试，也方便后续加条件判断）。
     */
    private static class TenantContextFilter extends OncePerRequestFilter {

        @Override
        protected void doFilterInternal(HttpServletRequest request,
                                        HttpServletResponse response,
                                        FilterChain filterChain) throws ServletException, IOException {
            try {
                // 1. 已登录：从 Sa Session 取 tenantId（SecurityUtils 封装，未登录返回 null）
                String tid = SecurityUtils.getTenantId();
                if (tid != null) {
                    TenantContextHolder.set(tid);
                }
                // 2. 平台超管跳过租户条件：档案是超管 + 归属内置租户 + 会话仍停留在内置租户（未切换租户）。
                //    这里读登录档案缓存、不查库，避免拦截器内触发 SQL 形成递归。
                UserProfileVo me = SecurityUtils.getLoginUserQuietly();
                TenantContextHolder.setSkipTenant(
                        SecurityUtils.isSuperAdmin(me) && Security.BUILTIN_TENANT_ID.equals(tid));
                filterChain.doFilter(request, response);
            } finally {
                // 3. 请求结束必清——ThreadLocal 在线程池复用时会串租户，也会串放行标记
                TenantContextHolder.clear();
            }
        }
    }
}
