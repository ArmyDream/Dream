package com.dream.common.file.service;

import com.dream.common.core.enums.StorageType;
import com.dream.common.file.model.FileDeleteContext;
import com.dream.common.file.model.FileDeleteResult;
import com.dream.common.file.model.FileDownloadContext;
import com.dream.common.file.model.FileInfo;
import com.dream.common.file.model.FileQueryContext;
import com.dream.common.file.model.FileUploadContext;
import com.dream.common.file.model.FileUploadOptions;
import org.springframework.web.multipart.MultipartFile;

import java.util.Collections;
import java.util.List;

/**
 * 文件上传服务。
 * <p>
 * 统一封装上传、下载、删除与按 ID 批量查询能力，并提供对应业务钩子方法
 * （{@code beforeXxx}/{@code afterXxx}），业务方继承本接口并注册为 Spring Bean
 * 即可在操作前后插入自定义逻辑，钩子均在业务执行的前后边界处调用。
 * </p>
 *
 * <h2>钩子约定</h2>
 * <ul>
 *   <li>{@link #beforeUpload(FileUploadContext)} —— 上传前（文件校验通过、尚未写入存储），
 *       抛出异常可中断上传</li>
 *   <li>{@link #afterUpload(FileUploadContext)} —— 上传后（已写入存储，
 *       不持久化模式下于临时文件删除前执行，之后存储路径会被清空）</li>
 *   <li>{@link #beforeDelete(FileDeleteContext)} / {@link #afterDelete(FileDeleteContext)}
 *       —— 删除前 / 删除后</li>
 *   <li>{@link #beforeGetInfo(FileQueryContext)} / {@link #afterGetInfo(FileQueryContext)}
 *       —— 按 ID 查询文件信息前 / 后</li>
 *   <li>{@link #beforeDownload(FileDownloadContext)} / {@link #afterDownload(FileDownloadContext)}
 *       —— 下载前 / 后</li>
 * </ul>
 *
 * <h2>使用示例</h2>
 * <pre>{@code
 * @Autowired
 * private FileUploadService fileUploadService;
 *
 * // 1. 默认存储（按 dream.file.types 配置的第一个可用类型）
 * FileInfo info = fileUploadService.upload(file);
 *
 * // 2. 指定存储类型与桶名
 * FileInfo info = fileUploadService.upload(file, FileUploadOptions.builder()
 *     .storageType(StorageType.LOCAL)
 *     .bucket("group")
 *     .build());
 *
 * // 3. 仅读取文件信息，不持久化
 * FileInfo info = fileUploadService.upload(file, FileUploadOptions.builder()
 *     .persist(false)
 *     .build());
 *
 * // 4. 按 ID 批量查询文件信息
 * List<FileInfo> list = fileUploadService.getFileInfo(Arrays.asList("1", "2"));
 *
 * // 5. 下载文件（返回文件信息，内容在 FileInfo#getContent()）
 * FileInfo download = fileUploadService.download(info);
 *
 * // 6. 删除文件
 * fileUploadService.delete(info);
 * }</pre>
 *
 * @author dream
 * @since 2026-12-02
 */
public interface FileUploadService {

    // ==================== 业务钩子（before/after，位于业务边界处） ====================

    /**
     * 上传前钩子。
     * <p>
     * 此时文件已完成类型校验、元数据计算，但尚未写入存储；
     * 抛出异常将中断本次上传。
     * </p>
     *
     * @param context 上传上下文
     */
    default void beforeUpload(FileUploadContext context) {
    }

    /**
     * 上传后钩子。
     * <p>
     * 文件已写入存储，可通过 {@link FileUploadContext#getFileInfo()} 获取文件信息；
     * 不持久化模式下于临时文件删除前执行。
     * </p>
     *
     * @param context 上传上下文
     */
    default void afterUpload(FileUploadContext context) {
    }

    /**
     * 删除前钩子。
     *
     * @param context 删除上下文
     */
    default void beforeDelete(FileDeleteContext context) {
    }

    /**
     * 删除后钩子。
     *
     * @param context 删除上下文
     */
    default void afterDelete(FileDeleteContext context) {
    }

    /**
     * 按 ID 查询文件信息前钩子。
     *
     * @param context 查询上下文
     */
    default void beforeGetInfo(FileQueryContext context) {
    }

