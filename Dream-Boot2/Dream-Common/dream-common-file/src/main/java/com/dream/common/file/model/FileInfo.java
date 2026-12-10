package com.dream.common.file.model;

import com.dream.common.core.enums.StorageType;
import com.dream.common.framework.utils.file.FileUtils;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * 文件信息。
 * <p>
 * 文件存储成功后返回的对象，业务方可自行决定后续处理（如写入数据库、返回前端等）；
 * 按多个 ID 查询文件信息时也返回本对象列表。
 * </p>
 *
 * <h2>字段说明</h2>
 * <ul>
 *   <li>{@link #id} —— 业务主键，上传时不填充，由业务侧持久化时设置</li>
 *   <li>{@link #storageType} —— 实际使用的存储类型</li>
 *   <li>{@link #bucket} —— 桶名（分组），与 {@link #storagePath} 第一段一致，
 *       即实际存储位置（本地目录名 / MinIO 桶名 / FastDFS group）</li>
 *   <li>{@link #size} —— 文件大小（字节）</li>
 *   <li>{@link #uploadTime} —— 上传时间</li>
 *   <li>{@link #originalName} —— 原始文件名</li>
 *   <li>{@link #extension} —— 文件后缀（小写，不含点号）</li>
 *   <li>{@link #storagePath} —— 存储路径，如 {@code /group/2026/12/02/a.png}</li>
 *   <li>{@link #persisted} —— 是否已持久化（{@code false} 表示仅读取信息后临时文件已删除）</li>
 * </ul>
 *
 * @author dream
 * @since 2026-12-02
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileInfo implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 业务主键，上传时不填充，由业务侧持久化时自行设置 */
    private String id;

    /** 存储类型 */
    private StorageType storageType;

    /** 桶名（分组），与存储路径第一段一致，即实际存储位置 */
    private String bucket;

    /** 原始文件名 */
    private String originalName;

    /** 存储文件名 */
    private String storedName;

    /** 文件后缀（小写，不含点号） */
    private String extension;

    /** MIME 类型 */
    private String mimeType;

    /** 文件大小（字节） */
    private Long size;

    /** 上传时间 */
    private LocalDateTime uploadTime;

    /** 存储路径，如 {@code /group/2026/12/02/a.png} */
    private String storagePath;

    /** 访问地址，未配置访问前缀时可能为空 */
    private String accessUrl;

    /** 文件 MD5 */
    private String md5;

    /**
     * 文件内容，仅下载场景（{@code download} 系列方法）填充，
     * 上传返回的文件信息中不包含内容。
     */
    private byte[] content;

    /** 是否已持久化 */
    private boolean persisted;

    /** 扩展属性（如业务自定义元数据） */
    private Map<String, Object> attributes;

    /**
     * 获取存储类型值，便于序列化。
     *
     * @return 存储类型值，如 {@code local}；存储类型为空时返回 {@code null}
     */
    public String getStorageTypeValue() {
        return storageType != null ? storageType.getValue() : null;
    }

    /**
     * 获取格式化的文件大小，如 {@code 1.50 MB}。
     *
     * @return 格式化后的大小
     */
    public String getFormattedSize() {
        return size == null ? "0 B" : FileUtils.formatSize(size);
    }
}
