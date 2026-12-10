package com.dream.standalone.system.column.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.dream.common.core.exception.BusinessException;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.dream.common.data.entity.CommonPageQuery;
import com.dream.common.data.service.impl.CommonServiceImpl;
import com.dream.standalone.system.column.entity.SysColumnDefine;
import com.dream.standalone.system.column.entity.SysUserColumn;
import com.dream.standalone.system.column.mapper.SysColumnDefineMapper;
import com.dream.standalone.system.column.mapper.SysUserColumnMapper;
import com.dream.standalone.system.column.service.SysColumnDefineService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.Serializable;
import java.util.Arrays;
import java.util.Collection;

/**
 * 列表列定义 Service 实现。
 * <p>
 * 列定义被删除后，所属用户的自定义记录已无意义，因此在删除成功后级联清理
 * {@code sys_user_column} 中 {@code column_id} 命中的行，避免产生孤儿数据。
 * </p>
 * <p>
 * 新增 / 修改时校验单元格渲染配置（{@code show_type} 白名单、开关列取值成对、标志位只认 0/1），
 * 把错误挡在写库之前，而不是留到前端渲染时才暴露。
 * </p>
 *
 * @author dream
 */
@Service
@RequiredArgsConstructor
public class SysColumnDefineServiceImpl
        extends CommonServiceImpl<SysColumnDefineMapper, SysColumnDefine>
        implements SysColumnDefineService {

    @Override
    public IPage<SysColumnDefine> findPage(CommonPageQuery<SysColumnDefine> pageQuery) {
        if (pageQuery.getOrderFields() == null || pageQuery.getOrderFields().isEmpty()) {
            pageQuery.addOrder("sort_no", true);
            pageQuery.addOrder("id", true);
        }
        return super.findPage(pageQuery);
    }

    /** 标志位：1=是（字典 sys_yes_no） */
    private static final String FLAG_YES = "1";

    /** 标志位：0=否（字典 sys_yes_no） */
    private static final String FLAG_NO = "0";

    /** 默认单元格渲染类型（纯文本） */
    private static final String DEFAULT_SHOW_TYPE = "text";

    /** 开关渲染类型（必须成对配置开启值与关闭值） */
    private static final String SHOW_TYPE_SWITCH = "switch";

    /**
     * 支持的渲染类型。新增渲染方式只改这里并补字典 {@code sys_column_show_type}，
     * 不加新列；前端遇到未识别的值一律按 {@code text} 渲染，保证旧前端不会被新配置打挂。
     */
    private static final String[] SHOW_TYPES = {"text", "tag", "switch", "image"};

    private final SysUserColumnMapper sysUserColumnMapper;

    /**
     * 新增列定义前补默认渲染配置并校验。
     *
     * @param entity 待新增列定义
     */
    @Override
    protected void beforeAdd(SysColumnDefine entity) {
        super.beforeAdd(entity);
        validateRenderConfig(entity, null, true);
    }

    /**
     * 修改列定义前校验渲染配置。
     * <p>
     * 更新沿用 MyBatis-Plus「非空才写」策略，因此空字段不补默认值，交叉校验用原数据兜底，
     * 避免部分提交把已保存的渲染配置重置回默认。
     * </p>
     *
     * @param oldEntity 原数据
     * @param newEntity 新数据
     */
    @Override
    protected void beforeUpdate(SysColumnDefine oldEntity, SysColumnDefine newEntity) {
        super.beforeUpdate(oldEntity, newEntity);
        validateRenderConfig(newEntity, oldEntity, false);
    }

    /**
     * 校验并归一单元格渲染配置。
     *
     * @param entity       待保存实体
     * @param oldEntity    原数据，更新时用于兜底；新增时为 {@code null}
     * @param fillDefaults 是否把空值补成默认（仅新增）
     */
    private void validateRenderConfig(SysColumnDefine entity, SysColumnDefine oldEntity, boolean fillDefaults) {
        if (entity == null) {
            return;
        }
        String showType = firstText(entity.getShowType(), oldEntity == null ? null : oldEntity.getShowType());
        if (showType != null && !Arrays.asList(SHOW_TYPES).contains(showType)) {
            throw BusinessException.badRequest("列渲染类型不支持: " + showType + "，可选 " + String.join("/", SHOW_TYPES));
        }
        if (showType == null && fillDefaults) {
            showType = DEFAULT_SHOW_TYPE;
        }
        if (showType != null) {
            entity.setShowType(showType);
        }
        entity.setCopyable(normalizeFlag(entity.getCopyable(), fillDefaults));
        entity.setClickable(normalizeFlag(entity.getClickable(), fillDefaults));
        entity.setChangeConfirm(normalizeFlag(entity.getChangeConfirm(), fillDefaults));
        if (SHOW_TYPE_SWITCH.equals(showType)) {
            String activeValue = firstText(entity.getActiveValue(), oldEntity == null ? null : oldEntity.getActiveValue());
            String inactiveValue = firstText(entity.getInactiveValue(), oldEntity == null ? null : oldEntity.getInactiveValue());
            if (activeValue == null || inactiveValue == null) {
                throw BusinessException.badRequest("开关列必须同时配置开启值与关闭值（activeValue / inactiveValue）");
            }
            if (activeValue.equals(inactiveValue)) {
                throw BusinessException.badRequest("开关列的开启值与关闭值不能相同");
            }
            entity.setActiveValue(activeValue);
            entity.setInactiveValue(inactiveValue);
        }
    }

    /**
     * 标志位归一：只接受 0/1；空值在新增时补默认（否），更新时保持 {@code null} 交由非空更新策略跳过该列。
     *
     * @param submitted    提交值
     * @param fillDefaults 是否补默认
     * @return 归一后的标志位，或 {@code null}
     */
    private String normalizeFlag(String submitted, boolean fillDefaults) {
        String flag = trimToNull(submitted);
        if (flag == null) {
            return fillDefaults ? FLAG_NO : null;
        }
        if (!FLAG_YES.equals(flag) && !FLAG_NO.equals(flag)) {
            throw BusinessException.badRequest("标志位取值只能是 0（否）或 1（是）: " + submitted);
        }
        return flag;
    }

    /**
     * 取第一个非空白值。
     *
     * @param submitted 提交值
     * @param fallback  兜底值
     * @return 去空格后的值，两者都空时返回 {@code null}
     */
    private String firstText(String submitted, String fallback) {
        String value = trimToNull(submitted);
        return value != null ? value : trimToNull(fallback);
    }

    /**
     * 去首尾空格，空串转 {@code null}。
     *
     * @param value 原值
     * @return 去空格后的值，空白返回 {@code null}
     */
    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /**
     * 根据主键删除列定义，并级联清理用户自定义记录。
     *
     * @param id 列定义ID
     * @return 是否删除成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean removeById(Serializable id) {
        boolean success = super.removeById(id);
        if (success) {
            sysUserColumnMapper.delete(Wrappers.<SysUserColumn>lambdaQuery()
                    .eq(SysUserColumn::getColumnId, String.valueOf(id)));
        }
        return success;
    }

    /**
     * 根据主键批量删除列定义，并级联清理用户自定义记录。
     * <p>
     * 参数沿用原生 {@link Collection} 类型（擦除泛型），以同时覆盖
     * {@code IRepository#removeByIds(Collection)} 与 {@code IService#removeByIds(Collection)}。
     * </p>
     *
     * @param ids 列定义ID列表
     * @return 是否删除成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @SuppressWarnings({"rawtypes", "unchecked"})
    public boolean removeByIds(Collection ids) {
        if (ids == null || ids.isEmpty()) {
            return false;
        }
        boolean success = super.removeByIds(ids);
        if (success) {
            sysUserColumnMapper.delete(Wrappers.<SysUserColumn>lambdaQuery()
                    .in(SysUserColumn::getColumnId, ids));
        }
        return success;
    }
}
