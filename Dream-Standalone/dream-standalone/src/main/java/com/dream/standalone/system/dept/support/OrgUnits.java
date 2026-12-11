package com.dream.standalone.system.dept.support;

import com.dream.common.tool.utils.dict.DictItem;
import com.dream.common.tool.utils.dict.DictSource;
import com.dream.standalone.system.dept.entity.SysDept;
import com.dream.standalone.system.dict.DictProperties;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 组织单元纯函数工具：机构与部门共用 {@code sys_dept} 一张表，靠 {@code dept_type} 与
 * {@code ancestors} 区分。字典源与用户档案构建都复用这里，避免各自维护一套上溯逻辑。
 * <p>
 * 展示属性名取自业务侧 {@link DictProperties}，框架只提供 {@link DictSource#LABEL} 约定。
 * </p>
 *
 * @author dream
 */
public final class OrgUnits {

    /** dept_type：0=机构、1=部门（字典 sys_dept_type） */
    public static final String ORG = "0";

    /** 工具类，禁止实例化。 */
    private OrgUnits() {
    }

    /**
     * 判断节点是否为机构（null 安全）。
     *
     * @param dept 组织单元节点，可为 {@code null}
     * @return {@code dept_type = 0} 时返回 {@code true}
     */
    public static boolean isOrg(SysDept dept) {
        return dept != null && ORG.equals(dept.getDeptType());
    }

    /** ancestors 形如 "0,100,200"，去掉空串与根 "0"，保留由远到近的顺序。 */
    public static List<String> ancestorIds(String ancestors) {
        List<String> ids = new ArrayList<>();
        if (ancestors == null || ancestors.isEmpty()) {
            return ids;
        }
        for (String id : ancestors.split(",")) {
            String trimmed = id.trim();
            if (!trimmed.isEmpty() && !"0".equals(trimmed)) {
                ids.add(trimmed);
            }
        }
        return ids;
    }

    /** 自身是机构则取自身，否则从最近父级向根找第一个机构节点。 */
    public static SysDept resolveOrg(SysDept dept, Map<String, SysDept> nodes) {
        if (dept == null) {
            return null;
        }
        if (isOrg(dept)) {
            return dept;
        }
        List<String> ids = ancestorIds(dept.getAncestors());
        for (int i = ids.size() - 1; i >= 0; i--) {
            SysDept node = nodes.get(ids.get(i));
            if (isOrg(node)) {
                return node;
            }
        }
        return null;
    }

    /**
     * 按 id 建立节点索引，过滤 null 行与无 id 的行；同 id 以后出现者为准。
     *
     * @param rows 批量查询返回的组织单元列表，可为 {@code null}
     * @return {@code id → 节点} 映射，不为 {@code null}
     */
    public static Map<String, SysDept> index(List<SysDept> rows) {
        Map<String, SysDept> map = new LinkedHashMap<>();
        if (rows != null) {
            for (SysDept row : rows) {
                if (row != null && row.getId() != null) {
                    map.put(row.getId(), row);
                }
            }
        }
        return map;
    }

    /** value 保持调用方传入的部门 ID，名称与属性取（可能是上溯得到的）机构节点。 */
    public static DictItem toItem(String value, SysDept dept) {
        DictItem item = new DictItem(value, dept.getDeptName());
        item.put(DictSource.LABEL, dept.getDeptName())
                .put(DictProperties.DEPT_NAME, dept.getDeptName())
                .put(DictProperties.SHORT_NAME, dept.getShortName())
                .put(DictProperties.DEPT_TYPE, dept.getDeptType())
                .put(DictProperties.ORG_LEVEL, dept.getOrgLevel())
                .put(DictProperties.ANCESTORS, dept.getAncestors())
                .put(DictProperties.PARENT_ID, dept.getParentId());
        return item;
    }
}
