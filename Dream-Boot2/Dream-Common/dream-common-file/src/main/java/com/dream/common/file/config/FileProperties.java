package com.dream.common.file.config;

import com.dream.common.core.enums.BaseEnum;
import com.dream.common.core.enums.StorageType;
import com.dream.common.tool.utils.StringUtils;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * 文件模块配置属性。
 * <p>
 * 前缀 {@code dream.file}，统一控制启用的存储类型列表、默认桶名以及各存储实现的连接参数。
 * 所有存储实现均按需装配：引入对应依赖并完成配置后才会真正可用，
 * 未引入对应依赖不会产生任何影响。
 * </p>
 *
 * <h2>核心配置项</h2>
 * <ul>
 *   <li>{@code dream.file.types} —— 启用的存储类型列表（按顺序）：
 *       业务上传未指定存储类型时使用第一个可用的类型；
 *       业务指定了类型则以业务指定的为准</li>
 *   <li>{@code dream.file.default-bucket} —— 默认桶名（业务分组），默认 {@code file}</li>
 * </ul>
 *
 * <h2>配置示例</h2>
 * <pre>{@code
 * dream:
 *   file:
 *     enabled: true                     # 模块总开关，默认 true
 *     types: minio,local,fastdfs        # 启用的存储类型（顺序即默认优先级）
 *     default-bucket: file              # 业务未指定桶名时的默认桶名
 *     local:
 *       base-path: /data/dream/file     # 本地存储根目录，必须为绝对路径
 *       access-url-prefix: /files       # 本地文件访问前缀（可选）
 *     minio:
 *       endpoint: http://127.0.0.1:9000
 *       access-key: minioadmin
 *       secret-key: minioadmin
 *       bucket: dream                   # MinIO 默认桶名（业务指定 bucket 时以业务为准）
 *       region:                         # 可选
 *       auto-create-bucket: true        # 桶不存在时自动创建
 *       access-url-prefix:              # 可选，默认 endpoint/bucket
 *     fast:
 *       enabled: true                   # 是否启用 FastDFS，默认 true
 *       trackers:                       # tracker 地址列表（ip:port）
 *         - 192.168.1.2:22122
 *       # group: group1                 # 可选，指定上传分组，不配置由 tracker 自动分配
 *       so-timeout: 3000                # 读取超时（毫秒）
 *       connect-timeout: 3000           # 连接超时（毫秒）
 *       charset: UTF-8                  # 协议字符集
 *       access-url-prefix:              # 可选，文件访问前缀
 * }</pre>
 *
 * <h2>桶名规则</h2>
 * <p>
 * 桶名即存储路径第一段（{@code /桶名/yyyy/MM/dd/文件名}），保存时与实际存储位置保持一致：
 * </p>
 * <ul>
 *   <li>本地存储：桶名为 {@code base-path} 下的目录名</li>
 *   <li>MinIO：桶名即 MinIO 物理桶名（业务指定的桶不存在时按 {@code auto-create-bucket} 自动创建）</li>
 *   <li>FastDFS：桶名为 FastDFS 的 group（由 tracker 分配或按 {@code fast.group} 指定）</li>
 * </ul>
 *
 * @author dream
 * @since 2026-12-02
 */
@Data
@ConfigurationProperties(prefix = "dream.file")
public class FileProperties {

    /**
     * 文件模块总开关，默认 {@code true}。
     * 关闭后不注册文件上传服务与任何存储实现。
     */
    private boolean enabled = true;

    /**
     * 启用的存储类型列表（按顺序）。
     * <p>
     * 值为 {@link StorageType} 的 value（如 {@code minio}）或枚举名（如 {@code MINIO}），
     * 不区分大小写；无法识别的条目将被忽略。
     * 业务上传未指定存储类型时，按顺序取第一个已配置可用的类型；
     * 未配置时自动选择：优先首个可用的非本地存储，否则使用本地存储。
     * </p>
     */
    private List<String> types = new ArrayList<>();

    /**
     * 默认桶名（业务分组），默认 {@code file}。
     * <p>
     * 业务上传未指定桶名时使用该值，最终路径为 {@code /桶名/yyyy/MM/dd/文件名}。
     * </p>
     */
    private String defaultBucket = "dream";

    /**
     * 本地存储配置。
     */
    private Local local = new Local();

    /**
     * MinIO 存储配置。
     */
    private Minio minio = new Minio();

    /**
     * FastDFS 存储配置。
     */
    private Fast fast = new Fast();

