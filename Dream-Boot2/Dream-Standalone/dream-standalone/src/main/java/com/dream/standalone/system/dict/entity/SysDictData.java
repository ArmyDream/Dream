package com.dream.standalone.system.dict.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.dream.common.data.annotation.DataChangeField;
import com.dream.common.data.annotation.DataChangeRecord;
import com.dream.common.data.annotation.QueryCondition;
import com.dream.common.data.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 字典数据项（全局表，拦截器跳过）。
 *
 * @author dream
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_dict_data")
@DataChangeRecord(tableName = "sys_dict_data", tableDesc = "字典数据", persistent = true)
public class SysDictData extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 所属字典编码 */
    @DataChangeField("所属字典")
    @QueryCondition
    private String dictCode;

    /** 字典值（枚举 code） */
    @DataChangeField("字典值")
    private String dictValue;

    /** 字典标签（显示文本） */
    @DataChangeField("字典标签")
    private String dictLabel;

    /** 显示顺序 */
    @DataChangeField("显示顺序")
    private Integer sortNo;

    /** 自定义底色（统一 #RRGGBB） */
    @DataChangeField("自定义颜色")
    private String dictColor;

    /** 语义样式（primary/success/info/warning/danger/text，供标签或按钮 type 使用） */
    @DataChangeField("语义样式")
    private String dictStyle;

    /** 备注 */
    @DataChangeField("备注")
    private String remark;

    /** 状态（0=启用,1=停用） */
    @DataChangeField("状态")
    private String status;
}
