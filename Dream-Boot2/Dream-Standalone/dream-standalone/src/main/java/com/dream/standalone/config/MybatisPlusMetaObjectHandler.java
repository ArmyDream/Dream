package com.dream.standalone.config;

import com.dream.common.security.utils.SecurityUtils;
import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * MyBatis-Plus 自动填充处理器。
 * <p>
 * 为 {@code createBy / createTime / updateBy / updateTime} 注入当前操作人与时间，
 * 为 {@code tenantId} 注入当前租户 ID。
 * 当前用户 ID 从 Sa-Token 会话中获取；未登录（如后台定时任务 / 启动初始化）
 * 时回退为 "system"，保证审计字段不为空。
 * </p>
 *
 * @author dream
 */
@Slf4j
@Component
public class MybatisPlusMetaObjectHandler implements MetaObjectHandler {

    /** 未登录时的默认操作人标识 */
    private static final String SYSTEM_USER = "system";

    /** 逻辑删除正常值 */
    private static final int NOT_DELETED = 0;

    @Override
    public void insertFill(MetaObject metaObject) {
        LocalDateTime now = LocalDateTime.now();
        String userId = resolveUserId();

        strictInsertFill(metaObject, "createBy", String.class, userId);
        strictInsertFill(metaObject, "createTime", LocalDateTime.class, now);
        strictInsertFill(metaObject, "updateBy", String.class, userId);
        strictInsertFill(metaObject, "updateTime", LocalDateTime.class, now);
        fillTenantId(metaObject);
        fillDeleted(metaObject);
    }

    @Override
    public void updateFill(MetaObject metaObject) {
        String userId = resolveUserId();
        strictUpdateFill(metaObject, "updateBy", String.class, userId);
        strictUpdateFill(metaObject, "updateTime", LocalDateTime.class, LocalDateTime.now());
    }

    /**
     * 获取当前登录用户 ID（SecurityUtils 静默版，无 SaTokenContext 线程安全）。
     * <p>
     * 未登录 / 上下文未初始化 / Session 异常时统一回退为 "system"，
     * 避免审计字段因空值导致数据库 NOT NULL 约束失败。
     * </p>
     *
     * @return 用户 ID 或 "system"
     */
    private String resolveUserId() {
        String userId = SecurityUtils.getUserIdQuietly();
        return userId != null ? userId : SYSTEM_USER;
    }

    /**
     * 填充租户 ID（{@code tenantId} 属性存在且为空时才填充，业务显式赋值优先）。
     * <p>
     * 租户来源：{@link TenantContextHolder#get()}（ThreadLocal 优先，兜底 Sa-Token 会话）；
     * 无租户上下文（系统级写入 / 启动初始化）时保持为空；实体没带 {@code tenant_id} 列的
     * XML 手写 INSERT 由 {@link DreamTenantLineHandler} 在 SQL 层补列，无上下文时它整体放行。
     * </p>
     *
     * @param metaObject 实体元对象
     */
    private void fillTenantId(MetaObject metaObject) {
        if (!metaObject.hasSetter("tenantId")) {
            return;
        }
        // 租户可选实体（TenantOptional）：租户值完全由业务决定，NULL 也是合法语义
        if (metaObject.getOriginalObject() instanceof TenantOptional) {
            return;
        }
        Object current = metaObject.getValue("tenantId");
        if (current != null && !current.toString().isEmpty()) {
            return;
        }
        try {
            metaObject.setValue("tenantId", TenantContextHolder.get());
        } catch (Exception ignored) {
            // 无租户上下文时保持为空（全局数据 / 系统级写入）
        }
    }

    /**
     * 逻辑删除标志显式为 0：字段带 INSERT 填充策略但值为 null 时，
     * MyBatis-Plus 仍会写入该列，覆盖数据库默认值，导致 deleted=0 查询不到新增数据。
     */
    private void fillDeleted(MetaObject metaObject) {
        if (!metaObject.hasSetter("deleted")) {
            return;
        }
        if (metaObject.getValue("deleted") == null) {
            metaObject.setValue("deleted", NOT_DELETED);
        }
    }
}
