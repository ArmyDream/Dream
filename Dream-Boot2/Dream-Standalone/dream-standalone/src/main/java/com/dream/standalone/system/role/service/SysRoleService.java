package com.dream.standalone.system.role.service;

import com.dream.common.data.service.CommonService;
import com.dream.standalone.system.role.entity.SysRole;
import com.dream.standalone.system.user.entity.SysUser;

import java.util.List;

/**
 * 角色 Service。
 *
 * @author dream
 */
public interface SysRoleService extends CommonService<SysRole> {

    /**
     * 根据角色编码查询角色。
     *
     * @param roleCode 角色编码
     * @return 角色实体
     */
    SysRole getByRoleCode(String roleCode);

    /**
     * 给角色分配菜单权限（先清后加）。
     *
     * @param roleId  角色 ID
     * @param menuIds 菜单 ID 列表
     */
    void assignMenus(String roleId, List<String> menuIds);

    /**
     * 查询指定角色已分配的全部菜单 ID。
     *
     * @param roleId 角色 ID
     * @return 菜单 ID 列表
     */
    List<String> listMenuIdsByRoleId(String roleId);

    /**
     * 查询角色已授权的用户。
     *
     * @param roleId 角色 ID
     * @return 用户列表
     */
    List<SysUser> listUsersByRoleId(String roleId);

    /**
     * 给角色批量追加用户授权。
     *
     * @param roleId  角色 ID
     * @param userIds 用户 ID 列表
     */
    void addUsersToRole(String roleId, List<String> userIds);

    /**
     * 批量取消角色的用户授权。
     *
     * @param roleId  角色 ID
     * @param userIds 用户 ID 列表
     */
    void removeUsersFromRole(String roleId, List<String> userIds);
}
