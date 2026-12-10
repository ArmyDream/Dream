package com.dream.common.security.provider;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.stp.StpInterface;
import cn.dev33.satoken.stp.StpUtil;
import com.dream.common.core.constant.Security;
import com.dream.common.core.vo.sys.RoleVo;
import com.dream.common.core.vo.sys.UserProfileVo;
import com.dream.common.framework.cache.CachesUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Sa-Token 权限/角色数据提供者。
 * <p>
 * 从 {@link CachesUtils} 读取 {@link UserProfileVo}（key =
 * {@link Security#CACHE_PREFIX_USER} + userId），提取权限标识列表与角色编码列表。
 * </p>
 * <p>
 * Sa-Token 在调用 {@link StpUtil#checkPermission(String)} /
 * {@link StpUtil#checkRole(String)} 时回调本实现，因此读缓存而非读库，
 * 避免每次鉴权触发数据库查询；缓存由 {@link com.dream.common.security.utils.SecurityUtils#login}
 * 在登录时写入。缓存缺失时通过 {@link LoginUserProvider} 回源重建并回填，
 * 避免集群下 Redis 清库 / 抖动导致「token 仍有效但全站鉴权失败」。
 * </p>
 * <p>
 * 由 {@link com.dream.common.security.config.SecurityAutoConfiguration} 通过 {@code @Import}
 * 注册，不标注 {@code @Component}，避免与组件扫描形成双重注册。
 * </p>
 *
 * @author dream
 * @since 2026-09-03
 */
@Slf4j
@ConditionalOnClass(name = "cn.dev33.satoken.stp.StpInterface")
@ConditionalOnMissingBean(StpInterface.class)
@ConditionalOnProperty(prefix = "dream.security", name = "enabled", havingValue = "true", matchIfMissing = true)
public class StpInterfaceImpl implements StpInterface {

    /** 回源失败后的防抖窗口（秒），避免缓存缺失时每次鉴权都打一次库 */
    private static final long MISS_DEBOUNCE_SECONDS = 10L;

    /** 回源重入保护：重建档案过程里若又触发鉴权，直接按空权限返回，避免递归查库 */
    private static final ThreadLocal<Boolean> RELOADING = new ThreadLocal<>();

    /** 档案回源实现（可选，由业务模块注册；未注册时保持旧的空权限语义） */
    private final ObjectProvider<LoginUserProvider> loginUserProviders;

    /** 兼容手动实例化 / 无回源实现的场景 */
    public StpInterfaceImpl() {
        this(null);
    }

    @Autowired
    public StpInterfaceImpl(ObjectProvider<LoginUserProvider> loginUserProviders) {
        this.loginUserProviders = loginUserProviders;
    }

    /**
     * 返回一个账号所拥有的权限码集合。
     *
     * @param loginId   账号ID
     * @param loginType 账号类型
     * @return 权限码列表，无数据返回空列表
     */
    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        if (loginId == null) {
            return Collections.emptyList();
        }
        UserProfileVo loginUser = loadLoginUser(loginId.toString());
        if (loginUser == null) {
            return Collections.emptyList();
        }
        List<String> permissions = loginUser.getPermissions();
        return permissions == null ? Collections.emptyList() : permissions;
    }

    /**
     * 返回一个账号所拥有的角色标识集合（权限与角色可分开校验）。
     *
     * @param loginId   账号ID
     * @param loginType 账号类型
     * @return 角色编码列表，无数据返回空列表
     */
    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        if (loginId == null) {
            return Collections.emptyList();
        }
        UserProfileVo loginUser = loadLoginUser(loginId.toString());
        if (loginUser == null) {
            return Collections.emptyList();
        }
        List<RoleVo> roles = loginUser.getRoles();
        if (roles == null || roles.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> roleCodes = new ArrayList<>(roles.size());
        for (RoleVo role : roles) {
            if (role != null && role.getRoleCode() != null) {
                roleCodes.add(role.getRoleCode());
            }
        }
        return roleCodes;
    }

    /**
     * 从缓存加载用户档案。
     * <p>
     * 缓存未命中时交给 {@link #onCacheMiss(String)} 处理；缓存读取异常时返回 {@code null}，
     * 由调用方降级为空权限/角色列表（即鉴权不通过），不阻断鉴权流程。
     * </p>
     *
     * @param userId 用户ID
     * @return UserProfileVo，缓存不存在或异常返回 {@code null}
     */
    private UserProfileVo loadLoginUser(String userId) {
        try {
            UserProfileVo profile = CachesUtils.get(Security.CACHE_PREFIX_USER + userId);
            if (profile == null) {
                return onCacheMiss(userId);
            }
            return profile;
        } catch (Exception e) {
            log.warn("[StpInterface] 从缓存加载用户失败 | userId={} | err={}", userId, e.getMessage());
            return null;
        }
    }

    /**
     * 用户档案缓存缺失时从业务侧回源重建，并回填缓存。
     * <p>
     * 三层保护：{@link #RELOADING} 防重入、共享缓存的原子 miss 占位防回源风暴、
     * 回写缓存让后续鉴权重新命中。业务未注册 {@link LoginUserProvider} 时保持
     * 原有的「空权限/空角色」语义，不改变任何行为。
     * </p>
     *
     * @param userId 用户ID
     * @return 重建后的用户档案；返回 {@code null} 表示按空权限/角色处理
     */
    protected UserProfileVo onCacheMiss(String userId) {
        if (Boolean.TRUE.equals(RELOADING.get())) {
            return null;
        }
        // getIfUnique：业务方注册了多个实现且没有 @Primary 时，退回空权限而不是抛异常打断鉴权
        LoginUserProvider provider = loginUserProviders != null ? loginUserProviders.getIfUnique() : null;
        if (provider == null) {
            log.warn("[StpInterface] 用户档案缓存缺失且未注册 LoginUserProvider，本次按空权限处理 | userId={}", userId);
            return null;
        }
        String cacheKey = Security.CACHE_PREFIX_USER + userId;
        String missKey = cacheKey + ":miss";
        // 原子占位：并发下只有一个线程回源，其它线程本轮直接按空权限返回（fail-closed）
        if (!CachesUtils.setIfAbsent(missKey, "1", MISS_DEBOUNCE_SECONDS, TimeUnit.SECONDS)) {
            return null;
        }
        RELOADING.set(Boolean.TRUE);
        try {
            UserProfileVo profile = provider.load(userId);
            if (profile == null) {
                // 占位保留到自然过期，避免同一用户反复打库
                return null;
            }
            CachesUtils.set(cacheKey, profile, resolveCacheTimeout(), TimeUnit.SECONDS);
            CachesUtils.delete(missKey);
            log.info("[StpInterface] 用户档案已从业务侧重建并回填缓存 | userId={}", userId);
            return profile;
        } catch (Exception e) {
            log.warn("[StpInterface] 用户档案回源失败，{} 秒内不再重试 | userId={} | err={}",
                    MISS_DEBOUNCE_SECONDS, userId, e.getMessage());
            return null;
        } finally {
            RELOADING.remove();
        }
    }

    /**
     * 回填缓存的 TTL 优先跟随当前 token 剩余有效期，避免「token 快过期、档案却缓存 30 天」；
     * 无 token 上下文时回退 sa-token 全局配置，永久 token 用 {@link Integer#MAX_VALUE} 秒近似。
     */
    private static long resolveCacheTimeout() {
        try {
            long tokenTimeout = StpUtil.getTokenTimeout();
            if (tokenTimeout > 0) {
                return tokenTimeout;
            }
        } catch (Exception ignored) {
            // 无 Sa-Token 上下文（内部任务 / 单测），走全局配置
        }
        try {
            long config = SaManager.getConfig().getTimeout();
            return config > 0 ? config : Integer.MAX_VALUE;
        } catch (Exception e) {
            return 2592000L;
        }
    }
}
