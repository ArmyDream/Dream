package com.dream.common.file.storage;

import com.dream.common.core.enums.StorageType;
import com.dream.common.core.exception.BusinessException;
import com.dream.common.file.config.FileProperties;
import com.dream.common.file.model.FileInfo;
import com.dream.common.file.model.FileUploadRequest;
import com.dream.common.framework.utils.file.FileStorageUtils;
import com.dream.common.tool.utils.StringUtils;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 本地文件存储。
 * <p>
 * 文件写入 {@code dream.file.local.base-path}（必须为绝对路径，如 {@code D:/dream/file}）下的
 * {@code 桶名/yyyy/MM/dd/文件名} 相对路径，对外统一存储路径为
 * {@code /桶名/yyyy/MM/dd/文件名}。
 * </p>
 *
 * @author dream
 * @since 2026-12-02
 */
@Slf4j
public class LocalFileStorage implements FileStorage {

    private final FileProperties properties;

    /**
     * 构造本地文件存储。
     *
     * @param properties 文件配置
     */
    public LocalFileStorage(FileProperties properties) {
        this.properties = properties;
    }

    @Override
    public StorageType getType() {
        return StorageType.LOCAL;
    }

    @Override
    public boolean isConfigured() {
        return true;
    }

    @Override
    public FileInfo store(FileUploadRequest request) {
        Path basePath = resolveBasePath();
        String relative = FileStorageUtils.validateObjectName(
                request.getBucket() + "/" + request.getObjectName());
        Path target = basePath.resolve(relative).normalize();
        if (!target.startsWith(basePath)) {
            throw BusinessException.badRequest("非法的文件存储路径：" + request.getObjectName());
        }
        try {
            Path parent = target.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.write(target, request.getContent());
        } catch (IOException e) {
            throw new BusinessException("本地文件写入失败：" + e.getMessage(), e);
        }

        String storagePath = FileStorageUtils.buildStoragePath(relative);
        String accessUrl = FileStorageUtils.buildAccessUrl(
                properties.getLocal().getAccessUrlPrefix(), storagePath);
        log.info("本地文件存储成功：{} -> {}", request.getOriginalName(), target);
        return FileInfo.builder()
                .storageType(StorageType.LOCAL)
                .bucket(request.getBucket())
                .storedName(request.getStoredName())
                .storagePath(storagePath)
                .accessUrl(accessUrl)
                .persisted(true)
                .build();
    }

    @Override
    public byte[] download(String storagePath) {
        Path basePath = resolveBasePath();
        String relative = FileStorageUtils.validateObjectName(storagePath);
        Path target = basePath.resolve(relative).normalize();
        if (!target.startsWith(basePath)) {
            throw BusinessException.badRequest("非法的文件存储路径：" + storagePath);
        }
        try {
            return Files.readAllBytes(target);
        } catch (IOException e) {
            throw new BusinessException("本地文件读取失败：" + e.getMessage(), e);
        }
    }

    @Override
    public boolean delete(String storagePath) {
        if (StringUtils.isObjectBlank(storagePath)) {
            return true;
        }
        Path basePath = resolveBasePath();
        String relative = FileStorageUtils.validateObjectName(storagePath);
        Path target = basePath.resolve(relative).normalize();
        if (!target.startsWith(basePath)) {
            throw BusinessException.badRequest("非法的文件存储路径：" + storagePath);
        }
        try {
            boolean deleted = Files.deleteIfExists(target);
            if (deleted) {
                log.info("本地文件已删除：{}", target);
            }
            return true;
        } catch (IOException e) {
            throw new BusinessException("本地文件删除失败：" + e.getMessage(), e);
        }
    }

    /**
     * 解析本地存储根目录（绝对路径）。
     * <p>
     * 强制要求绝对路径：未配置或配置了相对路径时直接抛出明确的配置错误，
     * 避免文件散落在应用工作目录下难以定位与迁移。
     * </p>
     *
     * @return 根目录
     */
    private Path resolveBasePath() {
        String basePath = properties.getLocal().getBasePath();
        if (StringUtils.isObjectBlank(basePath)) {
            throw new BusinessException("本地存储根目录未配置：dream.file.local.base-path（必须为绝对路径）");
        }
        Path path = Paths.get(basePath.trim());
        if (!path.isAbsolute()) {
            throw new BusinessException("本地存储根目录必须为绝对路径：dream.file.local.base-path=" + basePath.trim());
        }
        return path.normalize();
    }
}
