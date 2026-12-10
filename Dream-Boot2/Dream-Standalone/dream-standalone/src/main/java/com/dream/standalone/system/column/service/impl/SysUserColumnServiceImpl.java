package com.dream.standalone.system.column.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.dream.common.core.exception.BusinessException;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.dream.common.data.entity.CommonPageQuery;
import com.dream.common.data.service.impl.CommonServiceImpl;
import com.dream.common.data.utils.SqlIdentifierUtils;
import com.dream.common.security.utils.SecurityUtils;
import com.dream.standalone.system.column.dto.UserColumnSaveDto;
import com.dream.standalone.system.column.entity.SysColumnDefine;
import com.dream.standalone.system.column.entity.SysUserColumn;
import com.dream.standalone.system.column.mapper.SysUserColumnMapper;
import com.dream.standalone.system.column.service.SysColumnDefineService;
import com.dream.standalone.system.column.service.SysUserColumnService;
import com.dream.standalone.system.column.vo.ColumnViewVo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 用户自定义列 Service 实现。
 * <h3>合并规则</h3>
 * <ol>
 *   <li>用户无记录：可见性取列定义的 {@code defaultVisible}</li>
 *   <li>用户有记录：仅选中列可见；{@code sortNo}/{@code width}/{@code fixed} 用户值非空优先，否则回落定义</li>
 *   <li>{@code mustShow} 列无论用户是否选择，一律强制可见</li>
 * </ol>
 *
 * @author dream
 */
