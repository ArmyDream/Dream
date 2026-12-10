package com.dream.common.file.storage;

import com.dream.common.core.enums.StorageType;
import com.dream.common.file.model.FileInfo;
import com.dream.common.file.model.FileUploadRequest;

/**
 * 文件存储 SPI。
 * <p>
 * 每种存储类型（本地、MinIO、FastDFS 等）实现本接口并注册为 Spring Bean 即可接入。
 * 内置实现按需装配：引入 MinIO / FastDFS 依赖并完成配置后才会注册对应实现，
 * 未引入依赖不会产生任何影响；业务方也可注册自定义实现覆盖或扩展存储类型。
 * </p>
 *
 * <h2>路径约定</h2>
 * <ul>
 *   <li>存储路径统一为 {@code /桶名/对象路径}，如 {@code /group/2026/12/02/a.png}；
 *       FastDFS 为 {@code /group1/M00/00/00/a.png}（远程路径由服务端生成）</li>
 *   <li>{@link FileInfo#getBucket()} 与存储路径第一段保持一致</li>
 * </ul>
 *
 * @author dream
 * @since 2026-12-02
 */
public interface FileStorage {

    /**
     * 获取存储类型。
     *
     * @return 存储类型
     */
    StorageType getType();

    /**
     * 是否已完成配置。
     * <p>
     * 未配置的实现不会被自动选中；业务显式指定时会得到明确提示。
     * </p>
     *
     * @return true 表示可用
     */
    boolean isConfigured();

    /**
     * 存储文件。
     *
     * @param request 存储请求
     * @return 文件信息（至少包含桶名与存储路径），失败时抛出异常
     * @throws Exception 存储失败
     */
    FileInfo store(FileUploadRequest request) throws Exception;

    /**
     * 下载文件内容。
     *
     * @param storagePath 存储路径，如 {@code /group/2026/12/02/a.png}
     * @return 文件内容字节
     * @throws Exception 下载失败
     */
    byte[] download(String storagePath) throws Exception;

    /**
     * 删除文件。
     *
     * @param storagePath 存储路径，如 {@code /group/2026/12/02/a.png}
     * @return true 表示删除成功或文件不存在
     * @throws Exception 删除失败
     */
    boolean delete(String storagePath) throws Exception;
}
