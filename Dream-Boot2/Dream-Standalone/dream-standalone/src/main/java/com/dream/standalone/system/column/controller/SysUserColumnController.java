package com.dream.standalone.system.column.controller;

import com.dream.common.core.annotation.Log;
import com.dream.common.core.enums.OperationType;
import com.dream.common.core.utils.R;
import com.dream.common.data.utils.RequestBodyUtils;
import com.dream.standalone.system.column.entity.SysUserColumn;
import com.dream.standalone.system.column.service.SysUserColumnService;
import com.dream.standalone.system.column.vo.ColumnViewVo;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 用户自定义列 Controller。
 * <p>
 * 用户身份一律取自登录上下文（{@code SecurityUtils}），<b>不接受外部传入 user_id</b>，
 * 因此不额外声明权限，登录即可访问自己的配置。
 * </p>
 * <h3>接口语义（统一 POST + {@code @RequestBody}，参数走 body）</h3>
 * <ul>
 *   <li>{@code POST /get} —— body 携带 pageKey，返回该页面全部启用列的合并视图</li>
 *   <li>{@code POST /save} —— body 携带 pageKey + columns，覆盖式保存可见列清单</li>
 *   <li>{@code POST /reset} —— body 携带 pageKey，重置为默认可见性</li>
 * </ul>
 *
 * @author dream
 */
@RestController
@RequestMapping("/system/column/user")
public class SysUserColumnController {

    private final SysUserColumnService sysUserColumnService;

    public SysUserColumnController(SysUserColumnService sysUserColumnService) {
        this.sysUserColumnService = sysUserColumnService;
    }

    /**
     * 查询指定页面的列合并视图。
     *
     * @param query 请求实体（body 中携带 pageKey，如 sys:user）
     * @return 全部启用列及其当前用户的可见性/顺序/列宽/固定配置
     */
    @PostMapping("/get")
    public R<List<ColumnViewVo>> getPageColumns(@RequestBody SysUserColumn query) {
        RequestBodyUtils.requireBody(query);
        return R.ok(sysUserColumnService.getPageColumns(query.getPageKey()));
    }

    /**
     * 覆盖式保存当前用户在指定页面的可见列清单。
     *
     * @param query 请求实体（body 中携带 pageKey + columns）
     * @return 保存结果
     */
    @Log(title = "列表列配置", operationType = OperationType.UPDATE, isSaveResponseData = false)
    @PostMapping("/save")
    public R<Void> savePageColumns(@RequestBody SysUserColumn query) {
        RequestBodyUtils.requireBody(query);
        sysUserColumnService.savePageColumns(query.getPageKey(), query.getColumns());
        return R.ok("保存成功");
    }

    /**
     * 重置当前用户在指定页面的自定义配置。
     *
     * @param query 请求实体（body 中携带 pageKey）
     * @return 重置结果
     */
    @Log(title = "列表列配置", operationType = OperationType.DELETE, isSaveResponseData = false)
    @PostMapping("/reset")
    public R<Void> resetPageColumns(@RequestBody SysUserColumn query) {
        RequestBodyUtils.requireBody(query);
        sysUserColumnService.resetPageColumns(query.getPageKey());
        return R.ok("已重置为默认配置");
    }
}
