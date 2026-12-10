package com.dream.common.file.storage;

import com.dream.common.core.enums.ResponseCode;
import com.dream.common.core.enums.StorageType;
import com.dream.common.core.exception.BusinessException;
import com.dream.common.file.config.FileProperties;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 文件存储注册表。
 * <p>
 * 负责收集所有已装配的 {@link FileStorage} 实现，并按以下优先级选择存储类型：
 * </p>
 * <ol>
 *   <li>业务显式指定：校验类型是否存在、是否已配置，不满足时给出明确提示</li>
 *   <li>配置了 {@code dream.file.types}：按配置顺序取第一个已注册且可用的类型
 *       （如 {@code minio,local,fastdfs} 则默认使用 minio）；列表中的类型全部不可用时报错</li>
 *   <li>未配置 {@code types}：优先使用首个已配置的非本地存储实现（如 MinIO、FastDFS）</li>
 *   <li>以上都不满足：使用本地存储（默认兜底）</li>
 * </ol>
 *
 * @author dream
 * @since 2026-12-02
 */
public class FileStorageRegistry {

    /** 存储类型 → 实现 */
    private final Map<StorageType, FileStorage> storageMap;

    /** 按 StorageType 声明顺序排序的实现列表 */
    private final List<FileStorage> orderedStorages;

    /** 文件配置 */
    private final FileProperties properties;

    /**
     * 构造文件存储注册表。
     *
     * @param storages   已装配的存储实现列表
     * @param properties 文件配置
     */
    public FileStorageRegistry(List<FileStorage> storages, FileProperties properties) {
        Map<StorageType, FileStorage> map = new EnumMap<>(StorageType.class);
        if (storages != null) {
            for (FileStorage storage : storages) {
                if (storage != null && storage.getType() != null) {
                    map.put(storage.getType(), storage);
                }
            }
        }
        this.storageMap = Collections.unmodifiableMap(map);
        List<FileStorage> ordered = new ArrayList<>(map.values());
        // 按 StorageType 声明顺序排序，保证"首个可用"的选择结果稳定
        ordered.sort(Comparator.comparingInt(storage -> storage.getType().ordinal()));
        this.orderedStorages = Collections.unmodifiableList(ordered);
        this.properties = properties;
    }

    /**
     * 解析本次上传使用的存储实现。
     *
     * @param requestedType 业务指定的存储类型，可为空
     * @return 存储实现
     * @throws BusinessException 类型不存在、未配置或配置列表全部不可用时抛出
     */
    public FileStorage resolve(StorageType requestedType) {
        if (requestedType != null) {
            return require(requestedType);
        }
        List<StorageType> configuredTypes = properties.resolveConfiguredTypes();
        if (!configuredTypes.isEmpty()) {
            for (StorageType type : configuredTypes) {
                FileStorage storage = storageMap.get(type);
                if (storage != null && storage.isConfigured()) {
                    return storage;
                }
            }
            throw new BusinessException(ResponseCode.CONFIG_ERROR,
                    "配置的文件存储类型均不可用（未引入依赖或未完成配置）：" + configuredTypes);
        }
        for (FileStorage storage : orderedStorages) {
            if (storage.getType() != StorageType.LOCAL && storage.isConfigured()) {
                return storage;
            }
        }
        return require(StorageType.LOCAL);
    }

    /**
     * 获取指定类型的存储实现。
     *
     * @param type 存储类型
     * @return 存储实现
     * @throws BusinessException 类型未装配或未配置时抛出
     */
    public FileStorage require(StorageType type) {
        if (type == null) {
            throw new BusinessException(ResponseCode.CONFIG_ERROR, "文件存储类型不能为空");
        }
        FileStorage storage = storageMap.get(type);
        if (storage == null) {
            throw new BusinessException(ResponseCode.CONFIG_ERROR,
                    "文件存储类型未启用或未引入依赖：" + type.getLabel() + "(" + type.getValue() + ")");
        }
        if (!storage.isConfigured()) {
            throw new BusinessException(ResponseCode.CONFIG_ERROR,
                    "文件存储类型未配置：" + type.getLabel() + "(" + type.getValue() + ")");
        }
        return storage;
    }

    /**
     * 获取当前已注册的存储类型。
     *
     * @return 存储类型列表
     */
    public List<StorageType> registeredTypes() {
        return Collections.unmodifiableList(new ArrayList<>(storageMap.keySet()));
    }

    /**
     * 获取当前已配置可用的存储类型。
     *
     * @return 可用存储类型列表
     */
    public List<StorageType> availableTypes() {
        List<StorageType> types = new ArrayList<>();
        for (FileStorage storage : orderedStorages) {
            if (storage.isConfigured()) {
                types.add(storage.getType());
            }
        }
        return Collections.unmodifiableList(types);
    }
}
