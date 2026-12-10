package com.dream.standalone.system.column.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.dream.common.data.entity.BaseEntity;
import com.dream.standalone.system.column.dto.UserColumnSaveDto;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 用户自定义列实体（关联表，无 tenant_id，租户归属由 user_id 关联 sys_user 推导）。
 * <p>
 * 仅保存用户显式选择的可见列及个性化属性，未保存任何记录即表示该用户尚未自定义，
 * 读取侧回退到 {@link SysColumnDefine} 的默认可见性。
 * </p>
 * <p>
 * {@link #sortNo} / {@link #width} / {@link #fixed} 允许为空，为空时回落列定义值。
 * </p>
 *
 * @author dream
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_user_column")
public class SysUserColumn extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 用户ID */
    private String userId;

    /** 页面标识（冗余，便于整页删除） */
    private String pageKey;

    /** 列定义ID（关联 sys_column_define.id） */
    private String columnId;

    /** 显示顺序（NULL=随定义） */
    private Integer sortNo;

    /** 列宽（NULL=随定义） */
    private Integer width;

    /** 固定列（left/right，NULL=随定义） */
    private String fixed;

    /** 保存请求体：用户提交的可见列清单（非表字段） */
    @TableField(exist = false)
    private List<UserColumnSaveDto> columns;
}
