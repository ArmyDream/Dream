package com.dream.standalone.system.tenant.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.dream.common.core.constant.Security;
import com.dream.common.core.enums.DataScope;
import com.dream.common.core.exception.BusinessException;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.dream.common.data.entity.CommonPageQuery;
import com.dream.common.data.service.impl.CommonServiceImpl;
import com.dream.common.security.utils.SecurityUtils;
import com.dream.standalone.config.TenantContextHolder;
import com.dream.standalone.system.dept.entity.SysDept;
import com.dream.standalone.system.dept.service.SysDeptService;
import com.dream.standalone.system.menu.service.SysMenuService;
import com.dream.standalone.system.post.entity.SysPost;
import com.dream.standalone.system.post.service.SysPostService;
import com.dream.standalone.system.role.entity.SysRole;
import com.dream.standalone.system.role.service.SysRoleService;
import com.dream.standalone.system.tenant.entity.SysTenant;
import com.dream.standalone.system.tenant.mapper.SysTenantMapper;
import com.dream.standalone.system.tenant.service.SysTenantService;
import com.dream.standalone.system.user.entity.SysUser;
import com.dream.standalone.system.user.service.SysUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.Serializable;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 租户 Service 实现。
 *
 * @author dream
 */
@Service
@RequiredArgsConstructor
public class SysTenantServiceImpl
        extends CommonServiceImpl<SysTenantMapper, SysTenant>
        implements SysTenantService {

    @Override
    public IPage<SysTenant> findPage(CommonPageQuery<SysTenant> pageQuery) {
        if (pageQuery.getOrderFields() == null || pageQuery.getOrderFields().isEmpty()) {
            pageQuery.addOrder("sort_no", true);
            pageQuery.addOrder("id", true);
        }
        return super.findPage(pageQuery);
    }

    private final SysDeptService deptService;
    private final SysRoleService roleService;
    private final SysUserService userService;
    private final SysPostService postService;
    private final SysMenuService menuService;

    /**
     * 租户表是全局表，拦截器不注入租户条件；非平台超管只能查询自己所属租户。
     */
    @Override
    protected void beforeQuery(QueryWrapper<SysTenant> queryWrapper, SysTenant query) {
        if (!SecurityUtils.isSuperAdmin()) {
            queryWrapper.eq("id", TenantContextHolder.get());
        }
    }

    @Override
    public SysTenant findById(String id) {
        SysTenant tenant = super.findById(id);
        assertAccessible(tenant);
        return tenant;
    }

    @Override
    public List<SysTenant> listByIds(Collection<? extends Serializable> idList) {
        List<SysTenant> list = super.listByIds(idList);
        for (SysTenant tenant : list) {
            assertAccessible(tenant);
        }
        return list;
    }

    @Override
    public SysTenant getByCode(String tenantCode) {
        // 取首行，等价于原先写死在 SQL 里的 LIMIT 1，但不带数据库方言
        List<SysTenant> list = baseMapper.selectByCode(tenantCode);
        SysTenant tenant = list.isEmpty() ? null : list.get(0);
        assertAccessible(tenant);
        return tenant;
    }

    private void assertAccessible(SysTenant tenant) {
        if (tenant != null && !TenantContextHolder.canAccessTenant(tenant.getId())) {
            throw new BusinessException("无权查看其他租户的数据");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SysTenant createWithInit(SysTenant tenant) {
        // 1. 租户编码唯一性
        long dup = count(new LambdaQueryWrapper<SysTenant>().eq(SysTenant::getTenantCode, tenant.getTenantCode()));
        if (dup > 0) {
            throw new BusinessException("租户编码已存在: " + tenant.getTenantCode());
        }
        save(tenant);
        String tenantId = tenant.getId();

        // 2. 切换租户上下文（后续 MP 写入会自动补 tenant_id）
        String prev = TenantContextHolder.isSet() ? TenantContextHolder.get() : null;
        boolean prevSkip = TenantContextHolder.isSkipTenant();
        try {
            TenantContextHolder.set(tenantId);
            // 初始化动作要按新租户落地，临时收起超管的「全表放行」标记
            TenantContextHolder.setSkipTenant(false);

            // 3. root 部门
            SysDept root = new SysDept();
            root.setTenantId(tenantId);
            root.setParentId("0");
            root.setAncestors("0");
            root.setDeptName(tenant.getTenantName() + " 总公司");
            root.setDeptCode("ROOT");
            root.setSortNo(1);
            root.setStatus("0");
            deptService.save(root);

            // 4. 租户级角色：管理员（本租户全量权限）+ 普通角色（按分配）。
            //    超级管理员角色是平台级、全局唯一的，只允许在内置租户存在；
            //    这里绝不能创建，否则每个租户都会产出一个可跨租户的账号。
            SysRole adminRole = new SysRole();
            adminRole.setTenantId(tenantId);
            adminRole.setRoleCode(Security.ROLE_ADMIN);
            adminRole.setRoleName("管理员");
            adminRole.setSortNo(1);
            adminRole.setDataScope(DataScope.ALL.getValue());
            adminRole.setRemark("拥有当前租户全部权限、全部菜单");
            adminRole.setStatus("0");
            roleService.save(adminRole);

            SysRole normalRole = new SysRole();
            normalRole.setTenantId(tenantId);
            normalRole.setRoleCode(Security.ROLE_NORMAL);
            normalRole.setRoleName("普通角色");
            normalRole.setSortNo(2);
            normalRole.setDataScope(DataScope.SELF.getValue());
            normalRole.setRemark("按分配的菜单与按钮授权");
            normalRole.setStatus("0");
            roleService.save(normalRole);

            // 5. 租户管理员账号
            SysUser adminUser = new SysUser();
            adminUser.setTenantId(tenantId);
            adminUser.setDeptId(root.getId());
            adminUser.setAccount("admin");
            adminUser.setUserName("管理员");
            adminUser.setRealName("管理员");
            String salt = userService.generateSalt();
            adminUser.setSalt(salt);
            adminUser.setPassword(userService.encryptPassword("admin123", salt));
            adminUser.setGender("0");
            adminUser.setStatus("0");
            userService.save(adminUser);

            // 6. 默认岗位 admin
            SysPost adminPost = new SysPost();
            adminPost.setTenantId(tenantId);
            adminPost.setPostCode("admin");
            adminPost.setPostName("管理员");
            adminPost.setSortNo(1);
            adminPost.setStatus("0");
            postService.save(adminPost);

            // 7. 给 admin 角色分配全部菜单（全局表，拦截器跳过）
            List<String> menuIds = menuService.list().stream()
                    .map(m -> m.getId()).collect(Collectors.toList());
            if (!menuIds.isEmpty()) {
                roleService.assignMenus(adminRole.getId(), menuIds);
            }

            // 8. admin 用户 ↔ admin 角色
            userService.assignRoles(adminUser.getId(),
                    java.util.Collections.singletonList(adminRole.getId()));

            return tenant;
        } finally {
            if (prev != null) {
                TenantContextHolder.set(prev);
            } else {
                TenantContextHolder.clear();
            }
            // clear() 会一并清掉放行标记，最后按进入时的状态恢复
            TenantContextHolder.setSkipTenant(prevSkip);
        }
    }
}
