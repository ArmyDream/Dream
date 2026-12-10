package com.dream.standalone.system.area.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.dream.common.core.annotation.Dict;
import com.dream.standalone.system.dict.DictKeys;
import com.dream.common.data.annotation.DataChangeField;
import com.dream.common.data.annotation.DataChangeRecord;
import com.dream.common.data.annotation.QueryCondition;
import com.dream.common.data.entity.BaseEntity;
import com.dream.common.data.enums.QueryType;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 行政区划（全局表，无 tenant_id，所有租户共享）。
 * <p>
 * 双码制设计（自动推导，调用方只需维护 areaCode / parentCode）：
 * </p>
 * <ul>
 *   <li>{@link #areaCode} —— 补0完整码（GB/T 2260 六位县级码，可扩展 9 位乡镇级 / 12 位村级），
 *       如 {@code 110000}（北京市）、{@code 110101001000}（安定门街道）</li>
 *   <li>{@link #shortCode} —— 去尾0简码，如 {@code 11}、{@code 1101}、{@code 110101001}，
 *       由 {@link #setAreaCode(String)} 自动计算，便于 LIKE 前缀查询</li>
 *   <li>{@link #shortParentCode} —— 父级去尾0简码（根为 {@code "0"}），
 *       由 {@link #setParentCode(String)} 自动计算，便于按简码做父级匹配</li>
 * </ul>
 * <p>
 * 其余属性对齐业内行政区划数据标准：简称 / 拼音 / 简拼 / 首字母 /
 * 电话区号 / 邮编 / 中心经纬度（WGS84）/ 合并名称。
 * </p>
 *
 * @author dream
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_area")
@DataChangeRecord(tableName = "sys_area", tableDesc = "行政区划", persistent = true)
public class SysArea extends BaseEntity {

    /** 简码最小长度（省级 2 位，去尾0不可短于 2 位；根标识 "0" 长度不足故天然不受影响） */
    private static final int SHORT_CODE_MIN_LENGTH = 2;

    /**
     * 行政区划代码（补0完整码，如 110000/110101001000）
     */
    @DataChangeField("行政区划代码")
    @QueryCondition
    private String areaCode;

    /**
     * 去尾0简码（如 11/1101/110101001），设置 areaCode 时自动计算
     */
    private String shortCode;

    /**
     * 父级去尾0简码（根为 0），设置 parentCode 时自动计算
     */
    @QueryCondition
    private String shortParentCode;

    /**
     * 名称（如 北京市/东城区）
     */
    @DataChangeField("名称")
    @QueryCondition(type = QueryType.LIKE)
    private String areaName;

    /**
     * 简称（如 北京/内蒙古/广西）
     */
    @DataChangeField("简称")
    private String shortName;

    /**
     * 别称/单字简称（如 京/鄂/川,蜀，多个逗号分隔，用于车牌前缀、公文代字等场景）
     */
    @DataChangeField("别称")
    private String alias;

    /**
     * 全拼（小写，如 beijing）
     */
    @DataChangeField("全拼")
    private String pinyin;

    /**
     * 简拼（首字母组合，如 bj）
     */
    @DataChangeField("简拼")
    private String jianPin;

    /**
     * 首字母（大写，如 B）
     */
    @DataChangeField("首字母")
    private String firstLetter;

    /**
     * 父级补0码（根为 0）
     */
    @DataChangeField("父级代码")
    @QueryCondition
    private String parentCode;

    /**
     * 级别（字典 sys_area_level：1省/2市/3区县/4乡镇/5村）
     */
    @DataChangeField("级别")
    @Dict(type = DictKeys.AREA_LEVEL, targetField = "areaLevelLabel")
    @QueryCondition
    private String areaLevel;

    /** 区划级别显示名称（后端字典翻译回填，非持久化） */
    @TableField(exist = false)
    private String areaLevelLabel;

    /**
     * 是否直辖（0=否,1=是；直辖市、省直辖县级行政单位）。
     */
    @DataChangeField("是否直辖")
    @Dict(type = DictKeys.YES_NO, targetField = "isDirectLabel")
    private String isDirect;

    /** 是否直辖显示名称（后端字典翻译回填，非持久化） */
    @TableField(exist = false)
    private String isDirectLabel;

    /**
     * 电话区号（如 010，仅地市级以上维护）
     */
    @DataChangeField("电话区号")
    private String cityCode;

    /**
     * 邮政编码（如 100000）
     */
    @DataChangeField("邮政编码")
    private String zipCode;

    /**
     * 中心点经度（WGS84）
     */
    @DataChangeField("经度")
    private BigDecimal lng;

    /**
     * 中心点纬度（WGS84）
     */
    @DataChangeField("纬度")
    private BigDecimal lat;

    /**
     * 合并名称/全路径（如 北京,北京市,东城区）
     */
    @DataChangeField("全路径")
    private String mergerName;

    /**
     * 显示排序
     */
    @DataChangeField("显示排序")
    private Integer sortNo;

    /**
     * 状态（0正常 1停用）
     */
    @DataChangeField("状态")
    @QueryCondition
    private String status;

    /**
     * 备注
     */
    @DataChangeField("备注")
    private String remark;

    /**
     * 设置补0完整码，并自动推导去尾0简码（保底 2 位）。
     * <p>示例：{@code 110000→11}、{@code 110100→1101}、{@code 110101001000→110101001}。</p>
     *
     * @param areaCode 补0完整行政区划代码
     */
    public void setAreaCode(String areaCode) {
        this.areaCode = areaCode;
        this.shortCode = trimTrailingZeros(areaCode);
    }

    /**
     * 设置父级补0码，并自动推导父级去尾0简码（根 {@code "0"} 保持原样）。
     *
     * @param parentCode 父级补0完整码
     */
    public void setParentCode(String parentCode) {
        this.parentCode = parentCode;
        this.shortParentCode = trimTrailingZeros(parentCode);
    }

    /**
     * 去除代码尾部 0（保底 {@link #SHORT_CODE_MIN_LENGTH} 位；长度不足时原样返回，
     * 根标识 {@code "0"} 不受影响）。
     *
     * @param code 补0完整码
     * @return 去尾0简码；入参为空时原样返回
     */
    private static String trimTrailingZeros(String code) {
        if (code == null || code.length() <= SHORT_CODE_MIN_LENGTH) {
            return code;
        }
        int end = code.length();
        while (end > SHORT_CODE_MIN_LENGTH && code.charAt(end - 1) == '0') {
            end--;
        }
        return code.substring(0, end);
    }
}
