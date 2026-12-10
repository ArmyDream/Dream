package com.dream.common.file.model;

import com.dream.common.core.enums.StorageType;
import com.dream.common.file.service.FileUploadService;
import lombok.Builder;
import lombok.Data;

/**
 * 文件删除上下文。
 * <p>
 * 在 {@link FileUploadService#beforeDelete(FileDeleteContext)} 与
 * {@link FileUploadService#afterDelete(FileDeleteContext)} 之间传递本次删除的信息。
 * </p>
 *
 * @author dream
 * @since 2026-12-02
 */
@Data
@Builder
public class FileDeleteContext {

    /** 存储类型 */
    private StorageType storageType;

    /** 存储路径，如 {@code /group/2026/12/02/a.png} */
    private String storagePath;

    /**
     * 关联的文件信息，通过 {@code delete(FileInfo)} 删除时存在，
     * 通过 {@code delete(StorageType, String)} 删除时为 {@code null}。
     */
    private FileInfo fileInfo;

    /** 是否删除成功，仅在 {@link FileUploadService#afterDelete(FileDeleteContext)} 中存在 */
    private boolean deleted;
}
