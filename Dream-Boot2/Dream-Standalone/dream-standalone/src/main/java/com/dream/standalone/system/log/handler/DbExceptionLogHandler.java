package com.dream.standalone.system.log.handler;

import com.dream.common.security.utils.SecurityUtils;
import com.dream.common.core.api.ExceptionHandlerDelegate;
import com.dream.common.core.constant.SysKey;
import com.dream.common.core.exception.BusinessException;
import com.dream.common.core.utils.DesensitizeUtils;
import com.dream.common.core.utils.HandleUtils;
import com.dream.common.framework.utils.IpUtils;
import com.dream.common.framework.utils.ThreadPoolUtils;
import com.dream.standalone.config.TenantContextHolder;
import com.dream.standalone.system.log.entity.SysErrorLog;
import com.dream.standalone.system.log.service.SysErrorLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.validation.BindException;
import org.springframework.web.context.request.NativeWebRequest;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.validation.ConstraintViolationException;
import java.time.LocalDateTime;

/**
 * 异常日志持久化处理器（dream-standalone 实现）。
 * <p>
 * 实现 {@link ExceptionHandlerDelegate} SPI 并注册为 Spring Bean 后，
 * {@code GlobalExceptionHandler}（经 {@code HandleUtils.handleWithDelegate}）会在每个异常
 * 处理分支前回调 {@link #onException(Exception, Object)}，本实现将异常信息落库到
 * {@code sys_error_log} 表。仅做副作用采集，不影响任何异常响应。
 * </p>
 * <h3>多线程异步落库（关键）</h3>
 * <p>租户 / 操作人 / traceId / 请求对象均绑定在调用线程（ThreadLocal / Sa-Token / MDC / Request），
 * 异步线程无法获取，因此<b>全部上下文在调用线程内同步捕获并构建好实体</b>，
 * 仅将"写库"动作通过 {@link ThreadPoolUtils#execute(Runnable)} 提交到全局默认线程池
 * （自动传播 MDC，不新建线程池）。</p>
 * <h3>tenant_id 注入（关键）</h3>
 * <p>{@code sys_error_log} 已加入 {@code DreamTenantLineHandler.IGNORE_TABLES}，拦截器不会自动注入
 * tenant_id，本 Handler 手动设置：优先 {@link TenantContextHolder}，兜底 Sa-Token 会话，
 * 最终 {@code "system"}（启动期 / 非 Web 场景）。</p>
 *
 * @author dream
 * @see ExceptionHandlerDelegate
 * @see com.dream.common.advice.handler.GlobalExceptionHandler
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DbExceptionLogHandler implements ExceptionHandlerDelegate {

    /** 未登录 / 无租户上下文时的默认租户标识 */
    private static final String SYSTEM_TENANT = "system";
    /** 未登录时的默认操作人标识 */
    private static final String SYSTEM_USER = "system";
    /** 异常消息最大长度（对齐 sys_error_log.exception_msg VARCHAR(2000)） */
    private static final int MAX_MSG_LENGTH = 2000;
    /** 异常堆栈最大长度（MEDIUMTEXT 容量充足，仍截断防止极端堆栈刷爆） */
    private static final int MAX_STACK_LENGTH = 8000;

    private final SysErrorLogService errorLogService;

    /**
     * 异常发生回调：同步捕获上下文并构建实体，异步落库。
     *
     * @param ex      异常
     * @param request 请求上下文（通常是 Spring Web 的 {@code WebRequest}），可能为空
     */
    @Override
    public void onException(Exception ex, Object request) {
        try {
            // ==================== 调用线程内同步捕获全部上下文 ====================
            SysErrorLog entity = new SysErrorLog();
            entity.setTenantId(resolveTenantId());
            entity.setOperId(resolveOperId());
            entity.setOperName(resolveOperName());
            entity.setTraceId(MDC.get(SysKey.TRACE_ID));
            entity.setExceptionCategory(resolveCategory(ex));
            entity.setExceptionType(ex.getClass().getName());
            entity.setExceptionMsg(truncate(ex.getMessage(), MAX_MSG_LENGTH));
            entity.setStackTrace(truncate(HandleUtils.stackTraceToString(ex), MAX_STACK_LENGTH));
            entity.setCreateTime(LocalDateTime.now());
            fillRequestInfo(entity, request);

            // ==================== 仅写库动作异步化 ====================
            ThreadPoolUtils.execute(() -> {
                try {
                    errorLogService.save(entity);
                } catch (Exception e) {
                    log.warn("[ErrorLog] 异步落库失败: type={}, error={}", entity.getExceptionType(), e.getMessage());
                }
            });
        } catch (Exception e) {
            // 日志采集失败绝不能影响异常响应
            log.warn("[ErrorLog] 采集失败: type={}, error={}", ex.getClass().getName(), e.getMessage());
        }
    }

    /**
     * 从请求上下文提取 URI（含脱敏查询串）/ HTTP 方法 / 客户端 IP；非 Web 上下文保持空。
     *
     * @param entity  待填充的日志实体
     * @param request 请求上下文对象
     */
    private void fillRequestInfo(SysErrorLog entity, Object request) {
        HttpServletRequest httpRequest = resolveHttpRequest(request);
        if (httpRequest == null) {
            return;
        }
        String queryString = httpRequest.getQueryString();
        entity.setRequestUri(queryString != null
                ? httpRequest.getRequestURI() + "?" + DesensitizeUtils.maskSensitiveQuery(queryString)
                : httpRequest.getRequestURI());
        entity.setHttpMethod(httpRequest.getMethod());
        entity.setOperIp(IpUtils.getIpAddress(httpRequest));
    }

    /**
     * 将委托传入的请求上下文还原为 {@link HttpServletRequest}。
     *
     * @param request 请求上下文（通常是 {@code WebRequest} / {@code NativeWebRequest}）
     * @return HttpServletRequest；无法还原时返回 {@code null}
     */
    private HttpServletRequest resolveHttpRequest(Object request) {
        if (request instanceof NativeWebRequest) {
            return ((NativeWebRequest) request).getNativeRequest(HttpServletRequest.class);
        }
        return null;
    }

    /**
     * 按异常类型归类：业务异常 → BUSINESS；参数绑定 / 校验异常 → VALIDATION；
     * Servlet 异常 → SERVLET；其余 → UNKNOWN。
     * <p>{@code MethodArgumentNotValidException} 继承自 {@link BindException}，无需单独判断。</p>
     *
     * @param ex 异常
     * @return 分类标识
     */
    private String resolveCategory(Exception ex) {
        if (ex instanceof BusinessException) {
            return "BUSINESS";
        }
        if (ex instanceof BindException || ex instanceof ConstraintViolationException) {
            return "VALIDATION";
        }
        if (ex instanceof ServletException) {
            return "SERVLET";
        }
        return "UNKNOWN";
    }

    /**
     * 解析当前租户 ID（优先 ThreadLocal，兜底 Sa-Token 会话，最终 "system"）。
     *
     * @return 租户 ID
     */
    private String resolveTenantId() {
        try {
            // TenantContextHolder.get() 内部已兜底 SecurityUtils.getTenantId()（Sa Session）
            return TenantContextHolder.get();
        } catch (Exception ignored) {
            // 线程上下文与 Sa 会话均无租户（定时任务 / 启动期）
        }
        return SYSTEM_TENANT;
    }

    /**
     * 获取当前操作人 ID（SecurityUtils 静默版）；未登录时回退为 "system"。
     *
     * @return 操作人 ID
     */
    private String resolveOperId() {
        String userId = SecurityUtils.getUserIdQuietly();
        return userId != null ? userId : SYSTEM_USER;
    }

    /**
     * 取当前操作人显示名称（列表「操作人」列展示用）；未登录或会话缺失时为 "system"。
     *
     * @return 操作人显示名称
     */
    private String resolveOperName() {
        String displayName = SecurityUtils.getUsernameQuietly();
        return displayName != null && !displayName.trim().isEmpty() ? displayName : SYSTEM_USER;
    }

    /**
     * 超长截断。
     *
     * @param content   原文
     * @param maxLength 最大长度
     * @return 截断后的文本；入参为 {@code null} 时返回 {@code null}
     */
    private String truncate(String content, int maxLength) {
        if (content == null || content.length() <= maxLength) {
            return content;
        }
        return content.substring(0, maxLength) + "...(truncated)";
    }
}