@Service
@RequiredArgsConstructor
public class SysUserColumnServiceImpl
        extends CommonServiceImpl<SysUserColumnMapper, SysUserColumn>
        implements SysUserColumnService {

    @Override
    public IPage<SysUserColumn> findPage(CommonPageQuery<SysUserColumn> pageQuery) {
        if (pageQuery.getOrderFields() == null || pageQuery.getOrderFields().isEmpty()) {
            pageQuery.addOrder("sort_no", true);
            pageQuery.addOrder("id", true);
        }
        return super.findPage(pageQuery);
    }

    /** 标志位：1=是（启用 / 必须展示 / 默认显示 / 可排序，字典 sys_yes_no） */
    private static final String FLAG_YES = "1";

    /** 列定义状态：启用 */
    private static final String STATUS_ENABLED = "0";

    private final SysColumnDefineService sysColumnDefineService;

    @Override
    public List<ColumnViewVo> getPageColumns(String pageKey) {
        validatePageKey(pageKey);
        String userId = SecurityUtils.getUserId();
        List<SysColumnDefine> defines = listEnabledDefines(pageKey);
        List<SysUserColumn> userColumns = baseMapper.selectList(Wrappers.<SysUserColumn>lambdaQuery()
                .eq(SysUserColumn::getUserId, userId)
                .eq(SysUserColumn::getPageKey, pageKey));
        Map<String, SysUserColumn> userColumnMap = new HashMap<>(userColumns.size());
        for (SysUserColumn userColumn : userColumns) {
            userColumnMap.put(userColumn.getColumnId(), userColumn);
        }
        boolean customized = !userColumns.isEmpty();
        List<ColumnViewVo> result = new ArrayList<>(defines.size());
        for (SysColumnDefine define : defines) {
            result.add(buildView(define, userColumnMap.get(define.getId()), customized));
        }
        result.sort(Comparator.comparing(
                view -> view.getSortNo() == null ? Integer.MAX_VALUE : view.getSortNo()));
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void savePageColumns(String pageKey, List<UserColumnSaveDto> columns) {
        validatePageKey(pageKey);
        String userId = SecurityUtils.getUserId();
        List<SysColumnDefine> defines = listEnabledDefines(pageKey);
        Map<String, SysColumnDefine> defineMap = new HashMap<>(defines.size());
        for (SysColumnDefine define : defines) {
            defineMap.put(define.getId(), define);
        }
        // 按 columnId 去重（后提交者覆盖前者），避免重复列触发唯一约束
        Map<String, UserColumnSaveDto> submitMap = new LinkedHashMap<>();
        if (columns != null) {
            for (UserColumnSaveDto item : columns) {
                if (item == null || !StringUtils.hasText(item.getColumnId())) {
                    continue;
                }
                if (!defineMap.containsKey(item.getColumnId())) {
                    throw BusinessException.badRequest("列定义不存在或不属于当前页面: " + item.getColumnId());
                }
                submitMap.put(item.getColumnId(), item);
            }
        }
        // 必须展示列强制纳入，避免用户未提交时记录缺失
        for (SysColumnDefine define : defines) {
            if (FLAG_YES.equals(define.getMustShow()) && !submitMap.containsKey(define.getId())) {
                UserColumnSaveDto dto = new UserColumnSaveDto();
                dto.setColumnId(define.getId());
                submitMap.put(define.getId(), dto);
            }
        }
        // 覆盖式保存：先整页删除，再批量插入
        baseMapper.delete(Wrappers.<SysUserColumn>lambdaQuery()
                .eq(SysUserColumn::getUserId, userId)
                .eq(SysUserColumn::getPageKey, pageKey));
        if (submitMap.isEmpty()) {
            return;
        }
        List<SysUserColumn> records = new ArrayList<>(submitMap.size());
        for (UserColumnSaveDto item : submitMap.values()) {
            SysUserColumn record = new SysUserColumn();
            record.setUserId(userId);
            record.setPageKey(pageKey);
            record.setColumnId(item.getColumnId());
            record.setSortNo(item.getSortNo());
            record.setWidth(item.getWidth());
            record.setFixed(item.getFixed());
            records.add(record);
        }
        saveBatch(records);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resetPageColumns(String pageKey) {
        validatePageKey(pageKey);
        String userId = SecurityUtils.getUserId();
        baseMapper.delete(Wrappers.<SysUserColumn>lambdaQuery()
                .eq(SysUserColumn::getUserId, userId)
                .eq(SysUserColumn::getPageKey, pageKey));
    }

    /**
     * 查询指定页面下启用状态的列定义，按显示顺序升序。
     *
     * @param pageKey 页面标识
     * @return 列定义列表
     */
    private List<SysColumnDefine> listEnabledDefines(String pageKey) {
        return sysColumnDefineService.list(Wrappers.<SysColumnDefine>lambdaQuery()
                .eq(SysColumnDefine::getPageKey, pageKey)
                .eq(SysColumnDefine::getStatus, STATUS_ENABLED)
                .orderByAsc(SysColumnDefine::getSortNo));
    }

    /**
     * 构建单列的合并视图。
     *
     * @param define       列定义
     * @param userColumn   当前用户的自定义配置，可为 {@code null}
     * @param customized   当前用户在该页面是否已有自定义记录
     * @return 合并视图
     */
    private ColumnViewVo buildView(SysColumnDefine define, SysUserColumn userColumn, boolean customized) {
        ColumnViewVo view = new ColumnViewVo();
        view.setId(define.getId());
        view.setPageKey(define.getPageKey());
        view.setColumnName(define.getColumnName());
        // 表别名与拼接后的查询/排序列名：别名默认为空时 queryColumn 就是裸字段名
        view.setTableAlias(define.getTableAlias());
        view.setQueryColumn(StringUtils.hasText(define.getColumnName())
                ? SqlIdentifierUtils.qualifyColumn(define.getTableAlias(), define.getColumnName())
                : null);
        view.setField(define.getField());
        view.setLabel(define.getLabel());
        boolean mustShow = FLAG_YES.equals(define.getMustShow());
        view.setMustShow(mustShow);
        view.setDefaultVisible(FLAG_YES.equals(define.getDefaultVisible()));
        boolean visible = customized ? userColumn != null : view.getDefaultVisible();
        if (mustShow) {
            visible = true;
        }
        view.setVisible(visible);
        view.setSortNo(define.getSortNo());
        view.setWidth(define.getWidth());
        view.setMinWidth(define.getMinWidth());
        view.setAlign(define.getAlign());
        view.setFixed(define.getFixed());
        view.setSortable(FLAG_YES.equals(define.getSortable()));
        // 渲染元数据不参与用户合并，始终取自列定义
        view.setShowType(define.getShowType());
        view.setDictCode(define.getDictCode());
        view.setCopyable(FLAG_YES.equals(define.getCopyable()));
        view.setClickable(FLAG_YES.equals(define.getClickable()));
        view.setActiveValue(define.getActiveValue());
        view.setInactiveValue(define.getInactiveValue());
        view.setChangeConfirm(FLAG_YES.equals(define.getChangeConfirm()));
        view.setFormat(define.getFormat());
        if (userColumn != null) {
            if (userColumn.getSortNo() != null) {
                view.setSortNo(userColumn.getSortNo());
            }
            if (userColumn.getWidth() != null) {
                view.setWidth(userColumn.getWidth());
            }
            if (StringUtils.hasText(userColumn.getFixed())) {
                view.setFixed(userColumn.getFixed());
            }
        }
        return view;
    }

    /**
     * 校验页面标识非空。
     *
     * @param pageKey 页面标识
     */
    private void validatePageKey(String pageKey) {
        if (!StringUtils.hasText(pageKey)) {
            throw BusinessException.badRequest("页面标识不能为空");
        }
    }
}
