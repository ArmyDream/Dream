package com.dream.standalone.system.post.service.impl;

import com.dream.common.core.constant.Security;
import com.dream.common.core.exception.BusinessException;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.dream.common.data.entity.CommonPageQuery;
import com.dream.common.data.service.impl.CommonServiceImpl;
import com.dream.common.security.utils.SecurityUtils;
import com.dream.common.tool.utils.StringUtils;
import com.dream.standalone.config.TenantContextHolder;
import com.dream.standalone.system.post.entity.SysPost;
import com.dream.standalone.system.post.mapper.SysPostMapper;
import com.dream.standalone.system.post.service.SysPostService;
import com.dream.standalone.system.role.mapper.SysRoleMapper;
import com.dream.standalone.system.user.entity.SysUser;
import com.dream.standalone.system.user.mapper.SysUserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/**
 * 岗位 Service 实现。
 *
 * @author dream
 */
@Service
public class SysPostServiceImpl
        extends CommonServiceImpl<SysPostMapper, SysPost>
        implements SysPostService {

    @Override
    public IPage<SysPost> findPage(CommonPageQuery<SysPost> pageQuery) {
        if (pageQuery.getOrderFields() == null || pageQuery.getOrderFields().isEmpty()) {
            pageQuery.addOrder("sort_no", true);
            pageQuery.addOrder("id", true);
        }
        return super.findPage(pageQuery);
    }

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;

    public SysPostServiceImpl(SysUserMapper userMapper, SysRoleMapper roleMapper) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
    }

    @Override
    public SysPost getByPostCode(String postCode) {
        // 取首行，等价于原先写死在 SQL 里的 LIMIT 1，但不带数据库方言
        List<SysPost> list = baseMapper.selectByPostCode(postCode);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignPosts(String userId, List<String> postIds) {
        // 防跨租户：校验 userId 属于当前租户（平台超管跨租户直通）
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        String targetTenantId = user.getTenantId();
        if (!TenantContextHolder.canAccessTenant(targetTenantId)) {
            throw new BusinessException("无权操作其他租户的用户");
        }
        if (isSuperAdminUser(user)) {
            throw new BusinessException("超级管理员不允许修改");
        }
        // 防跨租户：校验所有 postIds 属于目标用户所在租户
        if (postIds != null && !postIds.isEmpty()) {
            java.util.List<SysPost> found = baseMapper.selectBatchIds(postIds);
            long distinct = postIds.stream().distinct().count();
            if (found.stream().anyMatch(p -> !targetTenantId.equals(p.getTenantId()))) {
                throw new BusinessException("包含非本租户岗位，禁止分配");
            }
            // 不存在/已删除的 postId 不补数量校验就会写进孤儿关联
            if (found.size() != distinct) {
                throw new BusinessException("包含不存在的岗位，禁止分配");
            }
        }
        baseMapper.deleteUserPosts(userId, targetTenantId);
        if (postIds != null && !postIds.isEmpty()) {
            baseMapper.insertUserPosts(userId, postIds);
        }
    }

    @Override
    protected void beforeAdd(SysPost entity) {
        super.beforeAdd(entity);
        applyTenantForCreate(entity);
    }

    @Override
    protected void beforeUpdate(SysPost oldEntity, SysPost newEntity) {
        super.beforeUpdate(oldEntity, newEntity);
        validateUpdateIdentity(oldEntity, newEntity);
    }

    /**
     * 平台超管可指定任意租户创建岗位；普通用户只能使用当前租户。
     */
    private void applyTenantForCreate(SysPost entity) {
        if (entity == null) {
            return;
        }
        if (StringUtils.isObjectBlank(entity.getTenantId())) {
            entity.setTenantId(TenantContextHolder.get());
        }
        if (!TenantContextHolder.canAccessTenant(entity.getTenantId())) {
            throw new BusinessException("无权操作其他租户的岗位");
        }
    }

    /**
     * 平台超管可修改岗位编码与所属租户；岗位已分配给用户时不允许改这两项。
     */
    private void validateUpdateIdentity(SysPost oldEntity, SysPost newEntity) {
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
            && !Objects.equals(oldEntity.getPostCode(), newEntity.getPostCode());
        boolean tenantChanged = oldEntity != null && !Objects.equals(oldTenantId, targetTenantId);
        if (codeChanged || tenantChanged) {
            if (!SecurityUtils.isSuperAdmin()) {
                throw new BusinessException("只有超级管理员可以修改岗位编码或所属租户");
            }
            if (baseMapper.countUsersByPostId(oldEntity.getId()) > 0) {
                String target = codeChanged && tenantChanged
                    ? "岗位编码和所属租户" : (codeChanged ? "岗位编码" : "所属租户");
                throw new BusinessException("岗位已被用户使用，不允许修改" + target);
            }
        }
        if (!TenantContextHolder.canAccessTenant(targetTenantId)) {
            throw new BusinessException("无权操作其他租户的岗位");
        }
    }

    @Override
    public List<String> listPostIdsByUserId(String userId) {
        return baseMapper.selectPostIdsByUserId(userId);
    }

    @Override
    public List<String> listUserIdsByPostId(String postId) {
        return baseMapper.selectUserIdsByPostId(postId);
    }

    private boolean isSuperAdminUser(SysUser user) {
        if (user == null || !Security.BUILTIN_TENANT_ID.equals(user.getTenantId())) {
            return false;
        }
        return roleMapper.selectRolesByUserId(user.getId()).stream()
                .anyMatch(role -> Security.ROLE_SUPER_ADMIN.equals(role.getRoleCode()));
    }
}
