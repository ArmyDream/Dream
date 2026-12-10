package com.dream.standalone.system.log.handler;

import com.dream.common.security.utils.SecurityUtils;
import com.dream.common.data.api.DataChangeRecordHandler;
import com.dream.common.data.entity.DataChangeRecordEntity;
import com.dream.common.framework.utils.ThreadPoolUtils;
import com.dream.standalone.config.TenantContextHolder;
import com.dream.standalone.system.log.service.SysDataChangeRecordService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 数据变更记录持久化处理器（dream-standalone 实现）。
 * <p>
 * 注册为 Spring Bean 后，{@code CommonServiceImpl} 采集到的字段级变更记录
 * （实体标注 {@code @DataChangeRecord} 且 {@code persistent()=true}）会批量移交本实现，
 * 异步落库到 {@code sys_data_change_record} 表。
 * </p>
 * <h3>上下文同步捕获（关键）</h3>
 * <p>租户 / 操作人绑定在调用线程（ThreadLocal / Sa-Token），异步线程无法获取。
 * 因此在调用线程内为每条记录填充 tenantId 与 createBy / updateBy（填充后
 * {@code MetaObjectHandler} 的 strictInsertFill 不会覆盖非空值），仅将"批量写库"
 * 动作通过 {@link ThreadPoolUtils#execute(Runnable)} 提交到全局默认线程池。</p>
 * <h3>tenant_id 注入（关键）</h3>
 * <p>{@code sys_data_change_record} 已加入 {@code DreamTenantLineHandler.IGNORE_TABLES}，
 * 拦截器不会自动注入 tenant_id，必须在此手动设置。</p>
 *
 * @author dream
 * @see DataChangeRecordHandler
 * @see com.dream.common.data.annotation.DataChangeRecord
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DbDataChangeRecordHandler implements DataChangeRecordHandler {

    /** 未登录 / 无租户上下文时的默认租户标识 */
    private static final String SYSTEM_TENANT = "system";
    /** 未登录时的默认操作人标识 */
    private static final String SYSTEM_USER = "system";

    private final SysDataChangeRecordService dataChangeRecordService;

    /**
     * 处理一批变更记录：调用线程内补齐租户与操作人，异步批量落库。
     *
     * @param records 字段级变更记录列表
     */
    @Override
    public void handle(List<DataChangeRecordEntity> records) {
        if (records == null || records.isEmpty()) {
            return;
        }
        try {
            // ==================== 调用线程内同步捕获上下文 ====================
            String tenantId = resolveTenantId();
            String operName = resolveOperName();
            LocalDateTime now = LocalDateTime.now();
            for (DataChangeRecordEntity record : records) {
                record.setTenantId(tenantId);
                record.setCreateBy(operName);
                if (record.getCreateTime() == null) {
                    record.setCreateTime(now);
                }
                record.setUpdateBy(operName);
                record.setUpdateTime(now);
            }

            // ==================== 仅写库动作异步化 ====================
            ThreadPoolUtils.execute(() -> {
                try {
                    dataChangeRecordService.saveBatch(records);
                } catch (Exception e) {
                    log.warn("[DataChangeRecord] 异步落库失败: table={}, error={}",
                            records.get(0).getTableName(), e.getMessage());
                }
            });
        } catch (Exception e) {
            // 记录采集失败绝不能影响业务
            log.warn("[DataChangeRecord] 处理失败: error={}", e.getMessage());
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
     * 获取当前登录用户名（SecurityUtils 静默版）；未登录时回退为 "system"。
     *
     * @return 操作人用户名
     */
    private String resolveOperName() {
        String operName = SecurityUtils.getUserIdQuietly();
        return operName != null ? operName : SYSTEM_USER;
    }
}
