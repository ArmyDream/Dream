package com.dream.common.framework.utils.file;

import com.dream.common.core.enums.FileType;
import com.dream.common.core.exception.BusinessException;
import com.dream.common.tool.utils.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 文件存储路径工具类
 * <p>
 * 统一收敛文件存储中与"存储实现无关"的路径、桶名、访问地址计算逻辑，
 * 本地存储与对象存储（MinIO、FastDFS 等）共用同一套规则：
 * </p>
 * <ul>
 *   <li>逻辑存储路径：{@code /桶名/yyyy/MM/dd/文件名}，如 {@code /group/2026/12/02/a.png}</li>
 *   <li>日期相对路径：{@code yyyy/MM/dd/文件名}</li>
 *   <li>桶名（分组）：存储路径第一段，各存储实现保持一致</li>
 * </ul>
 *
 * <h2>使用示例</h2>
 * <pre>{@code
 * String bucket = FileStorageUtils.normalizeBucket("group", "file");
 * String objectName = FileStorageUtils.buildObjectName(bucket, LocalDateTime.now(), "a.png");
 * // => "group/2026/12/02/a.png"
 * String storagePath = FileStorageUtils.buildStoragePath(objectName);
 * // => "/group/2026/12/02/a.png"
 * }</pre>
 *
 * @author dream
 * @since 2026-12-02
 */
public final class FileStorageUtils {

    /**
     * 日期目录格式：年/月/日
     */
    private static final DateTimeFormatter DATE_DIR_FORMATTER = DateTimeFormatter.ofPattern("yyyy/MM/dd");

    /**
     * 默认桶名（业务分组）
     */
    private static final String DEFAULT_BUCKET = "file";

    /**
     * 默认 MIME 类型
     */
    private static final String DEFAULT_MIME_TYPE = "application/octet-stream";

    private FileStorageUtils() {
    }

    /**
     * 规范化桶名（业务分组）
     * <p>
     * 桶名最终会参与文件路径拼接，因此必须阻断 {@code ..}、盘符、控制字符等
     * 目录穿越与非法路径片段。允许使用多级目录，如 {@code group/avatar}。
     * </p>
     *
     * @param bucket        业务传入的桶名，可为空
     * @param defaultBucket 默认桶名，可为空（为空时使用 {@code file}）
     * @return 规范化后的桶名
     * @throws BusinessException 桶名包含非法路径片段时抛出
     */
    public static String normalizeBucket(String bucket, String defaultBucket) {
        String value = StringUtils.isObjectBlank(bucket) ? defaultBucket : bucket;
        if (StringUtils.isObjectBlank(value)) {
            value = DEFAULT_BUCKET;
        }
        String normalized = value.replace('\\', '/').trim();
        StringBuilder result = new StringBuilder();
        for (String segment : normalized.split("/")) {
            String part = segment.trim();
            if (part.isEmpty() || ".".equals(part)) {
                continue;
            }
            if ("..".equals(part) || part.indexOf(':') >= 0) {
                throw BusinessException.badRequest("非法的桶名：" + value);
            }
            if (containsIllegalPathChar(part)) {
                throw BusinessException.badRequest("桶名包含非法字符：" + value);
            }
            if (result.length() > 0) {
                result.append('/');
            }
            result.append(part);
        }
        if (result.length() == 0) {
            throw BusinessException.badRequest("桶名不能为空");
        }
        return result.toString();
    }

    /**
     * 构建日期相对路径（含文件名）
     * <p>
     * 规则：{@code yyyy/MM/dd/文件名}，桶名由各存储实现按需拼接，
     * 保证 {@code 存储路径 = /桶名 + /日期路径} 的统一格式。
     * </p>
     *
     * @param uploadTime 上传时间，为空时取当前时间
     * @param storedName 存储文件名
     * @return 日期相对路径
     */
    public static String buildDatePath(LocalDateTime uploadTime, String storedName) {
        LocalDateTime time = uploadTime != null ? uploadTime : LocalDateTime.now();
        return time.format(DATE_DIR_FORMATTER) + "/" + storedName;
    }

    /**
     * 拆分存储路径为桶名与对象路径
     * <p>
     * 存储路径统一为 {@code /桶名/yyyy/MM/dd/文件名}（FastDFS 为 {@code /group/M00/...}），
     * 本方法返回长度为 2 的数组：下标 0 为桶名（分组），下标 1 为剩余对象路径。
     * </p>
     *
     * @param storagePath 存储路径
     * @return {@code [桶名, 对象路径]}
     * @throws BusinessException 路径为空、无桶名段或包含非法片段时抛出
     */
    public static String[] splitStoragePath(String storagePath) {
        if (StringUtils.isObjectBlank(storagePath)) {
            throw BusinessException.badRequest("文件存储路径不能为空");
        }
        String relative = stripLeadingSlash(storagePath.replace('\\', '/'));
        int index = relative.indexOf('/');
        if (index <= 0) {
            throw BusinessException.badRequest("非法的文件存储路径：" + storagePath);
        }
        String bucket = relative.substring(0, index);
        String object = relative.substring(index + 1);
        if (StringUtils.isObjectBlank(object)) {
            throw BusinessException.badRequest("非法的文件存储路径：" + storagePath);
        }
        validateObjectName(relative);
        return new String[]{bucket, object};
    }

