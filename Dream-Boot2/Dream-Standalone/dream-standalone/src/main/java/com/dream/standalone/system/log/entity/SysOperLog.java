package com.dream.standalone.system.log.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.dream.common.data.annotation.QueryCondition;
import com.dream.common.data.entity.BaseIdEntity;
import com.dream.common.data.enums.QueryType;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 操作日志（租户内，IGNORE_TABLES，MetaObjectHandler 自动注入 tenant_id + create_time）。
 * <p>
 * 由 {@code @Log} 注解 + {@code OperationLogAspect} 采集，
 * {@code DbOperationLogHandler} 落库。继承 {@link BaseIdEntity} 使用雪花主键。
 * </p>
 *
 * @author dream
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_oper_log")
public class SysOperLog extends BaseIdEntity {

    /** 租户ID（MetaObjectHandler 从 TenantContextHolder 自动填充） */
    @QueryCondition
    private String tenantId;

    /** 链路追踪ID（MDC 传递） */
    private String traceId;

    /** 模块标题（如 用户管理） */
    @QueryCondition(type = QueryType.LIKE)
    private String title;

    /** 操作类型（INSERT/UPDATE/DELETE/QUERY/EXPORT/LOGIN/OTHER，见 OperationType 枚举 value） */
    private String operationType;

    /** 日志类型（OPERATION/LOGIN/SYSTEM/EXCEPTION，见 LogType 枚举 value） */
    private String logType;

    /** 目标类全限定名 */
    private String className;

    /** 目标方法名 */
    private String methodName;

    /** 请求URI（含脱敏查询串） */
    private String requestUri;

    /** HTTP方法（GET/POST等） */
    private String httpMethod;

    /** 请求参数JSON（已脱敏+截断） */
    private String params;

    /** 响应数据JSON（已截断） */
    private String responseData;

    /** 操作结果（0=成功,1=失败） */
    @QueryCondition
    private String success;

    /** 异常信息（类名+消息） */
    private String errorMsg;

    /** 执行耗时（毫秒） */
    private Integer costTime;

    /** 操作IP */
    private String operIp;

    /** 操作人ID（业务侧从 Sa-Token 补齐，未登录为 system） */
    private String operId;

    /** 操作人昵称（档案缓存缺失时退到登录账号，未登录为 system） */
    @QueryCondition(type = QueryType.LIKE)
    private String operName;

    /** 操作时间（MetaObjectHandler 自动填充 createTime） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
