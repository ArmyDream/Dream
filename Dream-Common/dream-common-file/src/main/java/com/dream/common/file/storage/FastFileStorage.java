package com.dream.common.file.storage;

import com.dream.common.core.enums.ResponseCode;
import com.dream.common.core.enums.StorageType;
import com.dream.common.core.exception.BusinessException;
import com.dream.common.file.config.FileProperties;
import com.dream.common.file.model.FileInfo;
import com.dream.common.file.model.FileUploadRequest;
import com.dream.common.framework.utils.file.FileStorageUtils;
import com.dream.common.tool.utils.StringUtils;
import com.github.tobato.fastdfs.domain.conn.FdfsConnectionManager;
import com.github.tobato.fastdfs.domain.conn.FdfsConnectionPool;
import com.github.tobato.fastdfs.domain.conn.PooledConnectionFactory;
import com.github.tobato.fastdfs.domain.conn.TrackerConnectionManager;
import com.github.tobato.fastdfs.domain.fdfs.StorageNode;
import com.github.tobato.fastdfs.domain.fdfs.StorageNodeInfo;
import com.github.tobato.fastdfs.domain.fdfs.StorePath;
import com.github.tobato.fastdfs.domain.proto.storage.DownloadCallback;
import com.github.tobato.fastdfs.domain.proto.storage.StorageDeleteFileCommand;
import com.github.tobato.fastdfs.domain.proto.storage.StorageDownloadCommand;
import com.github.tobato.fastdfs.domain.proto.storage.StorageUploadFileCommand;
import com.github.tobato.fastdfs.domain.proto.tracker.TrackerGetFetchStorageCommand;
import com.github.tobato.fastdfs.domain.proto.tracker.TrackerGetStoreStorageCommand;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.pool2.impl.GenericKeyedObjectPoolConfig;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * FastDFS 文件存储实现。
 * <p>
 * 基于 {@code com.github.tobato:fastdfs-client} 的原生命令 API 独立组装连接，
 * 不依赖其 {@code @ComponentScan} 自动配置，因此未引入该依赖时本类不会被加载，
 * 引入后仅在配置了 {@code dream.file.fast.trackers} 时装配。
 * </p>
 *
 * <h2>路径与桶名规则</h2>
 * <ul>
 *   <li>FastDFS 的远程路径由服务端生成（如 {@code M00/00/00/xxx.png}），
 *       存储路径为 {@code /group1/M00/00/00/xxx.png}，其中 {@code group1}
 *       即分组（桶名），与存储路径第一段保持一致</li>
 *   <li>上传分组由 {@code dream.file.fast.group} 指定，不配置由 tracker 自动分配</li>
 *   <li>FastDFS 要求上传文件必须带扩展名，无扩展名的文件无法上传</li>
 * </ul>
 *
 * @author dream
 * @since 2026-12-02
 */
@Slf4j
public class FastFileStorage implements FileStorage {

    /** 连接池默认最大连接数 */
    private static final int POOL_MAX_TOTAL = 100;

    /** 每个地址最大连接数 */
    private static final int POOL_MAX_TOTAL_PER_KEY = 50;

    /** 每个地址最大空闲连接数 */
    private static final int POOL_MAX_IDLE_PER_KEY = 20;

    /** 每个地址最小空闲连接数 */
    private static final int POOL_MIN_IDLE_PER_KEY = 2;

    private final FileProperties.Fast config;

    /** 延迟初始化，避免未配置 tracker 时影响应用启动 */
    private volatile TrackerConnectionManager trackerManager;

    /** 延迟初始化 */
    private volatile FdfsConnectionManager connectionManager;

    /**
     * 构造 FastDFS 文件存储。
     *
     * @param config FastDFS 配置
     */
    public FastFileStorage(FileProperties.Fast config) {
        this.config = config;
    }

    @Override
    public StorageType getType() {
        return StorageType.FASTDFS;
    }

    @Override
    public boolean isConfigured() {
        return config.isEnabled() && config.getTrackers() != null && !config.getTrackers().isEmpty();
    }

    @Override
    public FileInfo store(FileUploadRequest request) {
        if (StringUtils.isObjectBlank(request.getExtension())) {
            throw new BusinessException(ResponseCode.FILE_FORMAT_ERROR, "FastDFS 要求上传文件必须带扩展名");
        }
        TrackerConnectionManager tracker = tracker();
        FdfsConnectionManager manager = connection();
        try (ByteArrayInputStream inputStream = new ByteArrayInputStream(request.getContent())) {
            // 1. 向 tracker 请求可用的存储节点（可指定分组，即桶名）
            TrackerGetStoreStorageCommand storeCommand = StringUtils.isObjectNotBlank(config.getGroup())
                    ? new TrackerGetStoreStorageCommand(config.getGroup())
                    : new TrackerGetStoreStorageCommand();
            StorageNode node = tracker.executeFdfsTrackerCmd(storeCommand);
            // 2. 上传文件到存储节点
            StorePath storePath = manager.executeFdfsCmd(node.getInetSocketAddress(),
                    new StorageUploadFileCommand(node.getStoreIndex(), inputStream,
                            request.getExtension(), request.getSize(), false));
            // 3. 统一存储路径：/group/path，桶名即分组
            String storagePath = "/" + storePath.getFullPath();
            log.info("FastDFS 文件存储成功：{} -> {}", request.getOriginalName(), storagePath);
            return FileInfo.builder()
                    .storageType(StorageType.FASTDFS)
                    .bucket(storePath.getGroup())
                    .storedName(request.getStoredName())
                    .storagePath(storagePath)
                    .accessUrl(buildAccessUrl(storagePath))
                    .persisted(true)
                    .build();
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("FastDFS 文件上传失败：" + e.getMessage(), e);
        }
    }

