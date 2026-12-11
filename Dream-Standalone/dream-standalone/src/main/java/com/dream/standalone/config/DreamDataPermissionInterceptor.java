package com.dream.standalone.config;

import com.baomidou.mybatisplus.extension.plugins.inner.DataPermissionInterceptor;
import com.dream.common.core.enums.DataScope;
import com.dream.common.core.vo.sys.UserProfileVo;
import com.dream.common.security.utils.SecurityUtils;
import com.dream.standalone.system.user.service.impl.SysUserServiceImpl;
import lombok.extern.slf4j.Slf4j;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;
import net.sf.jsqlparser.expression.StringValue;
import net.sf.jsqlparser.expression.operators.relational.EqualsTo;
import net.sf.jsqlparser.expression.operators.relational.ExpressionList;
import net.sf.jsqlparser.expression.operators.relational.InExpression;
import net.sf.jsqlparser.schema.Column;
import net.sf.jsqlparser.schema.Table;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * 数据权限范围拦截器：MyBatis-Plus 官方多表改写器 + 本项目的范围映射规则。
 * <p>
 * 只覆写 {@link #buildTableExpression(Table, Expression, String)} 这一个「每张基础表回调一次」的钩子，
 * SQL 解析、递归进派生表 / 子查询 / JOIN、以及把条件 AND 进当前 WHERE 都由 MP 基类完成。
 * 自写的 {@code StatementHandler} 级实现在 FROM 是子查询时直接跳过，分页一旦把语句包成
 * 嵌套子查询（Oracle 方言、COUNT 低层包装）就不再注入，故改用官方实现。
 * </p>
 *
 * <h3>表过滤范围（白名单）</h3>
 * <ul>
 *   <li>{@link #DATA_SCOPE_TABLES} —— 有 {@code dept_id} 字段的业务表（仅这些表参与数据权限过滤）。</li>
 *   <li>其他表（sys_role / sys_post / sys_menu 等）返回 {@code null}，即本表不注入。</li>
 * </ul>
 *
 * <h3>数据范围 → SQL 条件映射</h3>
 * <pre>
 *   ALL             → 不注入（全部数据，超管用）
 *   CUSTOM          → 不注入（未实现，暂按不限制处理）
 *   DEPT_AND_CHILD  → 追加 user.dept_id IN (当前部门 + 所有子部门)
 *   DEPT            → 追加 user.dept_id = 当前部门
 *   ORG             → 追加 user.dept_id = 所属机构（最近的 dept_type='0' 祖先节点）
 *   ORG_AND_CHILD   → 追加 user.dept_id IN (所属机构子树所有节点)
 *   SELF            → sys_user 用 user.id = 当前用户；其他表用 create_by = 当前用户
 *   (其他未实现枚举) → 不注入（保留字典项，选中时不按空结果处理）
 * </pre>
 * <p>
 * 平台超管通过 {@code skipTenant} 同时跳过租户与数据权限；租户管理员显式不注入数据范围，
 * 但仍保留租户隔离。已实现范围所需的 deptId / orgId / userId 缺失时注入 {@code 1 = 0}。
 * </p>
 *
 * <h3>多角色权限合并规则</h3>
 * <p>当用户有多个角色时，取<b>最宽</b>的数据范围（优先级 ALL &gt; CUSTOM &gt; DEPT_AND_CHILD &gt; DEPT &gt; SELF）。</p>
 *
 * <h3>依赖</h3>
 * <ul>
 *   <li>{@link UserProfileVo} —— 已由 {@code StpInterfaceImpl} 存入 Sa-Token 会话缓存</li>
 *   <li>{@link TenantContextHolder} —— 已在 TenantContextFilter 中初始化</li>
 *   <li>{@link DataScope} —— dream-common-core 公共枚举</li>
 * </ul>
 *
 * @author dream
 * @see DataScope
 */
@Slf4j
public class DreamDataPermissionInterceptor extends DataPermissionInterceptor {

    /**
     * 需要数据权限过滤的表（有 dept_id / create_by 字段）。
     * <p>其他表（sys_role / sys_post / sys_menu / sys_dept / 关联表）跳过。</p>
     */
    private static final Set<String> DATA_SCOPE_TABLES = new HashSet<>(Arrays.asList(
            "sys_user"
    ));

    /**
     * 按语句放行的白名单（完整 mappedStatementId）。
     * <p>
     * 这些是「按 ID 批量取名称」的字典翻译专用只读语句：主查询已经过数据权限过滤，
     * 翻译子查询若再叠加部门/本人条件，会把本页其它创建人的名称滤掉——同一份数据
     * 在不同账号下将显示不一致（部门范围用户查不到同事昵称，超管却查得到）。
     * 因此放行；租户隔离不受影响，仍由 TenantLineInnerInterceptor 注入。
     * </p>
     */
    private static final Set<String> DATA_SCOPE_IGNORE_STATEMENTS = new HashSet<>(Arrays.asList(
            "com.dream.standalone.system.user.mapper.SysUserMapper.selectAttrsByIds"
    ));

    /**
     * MP 对查询块里的每张基础表回调一次。
     * <p>
     * 返回 {@code null} 表示本表不注入；返回表达式则由被告知的基类 AND 到该查询块 WHERE 上。
     * 不能把入参 {@code where} 原样返回，否则已有条件会被重复拼一遍。
     * </p>
     *
     * @param table             当前表（含别名）
     * @param where             该查询块已有的 WHERE（本实现不改动它，只返回新增条件）
     * @param mappedStatementId Mapper 语句 id，用于将来按语句放行
     * @return 需要追加的条件，或 {@code null}
     */
    @Override
    public Expression buildTableExpression(Table table, Expression where, String mappedStatementId) {
        // 平台超管已跳过租户隔离，数据权限链也不应再注入部门条件，否则「绕过了租户却查不到数据」
        if (TenantContextHolder.isSkipTenant()) {
            return null;
        }
        // 租户管理员特殊：当前租户全量数据，不注入数据范围条件；租户隔离仍由 TenantLineInnerInterceptor 负责
        if (SecurityUtils.isTenantAdmin()) {
            return null;
        }
        // 按语句放行：名称翻译专用只读查询不叠加数据权限（主查询已过滤，见白名单注释）
        if (mappedStatementId != null && DATA_SCOPE_IGNORE_STATEMENTS.contains(mappedStatementId)) {
            return null;
        }
        if (table == null || !DATA_SCOPE_TABLES.contains(table.getName().toLowerCase())) {
            return null;
        }
        DataScopeContext ctx = resolveDataScopeContext();
        // 拿不到档案（未登录 / 内部任务）时保持原语义：不注入
        if (ctx == null) {
            return null;
        }
        // ALL（全部数据）无需过滤
        if (DataScope.ALL.getValue().equals(ctx.dataScopeValue)
                || "1".equals(ctx.dataScopeValue)) { // 兼容历史数字值
            return null;
        }
        Expression condition = buildDataScopeCondition(table, ctx);
        if (log.isDebugEnabled()) {
            log.debug("[DataScope] {} 注入 | scope={} | condition={}", table.getName(), ctx.dataScopeValue, condition);
        }
        return condition;
    }

    /**
     * 解析当前用户的数据权限上下文。
     * <p>
     * 档案（dept / ancestors / userId）读用户缓存，预计算上下文（dataScope / childDeptIds /
     * orgId / orgChildDeptIds）由 {@link SysUserServiceImpl#buildProfile} 登录时计算并写入登录档案缓存。
     * dataScope 直接读登录档案，避免 Sa Session 旧值在角色变更后继续生效；
     * 全程只读缓存，不触发 SQL → 再次经过拦截器形成死循环。
     * </p>
     */
    private DataScopeContext resolveDataScopeContext() {
        try {
            UserProfileVo vo = SecurityUtils.getLoginUserQuietly();
            if (vo == null) {
                return null;
            }

            DataScopeContext ctx = new DataScopeContext();
            // 登录档案由 buildProfile 按当前角色重建，Sa Session 的 dataScope 可能还是旧值
            String scope = vo.getDataScope();
            ctx.dataScopeValue = scope != null ? scope : DataScope.SELF.getValue();
            ctx.deptId = vo.getDept() != null ? vo.getDept().getId() : null;
            ctx.userId = vo.getUserId();
            ctx.deptAncestors = vo.getDept() != null ? vo.getDept().getAncestors() : null;
            ctx.childDeptIds = SecurityUtils.getChildDeptIds();
            ctx.orgId = SecurityUtils.getOrgId();
            ctx.orgChildDeptIds = SecurityUtils.getOrgChildDeptIds();
            return ctx;
        } catch (Exception e) {
            log.warn("[DataScope] 解析用户档案失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 根据 dataScope 枚举值构建 WHERE 条件。
     * <p>
     * 已实现范围所需的 deptId/orgId/userId 缺失时 <b>fail-closed</b>，返回恒假条件；
     * 字典里保留但本类未实现的范围（CUSTOM、DEPT_AND_PARENT 等）返回 {@code null}，
     * 即不注入数据范围条件，避免用户选中后查询直接为空。
     * </p>
     */
    private Expression buildDataScopeCondition(Table table, DataScopeContext ctx) {
        String tableAlias = table.getAlias() != null ? table.getAlias().getName() : table.getName();
        switch (ctx.dataScopeValue) {
            case "DEPT":
                // dept_id = 当前部门
                if (ctx.deptId == null) return denyAll("DEPT 但当前用户无部门");
                return new EqualsTo(new Column(tableAlias + ".dept_id"), new StringValue(ctx.deptId));
            case "DEPT_AND_CHILD":
                // dept_id IN (当前部门 + 所有子部门) —— 列表在 buildProfile 里预计算存 StpUtil 会话
                if (ctx.childDeptIds != null && !ctx.childDeptIds.isEmpty()) {
                    return buildDeptIdIn(tableAlias, ctx.childDeptIds);
                }
                // 兜底：无预计算数据但有当前部门ID时降级为 dept_id = 当前部门
                if (ctx.deptId == null) return denyAll("DEPT_AND_CHILD 但无部门及子部门数据");
                return new EqualsTo(new Column(tableAlias + ".dept_id"), new StringValue(ctx.deptId));
            case "ORG":
                // dept_id = 所属机构节点（仅机构自身这一层的数据）
                if (ctx.orgId == null) return denyAll("ORG 但当前用户无所属机构");
                return new EqualsTo(new Column(tableAlias + ".dept_id"), new StringValue(ctx.orgId));
            case "ORG_AND_CHILD":
                // dept_id IN (所属机构子树所有节点) —— 列表在 buildProfile 里预计算存 StpUtil 会话
                if (ctx.orgChildDeptIds != null && !ctx.orgChildDeptIds.isEmpty()) {
                    return buildDeptIdIn(tableAlias, ctx.orgChildDeptIds);
                }
                // 兜底：无预计算数据但有机构ID时降级为 dept_id = 所属机构
                if (ctx.orgId == null) return denyAll("ORG_AND_CHILD 但无机构及子机构数据");
                return new EqualsTo(new Column(tableAlias + ".dept_id"), new StringValue(ctx.orgId));
            case "SELF":
                // 用户表的「本人」就是该账号本身；历史数据 create_by 多为空，不能用创建人判断
                if (ctx.userId == null) return denyAll("SELF 但当前无登录用户 ID");
                if ("sys_user".equals(table.getName().toLowerCase())) {
                    return new EqualsTo(new Column(tableAlias + ".id"), new StringValue(ctx.userId));
                }
                return new EqualsTo(new Column(tableAlias + ".create_by"), new StringValue(ctx.userId));
            default:
                // CUSTOM、DEPT_AND_PARENT 等字典项保留但本类未实现：不注入条件，按不限制处理
                log.warn("[DataScope] 未实现的数据范围 {}，本次查询不注入数据权限条件", ctx.dataScopeValue);
                return null;
        }
    }

    /** 恒假条件：让命中本表的数据权限查询返回空集，而不是放行全表。 */
    private Expression denyAll(String reason) {
        log.warn("[DataScope] {}，按空结果处理", reason);
        return new EqualsTo(new Column("1"), new LongValue(0));
    }

    /** 构建 {@code tableAlias.dept_id IN (...)} 条件（idList 必须非空）。 */
    private Expression buildDeptIdIn(String tableAlias, java.util.List<String> idList) {
        ExpressionList<Expression> exprList = new ExpressionList<>();
        for (String id : idList) {
            exprList.addExpression(new StringValue(id));
        }
        InExpression inExpr = new InExpression();
        inExpr.setLeftExpression(new Column(tableAlias + ".dept_id"));
        inExpr.setRightExpression(exprList);
        return inExpr;
    }

    /** 数据权限上下文（内部传递）。 */
    private static class DataScopeContext {
        String dataScopeValue;   // ALL / CUSTOM / ORG_AND_CHILD / ORG / DEPT_AND_CHILD / DEPT / SELF
        String deptId;           // 当前用户所属部门
        String deptAncestors;    // 当前部门祖先链（如 "0,100,200"）
        String userId;           // 当前登录用户 ID
        String orgId;            // 所属机构 ID（最近的 dept_type='0' 祖先节点）
        java.util.List<String> childDeptIds;    // 预计算子部门 ID 列表（DEPT_AND_CHILD 专用）
        java.util.List<String> orgChildDeptIds; // 预计算机构子树 ID 列表（ORG_AND_CHILD 专用）
    }
}
