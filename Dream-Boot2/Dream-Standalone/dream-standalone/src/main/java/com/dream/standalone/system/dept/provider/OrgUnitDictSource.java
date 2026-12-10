package com.dream.standalone.system.dept.provider;

import com.dream.common.core.constant.DictTypes;
import com.dream.common.tool.utils.dict.AbstractDictSource;
import com.dream.common.tool.utils.dict.DictItem;
import com.dream.common.tool.utils.dict.DictSource;
import com.dream.standalone.system.dept.entity.SysDept;
import com.dream.standalone.system.dept.mapper.SysDeptMapper;
import com.dream.standalone.system.dept.support.OrgUnits;
import com.dream.standalone.system.dict.DictProperties;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 部门 / 机构字典源（唯一需要自定义投影规则的数据源）。
 * <p>
 * 基类已负责空值、异常兜底与结果组装，本类只描述两个逻辑视图：
 * {@code DEPT} 取本行；{@code ORG} 把本批所有 ancestors 链 ID 合并后一次批量取回，
 * 再内存上溯最近机构节点，避免逐个 getById 的 N 次单查。
 * </p>
 *
 * @author dream
 */
public class OrgUnitDictSource extends AbstractDictSource {

    /** 展示属性白名单：框架 label + 业务侧定义的组织单元属性。 */
    private static final Set<String> PROPERTIES = Collections.unmodifiableSet(
            new LinkedHashSet<>(Arrays.asList(
                    DictSource.LABEL,
                    DictProperties.DEPT_NAME,
                    DictProperties.SHORT_NAME,
                    DictProperties.DEPT_TYPE,
                    DictProperties.ORG_LEVEL,
                    DictProperties.ANCESTORS,
                    DictProperties.PARENT_ID)));

    /** 部门表批量查询入口（一次 {@code WHERE id IN}，由 Mapper XML 提供）。 */
    private final SysDeptMapper deptMapper;

    /**
     * 固定注册为 {@link DictTypes#ORG_UNIT} 语义类型，并登记展示属性白名单。
     *
     * @param deptMapper 部门表批量查询入口
     */
    public OrgUnitDictSource(SysDeptMapper deptMapper) {
        super(DictTypes.ORG_UNIT, PROPERTIES);
        this.deptMapper = deptMapper;
    }

    /**
     * 两个逻辑视图的投影规则：
     * <ul>
     *   <li>{@code DEPT} / 默认：取本行部门名与属性；</li>
     *   <li>{@code ORG}：合并本批所有 ancestors 链 ID 后一次批量取回祖先节点，
     *       再内存上溯最近的机构节点，避免逐个 getById 的 N 次单查。</li>
     * </ul>
     *
     * @param dictType 本次请求的字典类型
     * @param ids      本批出现的部门 ID
     * @param view     逻辑视图
     * @return 命中的字典项列表，value 始终为调用方传入的部门 ID
     */
    @Override
    protected List<DictItem> query(String dictType, Collection<String> ids, String view) {
        List<SysDept> rows = deptMapper.selectDeptByIds(new ArrayList<>(ids));
        Map<String, SysDept> byId = OrgUnits.index(rows);
        List<DictItem> result = new ArrayList<>();

        if (!DictTypes.OrgUnitView.ORG.equals(view)) {
            for (String id : ids) {
                SysDept dept = byId.get(id);
                if (dept != null) {
                    result.add(OrgUnits.toItem(id, dept));
                }
            }
            return result;
        }

        Set<String> ancestorIds = new LinkedHashSet<>();
        for (SysDept dept : rows) {
            ancestorIds.addAll(OrgUnits.ancestorIds(dept.getAncestors()));
        }
        Map<String, SysDept> allNodes = new LinkedHashMap<>(byId);
        if (!ancestorIds.isEmpty()) {
            allNodes.putAll(OrgUnits.index(deptMapper.selectDeptByIds(new ArrayList<>(ancestorIds))));
        }
        for (String id : ids) {
            SysDept org = OrgUnits.resolveOrg(byId.get(id), allNodes);
            if (org != null) {
                result.add(OrgUnits.toItem(id, org));
            }
        }
        return result;
    }
}
