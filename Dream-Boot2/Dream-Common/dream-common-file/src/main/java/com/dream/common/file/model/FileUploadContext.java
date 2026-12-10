package com.dream.common.file.model;

import com.dream.common.core.enums.StorageType;
import com.dream.common.file.service.FileUploadService;
import lombok.Builder;
import lombok.Data;

import java.util.HashMap;
import java.util.Map;

/**
 * 文件上传上下文。
 * <p>
 * 在 {@link FileUploadService#beforeUpload(FileUploadContext)} 与
 * {@link FileUploadService#afterUpload(FileUploadContext)} 之间传递本次上传的元数据，
 * 业务可在前后方法中做校验、日志、审计或读取文件信息。
 * </p>
 *
 * @author dream
 * @since 2026-12-02
 */
@Data
@Builder
public class FileUploadContext {

    /** 原始文件名 */
    private String originalName;

    /** 文件后缀（小写，不含点号） */
    private String extension;

    /** MIME 类型 */
    private String mimeType;

    /** 文件大小（字节） */
    private long size;

    /** 桶名（分组） */
    private String bucket;

    /** 存储文件名 */
    private String storedName;

    /** 实际使用的存储类型 */
    private StorageType storageType;

    /** 是否持久化 */
    private boolean persist;

    /** 上传选项 */
    private FileUploadOptions options;

    /**
     * 上传结果，仅在 {@link FileUploadService#afterUpload(FileUploadContext)} 中存在。
     * 不持久化模式下该结果在临时文件删除前提供，存储路径随后会被清空。
     */
    private FileInfo fileInfo;

    /** 扩展属性，前后方法之间可共享数据 */
    @Builder.Default
    private Map<String, Object> attributes = new HashMap<>();
}
