package com.dream.common.file.config;

import com.dream.common.file.service.DefaultFileUploadService;
import com.dream.common.file.service.FileUploadService;
import com.dream.common.file.storage.FastFileStorage;
import com.dream.common.file.storage.FileStorage;
import com.dream.common.file.storage.FileStorageRegistry;
import com.dream.common.file.storage.LocalFileStorage;
import com.dream.common.file.storage.MinioFileStorage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * 文件模块自动配置。
 * <p>
 * 仅在 {@code dream.file.enabled=true}（默认）时生效，提供：
 * </p>
 * <ul>
 *   <li>{@link LocalFileStorage} —— 本地存储，始终可用</li>
 *   <li>{@link MinioFileStorage} —— 仅当 classpath 存在 MinIO SDK 且配置了
 *       {@code dream.file.minio.endpoint} 时装配，未引入依赖不会报错</li>
 *   <li>{@link FastFileStorage} —— 仅当 classpath 存在 FastDFS 客户端且配置了
 *       {@code dream.file.fast.trackers} 时装配，未引入依赖不会报错</li>
 *   <li>{@link FileStorageRegistry} —— 存储类型注册与选择（支持
 *       {@code dream.file.types} 多类型列表）</li>
 *   <li>{@link FileUploadService} —— 统一上传/下载/删除/查询服务</li>
 * </ul>
 * <p>
 * 业务方可通过注册自定义 {@link FileStorage} 扩展存储类型，
 * 或继承 {@link FileUploadService} 覆盖上传前后的钩子方法；
 * 按 ID 批量查询文件信息（{@code getFileInfo}）由业务自行实现。
 * </p>
 *
 * @author dream
 * @since 2026-12-02
 */
@Slf4j
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(FileProperties.class)
@ConditionalOnProperty(prefix = "dream.file", name = "enabled", havingValue = "true", matchIfMissing = true)
public class FileAutoConfiguration {

    /**
     * 注册本地文件存储（默认兜底实现）。
     *
     * @param properties 文件配置
     * @return 本地文件存储
     */
    @Bean
    @ConditionalOnMissingBean(LocalFileStorage.class)
    public LocalFileStorage localFileStorage(FileProperties properties) {
        log.info("[File] 本地文件存储已启用，根目录：{}", properties.getLocal().getBasePath());
        return new LocalFileStorage(properties);
    }

    /**
     * 注册文件存储注册表。
     *
     * @param storages   已装配的存储实现
     * @param properties 文件配置
     * @return 存储注册表
     */
    @Bean
    @ConditionalOnMissingBean(FileStorageRegistry.class)
    public FileStorageRegistry fileStorageRegistry(List<FileStorage> storages, FileProperties properties) {
        return new FileStorageRegistry(storages, properties);
    }

    /**
     * 注册文件上传服务。
     *
     * @param storageRegistry 存储注册表
     * @param properties      文件配置
     * @return 文件上传服务
     */
    @Bean
    @ConditionalOnMissingBean(FileUploadService.class)
    public FileUploadService fileUploadService(FileStorageRegistry storageRegistry,
                                               FileProperties properties) {
        return new DefaultFileUploadService(storageRegistry, properties);
    }

    /**
     * MinIO 存储按需装配。
     * <p>
     * {@link ConditionalOnClass} 使用类名字符串，未引入 MinIO 依赖时不会加载本配置，
     * 也不会有任何报错；配置了 {@code endpoint} 后才注册实现。
     * </p>
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "io.minio.MinioClient")
    @ConditionalOnProperty(prefix = "dream.file.minio", name = "endpoint")
    static class MinioStorageConfiguration {

        /**
         * 注册 MinIO 文件存储。
         *
         * @param properties 文件配置
         * @return MinIO 文件存储
         */
        @Bean
        @ConditionalOnMissingBean(MinioFileStorage.class)
        public MinioFileStorage minioFileStorage(FileProperties properties) {
            log.info("[File] MinIO 文件存储已启用，endpoint：{}", properties.getMinio().getEndpoint());
            return new MinioFileStorage(properties.getMinio());
        }
    }

    /**
     * FastDFS 存储按需装配。
     * <p>
     * {@link ConditionalOnClass} 使用类名字符串，未引入 FastDFS 客户端依赖时不会加载本配置，
     * 也不会有任何报错；是否真正可用由 {@code dream.file.fast.trackers} 是否配置决定
     * （见 {@code FastFileStorage#isConfigured()}），未配置时不会参与默认类型选择，
     * 业务显式指定 fastdfs 会得到明确提示。
     * </p>
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "com.github.tobato.fastdfs.domain.conn.TrackerConnectionManager")
    static class FastStorageConfiguration {

        /**
         * 注册 FastDFS 文件存储。
         *
         * @param properties 文件配置
         * @return FastDFS 文件存储
         */
        @Bean
        @ConditionalOnMissingBean(FastFileStorage.class)
        public FastFileStorage fastFileStorage(FileProperties properties) {
            log.info("[File] FastDFS 文件存储已启用，trackers：{}", properties.getFast().getTrackers());
            return new FastFileStorage(properties.getFast());
        }
    }
}