    @Override
    public byte[] download(String storagePath) {
        String[] parts = FileStorageUtils.splitStoragePath(storagePath);
        TrackerConnectionManager tracker = tracker();
        FdfsConnectionManager manager = connection();
        try {
            // 1. 向 tracker 请求可读取的存储节点
            StorageNodeInfo node = tracker.executeFdfsTrackerCmd(
                    new TrackerGetFetchStorageCommand(parts[0], parts[1], false));
            // 2. 下载文件内容
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            DownloadCallback<byte[]> callback = inputStream -> {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = inputStream.read(buffer)) != -1) {
                    output.write(buffer, 0, read);
                }
                return output.toByteArray();
            };
            return manager.executeFdfsCmd(node.getInetSocketAddress(),
                    new StorageDownloadCommand<>(parts[0], parts[1], callback));
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("FastDFS 文件下载失败：" + e.getMessage(), e);
        }
    }

    @Override
    public boolean delete(String storagePath) {
        if (StringUtils.isObjectBlank(storagePath)) {
            return true;
        }
        String[] parts = FileStorageUtils.splitStoragePath(storagePath);
        TrackerConnectionManager tracker = tracker();
        FdfsConnectionManager manager = connection();
        try {
            // 1. 向 tracker 请求可更新的存储节点
            StorageNodeInfo node = tracker.executeFdfsTrackerCmd(
                    new TrackerGetFetchStorageCommand(parts[0], parts[1], true));
            // 2. 删除文件
            manager.executeFdfsCmd(node.getInetSocketAddress(),
                    new StorageDeleteFileCommand(parts[0], parts[1]));
            log.info("FastDFS 文件已删除：{}/{}", parts[0], parts[1]);
            return true;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("FastDFS 文件删除失败：" + e.getMessage(), e);
        }
    }

    /**
     * 初始化并获取 tracker 连接管理器（延迟初始化）。
     *
     * @return tracker 连接管理器
     */
    private TrackerConnectionManager tracker() {
        if (trackerManager == null) {
            synchronized (this) {
                if (trackerManager == null) {
                    if (!isConfigured()) {
                        throw new BusinessException("FastDFS 文件存储未配置完整，请检查 dream.file.fast.trackers 配置");
                    }
                    FdfsConnectionPool pool = buildPool();
                    TrackerConnectionManager tracker = new TrackerConnectionManager(pool);
                    tracker.setTrackerList(config.getTrackers());
                    tracker.initTracker();
                    this.connectionManager = new FdfsConnectionManager(pool);
                    this.trackerManager = tracker;
                }
            }
        }
        return trackerManager;
    }

    /**
     * 获取存储连接管理器（依赖 {@link #tracker()} 初始化）。
     *
     * @return 存储连接管理器
     */
    private FdfsConnectionManager connection() {
        tracker();
        return connectionManager;
    }

    /**
     * 构建 FastDFS 连接池。
     *
     * @return 连接池
     */
    private FdfsConnectionPool buildPool() {
        PooledConnectionFactory factory = new PooledConnectionFactory();
        factory.setSoTimeout(config.getSoTimeout());
        factory.setConnectTimeout(config.getConnectTimeout());
        if (StringUtils.isObjectNotBlank(config.getCharset())) {
            factory.setCharsetName(config.getCharset().trim());
        }
        GenericKeyedObjectPoolConfig poolConfig = new GenericKeyedObjectPoolConfig();
        poolConfig.setMaxTotal(POOL_MAX_TOTAL);
        poolConfig.setMaxTotalPerKey(POOL_MAX_TOTAL_PER_KEY);
        poolConfig.setMaxIdlePerKey(POOL_MAX_IDLE_PER_KEY);
        poolConfig.setMinIdlePerKey(POOL_MIN_IDLE_PER_KEY);
        poolConfig.setTestOnBorrow(false);
        poolConfig.setTestWhileIdle(true);
        return new FdfsConnectionPool(factory, poolConfig);
    }

    /**
     * 构建文件访问地址。
     *
     * @param storagePath 存储路径
     * @return 访问地址，未配置访问前缀时返回 {@code null}
     */
    private String buildAccessUrl(String storagePath) {
        return FileStorageUtils.buildAccessUrl(config.getAccessUrlPrefix(), storagePath);
    }
}
