package com.dream.standalone.config;

import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 插件配置：统一使用官方 {@link MybatisPlusInterceptor} 承载内部拦截器。
 * <h3>注册的内部拦截器（按 {@code addInnerInterceptor} 的顺序生效）</h3>
 * <pre>
 *   ① TenantLineInnerInterceptor      行级多租户隔离，规则见 {@link DreamTenantLineHandler}
 *   ② DreamDataPermissionInterceptor  数据权限范围（dept_id / create_by），基于 {@link com.dream.common.core.enums.DataScope}
 *   ③ PaginationInnerInterceptor      官方分页（COUNT + 方言化 LIMIT）
 * </pre>
 * <h3>顺序不能换</h3>
 * <p>
 * {@code MybatisPlusInterceptor} 拦 {@code Executor.query} 后，按注册顺序把<b>同一条 BoundSql</b>
 * 逐个交给内部拦截器改写。隔离条件必须先落在基础表上，分页才能把「已经隔离的语句」整体包成
 * MySQL 的 {@code LIMIT} 或 Oracle 的三层 {@code ROWNUM} 嵌套。
 * 反过来（分页在前）时，隔离改写看到的 FROM 已经是派生表而不是基础表，条件挂不上去，
 * 分页列表与 total 都会静默跨租户 —— 这也是原先三个自写 {@code StatementHandler} 级拦截器
 * 靠 {@code @Order} 保证「分页在最内层、最后执行」的同一件事，只是官方实现把它收敛到了同一个链里。
 * </p>
 * <p>
 * 分页排在最后还有一个好处：MP 的 COUNT 语句经 {@code executor.query} 重新走一遍这条链，
 * 因此 {@code tenant_id} 与数据权限条件同样会加到 COUNT 上，total 与列表口径天然一致。
 * </p>
 * <h3>分页 / 隔离为什么不再自写</h3>
 * <p>
 * 原自写 {@code PageInterceptor} 只会追加 {@code LIMIT size OFFSET offset}，属 MySQL 专有语法，
 * 换 Oracle / PG / SQLServer 直接语法失败。官方分页按 {@code IDialect} 生成语句，并且这里<b>不指定
 * DbType</b>：{@code PaginationInnerInterceptor.findIDialect} 在 dbType 与 dialect 都为空时，
 * 从连接的 {@code DatabaseMetaData#getURL()} 反推数据库类型再取方言，所以换数据源（含 Oracle）
 * 不需要改这段配置，只要驱动与 URL 正确。
 * </p>
 * <h3>依赖模块</h3>
 * <p>
 * 官方内部拦截器自 MP 3.5.9 起从 {@code mybatis-plus-extension} 拆到 {@code mybatis-plus-jsqlparser}，
 * 常规版依赖 jsqlparser 5.2 且按 Java 11 编译（class major 55），本项目 java.version=1.8 加载会抛
 * {@code UnsupportedClassVersionError}；因此 pom 里取 {@code mybatis-plus-jsqlparser-4.9} 变体
 * （class major 52 + jsqlparser 4.9），见 {@code Dream/pom.xml} 的 dependencyManagement。
 * </p>
 * <h3>SQL 不写数据库方言（约定）</h3>
 * <p>
 * Mapper XML 里不出现 {@code LIMIT}、{@code CONCAT} 等单方言写法：取一条用 List 返回 + Service 取首行，
 * LIKE 匹配串在 Java 侧拼好后作参数绑定；分页统一交给官方
 * {@code PaginationInnerInterceptor} 按方言生成。
 * </p>
 * <h3>切到 Oracle 前仍需单独处理（与 SQL 无关）</h3>
 * <ul>
 *   <li>{@code dbsql/schema.sql} 是 MySQL DDL（18 张表都带 {@code ENGINE=InnoDB} 与表/列
 *       {@code COMMENT}），换库需各自的脚本；主键用 MP 雪花 ID，无 {@code AUTO_INCREMENT}、不依赖序列。</li>
 *   <li>{@code application.yml} 的 {@code validation-query: SELECT 1 FROM DUAL} 保持原样：
 *       MySQL 与 Oracle 都接受这条，属双方言可用而非方言绑定。</li>
 * </ul>
 *
 * @author dream
 */
@Configuration
@MapperScan(basePackages = "com.dream.standalone.**.mapper")
public class MybatisPlusConfig {

    /**
     * 官方插件链：多租户 → 数据权限 → 分页。
     * <p>
     * {@code PaginationInnerInterceptor} 用无参构造，不锁死数据库方言。
     * </p>
     */
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        interceptor.addInnerInterceptor(new TenantLineInnerInterceptor(new DreamTenantLineHandler()));
        interceptor.addInnerInterceptor(new DreamDataPermissionInterceptor());
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor());
        return interceptor;
    }
}
