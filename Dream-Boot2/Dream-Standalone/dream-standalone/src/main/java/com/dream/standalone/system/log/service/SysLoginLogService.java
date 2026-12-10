package com.dream.standalone.system.log.service;

import com.dream.common.data.service.CommonService;
import com.dream.standalone.system.log.entity.SysLoginLog;

/**
 * 登录日志 Service（tenant-scoped，DreamTenantLineHandler 自动注入隔离条件）。
 * <p>
 * 通用 CRUD 与条件分页（{@code POST /page} + {@code CommonPageQuery}，
 * 条件由实体字段上的 {@code @QueryCondition} 声明）均由 {@link CommonService} 提供。
 * </p>
 *
 * @author dream
 */
public interface SysLoginLogService extends CommonService<SysLoginLog> {
}
