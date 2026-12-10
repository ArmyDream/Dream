package com.dream.standalone.system.log.handler;

import com.dream.common.security.utils.SecurityUtils;
import com.dream.common.framework.api.OperationLogHandler;
import com.dream.common.framework.model.OperationLog;
import com.dream.standalone.config.TenantContextHolder;
import com.dream.standalone.system.log.entity.SysOperLog;
import com.dream.standalone.system.log.service.SysOperLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 操作日志持久化处理器（dream-standalone 实现）。
 * <p>
 * 注册为 Spring Bean 后，{@code OperationLogAspect} 会通过 {@code ObjectProvider} 自动发现并调用本实现，
 * 将 {@code @Log} 注解采集到的日志数据落库到 {@code sys_oper_log} 表。
 * </p>
 * <h3>tenant_id 注入（关键）</h3>
 * <p>{@code sys_oper_log} 被加入了 {@code DreamTenantLineHandler.IGNORE_TABLES}，拦截器不会自动注入 tenant_id。
 * 本 Handler 必须手动设置：优先从 {@link TenantContextHolder} 取当前租户，兜底为 {@code "system"}
 * （定时任务 / 启动期 / 健康检查等无租户上下文场景），避免 DB NOT NULL 约束失败。</p>
 *
 * @author dream
 * @see OperationLogHandler
 * @see com.dream.common.framework.aspect.OperationLogAspect
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DbOperationLogHandler implements OperationLogHandler {

    /** 未登录 / 无租户上下文时的默认租户标识 */
    private static final String SYSTEM_TENANT = "system";
    /** 未登录时的默认操作人标识 */
    private static final String SYSTEM_USER = "system";

    private final SysOperLogService operLogService;

    @Override
    public void handle(OperationLog operLog) {
        try {
            SysOperLog entity = new SysOperLog();
            entity.setTenantId(resolveTenantId()); // IGNORE_TABLES 表必须手动设
            entity.setTraceId(operLog.getTraceId());
            entity.setTitle(operLog.getTitle());
            entity.setOperationType(operLog.getOperationType());
            entity.setLogType(operLog.getLogType());
            entity.setClassName(operLog.getClassName());
            entity.setMethodName(operLog.getMethodName());
            entity.setRequestUri(operLog.getRequestUri());
            entity.setHttpMethod(operLog.getHttpMethod());
            entity.setParams(operLog.getParams());
            entity.setResponseData(operLog.getResponseData());
            entity.setSuccess(operLog.isSuccess() ? "0" : "1");
            entity.setErrorMsg(operLog.getErrorMsg());
            entity.setCostTime(operLog.getCost() != null ? operLog.getCost().intValue() : null);
            entity.setOperIp(operLog.getIp());
            entity.setOperId(resolveOperId());
            entity.setOperName(resolveOperName());
            entity.setCreateTime(LocalDateTime.ofInstant(
                    java.time.Instant.ofEpochMilli(operLog.getTimestamp()),
                    java.time.ZoneId.systemDefault()));
            operLogService.save(entity);
        } catch (Exception e) {
            // 日志写入失败不阻塞业务，OperationLogAspect 会再兜底一次
            log.warn("[OperLog] 落库失败: title={}, error={}",
                    operLog.getTitle(), e.getMessage());
        }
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
     * 从 Sa-Token 获取当前操作人 ID；未登录时回退为 "system"。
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
}

