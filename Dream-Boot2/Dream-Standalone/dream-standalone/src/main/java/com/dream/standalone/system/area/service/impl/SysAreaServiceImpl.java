package com.dream.standalone.system.area.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.dream.common.core.exception.BusinessException;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.dream.common.data.entity.CommonPageQuery;
import com.dream.common.data.service.impl.CommonServiceImpl;
import com.dream.standalone.system.area.entity.SysArea;
import com.dream.standalone.system.area.mapper.SysAreaMapper;
import com.dream.standalone.system.area.service.SysAreaService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.Serializable;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

/**
 * 行政区划 Service 实现。
 * <p>
 * shortCode / shortParentCode 由 {@link SysArea#setAreaCode(String)} /
 * {@link SysArea#setParentCode(String)} 自动推导；本类在写入前统一强制重算，
 * 客户端传入的 shortCode / shortParentCode 一律忽略，保证双码永不失配。
 * </p>
 * <h3>存储保护规则</h3>
 * <ul>
 *   <li>areaCode 仅允许 6 / 9 / 12 位纯数字补0完整码（GB/T 2260 + 统计用区划代码）</li>
 *   <li>parentCode 为空自动归为根 {@code "0"}；非根时父级必须已存在</li>
 *   <li>areaCode 唯一性在写入前友好校验（不依赖数据库唯一约束报错）</li>
 *   <li>存在下级节点时：禁止删除，且禁止变更 areaCode / parentCode（防止子树失联）；
 *       叶子节点允许改码，short 码自动随之重算</li>
 * </ul>
 *
 * @author dream
 */
@Service
public class SysAreaServiceImpl
        extends CommonServiceImpl<SysAreaMapper, SysArea>
        implements SysAreaService {

    @Override
    public IPage<SysArea> findPage(CommonPageQuery<SysArea> pageQuery) {
        if (pageQuery.getOrderFields() == null || pageQuery.getOrderFields().isEmpty()) {
            pageQuery.addOrder("sort_no", true);
            pageQuery.addOrder("id", true);
        }
        return super.findPage(pageQuery);
    }

    /** 根节点父级标识 */
    private static final String ROOT_PARENT = "0";

    /** 合法的补0完整码长度：6 位县级 / 9 位乡镇级 / 12 位村级 */
    private static final List<Integer> VALID_CODE_LENGTHS = Arrays.asList(6, 9, 12);

    /**
     * 新增前：格式 / 父级 / 唯一性校验，并强制重算简码。
     *
     * @param entity 待新增实体
     */
    @Override
    protected void beforeAdd(SysArea entity) {
        normalizeAndValidate(entity, null);
    }

    /**
     * 修改前：同新增校验；存在下级时禁止变更代码或父级归属。
     *
     * @param oldEntity 数据库旧值
     * @param newEntity 待修改新值
     */
    @Override
    protected void beforeUpdate(SysArea oldEntity, SysArea newEntity) {
        normalizeAndValidate(newEntity, oldEntity);
        boolean codeChanged = !Objects.equals(oldEntity.getAreaCode(), newEntity.getAreaCode());
        boolean parentChanged = !Objects.equals(oldEntity.getParentCode(), newEntity.getParentCode());
        if ((codeChanged || parentChanged) && hasChildren(oldEntity.getAreaCode())) {
            throw new BusinessException("该区域存在下级节点，禁止变更区划代码或父级归属");
        }
    }

    /**
     * 删除前：存在下级节点时拒绝删除。
     *
     * @param id 主键
     * @return 是否删除成功
     */
    @Override
    public boolean removeById(Serializable id) {
        SysArea entity = baseMapper.selectById(id);
        if (entity != null && hasChildren(entity.getAreaCode())) {
            throw new BusinessException("该区域存在下级节点，请先删除下级: " + entity.getAreaName());
        }
        return super.removeById(id);
    }

    /**
     * 批量删除前：任一节点存在下级即整体拒绝。
     * <p>参数使用原生 {@link Collection} 擦除类型，与父类 override 签名保持一致。</p>
     *
     * @param ids 主键集合
     * @return 是否删除成功
     */
    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public boolean removeByIds(Collection ids) {
        List<SysArea> entities = baseMapper.selectByIds((Collection<? extends Serializable>) ids);
        for (SysArea entity : entities) {
            if (hasChildren(entity.getAreaCode())) {
                throw new BusinessException("该区域存在下级节点，请先删除下级: " + entity.getAreaName());
            }
        }
        return super.removeByIds(ids);
    }

    /**
     * 归一化并校验：格式 → 父级存在性 → 唯一性 → 强制重算简码。
     *
     * @param entity    待写入实体（会被就地修正）
     * @param oldEntity 数据库旧值；新增场景传 {@code null}
     */
    private void normalizeAndValidate(SysArea entity, SysArea oldEntity) {
        String areaCode = entity.getAreaCode();
        if (!StringUtils.hasText(areaCode) || !areaCode.matches("\\d+")
                || !VALID_CODE_LENGTHS.contains(areaCode.length())) {
            throw new BusinessException("区划代码必须为 6/9/12 位纯数字补0完整码");
        }
        String parentCode = StringUtils.hasText(entity.getParentCode()) ? entity.getParentCode() : ROOT_PARENT;

        if (!ROOT_PARENT.equals(parentCode)) {
            Long parentCount = baseMapper.selectCount(Wrappers.<SysArea>lambdaQuery()
                    .eq(SysArea::getAreaCode, parentCode));
            if (parentCount == 0) {
                throw new BusinessException("父级区划不存在: " + parentCode);
            }
        }

        boolean needUniqueCheck = oldEntity == null || !Objects.equals(oldEntity.getAreaCode(), areaCode);
        if (needUniqueCheck) {
            Long duplicateCount = baseMapper.selectCount(Wrappers.<SysArea>lambdaQuery()
                    .eq(SysArea::getAreaCode, areaCode));
            if (duplicateCount > 0) {
                throw new BusinessException("区划代码已存在: " + areaCode);
            }
        }

        // 强制重算简码，覆盖客户端可能传入的 shortCode / shortParentCode
        entity.setParentCode(parentCode);
        entity.setAreaCode(areaCode);
    }

    /**
     * 判断指定补0码下是否存在直接下级节点。
     *
     * @param areaCode 补0完整码
     * @return true=存在下级
     */
    private boolean hasChildren(String areaCode) {
        return baseMapper.selectCount(Wrappers.<SysArea>lambdaQuery()
                .eq(SysArea::getParentCode, areaCode)) > 0;
    }
}
