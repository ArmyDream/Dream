package com.dream.common.file.storage;

import com.dream.common.core.enums.StorageType;
import com.dream.common.core.exception.BusinessException;
import com.dream.common.file.config.FileProperties;
import com.dream.common.file.model.FileInfo;
import com.dream.common.file.model.FileUploadRequest;
import com.dream.common.framework.utils.file.FileStorageUtils;
import com.dream.common.tool.utils.StringUtils;
import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import lombok.extern.slf4j.Slf4j;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * MinIO 对象存储实现。
 * <p>
 * 仅在 classpath 存在 MinIO SDK 且配置了 {@code dream.file.minio.endpoint} 时装配，
 * 未引入 MinIO 依赖不会产生任何影响。
 * </p>
 *
 * <h2>桶名与路径</h2>
 * <ul>
 *   <li>MinIO 物理桶名 = 业务桶名（{@link FileUploadRequest#getBucket()}），
 *       保证 {@link FileInfo#getBucket()} 与实际存储桶一致；
 *       桶不存在时按 {@code auto-create-bucket} 自动创建</li>
 *   <li>对象名 = 日期相对路径 {@code yyyy/MM/dd/文件名}</li>
 *   <li>统一存储路径 = {@code /桶名/yyyy/MM/dd/文件名}，
 *       下载/删除时从路径第一段解析出桶名</li>
 * </ul>
 *
 * @author dream
 * @since 2026-12-02
 */
@Slf4j
public class MinioFileStorage implements FileStorage {

    private final FileProperties.Minio config;

    /** 延迟初始化，避免未配置凭据时影响应用启动 */
    private volatile MinioClient client;

    /**
     * 构造 MinIO 文件存储。
     *
     * @param config MinIO 配置
     */
    public MinioFileStorage(FileProperties.Minio config) {
        this.config = config;
    }

    @Override
    public StorageType getType() {
        return StorageType.MINIO;
    }

    @Override
    public boolean isConfigured() {
        return config.isEnabled()
                && StringUtils.isObjectNotBlank(config.getEndpoint())
                && StringUtils.isObjectNotBlank(config.getAccessKey())
                && StringUtils.isObjectNotBlank(config.getSecretKey())
                && StringUtils.isObjectNotBlank(config.getBucket());
    }

    @Override
    public FileInfo store(FileUploadRequest request) {
        String bucket = StringUtils.isObjectNotBlank(request.getBucket())
                ? request.getBucket() : config.getBucket();
        String objectName = FileStorageUtils.validateObjectName(request.getObjectName());
        MinioClient minioClient = client();
        ensureBucket(minioClient, bucket);
        try (ByteArrayInputStream inputStream = new ByteArrayInputStream(request.getContent())) {
            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectName)
                    .stream(inputStream, request.getSize(), -1)
                    .contentType(request.getMimeType())
                    .build());
        } catch (Exception e) {
            throw new BusinessException("MinIO 文件上传失败：" + e.getMessage(), e);
        }

        String storagePath = "/" + bucket + "/" + objectName;
        log.info("MinIO 文件存储成功：{} -> {}/{}", request.getOriginalName(), bucket, objectName);
        return FileInfo.builder()
                .storageType(StorageType.MINIO)
                .bucket(bucket)
                .storedName(request.getStoredName())
                .storagePath(storagePath)
                .accessUrl(buildAccessUrl(storagePath))
                .persisted(true)
                .build();
    }

    @Override
    public byte[] download(String storagePath) {
        String[] parts = FileStorageUtils.splitStoragePath(storagePath);
        try (InputStream inputStream = client().getObject(GetObjectArgs.builder()
                .bucket(parts[0])
                .object(parts[1])
                .build())) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = inputStream.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
            return output.toByteArray();
        } catch (Exception e) {
            throw new BusinessException("MinIO 文件下载失败：" + e.getMessage(), e);
        }
    }

    @Override
    public boolean delete(String storagePath) {
        if (StringUtils.isObjectBlank(storagePath)) {
            return true;
        }
        String[] parts = FileStorageUtils.splitStoragePath(storagePath);
        try {
            client().removeObject(RemoveObjectArgs.builder()
                    .bucket(parts[0])
                    .object(parts[1])
                    .build());
            log.info("MinIO 文件已删除：{}/{}", parts[0], parts[1]);
            return true;
        } catch (Exception e) {
            throw new BusinessException("MinIO 文件删除失败：" + e.getMessage(), e);
        }
    }

    /**
     * 获取 MinIO 客户端（延迟初始化）。
     *
     * @return MinIO 客户端
     */
    private MinioClient client() {
        if (client == null) {
            synchronized (this) {
                if (client == null) {
                    if (!isConfigured()) {
                        throw new BusinessException("MinIO 文件存储未配置完整，请检查 dream.file.minio 配置");
                    }
                    MinioClient.Builder builder = MinioClient.builder()
                            .endpoint(config.getEndpoint().trim())
                            .credentials(config.getAccessKey().trim(), config.getSecretKey().trim());
                    if (StringUtils.isObjectNotBlank(config.getRegion())) {
                        builder.region(config.getRegion().trim());
                    }
                    client = builder.build();
                }
            }
        }
        return client;
    }

    /**
     * 确保 MinIO 桶存在。
     *
     * @param minioClient MinIO 客户端
     * @param bucket      桶名
     */
    private void ensureBucket(MinioClient minioClient, String bucket) {
        if (!config.isAutoCreateBucket()) {
            return;
        }
        try {
            boolean exists = minioClient.bucketExists(BucketExistsArgs.builder()
                    .bucket(bucket)
                    .build());
            if (!exists) {
                minioClient.makeBucket(MakeBucketArgs.builder()
                        .bucket(bucket)
                        .build());
                log.info("MinIO 桶不存在，已自动创建：{}", bucket);
            }
        } catch (Exception e) {
            throw new BusinessException("MinIO 桶初始化失败：" + e.getMessage(), e);
        }
    }

    /**
     * 构建文件访问地址。
     * <p>
     * 配置了 {@code access-url-prefix} 时以前缀为准，否则默认 {@code endpoint/桶名/对象名}。
     * </p>
     *
     * @param storagePath 存储路径
     * @return 访问地址，无法构建时返回 {@code null}
     */
    private String buildAccessUrl(String storagePath) {
        if (StringUtils.isObjectNotBlank(config.getAccessUrlPrefix())) {
            return FileStorageUtils.buildAccessUrl(config.getAccessUrlPrefix(), storagePath);
        }
        if (StringUtils.isObjectBlank(config.getEndpoint())) {
            return null;
        }
        String endpoint = config.getEndpoint().trim();
        while (endpoint.endsWith("/")) {
            endpoint = endpoint.substring(0, endpoint.length() - 1);
        }
        return endpoint + storagePath;
    }
}
