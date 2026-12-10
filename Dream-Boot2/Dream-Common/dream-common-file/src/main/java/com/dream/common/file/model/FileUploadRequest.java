package com.dream.common.file.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 文件存储请求。
 * <p>
 * 由上传服务完成通用信息（文件名、后缀、大小、桶名、日期路径等）计算后，
 * 交给具体的 {@code FileStorage} 实现落盘/上传，保证各存储实现拿到一致的数据。
 * </p>
 *
 * <h2>路径规则</h2>
 * <ul>
 *   <li>{@link #bucket} —— 桶名（分组），即存储路径第一段</li>
 *   <li>{@link #objectName} —— 日期相对路径 {@code yyyy/MM/dd/文件名}（FastDFS 忽略此字段，
 *       远程路径由服务端生成）</li>
 *   <li>统一存储路径 = {@code /bucket/objectName}</li>
 * </ul>
 *
 * @author dream
 * @since 2026-12-02
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileUploadRequest {

    /** 原始文件名 */
    private String originalName;

    /** 存储文件名 */
    private String storedName;

    /** 文件后缀（小写，不含点号） */
    private String extension;

    /** MIME 类型 */
    private String mimeType;

    /** 文件大小（字节） */
    private long size;

    /** 文件内容 */
    private byte[] content;

    /** 桶名（分组），即存储路径第一段 */
    private String bucket;

    /** 日期相对路径 {@code yyyy/MM/dd/文件名}（不含桶名） */
    private String objectName;

    /** 上传时间 */
    private LocalDateTime uploadTime;

    /** 扩展属性 */
    private Map<String, Object> attributes;
}
