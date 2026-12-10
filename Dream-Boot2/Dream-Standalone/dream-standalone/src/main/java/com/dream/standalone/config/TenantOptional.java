package com.dream.standalone.config;

/**
 * 租户可选实体标记：实现本接口的实体，{@link MybatisPlusMetaObjectHandler}
 * 不做 tenant_id 自动填充，租户值完全由业务侧决定。
 * <p>
 * 典型场景：通知公告（sys_notice）——超管发布时不指定租户表示「所有租户可见」
 * （tenant_id 落库为 NULL）；非超管发布时由 Service 显式赋当前租户。
 * 若交给自动填充，NULL 会被无条件补成当前租户，全局语义就丢了。
 * </p>
 *
 * @author dream
 * @since 2026-12-04
 */
public interface TenantOptional {
}
