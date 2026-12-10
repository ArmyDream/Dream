package com.dream.standalone.system.dict.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.dream.common.data.annotation.DataChangeField;
import com.dream.common.data.annotation.DataChangeRecord;
import com.dream.common.data.annotation.QueryCondition;
import com.dream.common.data.entity.BaseEntity;
import com.dream.common.data.enums.QueryType;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 字典类型（全局表，拦截器跳过）。
 *
 * @author dream
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_dict_type")
@DataChangeRecord(tableName = "sys_dict_type", tableDesc = "字典类型", persistent = true)
public class SysDictType extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 字典编码（唯一） */
    @DataChangeField("字典编码")
    @QueryCondition(type = QueryType.LIKE)
    private String dictCode;

    /** 字典名称 */
    @DataChangeField("字典名称")
    @QueryCondition(type = QueryType.LIKE)
    private String dictName;

    /** 备注 */
    @DataChangeField("备注")
    private String remark;

    /** 状态（0=启用,1=停用） */
    @DataChangeField("状态")
    @QueryCondition
    private String status;
}
