package com.dream.standalone.system.user.provider;

import com.dream.common.core.vo.sys.UserProfileVo;
import com.dream.common.security.provider.LoginUserProvider;
import com.dream.standalone.system.user.entity.SysUser;
import com.dream.standalone.system.user.service.SysUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 登录档案回源实现（security SPI → 业务库）。
 * <p>
 * 缓存里的用户档案被清理 / 过期时，由 {@code StpInterfaceImpl} 回调本实现重建。
 * 业务侧若有多个 {@link LoginUserProvider} 实现，请用 {@code @Primary} 指定唯一入口。
 * </p>
 * <p>
 * 注意：{@link SysUserService#buildProfile(String)} 会查用户、部门、角色与菜单，
 * 这里把异常收敛成 {@code null}（空权限），绝不把数据库异常抛进鉴权链路。
 * </p>
 *
 * @author dream
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LoginUserProviderImpl implements LoginUserProvider {

    private final SysUserService userService;

    @Override
    public UserProfileVo load(String userId) {
        if (userId == null || userId.isEmpty()) {
            return null;
        }
        try {
            // 已删除 / 停用用户不得通过「缓存回源」重新拿到权限；
            // getById 走逻辑删除与租户/数据权限链，查不到就按空权限处理
            SysUser user = userService.getById(userId);
            if (user == null || "1".equals(user.getStatus())) {
                return null;
            }
            return userService.buildProfile(userId);
        } catch (Exception e) {
            log.warn("[LoginUserProvider] 重建用户档案失败 | userId={} | err={}", userId, e.getMessage());
            return null;
        }
    }
}
