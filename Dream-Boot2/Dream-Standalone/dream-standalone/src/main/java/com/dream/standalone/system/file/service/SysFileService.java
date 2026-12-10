package com.dream.standalone.system.file.service;

import com.dream.common.data.service.CommonService;
import com.dream.common.file.model.FileInfo;
import com.dream.common.file.model.FileUploadOptions;
import com.dream.standalone.system.file.entity.SysFile;
import org.springframework.web.multipart.MultipartFile;

/**
 * 文件信息 Service。
 * <p>
 * 封装「上传 + 入库」「预览」「下载」等业务能力：
 * </p>
 * <ul>
 *   <li>{@link #upload(MultipartFile, String, FileUploadOptions)} —— 上传成功后写入 {@code sys_file}；
 *       不持久化（{@code persist=false}）时不入库</li>
 *   <li>{@link #preview(String)} —— 读取文件内容并更新最后预览时间</li>
 *   <li>{@link #download(String)} —— 读取文件内容并更新最后预览时间</li>
 *   <li>详情/单条查询（{@code findById / findOne}）—— 查询同时更新最后预览时间</li>
 * </ul>
 * <p>
 * 删除能力复用 {@link CommonService}：调用 {@code removeById / removeByIds} 时，
 * 先删除存储中的文件（文件不存在或删除失败不影响记录逻辑删除），再逻辑删除表数据。
 * </p>
 *
 * @author dream
 * @since 2026-12-02
 */
public interface SysFileService extends CommonService<SysFile> {

    /**
     * 上传文件并入库。
     *
     * @param file         上传文件
     * @param businessType 业务类型（必填）
     * @param options      上传选项（存储类型、桶名、是否持久化等），可为空
     * @return 文件信息；入库成功后 {@code id} 为 {@code sys_file} 主键
     */
    FileInfo upload(MultipartFile file, String businessType, FileUploadOptions options);

    /**
     * 预览文件（返回文件信息与内容字节），并更新最后预览时间。
     *
     * @param id 文件记录 ID
     * @return 文件信息（{@code content} 为文件内容）
     */
    FileInfo preview(String id);

    /**
     * 下载文件（返回文件信息与内容字节），并更新最后预览时间。
     *
     * @param id 文件记录 ID
     * @return 文件信息（{@code content} 为文件内容）
     */
    FileInfo download(String id);

    /**
     * 替换文件内容并更新元数据（管理员专属）。
     * <p>
     * 先上传新文件 → 成功后删除旧存储文件 → 更新元数据；
     * 入库失败时补偿删除刚上传的新文件。
     * </p>
     *
     * @param id           原文件记录 ID
     * @param file         新上传的文件内容
     * @param originalName 新文件名（可选，为空时使用上传文件原名）
     * @param businessType 业务类型（可选，为空时沿用原记录）
     * @param storageType  目标存储类型（可选，为空时沿用原记录）
     * @param bucket       目标桶名（可选，为空时沿用原记录）
     * @return 更新后的文件信息
     */
    FileInfo replaceFile(String id, MultipartFile file, String originalName,
                         String businessType, String storageType, String bucket);
}
