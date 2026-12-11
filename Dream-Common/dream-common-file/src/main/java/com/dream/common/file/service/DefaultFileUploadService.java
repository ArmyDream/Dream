package com.dream.common.file.service;

import com.dream.common.core.enums.FileCat;
import com.dream.common.core.enums.FileType;
import com.dream.common.core.enums.ResponseCode;
import com.dream.common.core.enums.StorageType;
import com.dream.common.core.exception.BusinessException;
import com.dream.common.file.config.FileProperties;
import com.dream.common.file.model.FileDeleteContext;
import com.dream.common.file.model.FileDeleteResult;
import com.dream.common.file.model.FileDownloadContext;
import com.dream.common.file.model.FileInfo;
import com.dream.common.file.model.FileUploadContext;
import com.dream.common.file.model.FileUploadOptions;
import com.dream.common.file.model.FileUploadRequest;
import com.dream.common.file.storage.FileStorage;
import com.dream.common.file.storage.FileStorageRegistry;
import com.dream.common.framework.utils.file.FileStorageUtils;
import com.dream.common.framework.utils.file.FileUtils;
import com.dream.common.tool.utils.StringUtils;
import com.dream.common.tool.utils.crypto.DigestUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 文件上传服务默认实现。
 * <p>
 * 负责通用的文件校验（后缀 + 魔数双层校验）、元数据计算、存储选择与钩子编排；
 * 具体的落盘/上传/下载/删除逻辑委托给 {@link FileStorage} 实现。
 * </p>
 *
 * <h2>钩子调用位置</h2>
 * <p>
 * 所有 {@code beforeXxx} 在业务处理前、{@code afterXxx} 在业务处理完成后调用，
 * 钩子不穿插在业务步骤中间：
 * </p>
 * <ul>
 *   <li>上传：{@code beforeUpload → 存储写入 → afterUpload → (不持久化时清理临时文件)}</li>
 *   <li>删除：{@code beforeDelete → 存储删除 → afterDelete}</li>
 *   <li>下载：{@code beforeDownload → 存储下载 → afterDownload}</li>
 * </ul>
 * <p>
 * 按 ID 批量查询文件信息（{@link #getFileInfo(List)}）由业务自行实现，
 * 本类仅提供查询前后钩子的骨架。
 * </p>
 *
 * @author dream
 * @since 2026-12-02
 */
@Slf4j
public class DefaultFileUploadService implements FileUploadService {

    private final FileStorageRegistry storageRegistry;

    private final FileProperties properties;

    /**
     * 构造文件上传服务。
     *
     * @param storageRegistry 存储注册表
     * @param properties      文件配置
     */
    public DefaultFileUploadService(FileStorageRegistry storageRegistry, FileProperties properties) {
        this.storageRegistry = storageRegistry;
        this.properties = properties;
    }

    // ==================== 上传 ====================

    @Override
    public FileInfo upload(MultipartFile file) {
        return upload(file, FileUploadOptions.defaults());
    }

    @Override
    public FileInfo upload(MultipartFile file, StorageType storageType) {
        return upload(file, FileUploadOptions.builder().storageType(storageType).build());
    }

    @Override
    public FileInfo upload(MultipartFile file, FileUploadOptions options) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ResponseCode.FILE_EMPTY);
        }
        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException e) {
            throw new BusinessException("文件读取失败：" + e.getMessage(), e);
        }
        return doUpload(content, file.getOriginalFilename(), file.getContentType(), options);
    }

    @Override
    public FileInfo upload(byte[] content, String originalName, FileUploadOptions options) {
        return doUpload(content, originalName, null, options);
    }

    /**
     * 执行上传。
     * <p>
     * 钩子位于业务边界：{@code beforeUpload} 在存储写入前，
     * {@code afterUpload} 在存储写入后（临时清理前）。
     * </p>
     *
     * @param content           文件内容
     * @param originalName      原始文件名
     * @param clientContentType 客户端 Content-Type
     * @param options           上传选项
     * @return 文件信息
     */
    private FileInfo doUpload(byte[] content, String originalName, String clientContentType,
                              FileUploadOptions options) {
        if (content == null || content.length == 0) {
            throw new BusinessException(ResponseCode.FILE_EMPTY);
        }
        FileUploadOptions uploadOptions = options != null ? options : FileUploadOptions.defaults();
        String safeName = FileUtils.sanitizeFileName(originalName);
        String extension = FileUtils.getExtension(safeName);
        // 后缀 + 魔数双层校验（默认允许所有类型）
        validateAllowedType(safeName, extension, content, uploadOptions);

        boolean persist = uploadOptions.isPersist();
        // 不持久化时强制使用本地存储：写入临时文件 -> 钩子 -> 删除
        FileStorage storage = persist
                ? storageRegistry.resolve(uploadOptions.getStorageType())
                : storageRegistry.require(StorageType.LOCAL);
        StorageType storageType = storage.getType();

        String storedName = FileUtils.generateStoredName(safeName);
        String mimeType = FileStorageUtils.resolveMimeType(extension, clientContentType);
        String bucket = FileStorageUtils.normalizeBucket(
                uploadOptions.getBucket(), properties.getDefaultBucket());
        LocalDateTime uploadTime = LocalDateTime.now();
        String datePath = FileStorageUtils.buildDatePath(uploadTime, storedName);

        FileUploadContext context = FileUploadContext.builder()
                .originalName(safeName)
                .extension(extension)
                .mimeType(mimeType)
                .size(content.length)
                .bucket(bucket)
                .storedName(storedName)
                .storageType(storageType)
                .persist(persist)
                .options(uploadOptions)
                .build();
        if (uploadOptions.getAttributes() != null) {
            context.getAttributes().putAll(uploadOptions.getAttributes());
        }

        // 上传前钩子（业务边界）
        beforeUpload(context);

        FileInfo fileInfo = doStore(storage, content, safeName, storedName, extension,
                mimeType, bucket, datePath, uploadTime, uploadOptions);

        context.setFileInfo(fileInfo);
        // 上传后钩子（业务边界）
        afterUpload(context);

        if (!persist) {
            cleanupTempFile(storage, fileInfo);
        }
        log.info("文件上传完成：original={}, type={}, path={}, size={}",
                safeName, storageType.getValue(), fileInfo.getStoragePath(), content.length);
        return fileInfo;
    }

    /**
     * 执行文件存储（业务主体）。
     *
     * @param storage      存储实现
     * @param content      文件内容
     * @param originalName 原始文件名
     * @param storedName   存储文件名
     * @param extension    后缀
     * @param mimeType     MIME 类型
     * @param bucket       桶名
     * @param datePath     日期相对路径
     * @param uploadTime   上传时间
     * @param options      上传选项
     * @return 文件信息
     */
    private FileInfo doStore(FileStorage storage, byte[] content, String originalName, String storedName,
                             String extension, String mimeType, String bucket, String datePath,
                             LocalDateTime uploadTime, FileUploadOptions options) {
        FileUploadRequest request = FileUploadRequest.builder()
                .originalName(originalName)
                .storedName(storedName)
                .extension(extension)
                .mimeType(mimeType)
                .size(content.length)
                .content(content)
                .bucket(bucket)
                .objectName(datePath)
                .uploadTime(uploadTime)
                .attributes(options.getAttributes())
                .build();
        FileInfo fileInfo;
        try {
            fileInfo = storage.store(request);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("文件上传失败：" + e.getMessage(), e);
        }
        if (fileInfo == null) {
            throw new BusinessException(ResponseCode.FILE_UPLOAD_FAILED);
        }
        // 补齐通用文件信息，存储实现只负责存储特有字段
        fileInfo.setStorageType(storage.getType());
        fileInfo.setOriginalName(originalName);
        fileInfo.setStoredName(storedName);
        fileInfo.setExtension(extension);
        fileInfo.setMimeType(mimeType);
        fileInfo.setSize((long) content.length);
        fileInfo.setUploadTime(uploadTime);
        fileInfo.setMd5(DigestUtils.md5(content));
        fileInfo.setAttributes(options.getAttributes());
        if (StringUtils.isObjectBlank(fileInfo.getBucket())) {
            fileInfo.setBucket(bucket);
        }
        if (StringUtils.isObjectBlank(fileInfo.getStoragePath())) {
            fileInfo.setStoragePath(FileStorageUtils.buildStoragePath(
                    fileInfo.getBucket() + "/" + datePath));
        }
        return fileInfo;
    }

    /**
     * 清理不持久化模式下的临时文件并清空存储路径。
     *
     * @param storage  存储实现（本地）
     * @param fileInfo 文件信息
     */
    private void cleanupTempFile(FileStorage storage, FileInfo fileInfo) {
        try {
            storage.delete(fileInfo.getStoragePath());
        } catch (Exception e) {
            log.warn("临时文件删除失败：{}", fileInfo.getStoragePath(), e);
        }
        fileInfo.setPersisted(false);
        fileInfo.setStoragePath(null);
        fileInfo.setAccessUrl(null);
    }

    /**
     * 文件类型双层校验（后缀 + 魔数）。
     * <p>
     * 未配置任何白名单时默认允许上传所有类型；配置后先校验扩展名，
     * 再读取文件头魔数复核真实格式，两步都通过才算合法。
     * </p>
     *
     * @param fileName  原始文件名
     * @param extension 文件后缀
     * @param content   文件内容
     * @param options   上传选项
     */
    private void validateAllowedType(String fileName, String extension, byte[] content,
                                     FileUploadOptions options) {
        List<FileType> allowed = collectAllowedTypes(options);
        if (allowed.isEmpty()) {
            // 默认允许上传所有类型
            return;
        }
        FileType[] allowedArray = allowed.toArray(new FileType[0]);
        if (!FileUtils.validateFileType(fileName, allowedArray)) {
            throw new BusinessException(ResponseCode.FILE_FORMAT_ERROR,
                    "不支持的文件后缀：" + extension);
        }
        if (!FileUtils.validateFileContent(fileName, content, allowedArray)) {
            throw new BusinessException(ResponseCode.FILE_FORMAT_ERROR,
                    "文件内容与扩展名不匹配：" + extension);
        }
    }

    /**
     * 收集允许上传的文件类型（{@code allowedTypes} 与 {@code allowedCategories} 取并集）。
     *
     * @param options 上传选项
     * @return 允许的类型列表，为空表示不限制
     */
    private List<FileType> collectAllowedTypes(FileUploadOptions options) {
        List<FileType> allowed = new ArrayList<>();
        FileType[] types = options.getAllowedTypes();
        if (types != null) {
            for (FileType type : types) {
                if (type != null && !allowed.contains(type)) {
                    allowed.add(type);
                }
            }
        }
        FileCat[] cats = options.getAllowedCategories();
        if (cats != null) {
            for (FileCat cat : cats) {
                if (cat != null) {
                    for (FileType type : FileType.getTypesByCategory(cat)) {
                        if (!allowed.contains(type)) {
                            allowed.add(type);
                        }
                    }
                }
            }
        }
        return allowed;
    }

    // ==================== 下载 ====================

    @Override
    public FileInfo download(StorageType storageType, String storagePath) {
        if (StringUtils.isObjectBlank(storagePath)) {
            throw new BusinessException(ResponseCode.FILE_NOT_FOUND);
        }
        FileStorage storage = storageRegistry.require(storageType);
        String bucket = FileStorageUtils.bucketOf(storagePath);
        FileDownloadContext context = FileDownloadContext.builder()
                .storageType(storage.getType())
                .storagePath(storagePath)
                .build();
        // 下载前钩子（业务边界）
        beforeDownload(context);

        FileInfo fileInfo = doDownload(storage, storagePath, bucket);

        context.setFileInfo(fileInfo);
        // 下载后钩子（业务边界）
        afterDownload(context);
        return fileInfo;
    }

    @Override
    public FileInfo download(FileInfo fileInfo) {
        if (fileInfo == null || StringUtils.isObjectBlank(fileInfo.getStoragePath())) {
            throw new BusinessException(ResponseCode.FILE_NOT_FOUND);
        }
        return download(fileInfo.getStorageType(), fileInfo.getStoragePath());
    }

    /**
     * 执行文件下载（业务主体）。
     *
     * @param storage     存储实现
     * @param storagePath 存储路径
     * @param bucket      桶名
     * @return 文件信息（含内容字节）
     */
    private FileInfo doDownload(FileStorage storage, String storagePath, String bucket) {
        byte[] content;
        try {
            content = storage.download(storagePath);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("文件下载失败：" + e.getMessage(), e);
        }
        FileInfo fileInfo = FileInfo.builder()
                .storageType(storage.getType())
                .bucket(bucket)
                .storagePath(storagePath)
                .size(content != null ? (long) content.length : 0L)
                .content(content)
                .persisted(true)
                .build();
        log.info("文件下载完成：type={}, path={}, size={}",
                storage.getType().getValue(), storagePath,
                content != null ? content.length : 0);
        return fileInfo;
    }

    // ==================== 删除 ====================

    @Override
    public boolean delete(FileInfo fileInfo) {
        if (fileInfo == null || StringUtils.isObjectBlank(fileInfo.getStoragePath())) {
            return false;
        }
        return delete(fileInfo.getStorageType(), fileInfo.getStoragePath(), fileInfo);
    }

    @Override
    public boolean delete(StorageType storageType, String storagePath) {
        return delete(storageType, storagePath, null);
    }

    @Override
    public FileDeleteResult delete(List<FileInfo> fileInfos) {
        FileDeleteResult result = new FileDeleteResult();
        if (fileInfos == null || fileInfos.isEmpty()) {
            return result;
        }
        for (FileInfo fileInfo : fileInfos) {
            if (fileInfo == null) {
                continue;
            }
            try {
                delete(fileInfo);
                result.getSuccess().add(fileInfo);
            } catch (Exception e) {
                log.warn("文件删除失败：id={}, path={}, reason={}",
                        fileInfo.getId(), fileInfo.getStoragePath(), e.getMessage());
                result.getFailed().add(fileInfo);
            }
        }
        return result;
    }

    /**
     * 执行删除。
     * <p>
     * 钩子位于业务边界：{@code beforeDelete} 在存储删除前，
     * {@code afterDelete} 在存储删除后。
     * </p>
     *
     * @param storageType 存储类型
     * @param storagePath 存储路径
     * @param fileInfo    关联的文件信息，可为 {@code null}
     * @return true 表示删除成功
     */
    private boolean delete(StorageType storageType, String storagePath, FileInfo fileInfo) {
        if (StringUtils.isObjectBlank(storagePath)) {
            return false;
        }
        FileStorage storage = storageRegistry.require(storageType);
        FileDeleteContext context = FileDeleteContext.builder()
                .storageType(storage.getType())
                .storagePath(storagePath)
                .fileInfo(fileInfo)
                .build();
        // 删除前钩子（业务边界）
        beforeDelete(context);

        boolean deleted = doDelete(storage, storagePath);

        context.setDeleted(deleted);
        // 删除后钩子（业务边界）
        afterDelete(context);
        return deleted;
    }

    /**
     * 执行存储删除（业务主体）。
     *
     * @param storage     存储实现
     * @param storagePath 存储路径
     * @return true 表示删除成功
     */
    private boolean doDelete(FileStorage storage, String storagePath) {
        try {
            return storage.delete(storagePath);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("文件删除失败：" + e.getMessage(), e);
        }
    }
}
