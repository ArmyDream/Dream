package com.dream.standalone.system.column.vo;

import lombok.Data;

/**
 * 列表列合并视图（列定义 + 当前用户个性化配置的合并结果）。
 * <p>
 * 布尔属性在 API 边界统一转换为 {@link Boolean}，避免 {@code 0/1} 标志位语义歧义：
 * </p>
 * <ul>
 *   <li>{@link #visible} —— 是否可见：用户未自定义时取 {@code defaultVisible}；
 *       已自定义时仅选中列为 {@code true}，其中 {@code mustShow} 列强制为 {@code true}</li>
 *   <li>{@link #mustShow} —— 必须展示，前端配置面板应禁止取消勾选</li>
 *   <li>{@link #sortNo} / {@link #width} / {@link #fixed} —— 用户值非空优先，否则回落列定义</li>
 *   <li>{@link #showType} / {@link #dictCode} / {@link #copyable} / {@link #clickable} /
 *       {@link #activeValue} / {@link #inactiveValue} / {@link #changeConfirm} / {@link #format}
 *       —— 渲染元数据，不参与合并，始终取自列定义</li>
 * </ul>
 *
 * @author dream
 */
@Data
public class ColumnViewVo {

    /** 列定义ID */
    private String id;

    /** 页面标识（如 sys:user） */
    private String pageKey;

    /** 表实际字段名（如 user_name） */
    private String columnName;

    /** 表别名（多表联查时使用，NULL/空=不加前缀） */
    private String tableAlias;

    /** 查询/排序用列名：表别名为空时为 columnName，否则为 别名.columnName（如 u.user_name） */
    private String queryColumn;

    /** 别名（AS xx，前端表格 prop，如 username） */
    private String field;

    /** 列标题 */
    private String label;

    /** 必须展示（true=必须展示） */
    private Boolean mustShow;

    /** 默认是否显示（用户未自定义时生效） */
    private Boolean defaultVisible;

    /** 合并后的可见性 */
    private Boolean visible;

    /** 合并后的显示顺序 */
    private Integer sortNo;

    /** 合并后的列宽（NULL=自适应） */
    private Integer width;

    /** 最小列宽（px） */
    private Integer minWidth;

    /** 对齐方式（left/center/right） */
    private String align;

    /** 合并后的固定列（left/right，NULL=不固定） */
    private String fixed;

    /** 是否可排序（true=可排序） */
    private Boolean sortable;

    /** 单元格渲染类型（text/tag/switch/image；前端遇到未知值一律按 text 渲染） */
    private String showType;

    /** 关联字典编码（showType=tag 时用于取标签与颜色） */
    private String dictCode;

    /** 是否可复制（true=单元格显示复制图标） */
    private Boolean copyable;

    /** 是否可点击（true=文字变蓝，点击事件由业务实现） */
    private Boolean clickable;

    /** 开关开启值（showType=switch 生效） */
    private String activeValue;

    /** 开关关闭值（showType=switch 生效） */
    private String inactiveValue;

    /** 变更前需二次确认（true=先弹确认再触发业务事件） */
    private Boolean changeConfirm;

    /** 值格式化模式（前端格式化工具的模式串：日期 {@code YYYY-MM-DD HH:mm:ss} / 数字 {@code #,##0.00}，NULL=原样输出） */
    private String format;
}
