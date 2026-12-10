package com.dream.common.file.model;

import com.dream.common.file.service.FileUploadService;
import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 文件信息查询上下文。
 * <p>
 * 在 {@link FileUploadService#beforeGetInfo(FileQueryContext)} 与
 * {@link FileUploadService#afterGetInfo(FileQueryContext)} 之间传递本次查询的信息。
 * </p>
 *
 * @author dream
 * @since 2026-12-02
 */
@Data
@Builder
public class FileQueryContext {

    /** 查询的业务主键列表 */
    private List<String> ids;

    /**
     * 查询结果，仅在 {@link FileUploadService#afterGetInfo(FileQueryContext)} 中存在；
     * 未查询到的 ID 不会出现在结果中。
     */
    private List<FileInfo> result;
}
