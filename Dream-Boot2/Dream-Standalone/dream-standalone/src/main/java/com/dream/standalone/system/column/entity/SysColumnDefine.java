package com.dream.standalone.system.column.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.dream.common.core.annotation.Dict;
import com.dream.common.data.annotation.DataChangeField;
import com.dream.common.data.annotation.DataChangeRecord;
import com.dream.standalone.system.dict.DictKeys;
import com.dream.common.data.annotation.QueryCondition;
import com.dream.common.data.entity.BaseEntity;
import com.dream.common.data.enums.QueryType;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 列表列定义实体（全局表，无 tenant_id，所有租户共享）。
 * <p>
 * 承载「动态展示列」的列元数据，按 {@link #pageKey} 归属到具体列表页面：
 * </p>
 * <ul>
 *   <li>{@link #columnName} —— 表实际字段名（如 {@code user_name}），用于 SQL 查询与 AS 别名</li>
 *   <li>{@link #field} —— 别名（如 {@code username}），即响应属性名 / 前端表格 prop，二者分离</li>
 *   <li>{@link #mustShow} —— 必须展示，{@code 1}=是 / {@code 0}=否；为是时无论用户是否选择都强制可见</li>
 *   <li>{@link #defaultVisible} —— 用户未自定义时的默认可见性，{@code 1}=显示 / {@code 0}=隐藏</li>
 *   <li>{@link #showType} —— 单元格渲染方式（文本 / 标签 / 开关 / 图片），互斥选择，配
 *       {@link #dictCode} 或 {@link #activeValue} / {@link #inactiveValue} 取值</li>
 *   <li>{@link #copyable} / {@link #clickable} / {@link #changeConfirm} —— 与渲染方式正交的能力开关，
 *       任何 {@code showType} 都可叠加；点击与变更事件由业务侧实现，本表只声明「有没有」</li>
 * </ul>
 * <p>
 * 渲染属性属于列元数据（全局生效），不随用户个性化；{@code sys_user_column} 只覆盖可见性 / 顺序 / 列宽 / 固定。
 * </p>
 * <p>
 * {@code (page_key, field)} 唯一约束保证同一页面内别名去重；本表不设逻辑删除字段，
 * 删除即物理删除并级联清理 {@code sys_user_column} 中的对应记录。
 * </p>
 *
 * @author dream
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_column_define")
@DataChangeRecord(tableName = "sys_column_define", tableDesc = "列表列定义", persistent = true)
public class SysColumnDefine extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 页面标识（与权限前缀一致，如 sys:user） */
    @QueryCondition(type = QueryType.LIKE)
    @DataChangeField("页面标识")
    private String pageKey;

    /** 表实际字段名（如 user_name） */
    @DataChangeField("表字段名")
    private String columnName;

    /**
     * 表别名（多表联查时使用，默认空）。
     * <p>为空时查询与排序字段保持裸字段名 {@code user_name}；
     * 配了别名则按 {@code 别名.字段名} 拼接，如 {@code u.user_name}。</p>
     */
    @DataChangeField("表别名")
    private String tableAlias;

    /** 别名（AS xx，响应属性名/前端 prop，如 username） */
    @QueryCondition(type = QueryType.LIKE)
    @DataChangeField("字段别名")
    private String field;

    /** 列标题（前端显示文本） */
    @QueryCondition(type = QueryType.LIKE)
    @DataChangeField("列标题")
    private String label;

    /** 必须展示（0=否,1=是，字典 sys_yes_no；必须展示列强制可见） */
    @DataChangeField("必须展示")
    private String mustShow;

    /** 默认是否显示（0=否,1=是，字典 sys_yes_no；用户未自定义时生效） */
    @DataChangeField("默认显示")
    private String defaultVisible;

    /**
     * 单元格渲染类型（字典 sys_column_show_type：text/tag/switch/image）。
     * 与 {@link #copyable} / {@link #clickable} 正交，可叠加（如 tag + 可复制）
     */
    @Dict(type = DictKeys.COLUMN_SHOW_TYPE, targetField = "showTypeLabel")
    @DataChangeField("渲染方式")
    private String showType;

    /** 渲染类型显示名称（后端字典翻译回填，非持久化） */
    @TableField(exist = false)
    private String showTypeLabel;

    /** 关联字典编码（show_type=tag 时用于取标签与颜色，如 sys_enable_status） */
    @DataChangeField("字典编码")
    private String dictCode;

    /** 是否可复制（0=否,1=是；单元格显示复制图标） */
    @DataChangeField("可复制")
    private String copyable;

    /** 是否可点击（0=否,1=是；文字变蓝，点击事件由业务实现） */
    @DataChangeField("可点击")
    private String clickable;

    /** 开关开启值（show_type=switch 生效，如状态列的 0） */
    @DataChangeField("开启值")
    private String activeValue;

    /** 开关关闭值（show_type=switch 生效，如状态列的 1） */
    @DataChangeField("关闭值")
    private String inactiveValue;

    /** 变更前需二次确认（0=否,1=是；仅 switch 生效，点击列不改变值、不弹确认） */
    @DataChangeField("变更确认")
    private String changeConfirm;

    /** 值格式化（前端格式化工具的模式串：日期 {@code YYYY-MM-DD HH:mm:ss} / 数字 {@code #,##0.00}，NULL=原样输出） */
    @DataChangeField("值格式化")
    private String format;

    /** 列宽（px，NULL=自适应） */
    @DataChangeField("列宽")
    private Integer width;

    /** 最小列宽（px） */
    @DataChangeField("最小列宽")
    private Integer minWidth;

    /** 对齐方式（left/center/right，NULL=默认） */
    @DataChangeField("对齐方式")
    private String align;

    /** 固定列（left/right，NULL=不固定） */
    @DataChangeField("固定列")
    private String fixed;

    /** 是否可排序（0=否,1=是，字典 sys_yes_no） */
    @DataChangeField("可排序")
    private String sortable;

    /** 显示顺序（越小越靠前） */
    @DataChangeField("显示顺序")
    private Integer sortNo;

    /** 状态（0=启用,1=停用） */
    @Dict(type = DictKeys.ENABLE_STATUS, targetField = "statusLabel")
    @QueryCondition
    @DataChangeField("状态")
    private String status;

    /** 状态显示名称（后端字典翻译回填，非持久化） */
    @TableField(exist = false)
    private String statusLabel;

    /** 备注 */
    @DataChangeField("备注")
    private String remark;
}
