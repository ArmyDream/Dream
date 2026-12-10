package com.dream.standalone.system.column.dto;

import lombok.Data;

/**
 * 用户自定义列保存项（覆盖式提交的单个可见列）。
 *
 * @author dream
 */
@Data
public class UserColumnSaveDto {

    /** 列定义ID（必填，须属于当前页面） */
    private String columnId;

    /** 显示顺序（可空，空则随列定义） */
    private Integer sortNo;

    /** 列宽（可空，空则随列定义） */
    private Integer width;

    /** 固定列（left/right，可空，空则随列定义） */
    private String fixed;
}
