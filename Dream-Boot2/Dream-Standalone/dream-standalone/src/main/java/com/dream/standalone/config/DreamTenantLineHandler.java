package com.dream.standalone.config;

import com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.StringValue;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * 多租户行级隔离规则，供 MyBatis-Plus 官方 {@code TenantLineInnerInterceptor} 回调。
 * <p>
 * 本类只回答「这张表要不要注入、注入什么值」，SQL 改写交给 MP 的多表改写器
 * （{@code BaseMultiTableInnerInterceptor}）：它会递归进派生表 / 子查询 / JOIN 项，
 * 把条件挂在真实基础表上。原先自写的 {@code TenantInterceptor} 遇到
 * {@code FROM (SELECT ...)} 直接 return，分页包装成嵌套子查询后隔离条件就会落到外层而失效
 * —— Oracle 方言（ROWNUM 三层嵌套）与 COUNT 低层包装（{@code SELECT COUNT(*) FROM (原SQL) TOTAL}）
 * 都会命中这条路径，所以换成官方实现。
 * </p>
 * <h3>表分类</h3>
 * <ul>
 *   <li>tenant-scoped 表（自动注入 {@code tenant_id} 条件）：
 *       sys_dept / sys_user / sys_role / sys_post / sys_role_menu / sys_file。</li>
 *   <li>全局表 / 无 tenant_id 表（{@link #IGNORE_TABLES}，完全不注入）：
 *       sys_tenant / sys_dict_type / sys_dict_data / sys_menu（全局菜单池）
 *       / sys_user_role / sys_user_post（靠 JOIN 父表传租户条件）。</li>
 * </ul>
 * <h3>注入范围</h3>
 * <ul>
 *   <li>SELECT / UPDATE / DELETE —— 每张基础表追加 {@code 表或别名.tenant_id = '当前租户'}；</li>
 *   <li>INSERT —— MP 默认实现已判断列清单里是否带 {@code tenant_id}
 *       （{@code TenantLineHandler.ignoreInsert} 的默认实现按列名比对），
 *       所以 {@link com.dream.standalone.config.MybatisPlusMetaObjectHandler} 填过值的实体插入不会被重复补列，
 *       而 XML 手写 INSERT（sys_user_role / sys_role_menu 批量关联）会被补上。</li>
 * </ul>
 * <p>
 * 租户 ID 来源：{@link TenantContextHolder}（ThreadLocal 优先，兜底 Sa-Token 会话）。
 * 未设置租户上下文时（定时任务 / 启动期 / 系统级写入 / 异步线程落库）{@link #ignoreTable(String)}
 * 对每张表都返回 true，等价于原实现的「整条语句放行」。
 * </p>
 *
 * @author dream
 */
public class DreamTenantLineHandler implements TenantLineHandler {

    /** 租户列名 */
    private static final String TENANT_COLUMN = "tenant_id";

    /** 全局表 + 无 tenant_id 的关联表 + 手动注入 tenant_id 的日志表：完全不注入 */
    private static final Set<String> IGNORE_TABLES = new HashSet<>(Arrays.asList(
            "sys_tenant", "sys_dict_type", "sys_dict_data",
            "sys_menu",          // 全局菜单池，租户通过 role_menu 按需分配
            "sys_area",          // 全局行政区划参考数据，所有租户共享
            "sys_column_define", // 全局列表列定义池，所有租户共享
            "sys_user_column",   // 无 tenant_id，靠 JOIN sys_user 传租户条件
            "sys_user_role",     // 无 tenant_id，靠 JOIN sys_user 传租户条件
            "sys_user_post",     // 无 tenant_id，靠 JOIN sys_user 传租户条件
            "sys_role_menu",     // 无 tenant_id，靠 JOIN sys_role 传租户条件
            "sys_notice",        // tenant_id 手动管理（NULL=全局可见），业务侧自行拼接租户条件
            "sys_notice_read_log", // 无 tenant_id（设计冗余），按 user_id 维度读写
            // 以下日志/审计表：切面与异常回调的触发时机里 TenantContextHolder 未必就绪，
            // 且部分走异步线程落库（无线程上下文），改为业务侧 Handler 手动注入 tenant_id
            // （DbOperationLogHandler / 登录 Service / DbExceptionLogHandler / DbDataChangeRecordHandler）
            "sys_login_log",
            "sys_oper_log",
            "sys_error_log",
            "sys_data_change_record"
    ));

    @Override
    public Expression getTenantId() {
        return new StringValue(TenantContextHolder.get());
    }

    @Override
    public String getTenantIdColumn() {
        return TENANT_COLUMN;
    }

    @Override
    public boolean ignoreTable(String tableName) {
        // 平台超级管理员：整条 SQL 不注入 tenant_id（标记由 TenantContextFilter 每请求预计算）
        if (TenantContextHolder.isSkipTenant()) {
            return true;
        }
        // 未设置租户上下文时放行（定时任务 / 启动期 / 系统级写入）
        if (!TenantContextHolder.isSet()) {
            return true;
        }
        return tableName == null || IGNORE_TABLES.contains(tableName.toLowerCase());
    }
}
