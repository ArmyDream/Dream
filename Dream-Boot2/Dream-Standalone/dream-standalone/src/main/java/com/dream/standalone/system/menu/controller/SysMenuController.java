package com.dream.standalone.system.menu.controller;

import com.dream.common.security.utils.SecurityUtils;
import com.dream.common.core.config.ControllerConfig;
import com.dream.common.core.utils.R;
import com.dream.common.core.vo.sys.MenuButtonVo;
import com.dream.common.core.vo.sys.MenuVo;
import com.dream.common.data.controller.CommonController;
import com.dream.standalone.system.menu.entity.SysMenu;
import com.dream.standalone.system.menu.mapper.SysMenuMapper;
import com.dream.standalone.system.menu.service.SysMenuService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 菜单/按钮/权限管理。
 * <p>
 * sys_menu 是全局表，DreamTenantLineHandler 完全跳过；
 * 通用 CRUD 由父类 {@link CommonController} 提供；
 * 业务特有：按角色查询菜单 / 按角色查权限标识 / 当前用户权限列表。
 * </p>
 *
 * @author dream
 */
@RestController
@RequestMapping("/system/menu")
public class SysMenuController extends CommonController<SysMenuService, SysMenu> {

    private final SysMenuMapper menuMapper;

    public SysMenuController(SysMenuService baseService, SysMenuMapper menuMapper) {
        super(baseService);
        this.menuMapper = menuMapper;
    }

    @Override
    protected ControllerConfig getControllerConfig() {
        return new ControllerConfig("sys:menu", "菜单管理", true);
    }

    // ==================== 业务特有接口 ====================

    /** 根据角色 ID 查询已分配菜单（JOIN sys_role 传租户隔离） */
    @PostMapping("/listByRole")
    public R<List<SysMenu>> listByRole(@RequestBody SysMenu query) {
        requireBody(query);
        return R.ok(menuMapper.selectByRoleId(query.getRoleId()));
    }

    /** 根据角色列表查询权限标识（按钮 type=2） */
    @PostMapping("/listPermsByRoles")
    public R<List<String>> listPermsByRoles(@RequestBody SysMenu query) {
        requireBody(query);
        return R.ok(menuMapper.selectPermsByRoleIds(query.getRoleIds()));
    }

    /** 当前登录用户的权限标识（按钮 type=2，前端按钮权限渲染用） */
    @GetMapping("/listPerms")
    public R<List<String>> listPerms() {
        String userId = SecurityUtils.getUserId();
        return R.ok(baseService.listPermsByUserId(userId));
    }

    /** 当前登录用户的菜单树（目录/菜单，过滤按钮，供前端动态路由与侧边栏使用） */
    @GetMapping("/listUserMenus")
    public R<List<MenuVo>> listUserMenus() {
        String userId = SecurityUtils.getUserId();
        return R.ok(baseService.buildTree(baseService.listByUserId(userId)));
    }

    /**
     * 按页面标识查询可渲染按钮（已按当前用户权限过滤）。
     *
     * <p>前端页面头部工具栏与列表操作列共用此接口：按 {@code buttonPosition}
     * 自行分组（list=操作列、head=页面头部、both=两者）。
     * 仅返回 {@code click} 非空的按钮，纯权限标识不会下发。</p>
     *
     * @param query 请求实体（body 中携带 pageKey，如 sys:user）
     * @return 按钮列表（平铺，按 sort_no 升序）
     */
    @PostMapping("/buttons")
    public R<List<MenuButtonVo>> buttons(@RequestBody SysMenu query) {
        requireBody(query);
        return R.ok(baseService.listButtonsByPageKey(query.getPageKey()));
    }
}
