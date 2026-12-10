package com.dream.common.data.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.dream.common.core.annotation.Dict;
import com.dream.common.core.constant.DictTypes;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 公共字段实体类，提供统一的审计字段（创建人、创建时间、更新人、更新时间）。
 * <p>
 * 继承自 {@link BaseIdEntity}，在其基础上扩展四个公共审计字段：
 * createBy、createTime、updateBy、updateTime。这些字段通过 MyBatis-Plus 的
 * {@link FieldFill} 自动填充，无需业务代码手动赋值。
 * </p>
 * <p>
 * 继承关系：{@code BaseEntity} extends {@link BaseIdEntity}，可被
 * {@link BaseLogicEntity}、{@link BaseVersionEntity}、{@link DataChangeRecordEntity} 等进一步扩展。
 * </p>
 *
 * <p>
 * 审计人展示：{@code createBy}/{@code updateBy} 用 {@code DictTypes.AUDIT_USER}
 * 声明「这是审计人」这一语义；查询后由框架按「本批出现的 ID + 数据源签名」一次预取字典项，
 * 回填 {@code createName}/{@code updateName}（非持久化，随 JSON 返回前端，写库时被 MyBatis-Plus 忽略）。
 * 具体由哪张表、哪个服务提供数据，由业务侧注册的 {@code DictSource} 决定，框架既不感知业务表名，
 * 也不预设业务展示属性；需要多属性回填时由业务实体自己的 {@code @Dict(fields = ...)} 声明。
 * </p>
 *
 * <p>使用示例：</p>
 * <pre>{@code
 * @Data
 * @EqualsAndHashCode(callSuper = true)
 * @TableName("sys_user")
 * public class User extends BaseEntity {
 *     private String username;
 * }
 * }</pre>
 *
 * @author dream
 * @since 2026-08-21
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class BaseEntity extends BaseIdEntity {

    private static final long serialVersionUID = 1L;

    /**
     * 创建人id。
     * <p>
     * 仅声明「审计人 → 显示名称」这一框架契约。若业务还需要取回手机号、头像等其它属性，
     * 由业务侧自行在自己的字段上声明 {@code @Dict(fields = ...)}，框架基类不预设业务属性。
     * </p>
     */
    @Dict(type = DictTypes.AUDIT_USER, targetField = "createName")
    @TableField(value = "create_by", fill = FieldFill.INSERT)
    private String createBy;

    /** 创建人名称（用户显示名称；为空回退登录账号，查不到回退原 ID） */
    @TableField(exist = false)
    private String createName;

    /**
     * 创建时间
     */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    /**
     * 更新人ID
     */
    @Dict(type = DictTypes.AUDIT_USER, targetField = "updateName")
    @TableField(value = "update_by", fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /**
     * 更新人名称（用户昵称）。
     * <p>
     * 非持久化字段：查询后由框架后处理链按本批出现的用户 ID 批量翻译回填，直接随 JSON
     * 返回前端展示；显示名称为空时回退登录账号，查不到用户时回退原 ID。
     * 写库时被 MyBatis-Plus 忽略。
     * </p>
     */
    @TableField(exist = false)
    private String updateName;

    /**
     * 更新时间
     */
    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

}
