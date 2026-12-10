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
 * 异常日志（租户内，IGNORE_TABLES，业务侧手动注入 tenant_id）。
 * <p>
 * 由 {@code GlobalExceptionHandler} + {@code ExceptionHandlerDelegate.onException} 采集，
 * {@code DbExceptionLogHandler} 在调用线程捕获上下文后通过 {@code ThreadPoolUtils} 异步落库。
 * 继承 {@link BaseIdEntity} 使用雪花主键。
 * </p>
 *
 * @author dream
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_error_log")
public class SysErrorLog extends BaseIdEntity {

    /** 租户ID（DbExceptionLogHandler 在调用线程手动注入） */
    @QueryCondition
    private String tenantId;

    /** 链路追踪ID（MDC 传递） */
    private String traceId;

    /** 异常分类（BUSINESS/VALIDATION/SERVLET/UNKNOWN） */
    @QueryCondition
    private String exceptionCategory;

    /** 异常类全限定名 */
    private String exceptionType;

    /** 异常消息（已截断） */
    private String exceptionMsg;

    /** 异常堆栈（已截断） */
    private String stackTrace;

    /** 请求URI（含脱敏查询串） */
    private String requestUri;

    /** HTTP方法（GET/POST等） */
    private String httpMethod;

    /** 操作IP */
    private String operIp;

    /** 操作人ID（业务侧从 Sa-Token 补齐，未登录为 system） */
    private String operId;

    /** 操作人昵称（档案缓存缺失时退到登录账号，未登录为 system） */
    @QueryCondition(type = QueryType.LIKE)
    private String operName;

    /** 异常发生时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
