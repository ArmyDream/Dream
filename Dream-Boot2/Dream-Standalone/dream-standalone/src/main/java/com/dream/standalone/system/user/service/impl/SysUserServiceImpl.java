package com.dream.standalone.system.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.dream.common.core.constant.Security;
import com.dream.common.core.enums.DataScope;
import com.dream.common.core.enums.MenuType;
import com.dream.common.core.exception.BusinessException;
import com.dream.common.core.vo.sys.DeptVo;
import com.dream.common.core.vo.sys.OrgVo;
import com.dream.common.core.vo.sys.RoleVo;
import com.dream.common.core.vo.sys.UserProfileVo;
import com.dream.common.data.service.impl.CommonServiceImpl;
import com.dream.common.framework.utils.IpUtils;
import com.dream.common.security.utils.SecurityUtils;
import com.dream.common.tool.utils.StringUtils;
import com.dream.standalone.config.TenantContextHolder;
import com.dream.standalone.system.dept.entity.SysDept;
import com.dream.standalone.system.dept.service.SysDeptService;
import com.dream.standalone.system.dept.support.OrgUnits;
import com.dream.standalone.system.menu.entity.SysMenu;
import com.dream.standalone.system.menu.mapper.SysMenuMapper;
import com.dream.standalone.system.post.service.SysPostService;
import com.dream.standalone.system.role.entity.SysRole;
import com.dream.standalone.system.role.mapper.SysRoleMapper;
import com.dream.standalone.system.user.entity.SysUser;
import com.dream.standalone.system.user.mapper.SysUserMapper;
import com.dream.standalone.system.user.service.SysUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 用户 Service 实现。
 * <p>
 * 密码加密：{@code MD5(rawPwd + salt)}，盐值 16 位十六进制，由 {@link SecureRandom} 生成。
 * 使用 JDK 原生 {@link MessageDigest}，不依赖 hutool-crypto。
 * </p>
 *
 * @author dream
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysUserServiceImpl
        extends CommonServiceImpl<SysUserMapper, SysUser>
        implements SysUserService {

    /** 十六进制字符集 */
    private static final char[] HEX_CHARS = "0123456789abcdef".toCharArray();

    private final SysDeptService deptService;
    private final SysRoleMapper roleMapper;
    private final SysMenuMapper menuMapper;
    private final SysPostService postService;

    @Override
    public SysUser getByAccount(String account) {
        // 同名跨租户可命中多行（唯一键是 tenant_id + account，登录时租户上下文还没建立），
        // 取首行 —— 等价于原先写死在 SQL 里的 LIMIT 1，但不带数据库方言
        List<SysUser> list = baseMapper.selectByAccount(account);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public SysUser authenticate(String account, String rawPwd) {
        SysUser user = getByAccount(account);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        // selectByAccount 是手写 XML，不走 MP 的 @TableLogic 自动过滤（有意保留已删记录用于
        // 账号存在性校验），所以「已删除不能登录」必须在这里判
        if (user.getDeleted() != null && user.getDeleted() != 0) {
            throw new BusinessException("用户不存在");
        }
        if ("1".equals(user.getStatus())) {
            throw new BusinessException("用户已停用，请联系管理员");
        }
        // 空密码不入库比对：拼成 "null"+salt 会等价于密码字面量 "null"
        if (rawPwd == null || rawPwd.isEmpty()) {
            throw new BusinessException("用户名或密码错误");
        }
        String expected = encryptPassword(rawPwd, user.getSalt());
        if (!expected.equalsIgnoreCase(user.getPassword())) {
            throw new BusinessException("用户名或密码错误");
        }
        // 登录只更新最近登录时间，绕过管理端“超级管理员不可修改”的更新钩子
        LocalDateTime loginTime = LocalDateTime.now();
        String loginIp = IpUtils.getIpAddress();
        user.setLoginTime(loginTime);
        user.setLoginIp(loginIp);
        SysUser loginPatch = new SysUser();
        loginPatch.setId(user.getId());
        loginPatch.setLoginTime(loginTime);
        loginPatch.setLoginIp(loginIp);
        baseMapper.updateById(loginPatch);

        // 登录成功后将租户上下文写入当前线程 + Sa-Token 会话
        TenantContextHolder.set(user.getTenantId());
        return user;
    }

    @Override
    @Transactional(readOnly = true)
    public UserProfileVo buildProfile(String userId) {
        SysUser user = getById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }

        UserProfileVo vo = new UserProfileVo();
        vo.setUserId(user.getId());
        vo.setAccount(user.getAccount());
        vo.setUserName(user.getUserName());
        vo.setShortName(user.getRealName());
        vo.setAvatar(user.getAvatar());
        vo.setEmail(user.getEmail());
        vo.setMobile(user.getPhone());
        vo.setGender(user.getGender());
        // 超管标记在角色加载后按三档角色统一判定（见下方「角色」段），此处不预设

        // 租户信息
        vo.setTenantId(user.getTenantId());

        // 部门
        if (user.getDeptId() != null) {
            SysDept dept = deptService.getById(user.getDeptId());
            if (dept != null) {
                DeptVo deptVo = new DeptVo();
                deptVo.setId(dept.getId());
                deptVo.setName(dept.getDeptName());
                deptVo.setShortName(dept.getDeptName());
                deptVo.setParentId(dept.getParentId());
                deptVo.setAncestors(dept.getAncestors());
                deptVo.setLeader(dept.getLeader());
                vo.setDept(deptVo);

                // 预计算子部门 ID 列表存入档案（SecurityUtils.login 同步至 Sa Session），
                // 供 DreamDataPermissionInterceptor DEPT_AND_CHILD 使用；
                // buildProfile 执行时用户尚未登录，DreamDataPermissionInterceptor 会放行 listChildrenAndSelf 的 SQL
                try {
                    List<String> childDeptIds = deptService.listChildrenAndSelf(dept.getId())
                            .stream().map(SysDept::getId).collect(Collectors.toList());
                    vo.setDeptChildIds(childDeptIds);

                    // 预计算所属机构（沿 ancestors 向上找最近的 dept_type='0' 节点）及其子树，
                    // 供 DreamDataPermissionInterceptor ORG / ORG_AND_CHILD 使用
                    SysDept org = resolveOrg(dept);
                    if (org != null) {
                        OrgVo orgVo = new OrgVo();
                        orgVo.setId(org.getId());
                        orgVo.setName(org.getDeptName());
                        orgVo.setAncestors(org.getAncestors());
                        vo.setOrg(orgVo);
                        vo.setOrgChildDeptIds(deptService.listChildrenAndSelf(org.getId())
                                .stream().map(SysDept::getId).collect(Collectors.toList()));
                    }
                } catch (Exception e) {
                    log.warn("[DataScope] 预计算子部门/机构ID失败: {}", e.getMessage());
                }
            }
        }

        // 角色
        List<SysRole> roles = roleMapper.selectRolesByUserId(userId);
        vo.setRoles(roles.stream().map(r -> {
            RoleVo rv = new RoleVo();
            rv.setRoleId(r.getId());
            rv.setRoleCode(r.getRoleCode());
            rv.setRoleName(r.getRoleName());
            rv.setDataScope(r.getDataScope());
            rv.setRemark(r.getRemark());
            return rv;
        }).collect(Collectors.toList()));

        // 三档角色统一判定：
        // super_admin（且归属内置租户）= 超级管理员：全量菜单 / 按钮 / 权限 + 不带租户条件；
        // admin = 管理员：当前租户全量菜单 / 按钮 / 权限，仍带租户条件；
        // 其它 = 普通角色：完全按 sys_role_menu 分配。
        boolean builtinTenant = Security.BUILTIN_TENANT_ID.equals(user.getTenantId());
        boolean superRole = builtinTenant && roles.stream()
                .anyMatch(r -> Security.ROLE_SUPER_ADMIN.equals(r.getRoleCode()));
        boolean adminRole = roles.stream()
                .anyMatch(r -> Security.ROLE_ADMIN.equals(r.getRoleCode()));
        vo.setSuperAdmin(superRole);

        // 多角色数据范围合并（取最宽），登录时预计算，DreamDataPermissionInterceptor 直接读取会话值
        vo.setDataScope(mergeWidestDataScope(roles));

        // 权限标识：超管 / 管理员下发全部按钮标识 + "*" 通配
        //   —— 前端按钮按具体标识渲染，后端 Sa-Token 用通配兜底，新增菜单无需刷新权限缓存；
        //   普通角色按 role_menu 分配，无角色时不能进 selectPermsByRoleIds（IN () 会报错）。
        if (vo.getSuperAdmin() || adminRole) {
            List<String> perms = new ArrayList<>(menuMapper.selectAllEnabled().stream()
                    .filter(m -> MenuType.F.getValue().equals(m.getMenuType()))
                    .map(SysMenu::getPerms)
                    .filter(p -> p != null && !p.isEmpty())
                    .distinct()
                    .collect(Collectors.toList()));
            perms.add(0, Security.SUPER_ADMIN_PERMISSION);
            vo.setPermissions(perms);
        } else {
            List<String> roleIds = roles.stream().map(SysRole::getId).collect(Collectors.toList());
            vo.setPermissions(roleIds.isEmpty()
                    ? Collections.emptyList()
                    : menuMapper.selectPermsByRoleIds(roleIds));
        }

        // 最后登录信息
        vo.setLastLoginTime(user.getLoginTime() != null
                ? user.getLoginTime().atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                : null);
        vo.setLastLoginIp(user.getLoginIp());

        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignRoles(String userId, List<String> roleIds) {
        // 防跨租户：校验 userId 属于当前租户（平台超管跨租户直通）
        SysUser user = getById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        assertNotSuperAdmin(user, "修改");
        String targetTenantId = user.getTenantId();
        if (!TenantContextHolder.canAccessTenant(targetTenantId)) {
            throw new BusinessException("无权操作其他租户的用户");
        }
        // 防跨租户：校验所有 roleIds 属于目标用户所在租户
        if (roleIds != null && !roleIds.isEmpty()) {
            List<SysRole> found = roleMapper.selectBatchIds(roleIds);
            long distinct = roleIds.stream().distinct().count();
            if (found.stream().anyMatch(r -> !targetTenantId.equals(r.getTenantId()))) {
                throw new BusinessException("包含非本租户角色，禁止分配");
            }
            // 不存在/已删除的 roleId 只会让 selectBatchIds 少返回，不比数量就会写进孤儿关联
            if (found.size() != distinct) {
                throw new BusinessException("包含不存在的角色，禁止分配");
            }
            // 防越级：超级管理员角色只能由平台超管在内置租户内分配，
            // 否则租户管理员可以把 super_admin 角色授给自己完成提权。
            if (found.stream().anyMatch(r -> Security.ROLE_SUPER_ADMIN.equals(r.getRoleCode()))
                    && (!Security.BUILTIN_TENANT_ID.equals(TenantContextHolder.get())
                        || !SecurityUtils.isSuperAdmin())) {
                throw new BusinessException("无权分配超级管理员角色");
            }
        }
        baseMapper.deleteUserRoles(userId, targetTenantId);
        if (roleIds != null && !roleIds.isEmpty()) {
            baseMapper.insertUserRoles(userId, roleIds);
        }
        // 角色变更立即生效：失效该用户的登录档案，下一次鉴权由 StpInterfaceImpl 回源重建
        SecurityUtils.evictLoginUser(userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignRolesBatch(List<String> userIds, List<String> roleIds) {
        if (userIds == null || userIds.isEmpty()) {
            throw new BusinessException("请选择用户");
        }
        if (roleIds == null || roleIds.isEmpty()) {
            throw new BusinessException("请选择角色");
        }
        List<String> targetUserIds = userIds.stream().filter(id -> id != null && !id.trim().isEmpty())
                .distinct().collect(Collectors.toList());
        if (targetUserIds.isEmpty()) {
            throw new BusinessException("请选择用户");
        }
        for (String userId : targetUserIds) {
            SysUser user = getById(userId);
            if (user == null) {
                throw new BusinessException("用户不存在");
            }
            assertNotSuperAdmin(user, "修改");
            if (!TenantContextHolder.canAccessTenant(user.getTenantId())) {
                throw new BusinessException("无权操作其他租户的用户");
            }
            // 批量授权采用“追加”语义，避免误清空用户已有角色
            Set<String> merged = new LinkedHashSet<>(baseMapper.selectRoleIdsByUserId(userId));
            merged.addAll(roleIds);
            assignRoles(userId, new ArrayList<>(merged));
        }
    }

    @Override
    protected void beforeAdd(SysUser entity) {
        super.beforeAdd(entity);
        validateTenantAndDept(entity, null);
    }

    @Override
    protected void afterAdd(SysUser entity) {
        super.afterAdd(entity);
        syncRelations(entity);
    }

    @Override
    protected void beforeUpdate(SysUser oldEntity, SysUser newEntity) {
        super.beforeUpdate(oldEntity, newEntity);
        assertNotSuperAdmin(oldEntity, "修改");
        validateTenantAndDept(newEntity, oldEntity);
    }

    @Override
    protected void beforeDelete(SysUser entity) {
        super.beforeDelete(entity);
        assertNotSuperAdmin(entity, "删除");
    }

    @Override
    protected void beforeDeleteBatch(List<SysUser> entities) {
        super.beforeDeleteBatch(entities);
        for (SysUser entity : entities) {
            assertNotSuperAdmin(entity, "删除");
        }
    }

    /**
     * 用户资料 / 状态变更后失效其登录档案：停用用户不会因缓存或回源重新拿到权限。
     * 登录时记录登录时间走 {@link #authenticate} 的专用更新，不经过本钩子。
     */
    @Override
    protected void afterUpdate(SysUser entity) {
        super.afterUpdate(entity);
        syncRelations(entity);
        if (entity != null) {
            SecurityUtils.evictLoginUser(entity.getId());
        }
    }

    @Override
    protected void beforeQuery(QueryWrapper<SysUser> queryWrapper, SysUser query) {
        super.beforeQuery(queryWrapper, query);
        // 部门筛选会改写 SQL，这里按当前角色再兜底一次数据范围，避免会话/拦截器漏注入
        applyDataScopeVisibility(queryWrapper);
        if (query == null) {
            return;
        }
        if (StringUtils.isObjectNotBlank(query.getRoleId())) {
            queryWrapper.apply("id IN (SELECT user_id FROM sys_user_role WHERE role_id = {0})",
                    query.getRoleId());
        }
        if (StringUtils.isObjectNotBlank(query.getExcludeRoleId())) {
            queryWrapper.apply("id NOT IN (SELECT user_id FROM sys_user_role WHERE role_id = {0})",
                    query.getExcludeRoleId());
        }
        if (Boolean.TRUE.equals(query.getExcludeSuperAdmin())) {
            queryWrapper.apply("NOT EXISTS (SELECT 1 FROM sys_user_role ur "
                            + "INNER JOIN sys_role r ON r.id = ur.role_id "
                            + "WHERE ur.user_id = sys_user.id AND r.role_code = {0})",
                    Security.ROLE_SUPER_ADMIN);
        }
    }

    /**
     * 用户列表兜底：按当前角色实时计算 SELF / DEPT / DEPT_AND_CHILD 范围并追加条件。
     * 部门筛选会改写 SQL，这里不依赖可能滞后的登录档案/Sa Session。
     */
    private void applyDataScopeVisibility(QueryWrapper<SysUser> queryWrapper) {
        UserProfileVo me = SecurityUtils.getLoginUserQuietly();
        if (me == null || me.getUserId() == null) {
            return;
        }
        List<SysRole> roles = roleMapper.selectRolesByUserId(me.getUserId());
        boolean builtinTenant = Security.BUILTIN_TENANT_ID.equals(TenantContextHolder.get());
        boolean superRole = builtinTenant && roles.stream()
                .anyMatch(r -> Security.ROLE_SUPER_ADMIN.equals(r.getRoleCode()));
        boolean adminRole = roles.stream()
                .anyMatch(r -> Security.ROLE_ADMIN.equals(r.getRoleCode()));
        if (superRole || adminRole) {
            return;
        }
        String scope = mergeWidestDataScope(roles);
        if (DataScope.SELF.getValue().equals(scope)) {
            queryWrapper.eq("id", me.getUserId());
            return;
        }
        String deptId = me.getDept() == null ? null : me.getDept().getId();
        if (DataScope.DEPT.getValue().equals(scope)) {
            if (StringUtils.isObjectBlank(deptId)) {
                queryWrapper.apply("1 = 0");
            } else {
                queryWrapper.eq("dept_id", deptId);
            }
            return;
        }
        if (DataScope.DEPT_AND_CHILD.getValue().equals(scope)) {
            if (StringUtils.isObjectBlank(deptId)) {
                queryWrapper.apply("1 = 0");
                return;
            }
            List<String> deptIds = deptService.listChildrenAndSelf(deptId).stream()
                    .map(SysDept::getId)
                    .filter(id -> StringUtils.isObjectNotBlank(id))
                    .collect(Collectors.toList());
            if (deptIds.isEmpty()) {
                queryWrapper.apply("1 = 0");
            } else {
                queryWrapper.in("dept_id", deptIds);
            }
        }
    }

    @Override
    protected void afterQuery(List<SysUser> records, SysUser query) {
        super.afterQuery(records, query);
        if (records == null || records.isEmpty()) {
            return;
        }
        List<String> userIds = records.stream().map(SysUser::getId)
                .filter(id -> id != null && !id.trim().isEmpty())
                .distinct().collect(Collectors.toList());
        if (userIds.isEmpty()) {
            return;
        }
        Set<String> protectedIds = new HashSet<>(
                roleMapper.selectUserIdsByRoleCode(userIds, Security.ROLE_SUPER_ADMIN));
        records.forEach(user -> user.setSuperAdmin(protectedIds.contains(user.getId())));
    }

    /**
     * 保存用户时同步角色/岗位关联；字段为 null 表示本次不处理，空集合表示清空。
     */
    private void syncRelations(SysUser user) {
        if (user == null || user.getId() == null) {
            return;
        }
        // 先岗位后角色：新增超级管理员时避免岗位校验在角色写入后误判为受保护用户
        if (user.getPostIds() != null) {
            postService.assignPosts(user.getId(), user.getPostIds());
        }
        if (user.getRoleIds() != null) {
            assignRoles(user.getId(), user.getRoleIds());
        }
    }

    /**
     * 校验用户租户与部门租户一致，并确保操作范围仍在当前租户内；
     * 平台超级管理员不受跨租户限制。
     */
    private void validateTenantAndDept(SysUser entity, SysUser oldEntity) {
        if (entity == null) {
            return;
        }
        String tenantId = entity.getTenantId();
        if (tenantId == null || tenantId.trim().isEmpty()) {
            tenantId = oldEntity != null ? oldEntity.getTenantId() : TenantContextHolder.get();
        }
        if (entity.getDeptId() != null && !entity.getDeptId().trim().isEmpty()) {
            SysDept dept = deptService.getById(entity.getDeptId());
            if (dept == null) {
                throw new BusinessException("所属部门不存在");
            }
            if (tenantId != null && !tenantId.equals(dept.getTenantId())
                    && !SecurityUtils.isSuperAdmin()) {
                throw new BusinessException("用户租户必须与所属部门租户一致");
            }
            tenantId = dept.getTenantId();
        }
        if (!TenantContextHolder.canAccessTenant(tenantId)) {
            throw new BusinessException("无权操作其他租户的用户");
        }
        entity.setTenantId(tenantId);
    }

    /**
     * 平台超级管理员是受保护账号，不允许通过用户管理修改或删除。
     */
    private void assertNotSuperAdmin(SysUser user, String action) {
        if (isSuperAdminUser(user)) {
            throw new BusinessException("超级管理员不允许" + action);
        }
    }

    private boolean isSuperAdminUser(SysUser user) {
        if (user == null || user.getId() == null
                || !Security.BUILTIN_TENANT_ID.equals(user.getTenantId())) {
            return false;
        }
        return roleMapper.selectRolesByUserId(user.getId()).stream()
                .anyMatch(role -> Security.ROLE_SUPER_ADMIN.equals(role.getRoleCode()));
    }

    @Override
    public List<String> listRoleIdsByUserId(String userId) {
        return baseMapper.selectRoleIdsByUserId(userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resetPassword(String userId, String newPwd) {
        SysUser user = getById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        assertNotSuperAdmin(user, "修改");
        // 防跨租户
        if (!TenantContextHolder.canAccessTenant(user.getTenantId())) {
            throw new BusinessException("无权操作其他租户的用户");
        }
        // 空密码会被拼成 "null"+salt 存进去，等于把密码置成字面量 null
        if (newPwd == null || newPwd.isEmpty()) {
            throw new BusinessException("新密码不能为空");
        }
        String salt = generateSalt();
        user.setSalt(salt);
        user.setPassword(encryptPassword(newPwd, salt));
        user.setPwdUpdateTime(LocalDateTime.now());
        updateById(user);
    }

    @Override
    public UserProfileVo updateOwnProfile(SysUser patch) {
        String userId = SecurityUtils.getUserId();
        SysUser user = getById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        // 只开放基础资料字段；走 baseMapper 更新，理由见接口注释（本人自助修改，不受管理端超管保护钩子限制）
        SysUser update = new SysUser();
        update.setId(userId);
        update.setUserName(patch.getUserName());
        update.setPhone(patch.getPhone());
        update.setEmail(patch.getEmail());
        update.setGender(patch.getGender());
        update.setAvatar(patch.getAvatar());
        baseMapper.updateById(update);

        // 重建档案并刷新缓存（Redis + Sa Session），保证 Navbar/权限等立即读到最新资料
        UserProfileVo profile = buildProfile(userId);
        SecurityUtils.refreshLoginUser(profile);
        return profile;
    }

    @Override
    public void changeOwnPassword(String oldPassword, String newPassword) {
        if (StringUtils.isObjectBlank(oldPassword)) {
            throw new BusinessException("请输入当前密码");
        }
        if (StringUtils.isObjectBlank(newPassword)) {
            throw new BusinessException("请输入新密码");
        }
        if (newPassword.length() < 6 || newPassword.length() > 32) {
            throw new BusinessException("新密码长度须为 6-32 位");
        }
        if (oldPassword.equals(newPassword)) {
            throw new BusinessException("新密码不能与当前密码相同");
        }
        String userId = SecurityUtils.getUserId();
        SysUser user = getById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        if (!encryptPassword(oldPassword, user.getSalt()).equalsIgnoreCase(user.getPassword())) {
            throw new BusinessException("当前密码不正确");
        }
        // 同样绕过管理端更新钩子：本人改自己的密码，超管账号也允许
        String salt = generateSalt();
        SysUser update = new SysUser();
        update.setId(userId);
        update.setSalt(salt);
        update.setPassword(encryptPassword(newPassword, salt));
        update.setPwdUpdateTime(LocalDateTime.now());
        baseMapper.updateById(update);
    }

    /**
     * 使用 JDK 原生 MD5 加密：{@code MD5(rawPwd + salt)}。
     * <p>
     * 返回 32 位小写十六进制字符串，与 MySQL 存储保持一致。
     * </p>
     *
     * @param rawPwd 原始密码
     * @param salt   盐值
     * @return MD5 密文（32 位小写）
     */
    @Override
    public String encryptPassword(String rawPwd, String salt) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest((rawPwd + salt).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return toHexString(digest);
        } catch (NoSuchAlgorithmException e) {
            // MD5 在所有 JDK 中必存在，走到这里属于 JVM 配置异常
            throw new IllegalStateException("MD5 algorithm not available", e);
        }
    }

    /**
     * 生成 16 位十六进制随机盐（JDK SecureRandom，无第三方依赖）。
     *
     * @return 16 位十六进制字符串
     */
    @Override
    public String generateSalt() {
        SecureRandom random = new SecureRandom();
        byte[] bytes = new byte[8]; // 8 字节 = 16 位十六进制
        random.nextBytes(bytes);
        return toHexString(bytes);
    }

    /**
     * 合并多个角色的数据范围，取最宽的一个。
     * <p>优先级：ALL &gt; CUSTOM &gt; ORG_AND_CHILD &gt; ORG &gt; DEPT_AND_CHILD &gt; DEPT &gt; SELF。</p>
     *
     * @param roles 用户角色列表
     * @return 最宽数据范围字面量，角色均无数据范围时返回 {@link DataScope#SELF} 的值
     */
    private String mergeWidestDataScope(List<SysRole> roles) {
        String widest = DataScope.SELF.getValue();
        for (SysRole role : roles) {
            if (role.getDataScope() != null && priority(role.getDataScope()) > priority(widest)) {
                widest = role.getDataScope();
            }
        }
        return widest;
    }

    /**
     * 数据范围宽度优先级（数值越大越宽）。
     *
     * @param scope 数据范围字面量
     * @return 优先级，未知值返回 0
     */
    private int priority(String scope) {
        if (scope == null) {
            return 0;
        }
        switch (scope) {
            case "ALL": return 7;
            case "CUSTOM": return 6;
            case "ORG_AND_CHILD": return 5;
            case "ORG": return 4;
            case "DEPT_AND_CHILD": return 3;
            case "DEPT": return 2;
            case "SELF": return 1;
            default: return 0;
        }
    }

    /**
     * 解析用户所属机构：一次批量取回 ancestors 链上的节点后内存上溯。
     * <p>与字典 ORG 视图共用 {@link OrgUnits} 的纯函数，避免两处各写一套上溯逻辑。</p>
     *
     * @param dept 用户所在部门
     * @return 所属机构节点；找不到（数据异常）时返回 null
     */
    private SysDept resolveOrg(SysDept dept) {
        if (OrgUnits.isOrg(dept)) {
            return dept;
        }
        List<String> ancestorIds = OrgUnits.ancestorIds(dept == null ? null : dept.getAncestors());
        if (ancestorIds.isEmpty()) {
            return null;
        }
        return OrgUnits.resolveOrg(dept, OrgUnits.index(deptService.listByIds(ancestorIds)));
    }

    /**
     * 字节数组 → 小写十六进制字符串。
     */
    private String toHexString(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(HEX_CHARS[(b >> 4) & 0x0F]);
            sb.append(HEX_CHARS[b & 0x0F]);
        }
        return sb.toString();
    }
}
