package com.dream.common.file.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 文件批量删除结果。
 * <p>
 * 汇总多文件删除的执行情况：删除成功的文件信息列表与删除失败的文件信息列表，
 * 业务可按需逐条处理失败记录。
 * </p>
 *
 * @author dream
 * @since 2026-12-02
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileDeleteResult implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 删除成功的文件信息列表 */
    @Builder.Default
    private List<FileInfo> success = new ArrayList<>();

    /** 删除失败的文件信息列表 */
    @Builder.Default
    private List<FileInfo> failed = new ArrayList<>();

    /**
     * 是否存在删除失败的文件。
     *
     * @return true 表示存在失败记录
     */
    public boolean hasFailure() {
        return failed != null && !failed.isEmpty();
    }
}
