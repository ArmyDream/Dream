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
 * 登录日志（tenant-scoped，拦截器自动注入 tenant_id）。
 * <p>
 * 继承 {@link BaseIdEntity} 使用雪花主键；不继承 BaseEntity（审计字段对登录日志无意义）。
 * </p>
 *
 * @author dream
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_login_log")
public class SysLoginLog extends BaseIdEntity {

    /** 租户ID（拦截器自动注入） */
    @QueryCondition
    private String tenantId;

    /** 登录账号（sys_user.account；分页查询条件：模糊匹配） */
    @QueryCondition(type = QueryType.LIKE)
    private String account;

    /** 登录状态（0=成功,1=失败）（分页查询条件：精确匹配） */
    @QueryCondition
    private String loginStatus;

    /** 登录消息（失败原因等） */
    private String loginMessage;

    /** 登录IP */
    private String loginIp;

    /** 登录地点（城市/机房；未接 IP 归属地库时为本机/内网/未知） */
    private String loginLocation;

    /** 浏览器（名称 + 版本） */
    private String loginBrowser;

    /** 操作系统 */
    private String loginOs;

    /** 登录平台（PC/APP/H5/MINI） */
    private String loginPlatform;

    /** 登录方式（PASSWORD/SMS/QR_CODE/SSO） */
    private String loginType;

    /** 登录时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime loginTime;
}
