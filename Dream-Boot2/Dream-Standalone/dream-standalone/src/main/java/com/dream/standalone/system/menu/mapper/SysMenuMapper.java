package com.dream.standalone.system.menu.mapper;

import com.dream.common.data.mapper.CommonMapper;
import com.dream.standalone.system.menu.entity.SysMenu;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 菜单 Mapper。
 *
 * @author dream
 */
@Mapper
public interface SysMenuMapper extends CommonMapper<SysMenu> {

    /**
     * 查询指定角色拥有的全部菜单（目录 + 菜单 + 按钮）。
     *
     * @param roleId 角色 ID
     * @return 菜单列表
     */
    List<SysMenu> selectByRoleId(@Param("roleId") String roleId);

    /**
     * 查询指定角色拥有的全部权限标识字符串（menu_type=F 且 perms 非空）。
     *
     * @param roleIds 角色 ID 列表
     * @return 权限标识列表
     */
    List<String> selectPermsByRoleIds(@Param("roleIds") List<String> roleIds);

    /**
     * 查询全部菜单树（无关联过滤）。
     *
     * @return 菜单列表
     */
    List<SysMenu> selectAllEnabled();

    /**
     * 按页面标识查询可渲染按钮（menu_type=F 且 click 非空，通过 parent_id 关联 C 类菜单）。
     *
     * @param pageKey 页面标识（如 sys:user）
     * @return 按钮列表（按 sort_no 升序）
     */
    List<SysMenu> selectButtonsByPageKey(@Param("pageKey") String pageKey);
}
