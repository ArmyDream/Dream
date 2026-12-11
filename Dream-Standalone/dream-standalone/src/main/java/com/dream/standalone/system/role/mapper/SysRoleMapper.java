package com.dream.standalone.system.role.mapper;

import com.dream.common.data.mapper.CommonMapper;
import com.dream.standalone.system.role.entity.SysRole;
import com.dream.standalone.system.role.entity.SysRoleMenu;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;

/**
 * 角色 Mapper。
 *
 * @author dream
 */
@Mapper
public interface SysRoleMapper extends CommonMapper<SysRole> {

    /**
     * 根据角色编码查询角色。
     * <p>不用 {@code LIMIT 1} 方言：命中多行时由调用方取首行。</p>
     *
     * @param roleCode 角色编码
     * @return 命中的角色
     */
    List<SysRole> selectByRoleCode(@Param("roleCode") String roleCode);

    /**
     * 查询指定角色拥有的全部菜单 ID（JOIN sys_role 传递租户隔离）。
     *
     * @param roleId 角色 ID
     * @return 菜单 ID 列表
     */
    List<String> selectMenuIdsByRoleId(@Param("roleId") String roleId);

    /**
     * 查询指定用户拥有的全部角色（含菜单数量统计）。
     *
     * @param userId 用户 ID
     * @return 角色列表
     */
    List<SysRole> selectRolesByUserId(@Param("userId") String userId);

    /**
     * 在给定用户中筛出拥有指定角色编码的用户 ID。
     *
     * @param userIds  用户 ID 集合
     * @param roleCode 角色编码（如 super_admin）
     * @return 命中用户 ID
     */
    List<String> selectUserIdsByRoleCode(@Param("userIds") Collection<String> userIds,
                                         @Param("roleCode") String roleCode);

    /**
     * 统计角色已分配的用户数（用于判断角色是否已投入业务使用）。
     *
     * @param roleId 角色 ID
     * @return 关联用户数
     */
    int countUsersByRoleId(@Param("roleId") String roleId);

    /**
     * 批量给角色分配菜单权限（tenant_id 由 Service 层确保 roleId 属于当前租户）。
     *
     * @param roleId  角色 ID
     * @param menuIds 菜单 ID 列表
     */
    void insertRoleMenus(@Param("roleId") String roleId, @Param("menuIds") List<String> menuIds);

    /**
     * 删除角色的全部菜单关联（用 tenantId 防跨租户误删）。
     *
     * @param roleId  角色 ID
     * @param tenantId 当前租户 ID
     */
    void deleteRoleMenus(@Param("roleId") String roleId, @Param("tenantId") String tenantId);

    /**
     * 给角色批量追加用户授权。
     *
     * @param roleId  角色 ID
     * @param userIds 用户 ID 列表
     */
    void insertRoleUsers(@Param("roleId") String roleId, @Param("userIds") List<String> userIds);

    /**
     * 批量取消角色的用户授权。
     *
     * @param roleId  角色 ID
     * @param userIds 用户 ID 列表
     */
    void deleteRoleUsers(@Param("roleId") String roleId, @Param("userIds") List<String> userIds);

    /**
     * 查询全部角色-菜单关联（用于缓存刷新）。
     */
    List<SysRoleMenu> selectAllRoleMenus();
}
