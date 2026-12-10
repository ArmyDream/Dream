package com.dream.standalone.system.file.controller;

import com.dream.common.core.annotation.Log;
import com.dream.common.core.annotation.Permission;
import com.dream.common.core.config.ControllerConfig;
import com.dream.common.core.enums.BaseEnum;
import com.dream.common.core.enums.OperationType;
import com.dream.common.core.enums.PermissionType;
import com.dream.common.core.enums.StorageType;
import com.dream.common.core.exception.BusinessException;
import com.dream.common.core.utils.R;
import com.dream.common.data.controller.CommonController;
import com.dream.common.file.model.FileInfo;
import com.dream.common.file.model.FileUploadOptions;
import com.dream.common.tool.utils.StringUtils;
import com.dream.standalone.system.file.entity.SysFile;
import com.dream.standalone.system.file.service.SysFileService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * 文件管理。
 * <p>
 * 通用分页/列表/详情/删除由父类 {@link CommonController} 提供，权限前缀 {@code sys:file}；
 * 删除统一走 Service 的 {@code removeById / removeByIds}，会先清理存储文件再逻辑删除记录。
 * </p>
 * <p>
 * 业务特有接口：
 * </p>
 * <ul>
 *   <li>{@code POST /system/file/upload} —— 上传文件并入库（{@code persist=false} 时只读取信息、不入库）</li>
 *   <li>{@code GET  /system/file/preview} —— 预览文件（返回 byte[]，并更新最后预览时间）</li>
 *   <li>{@code GET  /system/file/download} —— 下载文件（返回 byte[]，并更新最后预览时间）</li>
 * </ul>
 *
 * @author dream
 * @since 2026-12-02
 */
@RestController
@RequestMapping("/system/file")
public class SysFileController extends CommonController<SysFileService, SysFile> {

    /**
     * 构造文件管理 Controller。
     *
     * @param baseService 文件信息 Service
     */
    public SysFileController(SysFileService baseService) {
        super(baseService);
    }

    @Override
    protected ControllerConfig getControllerConfig() {
        return new ControllerConfig("sys:file", "文件管理", true);
    }

    /**
     * 上传文件并入库（multipart：file 二进制 + meta JSON）。
     *
     * @param file 上传文件（multipart part: file）
     * @param meta 文件元数据（multipart part: meta，JSON 反序列化为 SysFile：
     *             businessType 必填；storageType 可选 local/fast；bucket 可选；
     *             persist 可选，默认 true，false 时只读取信息并在处理后删除临时文件、不入库）
     * @return 文件信息
     */
    @Permission(value = "upload", type = PermissionType.UPLOAD)
    @Log(operationType = OperationType.UPLOAD)
    @PostMapping("/upload")
    public R<FileInfo> upload(@RequestPart("file") MultipartFile file,
                              @RequestPart("meta") SysFile meta) {
        requireBody(meta);
        FileUploadOptions options = FileUploadOptions.builder()
                .storageType(parseStorageType(meta.getStorageType()))
                .bucket(meta.getBucket())
                .persist(meta.getPersist())
                .build();
        return R.ok("上传成功", baseService.upload(file, meta.getBusinessType(), options));
    }

    /**
     * 预览文件（返回文件内容字节，并更新最后预览时间）。
     *
     * @param query 请求实体（body 中携带 id）
     * @return 文件内容（Content-Type 取文件 MIME，Content-Disposition 为 inline）
     */
    @Permission(value = "preview", type = PermissionType.PREVIEW)
    @Log(operationType = OperationType.PREVIEW, isSaveResponseData = false)
    @PostMapping("/preview")
    public ResponseEntity<byte[]> preview(@RequestBody SysFile query) {
        return buildResponse(baseService.preview(requireBodyId(query)), true);
    }

    /**
     * 下载文件（返回文件内容字节）。
     *
     * @param query 请求实体（body 中携带 id）
     * @return 文件内容（Content-Type 取文件 MIME，Content-Disposition 为 attachment）
     */
    @Permission(value = "download", type = PermissionType.DOWNLOAD)
    @Log(operationType = OperationType.DOWNLOAD, isSaveResponseData = false)
    @PostMapping("/download")
    public ResponseEntity<byte[]> download(@RequestBody SysFile query) {
        return buildResponse(baseService.download(requireBodyId(query)), false);
    }