    /**
     * 解析配置的存储类型列表。
     *
     * @return 解析成功的存储类型列表（保持配置顺序），未配置返回空列表
     */
    public List<StorageType> resolveConfiguredTypes() {
        List<StorageType> result = new ArrayList<>();
        if (types == null || types.isEmpty()) {
            return result;
        }
        for (String item : types) {
            if (StringUtils.isObjectBlank(item)) {
                continue;
            }
            String value = item.trim();
            StorageType type = BaseEnum.fromValue(StorageType.class, value);
            if (type == null) {
                for (StorageType candidate : StorageType.values()) {
                    if (candidate.name().equalsIgnoreCase(value)) {
                        type = candidate;
                        break;
                    }
                }
            }
            if (type != null) {
                result.add(type);
            }
        }
        return result;
    }

    /**
     * 本地文件存储配置。
     * <p>
     * 本地存储始终可用，作为其它存储类型的兜底。
     * </p>
     */
    @Data
    public static class Local {

        /**
         * 本地存储根目录，必须为绝对路径（如 {@code D:/dream/file} 或 {@code /data/dream/file}）。
         * <p>
         * 未配置或配置为相对路径时，本地存储操作会抛出明确的配置错误。
         * </p>
         */
        private String basePath;

        /**
         * 文件访问前缀，例如 {@code /files} 或 {@code https://cdn.example.com}。
         * 为空时不返回访问地址。
         */
        private String accessUrlPrefix;
    }

    /**
     * MinIO 对象存储配置。
     * <p>
     * 仅当 classpath 存在 MinIO SDK 且配置了 {@code endpoint} 时才会注册 MinIO 存储实现；
     * 未引入 MinIO 依赖不会产生任何影响。
     * </p>
     */
    @Data
    public static class Minio {

        /**
         * 是否启用，默认 {@code true}。
         */
        private boolean enabled = true;

        /**
         * 服务地址，需带协议，如 {@code http://127.0.0.1:9000}。
         */
        private String endpoint;

        /**
         * Access Key。
         */
        private String accessKey;

        /**
         * Secret Key。
         */
        private String secretKey;

        /**
         * MinIO 默认桶名，默认 {@code dream}。
         * <p>
         * 业务上传指定了桶名时以业务桶名为准（桶不存在时按
         * {@link #autoCreateBucket} 自动创建），保证 {@link com.dream.common.file.model.FileInfo}
         * 中保存的桶名与实际存储桶一致。
         * </p>
         * <p>
         * 注意 MinIO 桶名要求：3~63 个字符，仅小写字母、数字、中划线。
         * </p>
         */
        private String bucket = "dream";

        /**
         * 区域，可选。
         */
        private String region;

        /**
         * 桶不存在时是否自动创建，默认 {@code true}。
         */
        private boolean autoCreateBucket = true;

        /**
         * 文件访问前缀，可选。
         * 为空时默认使用 {@code endpoint/桶名/对象名}。
         */
        private String accessUrlPrefix;
    }

    /**
     * FastDFS 存储配置。
     * <p>
     * 仅当 classpath 存在 FastDFS 客户端（{@code com.github.tobato:fastdfs-client}）且配置了
     * {@code trackers} 时才会注册 FastDFS 存储实现；未引入依赖不会产生任何影响。
     * </p>
     * <p>
     * 注意：FastDFS 的文件远程路径由服务端生成（如 {@code M00/00/00/xxx.png}），
     * 存储路径为 {@code /group/M00/00/00/xxx.png}，与本地存储的日期目录规则不同；
     * 且要求上传文件必须带扩展名。
     * </p>
     */
    @Data
    public static class Fast {

        /**
         * 是否启用，默认 {@code true}。
         */
        private boolean enabled = true;

        /**
         * tracker 服务地址列表，格式 {@code ip:port}，如 {@code 192.168.1.2:22122}。
         * 至少配置一个，否则 FastDFS 存储视为不可用。
         */
        private List<String> trackers = new ArrayList<>();

        /**
         * 上传分组，可选。
         * 配置后上传到指定 group（桶名即该分组），不配置由 tracker 自动分配。
         */
        private String group = "dream";

        /**
         * 读取超时（毫秒），默认 {@code 3000}。
         */
        private int soTimeout = 3000;

        /**
         * 连接超时（毫秒），默认 {@code 3000}。
         */
        private int connectTimeout = 3000;

        /**
         * 协议字符集，默认 {@code UTF-8}。
         */
        private String charset = "UTF-8";

        /**
         * 文件访问前缀，可选。
         * 为空时不返回访问地址。
         */
        private String accessUrlPrefix;
    }
}