    /**
     * 按 ID 查询文件信息后钩子。
     * <p>
     * 可通过 {@link FileQueryContext#getResult()} 获取或调整查询结果。
     * </p>
     *
     * @param context 查询上下文
     */
    default void afterGetInfo(FileQueryContext context) {
    }

    /**
     * 下载前钩子。
     *
     * @param context 下载上下文
     */
    default void beforeDownload(FileDownloadContext context) {
    }

    /**
     * 下载后钩子。
     * <p>
     * 可通过 {@link FileDownloadContext#getFileInfo()} 与
     * {@link FileDownloadContext#getContent()} 获取下载结果。
     * </p>
     *
     * @param context 下载上下文
     */
    default void afterDownload(FileDownloadContext context) {
    }

    // ==================== 上传 ====================

    /**
     * 上传文件（使用默认存储）。
     *
     * @param file 上传文件
     * @return 文件信息
     */
    FileInfo upload(MultipartFile file);

    /**
     * 上传文件（指定存储类型）。
     *
     * @param file        上传文件
     * @param storageType 存储类型
     * @return 文件信息
     */
    FileInfo upload(MultipartFile file, StorageType storageType);

    /**
     * 上传文件（自定义选项）。
     *
     * @param file    上传文件
     * @param options 上传选项，可为空
     * @return 文件信息
     */
    FileInfo upload(MultipartFile file, FileUploadOptions options);

    /**
     * 上传字节内容。
     *
     * @param content      文件内容
     * @param originalName 原始文件名
     * @param options      上传选项，可为空
     * @return 文件信息
     */
    FileInfo upload(byte[] content, String originalName, FileUploadOptions options);

    // ==================== 查询 / 下载 / 删除 ====================

    /**
     * 按业务主键批量查询文件信息。
     * <p>
     * 本接口只负责查询前后钩子的编排，查询逻辑由业务自行实现
     * （覆盖本方法即可，可调用 {@code super.getFileInfo(ids)} 复用钩子骨架）：
     * </p>
     * <pre>{@code
     * @Override
     * public List<FileInfo> getFileInfo(List<String> ids) {
     *     FileQueryContext context = FileQueryContext.builder().ids(ids).build();
     *     beforeGetInfo(context);
     *     context.setResult(fileInfoMapper.selectByIds(ids));
     *     afterGetInfo(context);
     *     return context.getResult();
     * }
     * }</pre>
     *
     * @param ids 业务主键列表
     * @return 文件信息列表，默认实现返回空列表
     */
    default List<FileInfo> getFileInfo(List<String> ids) {
        FileQueryContext context = FileQueryContext.builder()
                .ids(ids)
                .build();
        beforeGetInfo(context);
        afterGetInfo(context);
        return context.getResult() != null ? context.getResult() : Collections.emptyList();
    }

    /**
     * 下载文件（返回文件信息，内容在 {@link FileInfo#getContent()} 中）。
     *
     * @param storageType 存储类型
     * @param storagePath 存储路径
     * @return 文件信息（含内容字节）
     */
    FileInfo download(StorageType storageType, String storagePath);

    /**
     * 下载文件（返回文件信息，内容在 {@link FileInfo#getContent()} 中）。
     *
     * @param fileInfo 文件信息
     * @return 文件信息（含内容字节）
     */
    FileInfo download(FileInfo fileInfo);

    /**
     * 删除文件。
     *
     * @param fileInfo 文件信息
     * @return true 表示删除成功
     */
    boolean delete(FileInfo fileInfo);

    /**
     * 删除文件。
     *
     * @param storageType 存储类型
     * @param storagePath 存储路径
     * @return true 表示删除成功
     */
    boolean delete(StorageType storageType, String storagePath);

    /**
     * 批量删除文件。
     * <p>
     * 逐条执行删除，单条失败不影响其余文件；
     * 每条删除同样触发 {@link #beforeDelete(FileDeleteContext)} /
     * {@link #afterDelete(FileDeleteContext)} 钩子。
     * </p>
     *
     * @param fileInfos 待删除的文件信息列表
     * @return 删除结果，包含成功与失败的文件信息列表
     */
    FileDeleteResult delete(List<FileInfo> fileInfos);
}
