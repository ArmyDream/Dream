package com.dream.standalone.system.user.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.dream.common.core.annotation.Dict;
import com.dream.standalone.system.dict.DictKeys;
import com.dream.common.core.annotation.DictField;
import com.dream.common.core.constant.DictTypes;
import com.dream.common.data.annotation.DataChangeField;
import com.dream.common.data.annotation.DataChangeRecord;
import com.dream.common.data.annotation.QueryCondition;
import com.dream.standalone.system.dict.DictProperties;
import com.dream.common.data.entity.BaseLogicEntity;
import com.dream.common.data.enums.DateQueryGranularity;
import com.dream.common.data.enums.QueryType;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户实体。
 *
 * @author dream
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_user")
@DataChangeRecord(tableName = "sys_user", tableDesc = "用户", persistent = true)
public class SysUser extends BaseLogicEntity {

    private static final long serialVersionUID = 1L;

    /** 租户ID（TenantLineHandler 自动注入条件；超管可按租户筛选） */
    @QueryCondition
    private String tenantId;

    /**
     * 所属部门ID。
     * <p>
     * 机构与部门是 sys_dept 同一张表：这里用两个逻辑视图重复标注，
     * DEPT 取本行部门名（并带回简称），ORG 沿 ancestors 上溯取最近机构名。
     * 两个视图各一次批量查询，不新增数据源、不新增表。
     * </p>
     */
    @DataChangeField("所属部门")
    @Dict(type = DictTypes.ORG_UNIT, view = DictTypes.OrgUnitView.DEPT, targetField = "deptName",
            fields = {@DictField(property = DictProperties.SHORT_NAME, target = "deptShortName")})
    @Dict(type = DictTypes.ORG_UNIT, view = DictTypes.OrgUnitView.ORG, targetField = "orgName")
    private String deptId;

    /** 部门筛选（含子部门）条件，不映射数据库列 */
    @TableField(exist = false)
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @QueryCondition(column = "dept_id", type = QueryType.IN)
    private List<String> deptIds;

    /** 新增/修改时一并保存的角色 ID；列表和详情通过独立接口回显 */
    @TableField(exist = false)
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private List<String> roleIds;

    /** 新增/修改时一并保存的岗位 ID；列表和详情通过独立接口回显 */
    @TableField(exist = false)
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private List<String> postIds;

    /** 是否平台超级管理员（列表查询时回填，供前端隐藏修改/删除入口） */
    @TableField(exist = false)
    private Boolean superAdmin;

    /** 仅查询：按角色过滤已授权用户 */
    @TableField(exist = false)
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String roleId;

    /** 仅查询：排除指定角色已授权用户 */
    @TableField(exist = false)
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String excludeRoleId;

    /** 仅查询：是否排除超级管理员账号 */
    @TableField(exist = false)
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private Boolean excludeSuperAdmin;

    /** 部门名称（sys_dept DEPT 视图回填，非持久化） */
    @TableField(exist = false)
    private String deptName;

    /** 部门简称（sys_dept DEPT 视图属性包，非持久化） */
    @TableField(exist = false)
    private String deptShortName;

    /** 所属机构名称（sys_dept ORG 视图沿 ancestors 上溯回填，非持久化） */
    @TableField(exist = false)
    private String orgName;

    /** 登录账号（同租户内唯一，用于认证；对应 sys_user.account） */
    @DataChangeField("登录账号")
    @QueryCondition(type = QueryType.LIKE)
    private String account;

    /** 显示名称（列表、审计人、操作人等对外展示用，不参与登录；对应 sys_user.user_name） */
    @DataChangeField("显示名称")
    @QueryCondition(type = QueryType.LIKE)
    private String userName;

    /** 真实姓名（实名信息，对应 sys_user.real_name） */
    @DataChangeField("真实姓名")
    private String realName;

    /**
     * 密码（MD5(password + salt)）。
     * <p>只允许入参不允许出参：{@code POST /system/user/add} 要靠请求体带初始密码，
     * 但 {@code /one} {@code /list} {@code /page} 返回实体时不能把密文吐给前端。</p>
     */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String password;

    /** 密码盐（服务端生成，不参与任何 JSON 收发） */
    @JsonIgnore
    private String salt;

    /** 邮箱 */
    @DataChangeField("邮箱")
    private String email;

    /** 手机号 */
    @DataChangeField("手机号")
    @QueryCondition(type = QueryType.LIKE)
    private String phone;

    /** 头像URL */
    @DataChangeField("头像")
    private String avatar;

    /** 性别（0=男,1=女,2=保密） */
    @DataChangeField("性别")
    @Dict(type = DictKeys.USER_GENDER, targetField = "genderLabel")
    private String gender;

    /** 性别显示名称（后端字典翻译回填，非持久化） */
    @TableField(exist = false)
    private String genderLabel;

    /** 最后登录IP */
    private String loginIp;

    /** 最后登录时间 */
    private LocalDateTime loginTime;

    /** 密码最后修改时间 */
    private LocalDateTime pwdUpdateTime;

    /** 状态（0=启用,1=停用） */
    @DataChangeField("状态")
    @Dict(type = DictKeys.ENABLE_STATUS, targetField = "statusLabel")
    @QueryCondition
    private String status;

    /** 状态显示名称（后端字典翻译回填，非持久化） */
    @TableField(exist = false)
    private String statusLabel;

    /**
     * 创建时间范围（查询专用，不映射数据库列）。
     * <p>前端 SearchForm 的 daterange / datetimerange 直接发两元素数组，
     * 由 BETWEEN + AUTO 归一化：日期粒度生成左闭右开区间（含结束当天），完整时间生成闭区间。
     * 只入参不出参，列表响应里不会多一列 null。</p>
     */
    @TableField(exist = false)
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @QueryCondition(column = "create_time", type = QueryType.BETWEEN, dateGranularity = DateQueryGranularity.AUTO)
    private List<String> createTimeRange;
}