    /**
     * 获取存储路径中的桶名（第一段）
     *
     * @param storagePath 存储路径
     * @return 桶名（分组）
     */
    public static String bucketOf(String storagePath) {
        return splitStoragePath(storagePath)[0];
    }

    /**
     * 构建对象名（不含前导斜杠）
     * <p>
     * 规则：{@code 桶名/yyyy/MM/dd/文件名}。
     * </p>
     *
     * @param bucket     规范化后的桶名
     * @param uploadTime 上传时间，为空时取当前时间
     * @param storedName 存储文件名
     * @return 对象名
     */
    public static String buildObjectName(String bucket, LocalDateTime uploadTime, String storedName) {
        LocalDateTime time = uploadTime != null ? uploadTime : LocalDateTime.now();
        return bucket + "/" + time.format(DATE_DIR_FORMATTER) + "/" + storedName;
    }

    /**
     * 构建对外展示的存储路径（含前导斜杠）
     *
     * @param objectName 对象名
     * @return 存储路径，入参为空时返回 {@code null}
     */
    public static String buildStoragePath(String objectName) {
        if (StringUtils.isObjectBlank(objectName)) {
            return null;
        }
        return "/" + stripLeadingSlash(objectName);
    }

    /**
     * 构建文件访问地址
     *
     * @param prefix      访问前缀（如 {@code /files}、{@code https://cdn.example.com}），可为空
     * @param storagePath 存储路径
     * @return 访问地址，前缀为空时返回 {@code null}
     */
    public static String buildAccessUrl(String prefix, String storagePath) {
        if (StringUtils.isObjectBlank(prefix)) {
            return null;
        }
        String base = prefix.trim();
        String path = storagePath == null ? "" : storagePath;
        if (base.endsWith("/") && path.startsWith("/")) {
            return base.substring(0, base.length() - 1) + path;
        }
        if (!base.endsWith("/") && !path.isEmpty() && !path.startsWith("/")) {
            return base + "/" + path;
        }
        return base + path;
    }

    /**
     * 去掉路径前导斜杠
     *
     * @param path 路径
     * @return 去掉前导斜杠后的路径
     */
    public static String stripLeadingSlash(String path) {
        if (path == null) {
            return "";
        }
        String result = path;
        while (result.startsWith("/") || result.startsWith("\\")) {
            result = result.substring(1);
        }
        return result;
    }

    /**
     * 解析可信 MIME 类型
     * <p>
     * 客户端提交的 Content-Type 不可信，扩展名可识别时以文件类型注册表中的 MIME 为准，
     * 仅在无法识别时回退到客户端值。
     * </p>
     *
     * @param extension         文件扩展名（不含点号）
     * @param clientContentType 客户端提交的 Content-Type，可为空
     * @return 可信 MIME 类型
     */
    public static String resolveMimeType(String extension, String clientContentType) {
        FileType type = FileType.fromExtension(extension);
        if (type != null && StringUtils.isObjectNotBlank(type.getMimeType())) {
            return type.getMimeType();
        }
        if (StringUtils.isObjectNotBlank(clientContentType)) {
            return clientContentType.trim();
        }
        return DEFAULT_MIME_TYPE;
    }

    /**
     * 校验并解析相对路径，阻断目录穿越。
     *
     * @param objectName 对象名
     * @return 规范化后的相对路径
     * @throws BusinessException 路径非法时抛出
     */
    public static String validateObjectName(String objectName) {
        if (StringUtils.isObjectBlank(objectName)) {
            throw BusinessException.badRequest("文件存储路径不能为空");
        }
        String relative = stripLeadingSlash(objectName.replace('\\', '/'));
        for (String segment : relative.split("/")) {
            if ("..".equals(segment)) {
                throw BusinessException.badRequest("非法的文件存储路径：" + objectName);
            }
            if (containsIllegalPathChar(segment)) {
                throw BusinessException.badRequest("文件存储路径包含非法字符：" + objectName);
            }
        }
        return relative;
    }

    /**
     * 判断路径片段是否包含跨平台非法字符。
     *
     * @param segment 路径片段
     * @return true 表示包含非法字符
     */
    private static boolean containsIllegalPathChar(String segment) {
        if (segment == null) {
            return false;
        }
        for (int i = 0; i < segment.length(); i++) {
            char c = segment.charAt(i);
            if (c < 0x20 || "<>:\"|?*".indexOf(c) >= 0) {
                return true;
            }
        }
        return segment.endsWith(".") || segment.endsWith(" ");
    }
}
