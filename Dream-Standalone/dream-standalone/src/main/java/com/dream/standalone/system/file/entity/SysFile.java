package com.dream.standalone.system.file.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.dream.common.data.annotation.DataChangeField;
import com.dream.common.data.annotation.DataChangeRecord;
import com.dream.common.data.annotation.QueryCondition;
import com.dream.common.data.entity.BaseLogicEntity;
import com.dream.common.data.enums.QueryType;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 文件信息（租户内）。
 * <p>
 * 记录文件上传成功后的元数据，业务类型由调用方传入，便于按业务维度检索；
 * 文件内容本身不落库，存储在本地或 FastDFS，通过 {@code storageType + storagePath} 定位。
 * </p>
 * <p>
 * 继承 {@link BaseLogicEntity}，删除为逻辑删除（{@code deleted} 列）；
 * 表包含 {@code tenant_id}，由多租户拦截器自动注入租户隔离条件。
 * </p>
 *
 * @author dream
 * @since 2026-12-02
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_file")
@DataChangeRecord(tableName = "sys_file", tableDesc = "文件信息", persistent = true)
public class SysFile extends BaseLogicEntity {

    private static final long serialVersionUID = 1L;

    /** 租户ID */
    @QueryCondition
    private String tenantId;

    /** 业务类型（业务模块自定义标识，如 user_avatar、contract） */
    @QueryCondition(type = QueryType.EQ)
    @DataChangeField("业务类型")
    private String businessType;

    /** 原始文件名 */
    @QueryCondition(type = QueryType.LIKE)
    @DataChangeField("原始文件名")
    private String originalName;

    /** 存储文件名 */
    @DataChangeField("存储文件名")
    private String storedName;

    /** 文件后缀（小写，不含点号） */
    private String extension;

    /** MIME 类型 */
    private String mimeType;

    /** 文件大小（字节） */
    private Long fileSize;

    /** 存储类型（local/minio/fast 等，对应 StorageType 的 value） */
    @QueryCondition(type = QueryType.EQ)
    @DataChangeField("存储类型")
    private String storageType;

    /** 桶名（分组），与存储路径第一段一致 */
    @QueryCondition(type = QueryType.EQ)
    @DataChangeField("桶名（分组）")
    private String bucket;

    /** 存储路径，如 {@code /dream/2026/12/02/a.png} */
    @DataChangeField("存储路径")
    private String storagePath;

    /** 访问地址（配置了访问前缀时才有值） */
    private String accessUrl;

    /** 文件 MD5 */
    private String md5;

    /** 最后预览时间（查询文件信息、预览、下载时更新） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastPreviewTime;

    /** 预览次数（预览 / 下载 / 查询文件信息时自增，用于热度统计） */
    private Integer previewCount;

    /** 备注 */
    @DataChangeField("备注")
    private String remark;

    /** 上传选项：是否持久化（false 时只读取信息、处理后删除临时文件，不入库），非表字段 */
    @TableField(exist = false)
    private Boolean persist;
}
