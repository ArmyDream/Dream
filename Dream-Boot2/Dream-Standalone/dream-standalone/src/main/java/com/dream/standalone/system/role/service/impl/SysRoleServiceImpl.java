package com.dream.standalone.system.role.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.dream.common.data.entity.CommonPageQuery;
import com.dream.common.core.constant.Security;
import com.dream.common.core.enums.DataScope;
import com.dream.common.core.exception.BusinessException;
import com.dream.common.data.service.impl.CommonServiceImpl;
import com.dream.common.security.utils.SecurityUtils;
import com.dream.common.tool.utils.StringUtils;
import com.dream.standalone.config.TenantContextHolder;
import com.dream.standalone.system.role.entity.SysRole;
import com.dream.standalone.system.role.mapper.SysRoleMapper;
import com.dream.standalone.system.role.service.SysRoleService;
import com.dream.standalone.system.user.entity.SysUser;
import com.dream.standalone.system.user.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 角色 Service 实现。
 *
 * @author dream
 */
@Service
@RequiredArgsConstructor
public class SysRoleServiceImpl
        extends CommonServiceImpl<SysRoleMapper, SysRole>
        implements SysRoleService {

    private final SysUserMapper userMapper;

    @Override
    public IPage<SysRole> findPage(CommonPageQuery<SysRole> pageQuery) {
        if (pageQuery.getOrderFields() == null || pageQuery.getOrderFields().isEmpty()) {
            pageQuery.addOrder("sort_no", true);
            pageQuery.addOrder("id", true);
        }
        return super.findPage(pageQuery);
    }

    @Override
    public SysRole getByRoleCode(String roleCode) {
        // 取首行，等价于原先写死在 SQL 里的 LIMIT 1，但不带数据库方言
        List<SysRole> list = baseMapper.selectByRoleCode(roleCode);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignMenus(String roleId, List<String> menuIds) {
        // 防跨租户：校验 roleId 属于当前租户（平台超管跨租户直通；menu 是全局表，无需校验）
        SysRole role = getById(roleId);
        if (role == null) {
            throw new BusinessException("角色不存在");
        }
        String targetTenantId = role.getTenantId();
        if (!TenantContextHolder.canAccessTenant(targetTenantId)) {
            throw new BusinessException("无权操作其他租户的角色");
        }
        assertCanModifyRole(role, "修改权限");
        baseMapper.deleteRoleMenus(roleId, targetTenantId);
        if (menuIds != null && !menuIds.isEmpty()) {
            baseMapper.insertRoleMenus(roleId, menuIds);
        }
        // 菜单授权影响该角色下所有用户且没有轻量反查入口，按前缀失效全部档案；
        // 有回源实现兜底，清空后各用户首次鉴权自动重建，不会全站鉴权失败
        SecurityUtils.evictAllLoginUsers();
    }

    @Override
    public List<String> listMenuIdsByRoleId(String roleId) {
        return baseMapper.selectMenuIdsByRoleId(roleId);
    }

    @Override
    public List<SysUser> listUsersByRoleId(String roleId) {
        SysRole role = requireAccessibleRole(roleId);
        List<SysUser> users = userMapper.selectUsersByRoleId(role.getId());
        users.forEach(user -> user.setSuperAdmin(isSuperAdminUser(user)));
        return users;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addUsersToRole(String roleId, List<String> userIds) {
        SysRole role = requireUserAssignableRole(roleId);
        List<String> ids = normalizeUserIds(userIds);
        if (ids.isEmpty()) {
            return;
        }
        List<SysUser> users = userMapper.selectBatchIds(ids);
        if (users.size() != ids.size()) {
            throw new BusinessException("包含不存在或已删除的用户");
        }
        Set<String> authorized = userMapper.selectUsersByRoleId(roleId).stream()
                .map(SysUser::getId).collect(Collectors.toSet());
        List<String> appendIds = new ArrayList<>();
        for (SysUser user : users) {
            if (!Objects.equals(role.getTenantId(), user.getTenantId())) {
                throw new BusinessException("只能添加角色所属租户的用户");
            }
            if (isSuperAdminUser(user)) {
                throw new BusinessException("超级管理员账号不允许调整角色授权");
            }
            if (!authorized.contains(user.getId())) {
                appendIds.add(user.getId());
            }
        }
        if (!appendIds.isEmpty()) {
            baseMapper.insertRoleUsers(roleId, appendIds);
            appendIds.forEach(SecurityUtils::evictLoginUser);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeUsersFromRole(String roleId, List<String> userIds) {
        SysRole role = requireUserAssignableRole(roleId);
        List<String> ids = normalizeUserIds(userIds);
        if (ids.isEmpty()) {
            return;
        }
        List<SysUser> users = userMapper.selectBatchIds(ids);
        for (SysUser user : users) {
            if (!Objects.equals(role.getTenantId(), user.getTenantId())) {
                throw new BusinessException("只能取消角色所属租户的用户");
            }
            if (isSuperAdminUser(user)) {
                throw new BusinessException("超级管理员账号不允许调整角色授权");
            }
        }
        baseMapper.deleteRoleUsers(roleId, ids);
        ids.forEach(SecurityUtils::evictLoginUser);
    }

    private SysRole requireAccessibleRole(String roleId) {
        if (StringUtils.isObjectBlank(roleId)) {
            throw new BusinessException("角色ID不能为空");
        }
        SysRole role = getById(roleId);
        if (role == null) {
            throw new BusinessException("角色不存在");
        }
        if (!TenantContextHolder.canAccessTenant(role.getTenantId())) {
            throw new BusinessException("无权操作其他租户的角色");
        }
        return role;
    }

    /** 超级管理员角色本身不允许从角色侧调整用户授权 */
    private SysRole requireUserAssignableRole(String roleId) {
        SysRole role = requireAccessibleRole(roleId);
        if (Security.ROLE_SUPER_ADMIN.equals(role.getRoleCode())) {
            throw new BusinessException("超级管理员角色不允许调整用户授权");
        }
        if (Security.ROLE_ADMIN.equals(role.getRoleCode()) && !SecurityUtils.isSuperAdmin()) {
            throw new BusinessException("内置管理员角色仅超级管理员可调整用户授权");
        }
        return role;
    }

    private List<String> normalizeUserIds(List<String> userIds) {
        if (userIds == null) {
            return new ArrayList<>();
        }
        return userIds.stream()
                .filter(StringUtils::isObjectNotBlank)
                .map(String::trim)
                .distinct()
                .collect(Collectors.toList());
    }

    private boolean isSuperAdminUser(SysUser user) {
        if (user == null || user.getId() == null
                || !Security.BUILTIN_TENANT_ID.equals(user.getTenantId())) {
            return false;
        }
        return baseMapper.selectRolesByUserId(user.getId()).stream()
                .anyMatch(role -> Security.ROLE_SUPER_ADMIN.equals(role.getRoleCode()));
    }

    // ==================== 角色变更 → 权限档案失效 ====================
    /**
     * 角色新增 / 改名 / 启停 / 删除都会改变用户最终的角色码或权限集合，
     * 借父类生命周期钩子统一失效全部登录档案；下一次鉴权由 StpInterfaceImpl 回源重建。
     * 保留 super 调用，不影响父类的加密与数据变更记录。
     */
    @Override
    protected void beforeAdd(SysRole entity) {
        super.beforeAdd(entity);
        applyTenantForCreate(entity);
        normalizeBuiltinDataScope(entity);
    }

    @Override
    protected void beforeUpdate(SysRole oldEntity, SysRole newEntity) {
        super.beforeUpdate(oldEntity, newEntity);
        assertCanModifyRole(oldEntity, "修改");
        validateUpdateIdentity(oldEntity, newEntity);
        normalizeBuiltinDataScope(newEntity);
    }

    /**
     * 平台超管可指定任意租户创建角色；普通用户只能使用当前租户。
     */
    private void applyTenantForCreate(SysRole entity) {
        if (entity == null) {
            return;
        }
        if (StringUtils.isObjectBlank(entity.getTenantId())) {
            entity.setTenantId(TenantContextHolder.get());
        }
        if (!TenantContextHolder.canAccessTenant(entity.getTenantId())) {
            throw new BusinessException("无权操作其他租户的角色");
        }
    }

    /**
     * 平台超管可修改角色编码与所属租户；角色已分配给用户时不允许改这两项。
     */
    private void validateUpdateIdentity(SysRole oldEntity, SysRole newEntity) {
        if (newEntity == null) {
            return;
        }
        String oldTenantId = oldEntity != null ? oldEntity.getTenantId() : null;
        String targetTenantId = newEntity.getTenantId();
        if (StringUtils.isObjectBlank(targetTenantId)) {
            targetTenantId = StringUtils.isObjectNotBlank(oldTenantId)
                ? oldTenantId : TenantContextHolder.get();
            newEntity.setTenantId(targetTenantId);
        }
        boolean codeChanged = oldEntity != null
            && !Objects.equals(oldEntity.getRoleCode(), newEntity.getRoleCode());
        boolean tenantChanged = oldEntity != null && !Objects.equals(oldTenantId, targetTenantId);
        if (codeChanged || tenantChanged) {
            if (!SecurityUtils.isSuperAdmin()) {
                throw new BusinessException("只有超级管理员可以修改角色编码或所属租户");
            }
            if (baseMapper.countUsersByRoleId(oldEntity.getId()) > 0) {
                String target = codeChanged && tenantChanged
                    ? "角色编码和所属租户" : (codeChanged ? "角色编码" : "所属租户");
                throw new BusinessException("角色已被用户使用，不允许修改" + target);
            }
        }
        if (!TenantContextHolder.canAccessTenant(targetTenantId)) {
            throw new BusinessException("无权操作其他租户的角色");
        }
    }

    @Override
    protected void beforeDelete(SysRole entity) {
        super.beforeDelete(entity);
        assertNotDeletable(entity);
    }

    @Override
    protected void beforeDeleteBatch(List<SysRole> entities) {
        super.beforeDeleteBatch(entities);
        for (SysRole entity : entities) {
            assertNotDeletable(entity);
        }
    }

    @Override
    protected void afterAdd(SysRole entity) {
        super.afterAdd(entity);
        SecurityUtils.evictAllLoginUsers();
    }

    @Override
    protected void afterUpdate(SysRole entity) {
        super.afterUpdate(entity);
        SecurityUtils.evictAllLoginUsers();
    }

    @Override
    protected void afterDelete(SysRole entity) {
        super.afterDelete(entity);
        SecurityUtils.evictAllLoginUsers();
    }

    @Override
    protected void afterDeleteBatch(List<SysRole> entities) {
        super.afterDeleteBatch(entities);
        SecurityUtils.evictAllLoginUsers();
    }

    /** 内置角色不走 data_scope：强制保持 ALL，避免与超管/管理员特判语义冲突。 */
    private void normalizeBuiltinDataScope(SysRole role) {
        if (role == null) {
            return;
        }
        if (Security.ROLE_SUPER_ADMIN.equals(role.getRoleCode())
                || Security.ROLE_ADMIN.equals(role.getRoleCode())) {
            role.setDataScope(DataScope.ALL.getValue());
        }
    }

    /**
     * 平台超管角色始终保护；租户管理员角色仅平台超管可修改。
     */
    private void assertCanModifyRole(SysRole role, String action) {
        if (role == null) {
            return;
        }
        if (Security.ROLE_SUPER_ADMIN.equals(role.getRoleCode())) {
            throw new BusinessException("超级管理员角色不允许" + action);
        }
        if (Security.ROLE_ADMIN.equals(role.getRoleCode()) && !SecurityUtils.isSuperAdmin()) {
            throw new BusinessException("内置管理员角色仅超级管理员可" + action);
        }
    }

    /** 系统内置角色不允许删除 */
    private void assertNotDeletable(SysRole role) {
        if (role != null && (Security.ROLE_SUPER_ADMIN.equals(role.getRoleCode())
                || Security.ROLE_ADMIN.equals(role.getRoleCode()))) {
            throw new BusinessException("内置角色 super_admin/admin 不允许删除");
        }
    }
}
