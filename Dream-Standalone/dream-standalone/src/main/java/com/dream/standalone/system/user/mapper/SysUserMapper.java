package com.dream.standalone.system.user.mapper;

import com.dream.common.data.mapper.CommonMapper;
import com.dream.standalone.system.user.entity.SysUser;
import com.dream.standalone.system.user.entity.SysUserRole;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;

/**
 * 用户 Mapper。
 *
 * @author dream
 */
@Mapper
public interface SysUserMapper extends CommonMapper<SysUser> {

    /**
     * 根据登录账号查询用户（含已逻辑删除，用于校验账号存在性）。
     * <p>
     * 不用 {@code LIMIT 1} 方言：唯一键是 {@code (tenant_id, account)}，而登录时租户上下文
     * 尚未建立、SQL 不会被注入 tenant_id 条件，同名跨租户命中多行属正常情况，
     * 由调用方取首行（语义与原 {@code LIMIT 1} 一致）。
     * </p>
     *
     * @param account 登录账号
     * @return 命中的用户（可为空列表）
     */
    List<SysUser> selectByAccount(@Param("account") String account);

    /**
     * 根据手机号查询用户。
     * <p>phone 上只有普通索引 {@code idx_phone}，可能多行，由调用方取首行。</p>
     *
     * @param phone 手机号
     * @return 命中的用户
     */
    List<SysUser> selectByPhone(@Param("phone") String phone);

    /**
     * 查询指定用户所属的全部角色 ID（JOIN sys_user 传递租户隔离）。
     *
     * @param userId 用户 ID
     * @return 角色 ID 列表
     */
    List<String> selectRoleIdsByUserId(@Param("userId") String userId);

    /**
     * 批量给用户分配角色（tenant_id 由 Service 层确保 userId 属于当前租户）。
     *
     * @param userId  用户 ID
     * @param roleIds 角色 ID 列表
     */
    void insertUserRoles(@Param("userId") String userId, @Param("roleIds") List<String> roleIds);

    /**
     * 删除用户的全部角色关联（用 tenantId 防跨租户误删）。
     *
     * @param userId  用户 ID
     * @param tenantId 当前租户 ID
     */
    void deleteUserRoles(@Param("userId") String userId, @Param("tenantId") String tenantId);

    /**
     * 查询用户的全部角色-关联记录（用于批量清理）。
     */
    List<SysUserRole> selectAllUserRoles();

    /**
     * 按用户 ID 批量查询展示属性包（白名单列：id / account / user_name / real_name / phone / avatar / dept_id）。
     * <p>
     * 供业务字典源（{@code DictTypes.AUDIT_USER}）按本批出现的 ID 一次取回多个属性
     * （{@code WHERE id IN (...)}），不是全量加载、也不带出 password / salt；
     * <b>含已逻辑删除用户</b>——历史数据的创建人仍要能显示名称。
     * 数据权限按语句白名单放行（见 DreamDataPermissionInterceptor），
     * 租户隔离仍由 TenantLineInnerInterceptor 注入，不会跨租户。
     * </p>
     *
     * @param ids 用户 ID 集合（须非空）
     * @return 命中的用户（只含白名单列，其余字段为 null）
     */
    List<SysUser> selectAttrsByIds(@Param("ids") Collection<String> ids);

    /**
     * 查询角色已授权的用户（JOIN sys_user 传递租户隔离）。
     *
     * @param roleId 角色 ID
     * @return 用户列表
     */
    List<SysUser> selectUsersByRoleId(@Param("roleId") String roleId);
}