    /**
     * 替换文件内容并更新元数据（管理员专属，Service 层已做超级管理员 / 租户管理员二次校验）。
     * <p>
     * 前端传 multipart：{@code file}（新文件）+ {@code meta}（JSON 反序列化为 SysFile，
     * 含 id / originalName / businessType / storageType / bucket）；
     * 未提交的项沿用原记录，实现「上传弹窗同款」的整体修改。
     * </p>
     *
     * @param meta 文件元数据（multipart part: meta，JSON，含原记录 id 及可选更新字段）
     * @param file 新文件（multipart part: file）
     * @return 更新后的文件信息
     */
    @Permission(value = "edit", type = PermissionType.EDIT)
    @Log(operationType = OperationType.UPLOAD)
    @PostMapping("/replace")
    public R<FileInfo> replace(@RequestPart("meta") SysFile meta,
                              @RequestPart("file") MultipartFile file) {
        requireBody(meta);
        if (file == null || file.isEmpty()) {
            throw BusinessException.badRequest("请选择要替换的文件");
        }
        return R.ok("文件替换成功",
                baseService.replaceFile(requireBodyId(meta), file, meta.getOriginalName(), meta.getBusinessType(), meta.getStorageType(), meta.getBucket()));
    }

    /**
     * 构建文件内容响应。
     *
     * @param fileInfo 文件信息（含内容字节）
     * @param inline   是否内联展示（预览）
     * @return 文件内容响应
     */
    private ResponseEntity<byte[]> buildResponse(FileInfo fileInfo, boolean inline) {
        byte[] content = fileInfo.getContent() != null ? fileInfo.getContent() : new byte[0];
        HttpHeaders headers = new HttpHeaders();
        String mimeType = StringUtils.isObjectNotBlank(fileInfo.getMimeType())
                ? fileInfo.getMimeType() : MediaType.APPLICATION_OCTET_STREAM_VALUE;
        headers.setContentType(MediaType.parseMediaType(mimeType));
        headers.setContentLength(content.length);
        String fileName = StringUtils.isObjectNotBlank(fileInfo.getOriginalName())
                ? fileInfo.getOriginalName() : fileInfo.getStoredName();
        headers.set(HttpHeaders.CONTENT_DISPOSITION, buildContentDisposition(inline, fileName));
        return new ResponseEntity<>(content, headers, HttpStatus.OK);
    }

    /**
     * 构建 Content-Disposition 响应头（文件名按 UTF-8 编码，兼容中文）。
     *
     * @param inline   是否内联展示
     * @param fileName 文件名
     * @return Content-Disposition 值
     */
    private String buildContentDisposition(boolean inline, String fileName) {
        String name = StringUtils.isObjectBlank(fileName) ? "file" : fileName;
        String encoded;
        try {
            encoded = URLEncoder.encode(name, StandardCharsets.UTF_8.name()).replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            encoded = name;
        }
        return (inline ? "inline" : "attachment")
                + "; filename=\"" + encoded + "\"; filename*=UTF-8''" + encoded;
    }

    /**
     * 解析存储类型参数（支持 value 如 {@code fast} 与枚举名如 {@code FAST}）。
     *
     * @param storageType 存储类型参数，可为空
     * @return 存储类型；参数为空时返回 {@code null}，表示使用默认类型
     */
    private StorageType parseStorageType(String storageType) {
        if (StringUtils.isObjectBlank(storageType)) {
            return null;
        }
        String value = storageType.trim();
        StorageType type = BaseEnum.fromValue(StorageType.class, value);
        if (type == null) {
            type = BaseEnum.resolve(StorageType.class, value.toUpperCase());
        }
        if (type == null) {
            throw BusinessException.badRequest("不支持的存储类型：" + storageType);
        }
        return type;
    }
}
