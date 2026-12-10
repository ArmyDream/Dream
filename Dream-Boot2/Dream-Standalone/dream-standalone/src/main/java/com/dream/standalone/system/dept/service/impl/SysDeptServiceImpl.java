package com.dream.standalone.system.dept.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.dream.common.core.enums.DataScope;
import com.dream.common.core.exception.BusinessException;
import com.dream.common.core.vo.sys.UserProfileVo;
import com.dream.common.data.entity.CommonPageQuery;
import com.dream.common.data.service.impl.CommonServiceImpl;
import com.dream.common.security.utils.SecurityUtils;
import com.dream.common.tool.utils.StringUtils;
import com.dream.standalone.config.TenantContextHolder;
import com.dream.standalone.system.dept.entity.SysDept;
import com.dream.standalone.system.dept.mapper.SysDeptMapper;
import com.dream.standalone.system.dept.service.SysDeptService;
import com.dream.standalone.system.dept.support.OrgUnits;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 部门 Service 实现。
 *
 * @author dream
 */
@Service
public class SysDeptServiceImpl
        extends CommonServiceImpl<SysDeptMapper, SysDept>
        implements SysDeptService {

    @Override
    public IPage<SysDept> findPage(CommonPageQuery<SysDept> pageQuery) {
        if (pageQuery.getOrderFields() == null || pageQuery.getOrderFields().isEmpty()) {
            pageQuery.addOrder("sort_no", true);
            pageQuery.addOrder("id", true);
        }
        return super.findPage(pageQuery);
    }

    /** 根部门在 sys_dept.parent_id 中的约定值 */
    private static final String ROOT_PARENT_ID = "0";

    @Override
    public List<SysDept> listAllEnabled() {
        return list(new LambdaQueryWrapper<SysDept>()
                .eq(SysDept::getStatus, "0")
                .orderByAsc(SysDept::getParentId)
                .orderByAsc(SysDept::getSortNo));
    }

    @Override
    public List<SysDept> listChildrenAndSelf(String deptId) {
        // 三种命中位置：串首 "100,%"、串中 "%,100,%"、串尾 "%,100"；匹配串在 Java 侧拼，
        // SQL 只留 LIKE ?，换数据库方言不需要改语句
        List<String> ancestorPatterns = Arrays.asList(
                deptId + ",%", "%," + deptId + ",%", "%," + deptId);
        return baseMapper.selectChildrenAndSelf(deptId, ancestorPatterns);
    }

    @Override
    public List<SysDept> listTreeForCurrentUser() {
        // 管理员维持原行为：当前租户全量部门树
        if (SecurityUtils.isPrivileged()) {
            return list(new LambdaQueryWrapper<SysDept>()
                    .orderByAsc(SysDept::getParentId)
                    .orderByAsc(SysDept::getSortNo));
        }
        UserProfileVo me = SecurityUtils.getLoginUserQuietly();
        if (me == null || me.getDept() == null || StringUtils.isObjectBlank(me.getDept().getId())) {
            return Collections.emptyList();
        }
        // 普通用户默认只看自身部门 + ancestors 链上的上级部门/机构，不含兄弟部门
        String deptId = me.getDept().getId();
        Set<String> ids = new LinkedHashSet<>(OrgUnits.ancestorIds(me.getDept().getAncestors()));
        ids.add(deptId);
        // 本部门及以下：把自身子树也放进树，前端点击父级部门时能带出下级部门数据
        if (DataScope.DEPT_AND_CHILD.getValue().equals(me.getDataScope())) {
            listChildrenAndSelf(deptId).forEach(dept -> {
                if (!StringUtils.isObjectBlank(dept.getId())) {
                    ids.add(dept.getId());
                }
            });
        }
        return list(new LambdaQueryWrapper<SysDept>()
                .in(SysDept::getId, ids)
                .orderByAsc(SysDept::getParentId)
                .orderByAsc(SysDept::getSortNo));
    }

    @Override
    protected void beforeAdd(SysDept entity) {
        super.beforeAdd(entity);
        applyTenantForCreate(entity);
    }

    @Override
    protected void beforeUpdate(SysDept oldEntity, SysDept newEntity) {
        super.beforeUpdate(oldEntity, newEntity);
        validateTenantForUpdate(oldEntity, newEntity);
        syncAncestors(oldEntity, newEntity);
    }

    /**
     * 根部门允许超管指定租户；子级必须继承父节点租户。
     */
    private void applyTenantForCreate(SysDept entity) {
        if (entity == null) {
            return;
        }
        String parentId = entity.getParentId();
        if (StringUtils.isObjectBlank(parentId)) {
            parentId = ROOT_PARENT_ID;
            entity.setParentId(parentId);
        }
        if (ROOT_PARENT_ID.equals(parentId)) {
            entity.setAncestors(ROOT_PARENT_ID);
            if (StringUtils.isObjectBlank(entity.getTenantId())) {
                entity.setTenantId(TenantContextHolder.get());
            }
        } else {
            SysDept parent = getById(parentId);
            if (parent == null) {
                throw new BusinessException("上级部门不存在");
            }
            entity.setTenantId(parent.getTenantId());
            entity.setAncestors(buildAncestors(parent));
        }
        if (!TenantContextHolder.canAccessTenant(entity.getTenantId())) {
            throw new BusinessException("无权在该租户下新增部门");
        }
    }

    private String buildAncestors(SysDept parent) {
        String parentAncestors = StringUtils.isObjectNotBlank(parent.getAncestors())
            ? parent.getAncestors() : ROOT_PARENT_ID;
        return parentAncestors + "," + parent.getId();
    }

    /**
     * 重算自身祖级链；上级变化时把整棵子树的祖级前缀一起替换。
     */
    private void syncAncestors(SysDept oldEntity, SysDept newEntity) {
        if (newEntity == null) {
            return;
        }
        String parentId = newEntity.getParentId();
        String newAncestors;
        if (ROOT_PARENT_ID.equals(parentId)) {
            newAncestors = ROOT_PARENT_ID;
        } else {
            SysDept parent = getById(parentId);
            if (parent == null) {
                throw new BusinessException("上级部门不存在");
            }
            newAncestors = buildAncestors(parent);
        }
        newEntity.setAncestors(newAncestors);

        if (oldEntity == null || oldEntity.getId() == null) {
            return;
        }
        String oldAncestors = StringUtils.isObjectNotBlank(oldEntity.getAncestors())
            ? oldEntity.getAncestors() : ROOT_PARENT_ID;
        if (Objects.equals(oldAncestors, newAncestors)) {
            return;
        }
        String oldPrefix = oldAncestors + "," + oldEntity.getId();
        String newPrefix = newAncestors + "," + oldEntity.getId();
        for (SysDept child : listChildrenAndSelf(oldEntity.getId())) {
            if (Objects.equals(child.getId(), oldEntity.getId())) {
                continue;
            }
            String ancestors = child.getAncestors();
            if (StringUtils.isObjectBlank(ancestors) || !ancestors.startsWith(oldPrefix)) {
                continue;
            }
            SysDept patch = new SysDept();
            patch.setId(child.getId());
            patch.setAncestors(newPrefix + ancestors.substring(oldPrefix.length()));
            baseMapper.updateById(patch);
        }
    }

    /**
     * 部门所属租户创建后不可修改；上级部门必须与当前部门同租户。
     */
    private void validateTenantForUpdate(SysDept oldEntity, SysDept newEntity) {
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
        if (oldEntity != null && !Objects.equals(oldTenantId, targetTenantId)) {
            throw new BusinessException("部门所属租户不允许修改");
        }
        String parentId = newEntity.getParentId();
        if (StringUtils.isObjectBlank(parentId)) {
            parentId = ROOT_PARENT_ID;
            newEntity.setParentId(parentId);
        }
        if (!ROOT_PARENT_ID.equals(parentId)) {
            SysDept parent = getById(parentId);
            if (parent == null) {
                throw new BusinessException("上级部门不存在");
            }
            if (!Objects.equals(parent.getTenantId(), targetTenantId)) {
                throw new BusinessException("上级部门与部门租户不一致");
            }
            if (oldEntity != null && oldEntity.getId() != null) {
                if (Objects.equals(parentId, oldEntity.getId())) {
                    throw new BusinessException("上级部门不能选择自身");
                }
                String parentAncestors = "," + (parent.getAncestors() == null ? "" : parent.getAncestors()) + ",";
                if (parentAncestors.contains("," + oldEntity.getId() + ",")) {
                    throw new BusinessException("上级部门不能选择自身或下级");
                }
            }
        }
        if (!TenantContextHolder.canAccessTenant(targetTenantId)) {
            throw new BusinessException("无权操作其他租户的部门");
        }
    }
}
