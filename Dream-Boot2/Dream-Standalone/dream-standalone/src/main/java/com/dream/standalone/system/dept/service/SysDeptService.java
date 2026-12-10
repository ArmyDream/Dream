package com.dream.standalone.system.dept.service;

import com.dream.common.data.service.CommonService;
import com.dream.standalone.system.dept.entity.SysDept;

import java.util.List;

/**
 * 部门 Service。
 *
 * @author dream
 */
public interface SysDeptService extends CommonService<SysDept> {

    /**
     * 查询全部启用的部门（返回列表，Service 层构建树）。
     *
     * @return 部门列表
     */
    List<SysDept> listAllEnabled();

    /**
     * 查询指定部门及其全部子部门（含自身，递归匹配 ancestors 前缀）。
     *
     * @param deptId 部门 ID
     * @return 部门列表
     */
    List<SysDept> listChildrenAndSelf(String deptId);

    /**
     * 查询当前用户可见的部门树节点：管理员看全量，普通用户只看自身部门及所有上级部门/机构。
     *
     * @return 部门列表（前端按 parentId 组装树）
     */
    List<SysDept> listTreeForCurrentUser();
}
