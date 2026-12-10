package com.dream.common.file.model;

import com.dream.common.core.enums.StorageType;
import com.dream.common.file.service.FileUploadService;
import lombok.Builder;
import lombok.Data;

/**
 * 文件下载上下文。
 * <p>
 * 在 {@link FileUploadService#beforeDownload(FileDownloadContext)} 与
 * {@link FileUploadService#afterDownload(FileDownloadContext)} 之间传递本次下载的信息。
 * </p>
 *
 * @author dream
 * @since 2026-12-02
 */
@Data
@Builder
public class FileDownloadContext {

    /** 存储类型 */
    private StorageType storageType;

    /** 存储路径，如 {@code /group/2026/12/02/a.png} */
    private String storagePath;

    /**
     * 文件信息，仅在 {@link FileUploadService#afterDownload(FileDownloadContext)} 中存在；
     * 包含桶名、文件大小与文件内容（{@link FileInfo#getContent()}）等下载结果。
     */
    private FileInfo fileInfo;
}
