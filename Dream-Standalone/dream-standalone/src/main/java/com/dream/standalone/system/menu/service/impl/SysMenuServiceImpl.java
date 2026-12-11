package com.dream.standalone.system.menu.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.dream.common.core.enums.ButtonPosition;
import com.dream.common.core.enums.ButtonType;
import com.dream.common.core.enums.MenuType;
import com.dream.common.core.enums.YesNo;
import com.dream.common.core.exception.BusinessException;
import com.dream.common.core.vo.sys.MenuButtonVo;
import com.dream.common.core.vo.sys.MenuVo;
import com.dream.common.security.utils.SecurityUtils;
import com.dream.common.data.provider.MenuButtonProvider;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.dream.common.data.entity.CommonPageQuery;
import com.dream.common.data.service.impl.CommonServiceImpl;
import com.dream.standalone.system.menu.entity.SysMenu;
import com.dream.standalone.system.menu.mapper.SysMenuMapper;
import com.dream.standalone.system.menu.service.SysMenuService;
import com.dream.standalone.system.role.mapper.SysRoleMapper;
import com.dream.standalone.system.user.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 菜单 Service 实现。
 *
 * @author dream
 */
@Service
@RequiredArgsConstructor
public class SysMenuServiceImpl
        extends CommonServiceImpl<SysMenuMapper, SysMenu>
        implements SysMenuService, MenuButtonProvider {

    @Override
    public IPage<SysMenu> findPage(CommonPageQuery<SysMenu> pageQuery) {
        if (pageQuery.getOrderFields() == null || pageQuery.getOrderFields().isEmpty()) {
            pageQuery.addOrder("sort_no", true);
            pageQuery.addOrder("id", true);
        }
        return super.findPage(pageQuery);
    }

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;

    @Override
    public List<SysMenu> listByRole(String roleId) {
        return baseMapper.selectByRoleId(roleId);
    }

    @Override
    public List<SysMenu> listByUserId(String userId) {
        // 超级管理员 / 管理员不看 role_menu：直接下发全部启用菜单（buildTree 会过滤掉 F 按钮）
        if (SecurityUtils.isPrivileged()) {
            return baseMapper.selectAllEnabled();
        }
        List<String> roleIds = userMapper.selectRoleIdsByUserId(userId);
        if (roleIds == null || roleIds.isEmpty()) {
            return new ArrayList<>();
        }
        // 多角色合并去重
        return roleIds.stream()
                .flatMap(rid -> baseMapper.selectByRoleId(rid).stream())
                .collect(Collectors.collectingAndThen(
                        Collectors.toMap(SysMenu::getId, m -> m, (a, b) -> a, LinkedHashMap::new),
                        m -> new ArrayList<>(m.values())));
    }

    @Override
    public List<String> listPermsByUserId(String userId) {
        // 特权角色下发全部按钮标识；缓存取不到档案时退回按角色分配，保持 fail-closed
        if (SecurityUtils.isPrivileged()) {
            return allPerms();
        }
        List<String> roleIds = userMapper.selectRoleIdsByUserId(userId);
        if (roleIds == null || roleIds.isEmpty()) {
            return new ArrayList<>();
        }
        return baseMapper.selectPermsByRoleIds(roleIds);
    }

    /** 全部启用的按钮权限标识（超级管理员 / 管理员用） */
    private List<String> allPerms() {
        return baseMapper.selectAllEnabled().stream()
                .filter(m -> MenuType.F.getValue().equals(m.getMenuType()))
                .map(SysMenu::getPerms)
                .filter(p -> p != null && !p.isEmpty())
                .distinct()
                .collect(Collectors.toList());
    }

    @Override
    public List<MenuVo> buildTree(List<SysMenu> menus) {
        // 按表字段还原层级：menu_type=F 的按钮不进入导航树；M/C 按 sort_no 升序，
        // 保证前端动态路由与侧边栏的排列跟菜单管理里配置的一致。
        List<SysMenu> nodes = (menus == null ? new ArrayList<SysMenu>() : menus).stream()
                .filter(m -> !MenuType.F.getValue().equals(m.getMenuType()))
                .sorted(Comparator.comparing(
                        (SysMenu m) -> m.getSortNo() == null ? 0 : m.getSortNo())
                        .thenComparing(SysMenu::getId))
                .collect(Collectors.toList());

        Map<String, MenuVo> nodeMap = new LinkedHashMap<>();
        for (SysMenu m : nodes) {
            nodeMap.put(m.getId(), toMenuVo(m));
        }

        List<MenuVo> roots = new ArrayList<>();
        for (SysMenu m : nodes) {
            MenuVo vo = nodeMap.get(m.getId());
            if ("0".equals(m.getParentId()) || !nodeMap.containsKey(m.getParentId())) {
                roots.add(vo);
            } else {
                nodeMap.get(m.getParentId()).getChildren().add(vo);
            }
        }
        return roots;
    }

    /**
     * 数据库与 VO 均存储 MenuType 枚举字面量 M/C/F，直接透传即可。
     *
     * @param menu 菜单实体
     * @return MenuVo
     */
    private MenuVo toMenuVo(SysMenu menu) {
        MenuVo vo = new MenuVo();
        // buildTree 要往 children 里 add 子节点；MenuVo.getChildren() 在 null 时返回
        // Collections.emptyList()（不可变），不先初始化可变 List 会抛 UnsupportedOperationException。
        vo.setChildren(new ArrayList<>());
        vo.setMenuId(menu.getId());
        vo.setParentId(menu.getParentId());
        vo.setMenuName(menu.getMenuName());
        vo.setIcon(menu.getIcon());
        vo.setSortNo(menu.getSortNo() != null ? menu.getSortNo() : 0);
        vo.setRoutePath(menu.getRoute());
        // 路由 name 必须全局唯一且稳定：tagsView 的 cachedViews 用 name 做 keep-alive 缓存键，
        // 表的 route 字段（如 user / menu）在不同目录下可能重复，这里统一取主键 id（menuId）。
        vo.setRouteName(menu.getId());
        vo.setComponent(menu.getComponent());
        vo.setRedirect(menu.getRedirect());
        vo.setPerms(menu.getPerms());
        vo.setMenuType(menu.getMenuType());
        vo.setVisible(!"1".equals(menu.getIsVisible()));
        vo.setExternal("1".equals(menu.getIsExternal()));
        // is_blank 为空时按「新窗口打开」处理（与表默认值一致）
        vo.setBlank(!YesNo.NO.getValue().equals(menu.getIsBlank()));
        vo.setKeepAlive("1".equals(menu.getIsCache()));
        vo.setEnabled(!"1".equals(menu.getStatus()));
        vo.setRemark(menu.getRemark());
        return vo;
    }

    @Override
    public List<MenuButtonVo> listButtonsByPageKey(String pageKey) {
        if (pageKey == null || pageKey.trim().isEmpty()) {
            return new ArrayList<>();
        }
        List<SysMenu> buttons = baseMapper.selectButtonsByPageKey(pageKey.trim());
        if (buttons.isEmpty()) {
            return new ArrayList<>();
        }
        // 超级管理员 / 管理员：全部可渲染按钮
        if (SecurityUtils.isPrivileged()) {
            return buttons.stream().map(this::toButtonVo).collect(Collectors.toList());
        }
        // 普通用户：按当前持有权限过滤（按钮未配置 perms 视为无需权限）
        Set<String> ownedPerms = new HashSet<>(listPermsByUserId(SecurityUtils.getUserId()));
        return buttons.stream()
                .filter(b -> b.getPerms() == null || b.getPerms().isEmpty() || ownedPerms.contains(b.getPerms()))
                .map(this::toButtonVo)
                .collect(Collectors.toList());
    }

    /**
     * 页面按钮提供者实现：分页接口按 pageKey 下发按钮时调用。
     *
     * @param pageKey 页面标识
     * @return 按钮列表（已按当前用户权限过滤）
     */
    @Override
    public List<MenuButtonVo> loadButtons(String pageKey) {
        return listButtonsByPageKey(pageKey);
    }

    /**
     * 按钮实体转 VO：btn_type / button_position 为空时回退默认枚举值，避免前端拿到空串。
     *
     * @param menu 按钮实体
     * @return MenuButtonVo
     */
    private MenuButtonVo toButtonVo(SysMenu menu) {
        MenuButtonVo vo = new MenuButtonVo();
        vo.setId(menu.getId());
        vo.setMenuName(menu.getMenuName());
        vo.setButtonLabel(menu.getButtonLabel());
        vo.setHeadLabel(menu.getHeadLabel());
        // 展示名后端一次性解析，避免前端各页重复实现回退规则
        vo.setHeadText(resolveHeadText(menu));
        vo.setListText(resolveListText(menu));
        vo.setPerms(menu.getPerms());
        vo.setIcon(menu.getIcon());
        vo.setClick(menu.getClick());
        vo.setBtnType(ButtonType.resolveOrDefault(menu.getBtnType()).getValue());
        vo.setButtonPosition(ButtonPosition.resolveOrDefault(menu.getButtonPosition()).getValue());
        vo.setSortNo(menu.getSortNo() != null ? menu.getSortNo() : 0);
        return vo;
    }

    /**
     * 头部按钮展示名：headLabel → buttonLabel → menuName。
     *
     * @param menu 按钮实体
     * @return 展示名
     */
    private String resolveHeadText(SysMenu menu) {
        if (isNotBlank(menu.getHeadLabel())) {
            return menu.getHeadLabel();
        }
        return resolveListText(menu);
    }

    /**
     * 列表按钮展示名：buttonLabel → menuName。
     *
     * @param menu 按钮实体
     * @return 展示名
     */
    private String resolveListText(SysMenu menu) {
        return isNotBlank(menu.getButtonLabel()) ? menu.getButtonLabel() : menu.getMenuName();
    }

    /**
     * 判断字符串非空白。
     *
     * @param value 字符串
     * @return 非 null 且含非空白字符时返回 true
     */
    private static boolean isNotBlank(String value) {
        return value != null && !value.trim().isEmpty();
    }

    @Override
    protected void beforeAdd(SysMenu entity) {
        super.beforeAdd(entity);
        normalizePageKey(entity);
        normalizeButtons(entity);
        // 按表字段 parent_id 初始化 ancestors：根为 "0"，否则为「父.ancestors,父.id」
        normalizeAncestors(entity);
    }

    @Override
    protected void beforeUpdate(SysMenu oldEntity, SysMenu newEntity) {
        super.beforeUpdate(oldEntity, newEntity);
        normalizePageKey(newEntity);
        normalizeButtons(newEntity);
        if (newEntity.getId() == null) {
            return;
        }
        // 菜单移动（parent_id 变化）：重算自身 ancestors 并级联更新子孙，
        // 否则祖级列表仍是旧位置，按 ancestors 查询或前端 breadcrumb 会出现错层。
        boolean parentChanged = newEntity.getParentId() != null
                && !newEntity.getParentId().equals(oldEntity.getParentId());
        if (parentChanged) {
            String oldAncestors = oldEntity.getAncestors();
            normalizeAncestors(newEntity);
            cascadeAncestors(newEntity.getId(), oldAncestors, newEntity.getAncestors());
        }
        // 非 C 类菜单需清空 page_key：MyBatis-Plus 默认忽略 null 字段，必须显式置空
        if (newEntity.getPageKey() == null && oldEntity.getPageKey() != null) {
            baseMapper.update(null, Wrappers.<SysMenu>lambdaUpdate()
                    .set(SysMenu::getPageKey, null)
                    .eq(SysMenu::getId, newEntity.getId()));
        }
        // 非 F 类型需清空按钮属性，避免切换类型后残留旧配置
        boolean clearButtons = !MenuType.F.getValue().equals(newEntity.getMenuType())
                && (oldEntity.getButtonLabel() != null || oldEntity.getClick() != null
                || oldEntity.getHeadLabel() != null || oldEntity.getBtnType() != null
                || oldEntity.getButtonPosition() != null);
        if (clearButtons) {
            baseMapper.update(null, Wrappers.<SysMenu>lambdaUpdate()
                    .set(SysMenu::getButtonLabel, null)
                    .set(SysMenu::getClick, null)
                    .set(SysMenu::getHeadLabel, null)
                    .set(SysMenu::getBtnType, null)
                    .set(SysMenu::getButtonPosition, null)
                    .eq(SysMenu::getId, newEntity.getId()));
        }
    }

    /**
     * 规整页面标识：仅 C 类菜单保留 page_key（其他类型强制清空），并保证 C 类唯一。
     *
     * @param entity 菜单实体（新增或修改后的对象）
     */
    private void normalizePageKey(SysMenu entity) {
        if (entity == null) {
            return;
        }
        if (!MenuType.C.getValue().equals(entity.getMenuType())
                || entity.getPageKey() == null || entity.getPageKey().trim().isEmpty()) {
            entity.setPageKey(null);
            return;
        }
        String pageKey = entity.getPageKey().trim();
        entity.setPageKey(pageKey);
        // 唯一性校验（逻辑删除条件由 MyBatis-Plus 自动追加），修改时排除自身
        Long count = baseMapper.selectCount(Wrappers.<SysMenu>lambdaQuery()
                .eq(SysMenu::getPageKey, pageKey)
                .ne(entity.getId() != null, SysMenu::getId, entity.getId()));
        if (count != null && count > 0) {
            throw new BusinessException("页面标识已存在：" + pageKey);
        }
    }

    /**
     * 规整按钮属性：仅 F 类保留（其他类型强制清空），并校验按钮必须挂在 C 类菜单下。
     *
     * @param entity 菜单实体（新增或修改后的对象）
     */
    private void normalizeButtons(SysMenu entity) {
        if (entity == null) {
            return;
        }
        if (!MenuType.F.getValue().equals(entity.getMenuType())) {
            entity.setButtonLabel(null);
            entity.setClick(null);
            entity.setHeadLabel(null);
            entity.setBtnType(null);
            entity.setButtonPosition(null);
            return;
        }
        entity.setButtonLabel(trimToNull(entity.getButtonLabel()));
        entity.setClick(trimToNull(entity.getClick()));
        entity.setHeadLabel(trimToNull(entity.getHeadLabel()));
        entity.setBtnType(trimToNull(entity.getBtnType()));
        entity.setButtonPosition(trimToNull(entity.getButtonPosition()));
        // 按钮按 parent_id 关联页面菜单查询，必须挂在 C 类下
        if (!isNotBlank(entity.getParentId()) || "0".equals(entity.getParentId())) {
            throw new BusinessException("按钮必须挂在菜单下");
        }
        SysMenu parent = baseMapper.selectById(entity.getParentId());
        if (parent == null || !MenuType.C.getValue().equals(parent.getMenuType())) {
            throw new BusinessException("按钮只能挂在菜单（C）类型下");
        }
    }

    /**
     * 去除首尾空白，空串归一为 null（便于数据库存 NULL 并回退默认值）。
     *
     * @param value 原始字符串
     * @return 去空白后的字符串或 null
     */
    private static String trimToNull(String value) {
        return isNotBlank(value) ? value.trim() : null;
    }

    /**
     * 按表字段 parent_id 重算 ancestors：根（"0"）为 "0"，否则为「父.ancestors,父.id」。
     * 父节点不存在时回落为根，避免脏数据把节点挂成孤儿。
     *
     * @param entity 新增或修改后的菜单实体
     */
    private void normalizeAncestors(SysMenu entity) {
        String parentId = entity.getParentId();
        if (!isNotBlank(parentId) || "0".equals(parentId)) {
            entity.setParentId("0");
            entity.setAncestors("0");
            return;
        }
        SysMenu parent = baseMapper.selectById(parentId);
        if (parent == null) {
            entity.setParentId("0");
            entity.setAncestors("0");
            return;
        }
        String parentAncestors = isNotBlank(parent.getAncestors()) ? parent.getAncestors() : "0";
        entity.setAncestors(parentAncestors + "," + parentId);
    }

    /**
     * 目录移动后级联更新子孙的 ancestors：把旧前缀「旧.ancestors,自身id」整体替换为新前缀。
     * 只处理仍挂载在该子树下的节点，逐条精确的 UPDATE 避免误改同名前缀的其它分支。
     *
     * @param rootId        被移动的节点 id
     * @param oldAncestors  移动前该节点的 ancestors
     * @param newAncestors  移动后该节点的 ancestors
     */
    private void cascadeAncestors(String rootId, String oldAncestors, String newAncestors) {
        if (!isNotBlank(oldAncestors) || !isNotBlank(newAncestors)) {
            return;
        }
        List<SysMenu> all = baseMapper.selectList(null);
        if (all == null || all.isEmpty()) {
            return;
        }
        String oldPrefix = oldAncestors + "," + rootId;
        String newPrefix = newAncestors + "," + rootId;
        for (SysMenu child : all) {
            String ancestors = child.getAncestors();
            if (!isNotBlank(ancestors) || !ancestors.startsWith(oldPrefix)) {
                continue;
            }
            String updated = newPrefix + ancestors.substring(oldPrefix.length());
            baseMapper.update(null, Wrappers.<SysMenu>lambdaUpdate()
                    .set(SysMenu::getAncestors, updated)
                    .eq(SysMenu::getId, child.getId()));
        }
    }

    /* ---------------- 菜单变更后失效登录档案 ----------------
       permissions 由角色关联的 menu 行聚合而来并缓存在登录档案里，菜单增删改后必须全量失效；
       只清当前用户不够，因为菜单是按角色共享的。 */

    @Override
    protected void afterAdd(SysMenu entity) {
        super.afterAdd(entity);
        SecurityUtils.evictAllLoginUsers();
    }

    @Override
    protected void afterUpdate(SysMenu entity) {
        super.afterUpdate(entity);
        SecurityUtils.evictAllLoginUsers();
    }

    @Override
    protected void afterDelete(SysMenu entity) {
        super.afterDelete(entity);
        SecurityUtils.evictAllLoginUsers();
    }

    @Override
    protected void afterDeleteBatch(List<SysMenu> entities) {
        super.afterDeleteBatch(entities);
        SecurityUtils.evictAllLoginUsers();
    }
}
