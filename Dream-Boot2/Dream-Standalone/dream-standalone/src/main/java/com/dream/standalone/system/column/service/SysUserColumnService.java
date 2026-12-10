package com.dream.standalone.system.column.service;

import com.dream.common.data.service.CommonService;
import com.dream.standalone.system.column.dto.UserColumnSaveDto;
import com.dream.standalone.system.column.entity.SysUserColumn;
import com.dream.standalone.system.column.vo.ColumnViewVo;

import java.util.List;

/**
 * 用户自定义列 Service（关联表，用户身份取自登录上下文，禁止外部传入）。
 *
 * @author dream
 */
public interface SysUserColumnService extends CommonService<SysUserColumn> {

    /**
     * 查询指定页面的列合并视图。
     * <p>
     * 始终返回该页面下状态为启用的<b>全部</b>列（前端配置面板需要全集），
     * 逐列合并当前用户的可见性、显示顺序、列宽与固定列。
     * 用户无任何自定义记录时，可见性取列定义的默认值。
     * </p>
     *
     * @param pageKey 页面标识（如 sys:user）
     * @return 合并视图列表，按显示顺序升序
     */
    List<ColumnViewVo> getPageColumns(String pageKey);

    /**
     * 覆盖式保存当前用户在指定页面的可见列清单。
     * <p>
     * 先按 {@code user_id + page_key} 整页删除再批量插入；提交未包含的「必须展示」列
     * 会被自动补全，确保强制展示列始终有记录。
     * </p>
     *
     * @param pageKey 页面标识
     * @param columns 用户提交的可见列清单
     */
    void savePageColumns(String pageKey, List<UserColumnSaveDto> columns);

    /**
     * 重置当前用户在指定页面的自定义配置（删除该页全部记录，回退到默认可见性）。
     *
     * @param pageKey 页面标识
     */
    void resetPageColumns(String pageKey);
}
