package com.dream.standalone.system.dept.mapper;

import com.dream.common.data.mapper.CommonMapper;
import com.dream.standalone.system.dept.entity.SysDept;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 部门 Mapper。
 *
 * @author dream
 */
@Mapper
public interface SysDeptMapper extends CommonMapper<SysDept> {

    /**
     * 根据部门 ID 列表查询部门（用于数据范围过滤）。
     * <p>命名避开 {@code BaseMapper#selectByIds}，否则与 MP 注入的语句 ID 冲突。</p>
     *
     * @param deptIds 部门 ID 列表
     * @return 部门列表
     */
    List<SysDept> selectDeptByIds(@Param("deptIds") List<String> deptIds);

    /**
     * 查询指定部门及其所有子部门。
     * <p>
     * ancestors 形如 {@code 0,100,200}，子节点可能落在串首 / 串中 / 串尾，
     * 三种 LIKE 匹配串由调用方拼好传入（SQL 里不写 CONCAT，避免 MySQL 专有函数）。
     * </p>
     *
     * @param parentId         父部门 ID
     * @param ancestorPatterns LIKE 匹配串列表
     * @return 部门列表（含 parentId 本身）
     */
    List<SysDept> selectChildrenAndSelf(@Param("parentId") String parentId,
                                        @Param("ancestorPatterns") List<String> ancestorPatterns);
}
