package com.dream.common.file.model;

import com.dream.common.core.enums.FileCat;
import com.dream.common.core.enums.FileType;
import com.dream.common.core.enums.StorageType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 文件上传选项。
 *
 * <h2>使用示例</h2>
 * <pre>{@code
 * // 指定 MinIO 存储、桶名为 group、只允许上传图片
 * FileUploadOptions options = FileUploadOptions.builder()
 *     .storageType(StorageType.MINIO)
 *     .bucket("group")
 *     .allowedCategories(FileCat.IMAGE)
 *     .build();
 *
 * // 仅读取文件信息，不持久化（内部使用本地存储，处理完成后删除）
 * FileUploadOptions readOnly = FileUploadOptions.builder()
 *     .persist(false)
 *     .build();
 * }</pre>
 *
 * <h2>类型限制</h2>
 * <p>
 * {@link #allowedTypes} 与 {@link #allowedCategories} 同时配置时取并集；
 * 配置后上传服务会做<b>后缀 + 魔数双层校验</b>（扩展名白名单 + 文件头真实格式复核），
 * 两者都为空时默认允许上传所有类型。
 * </p>
 *
 * @author dream
 * @since 2026-12-02
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileUploadOptions {

    /**
     * 存储类型。
     * 为空时按 {@code dream.file.types} 配置顺序取第一个可用类型；
     * 未配置 {@code types} 时优先首个可用的非本地存储，否则使用本地存储。
     */
    private StorageType storageType;

    /**
     * 桶名（业务分组），即存储路径第一段。
     * 为空时使用存储类型对应的默认桶名（MinIO 为 {@code dream.file.minio.bucket}），
     * 仍未取到则使用 {@code dream.file.default-bucket}。
     */
    private String bucket;

    /**
     * 是否持久化文件，默认 {@code true}。
     * <p>
     * 为 {@code false} 时强制使用本地存储完成临时写入，
     * {@code afterUpload} 执行完毕后立即删除临时文件并清空存储路径，
     * 仅返回文件信息（适用于只读取文件信息的场景）。
     * </p>
     */
    private Boolean persist;

    /**
     * 允许上传的文件类型（白名单）。
     * 配置后进行后缀 + 魔数双层校验；为空表示不限制（默认）。
     */
    private FileType[] allowedTypes;

    /**
     * 允许上传的文件分类（白名单）。
     * 与 {@link #allowedTypes} 取并集生效；为空表示不限制（默认）。
     */
    private FileCat[] allowedCategories;

    /**
     * 扩展属性，透传给上传上下文与存储实现。
     */
    private Map<String, Object> attributes;

    /**
     * 是否持久化文件，未显式设置时默认 {@code true}。
     *
     * @return true 表示需要持久化
     */
    public boolean isPersist() {
        return persist == null || persist;
    }

    /**
     * 创建默认选项。
     *
     * @return 默认上传选项
     */
    public static FileUploadOptions defaults() {
        return new FileUploadOptions();
    }
}
