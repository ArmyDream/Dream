package com.dream.standalone.system.menu.service;

import com.dream.common.core.vo.sys.MenuButtonVo;
import com.dream.common.core.vo.sys.MenuVo;
import com.dream.common.data.service.CommonService;
import com.dream.standalone.system.menu.entity.SysMenu;

import java.util.List;

/**
 * 菜单 Service。
 *
 * @author dream
 */
public interface SysMenuService extends CommonService<SysMenu> {

    /**
     * 查询指定角色可见的菜单（仅 menu_type 为目录/菜单，不含按钮）。
     *
     * @param roleId 角色 ID
     * @return 菜单列表（扁平）
     */
    List<SysMenu> listByRole(String roleId);

    /**
     * 查询指定用户的全部菜单列表（多角色合并去重后返回）。
     *
     * @param userId 用户 ID
     * @return 菜单列表（扁平）
     */
    List<SysMenu> listByUserId(String userId);

    /**
     * 查询指定用户的全部权限标识字符串（去重）。
     *
     * @param userId 用户 ID
     * @return 权限标识列表
     */
    List<String> listPermsByUserId(String userId);

    /**
     * 将菜单列表组装为树形结构（仅菜单 + 目录，过滤按钮）。
     *
     * @param menus 菜单列表（扁平，已按 parent_id + sort_no 排序）
     * @return 菜单树
     */
    List<MenuVo> buildTree(List<SysMenu> menus);

    /**
     * 按页面标识（page_key）查询可渲染按钮，并按当前用户权限过滤。
     *
     * <p>只返回 {@code click} 非空的按钮（纯权限标识不渲染）；
     * 超级管理员 / 管理员返回全部，普通用户仅返回已授权的按钮（perms 为空视为无需权限）。</p>
     *
     * @param pageKey 页面标识（如 {@code sys:user}）
     * @return 按钮列表，无数据返回空列表
     */
    List<MenuButtonVo> listButtonsByPageKey(String pageKey);
}
