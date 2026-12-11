package com.dream.common.security.provider;

import com.dream.common.core.vo.sys.UserProfileVo;

/**
 * 登录用户档案回源 SPI。
 * <p>
 * security 模块不能反向依赖业务模块（用户表、角色表都在 Standalone），
 * 因此由业务侧注册本接口的实现，在用户档案缓存缺失时从数据库重建档案。
 * 主要用于集群部署时 Redis 抖动 / 缓存被清理后，token 仍有效却不至于全站鉴权失败。
 * </p>
 * <p>
 * 实现应自行处理异常并返回 {@code null}（表示按空权限处理），
 * 且注意该方法会在鉴权回调里被调用，不要执行重逻辑或再次触发鉴权。
 * </p>
 *
 * @author dream
 */
public interface LoginUserProvider {

    /**
     * 按用户 ID 重建登录档案。
     *
     * @param userId 用户 ID
     * @return 用户档案；不存在或重建失败返回 {@code null}
     */
    UserProfileVo load(String userId);
}
