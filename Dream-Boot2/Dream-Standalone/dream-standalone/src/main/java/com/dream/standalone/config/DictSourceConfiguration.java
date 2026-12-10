package com.dream.standalone.config;

import com.dream.common.core.constant.DictTypes;
import com.dream.common.core.enums.MenuType;
import com.dream.common.core.enums.YesNo;
import com.dream.common.tool.utils.StringUtils;
import com.dream.common.tool.utils.dict.BeanDictSource;
import com.dream.common.tool.utils.dict.DictSource;
import com.dream.common.tool.utils.dict.LookupDictSource;
import com.dream.standalone.system.dept.mapper.SysDeptMapper;
import com.dream.standalone.system.dept.provider.OrgUnitDictSource;
import com.dream.standalone.system.dict.DictKeys;
import com.dream.standalone.system.dict.DictProperties;
import com.dream.standalone.system.dict.entity.SysDictData;
import com.dream.standalone.system.dict.service.SysDictDataService;
import com.dream.standalone.system.post.entity.SysPost;
import com.dream.standalone.system.post.mapper.SysPostMapper;
import com.dream.standalone.system.role.entity.SysRole;
import com.dream.standalone.system.role.mapper.SysRoleMapper;
import com.dream.standalone.system.user.entity.SysUser;
import com.dream.standalone.system.user.mapper.SysUserMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 字典数据源装配：只做「框架语义类型 → 业务数据来源」的声明，不含查询或缓存样板。
 * <p>
 * 框架按 {@link DictTypes} 的语义契约路由；这里决定每个语义由哪张表 / 哪个枚举提供，
 * 以及一次查询带回哪些展示属性（属性名见 {@link DictProperties}）。
 * 新增字典只需加一个 {@code @Bean DictSource}，无需写实现类、Provider 或配置开关。
 * </p>
 * <p><b>缓存由业务自行决定</b>：这些源默认每批实时查询；如需缓存，用装饰器包装对应
 * {@link DictSource} 即可，框架不介入。</p>
 *
 * @author dream
 */
@Configuration
public class DictSourceConfiguration {

    /**
     * 审计人：按本批用户 ID 一次取回显示名称与展示属性；{@code "system"} 不查库。
     * <p>label 优先 {@code userName}（显示名称），为空回退登录账号 {@code account}；
     * 属性名由业务定义，框架基类 {@code BaseEntity} 只消费默认的 label。</p>
     */
    @Bean
    public DictSource auditUserDictSource(SysUserMapper userMapper) {
        return BeanDictSource.<SysUser>builder(DictTypes.AUDIT_USER)
                .loader(userMapper::selectAttrsByIds)
                .id(SysUser::getId)
                .label(u -> StringUtils.isNotBlank(u.getUserName()) ? u.getUserName() : u.getAccount())
                .attribute(DictProperties.ACCOUNT, SysUser::getAccount)
                .attribute(DictProperties.REAL_NAME, SysUser::getRealName)
                .attribute(DictProperties.PHONE, SysUser::getPhone)
                .attribute(DictProperties.AVATAR, SysUser::getAvatar)
                .attribute(DictProperties.DEPT_ID, SysUser::getDeptId)
                .constant("system", "系统")
                .build();
    }

    /**
     * 岗位：ID → 岗位名称。复用 MyBatis-Plus 内置 {@code selectBatchIds}（主键批量），
     * 租户隔离与逻辑删除由既有拦截器负责，无需专用 SQL。
     */
    @Bean
    public DictSource postDictSource(SysPostMapper postMapper) {
        return BeanDictSource.<SysPost>builder(DictTypes.POST)
                .loader(postMapper::selectBatchIds)
                .id(SysPost::getId)
                .label(SysPost::getPostName)
                .build();
    }

    /** 角色：ID → 角色名称，同样走主键批量查询。 */
    @Bean
    public DictSource roleDictSource(SysRoleMapper roleMapper) {
        return BeanDictSource.<SysRole>builder(DictTypes.ROLE)
                .loader(roleMapper::selectBatchIds)
                .id(SysRole::getId)
                .label(SysRole::getRoleName)
                .build();
    }

    /** 部门 / 机构同表：唯一有自定义投影规则（ORG 上溯）的源。 */
    @Bean
    public DictSource orgUnitDictSource(SysDeptMapper deptMapper) {
        return new OrgUnitDictSource(deptMapper);
    }

    /** 通配兜底：未精确注册的类型按 dictCode 查 {@code sys_dict_data}。 */
    @Bean
    public DictSource dictDataDictSource(SysDictDataService dictDataService) {
        return BeanDictSource.<SysDictData>builder(DictTypes.DICT_DATA)
                .typeLoader((dictType, ids) -> dictDataService.listByDictCode(dictType))
                .id(SysDictData::getDictValue)
                .label(SysDictData::getDictLabel)
                .attribute(DictProperties.DICT_LABEL, SysDictData::getDictLabel)
                .attribute(DictProperties.DICT_COLOR, SysDictData::getDictColor)
                .attribute(DictProperties.DICT_STYLE, SysDictData::getDictStyle)
                .attribute(DictProperties.SORT_NO, SysDictData::getSortNo)
                .attribute(DictProperties.REMARK, SysDictData::getRemark)
                .wildcard()
                .build();
    }

    /** 是否：直接来自 {@link YesNo} 代码枚举，零 IO。 */
    @Bean
    public DictSource yesNoDictSource() {
        return LookupDictSource.ofEnum(DictKeys.YES_NO, YesNo.class);
    }

    /** 菜单类型：直接来自 {@link MenuType} 代码枚举，附带 color 等元数据。 */
    @Bean
    public DictSource menuTypeDictSource() {
        return LookupDictSource.ofEnum(DictKeys.MENU_TYPE, MenuType.class);
    }

    /** 启用状态：代码里的静态常量源。 */
    @Bean
    public DictSource enableStatusDictSource() {
        Map<String, String> labels = new LinkedHashMap<>();
        labels.put("0", "启用");
        labels.put("1", "停用");
        return LookupDictSource.ofLabels(DictKeys.ENABLE_STATUS, labels);
    }
}
