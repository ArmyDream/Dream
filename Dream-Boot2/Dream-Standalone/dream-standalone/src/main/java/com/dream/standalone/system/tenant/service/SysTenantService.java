package com.dream.standalone.system.tenant.service;

import com.dream.common.data.service.CommonService;
import com.dream.standalone.system.tenant.entity.SysTenant;

/**
 * 租户 Service（全局表）。
 *
 * @author dream
 */
public interface SysTenantService extends CommonService<SysTenant> {

    SysTenant getByCode(String tenantCode);

    /**
     * 创建租户并自动初始化：
     * <ol>
     *   <li>保存租户自身</li>
     *   <li>切换 TenantContextHolder 到新租户</li>
     *   <li>创建 root 部门 + admin 角色 + admin 用户</li>
     *   <li>给 admin 角色分配全部菜单</li>
     * </ol>
     *
     * @param tenant 租户实体
     * @return 持久化后的租户（含雪花 ID）
     */
    SysTenant createWithInit(SysTenant tenant);
}
