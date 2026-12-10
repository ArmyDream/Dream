package com.dream.standalone.system.file.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.dream.common.core.enums.BaseEnum;
import com.dream.common.core.enums.ResponseCode;
import com.dream.common.core.enums.StorageType;
import com.dream.common.core.exception.BusinessException;
import com.dream.common.data.entity.CommonPageQuery;
import com.dream.common.data.service.impl.CommonServiceImpl;
import com.dream.common.file.model.FileInfo;
import com.dream.common.file.model.FileUploadOptions;
import com.dream.common.file.service.FileUploadService;
import com.dream.common.security.utils.SecurityUtils;
import com.dream.common.tool.utils.StringUtils;
import com.dream.standalone.config.TenantContextHolder;
import com.dream.standalone.system.file.entity.SysFile;
import com.dream.standalone.system.file.mapper.SysFileMapper;
import com.dream.standalone.system.file.service.SysFileService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 文件信息 Service 实现。
 * <p>
 * 角色分层权限（硬编码判断，与前端一致）：
 * <ul>
 *   <li>{@code super_admin}（平台超管）/ {@code admin}（租户管理员）—— privileged，
 *       可替换文件内容、可删除文件；普通用户仅可修改元数据</li>
 *   <li>其他角色 —— 仅允许修改 {@code originalName / businessType / remark} 三个业务字段</li>
 * </ul>
 *
 * @author dream
 * @since 2026-12-02
 */
@Slf4j
@Service
public class SysFileServiceImpl
        extends CommonServiceImpl<SysFileMapper, SysFile>
        implements SysFileService {

    private final FileUploadService fileUploadService;

    /** 非管理员可修改的字段白名单：仅文件名和业务类型，其余字段一律忽略 */
    private static final Set<String> NON_PRIVILEGED_ALLOWED_FIELDS = new HashSet<>(Arrays.asList(
            "originalName", "businessType"
    ));

    /** 管理员可修改的字段白名单（存储侧字段只能通过替换文件变更，防止物理文件与记录不一致） */
    private static final Set<String> PRIVILEGED_ALLOWED_FIELDS = new HashSet<>(Arrays.asList(
            "originalName", "businessType", "remark"
    ));

    /** 标记服务端内部更新（如替换文件），此时放行 beforeUpdate 白名单 */
    private static final ThreadLocal<Boolean> INTERNAL_UPDATE = ThreadLocal.withInitial(() -> Boolean.FALSE);

    /**
     * 构造文件信息 Service。
     *
     * @param fileUploadService 文件上传服务（dream-common-file 自动装配）
     */
    public SysFileServiceImpl(FileUploadService fileUploadService) {
        this.fileUploadService = fileUploadService;
    }

    // ==================== 公开业务接口 ====================

    /**
     * 上传文件并入库（事务方法）。
     * <p>
     * 事务边界覆盖「文件存储 + {@code sys_file} 插入」：
     * 插入失败时先补偿删除已存储的文件（避免孤儿文件），再抛出异常回滚事务；
     * {@code persist=false} 时不入库，仅返回临时文件信息。
     * </p>
     *
     * @param file         上传文件
     * @param businessType 业务类型（必填）
     * @param options      上传选项（存储类型、桶名、是否持久化等），可为空
     * @return 文件信息；入库成功后 {@code id} 为 {@code sys_file} 主键
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public FileInfo upload(MultipartFile file, String businessType, FileUploadOptions options) {
        if (StringUtils.isObjectBlank(businessType)) {
            throw BusinessException.badRequest("业务类型不能为空");
        }
        FileInfo fileInfo = fileUploadService.upload(file, options);
        // 不持久化（仅读取文件信息）时不上报入库
        if (!fileInfo.isPersisted()) {
            return fileInfo;
        }
        SysFile entity = toEntity(fileInfo, businessType);
        try {
            addEntity(entity);
        } catch (RuntimeException e) {
            // 入库失败时回删已存储的文件，避免产生孤儿文件
            try {
                fileUploadService.delete(fileInfo.getStorageType(), fileInfo.getStoragePath());
            } catch (Exception deleteError) {
                log.warn("文件入库失败后回删存储文件失败：path={}, reason={}",
                        fileInfo.getStoragePath(), deleteError.getMessage());
            }
            throw e;
        }
        fileInfo.setId(entity.getId());
        return fileInfo;
    }

    /**
     * 替换文件内容并更新元数据（管理员专属）。
     * <p>
     * 流程：校验权限 → 读取原记录并暂存旧存储位置 → 上传新文件到目标存储
     * → 更新元数据 → 删除旧存储文件。上传/入库失败时补偿删除新文件，
     * 旧文件保持完整。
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
    @Override
    @Transactional(rollbackFor = Exception.class)
    public FileInfo replaceFile(String id, MultipartFile file, String originalName,
                                String businessType, String storageType, String bucket) {
        if (!SecurityUtils.isPrivileged()) {
            throw new BusinessException("仅超级管理员和管理员可替换文件");
        }
        SysFile entity = getFileOrThrow(id);

        // 先暂存旧存储位置（后续元数据会被新文件覆盖，删除时必须用旧值）
        StorageType oldStorageType = resolveStorageType(entity);
        String oldStoragePath = entity.getStoragePath();

        // 目标存储：参数显式指定优先，否则沿用原记录
        StorageType targetStorageType = parseStorageType(storageType, oldStorageType);
        String targetBucket = StringUtils.isObjectNotBlank(bucket) ? bucket.trim() : entity.getBucket();

        FileUploadOptions options = FileUploadOptions.builder()
                .storageType(targetStorageType)
                .bucket(targetBucket)
                .persist(true)
                .build();
        FileInfo newFileInfo = fileUploadService.upload(file, options);

        try {
            // 更新元数据（文件名/业务类型可改，存储侧字段全部按新文件刷新）
            if (StringUtils.isObjectNotBlank(originalName)) {
                entity.setOriginalName(originalName.trim());
            } else if (StringUtils.isObjectNotBlank(newFileInfo.getOriginalName())) {
                entity.setOriginalName(newFileInfo.getOriginalName());
            }
            if (StringUtils.isObjectNotBlank(businessType)) {
                entity.setBusinessType(businessType.trim());
            }
            entity.setStoredName(newFileInfo.getStoredName());
            entity.setExtension(newFileInfo.getExtension());
            entity.setMimeType(newFileInfo.getMimeType());
            entity.setFileSize(newFileInfo.getSize());
            entity.setStorageType(newFileInfo.getStorageType() != null
                    ? newFileInfo.getStorageType().getValue() : null);
            entity.setBucket(newFileInfo.getBucket());
            entity.setStoragePath(newFileInfo.getStoragePath());
            entity.setMd5(newFileInfo.getMd5());
            entity.setAccessUrl(newFileInfo.getAccessUrl());

            // 系统内部替换，存储字段由服务端生成，需放行 beforeUpdate 白名单
            INTERNAL_UPDATE.set(Boolean.TRUE);
            try {
                updateById(entity);
            } finally {
                INTERNAL_UPDATE.remove();
            }

            // 新文件落库成功 → 删除旧存储文件（失败只 warn，不影响事务）
            deleteStorageQuietly(oldStorageType, oldStoragePath);

            newFileInfo.setId(entity.getId());
            return newFileInfo;
        } catch (RuntimeException e) {
            // 入库失败 → 补偿删除刚上传的新文件
            try {
                fileUploadService.delete(newFileInfo.getStorageType(), newFileInfo.getStoragePath());
            } catch (Exception deleteError) {
                log.warn("替换文件入库失败后回删新文件失败：path={}, reason={}",
                        newFileInfo.getStoragePath(), deleteError.getMessage());
            }
            throw e;
        }
    }

    /**
     * 分页查询：未显式指定排序时默认按创建时间倒序。
     *
     * @param pageQuery 分页查询参数
     * @return 分页结果
     */
    @Override
    public IPage<SysFile> findPage(CommonPageQuery<SysFile> pageQuery) {
        if (pageQuery != null
                && (pageQuery.getOrderFields() == null || pageQuery.getOrderFields().isEmpty())) {
            pageQuery.addOrder("createTime", false);
        }
        return super.findPage(pageQuery);
    }

    @Override
    public FileInfo preview(String id) {
        SysFile entity = getFileOrThrow(id);
        FileInfo fileInfo = fileUploadService.download(
                resolveStorageType(entity), entity.getStoragePath());
        fillFileInfo(fileInfo, entity);
        touchPreviewStats(entity);
        return fileInfo;
    }

    @Override
    public FileInfo download(String id) {
        SysFile entity = getFileOrThrow(id);
        FileInfo fileInfo = fileUploadService.download(
                resolveStorageType(entity), entity.getStoragePath());
        fillFileInfo(fileInfo, entity);
        touchPreviewStats(entity);
        return fileInfo;
    }

    /**
     * 按 ID 查询文件信息，同时更新最后预览时间。
     *
     * @param id 文件记录 ID
     * @return 文件记录
     */
    @Override
    public SysFile findById(String id) {
        SysFile entity = super.findById(id);
        touchPreviewStats(entity);
        return entity;
    }

    /**
     * 按条件查询单条文件信息，同时更新最后预览时间。
     *
     * @param query 查询条件
     * @return 文件记录
     */
    @Override
    public SysFile findOne(SysFile query) {
        SysFile entity = super.findOne(query);
        touchPreviewStats(entity);
        return entity;
    }

    // ==================== 权限钩子 ====================

    /**
     * 更新前钩子：角色分层字段白名单过滤。
     * <p>
     * 管理员可修改 {@code originalName / businessType / remark}；
     * 其他角色仅可修改 {@code originalName / businessType}。
     * 存储相关字段（存储类型、桶名、路径、MD5 等）只能通过替换文件变更，
     * 非白名单字段统一置 {@code null} 由 MyBatis-Plus 忽略，防止前端篡改。
     * </p>
     *
     * @param oldEntity 数据库原记录
     * @param newEntity 本次提交的更新实体
     */
    @Override
    protected void beforeUpdate(SysFile oldEntity, SysFile newEntity) {
        super.beforeUpdate(oldEntity, newEntity);
        // 服务端内部替换文件：字段全部由服务端生成，直接放行
        if (Boolean.TRUE.equals(INTERNAL_UPDATE.get())) {
            return;
        }
        Set<String> allowed = SecurityUtils.isPrivileged()
                ? PRIVILEGED_ALLOWED_FIELDS : NON_PRIVILEGED_ALLOWED_FIELDS;
        nullifyNonWhitelistedFields(newEntity, allowed);
    }

    /**
     * 新增前钩子：填充租户并校验越权（与岗位/角色等模块的 applyTenantForCreate 惯例一致）。
     *
     * @param entity 待入库的文件记录
     */
    @Override
    protected void beforeAdd(SysFile entity) {
        super.beforeAdd(entity);
        applyTenantForCreate(entity);
    }

    /**
     * 删除前钩子：角色分层权限校验 + 先删存储文件。
     *
     * @param entity 待删除记录
     */
    @Override
    protected void beforeDelete(SysFile entity) {
        super.beforeDelete(entity);
        assertPrivileged("仅超级管理员和管理员可删除文件");
        deleteStorageQuietly(entity);
    }

    /**
     * 批量删除前钩子：角色分层权限校验 + 逐条删存储文件。
     *
     * @param entities 待删除记录列表
     */
    @Override
    protected void beforeDeleteBatch(List<SysFile> entities) {
        super.beforeDeleteBatch(entities);
        assertPrivileged("仅超级管理员和管理员可删除文件");
        if (entities == null) {
            return;
        }
        for (SysFile entity : entities) {
            deleteStorageQuietly(entity);
        }
    }

    // ==================== 内部工具 ====================

    /**
     * 角色分层断言：非管理员抛出异常。
     *
     * @param message 拒绝理由
     */
    private void assertPrivileged(String message) {
        if (!SecurityUtils.isPrivileged()) {
            throw new BusinessException(message);
        }
    }

    /**
     * 将不在白名单内的字段置为 {@code null}，让 MyBatis-Plus updateById 自动忽略。
     * <p>
     * 使用反射把 SysFile 的全部 JavaBean 属性（不含 {@code id}）遍历一遍，
     * 白名单字段保持原样，其它字段设为 {@code null}，不影响原始实体的引用。
     * </p>
     *
     * @param entity 待清理字段的实体
     * @param keep   允许保留的字段名集合
     */
    private void nullifyNonWhitelistedFields(SysFile entity, Set<String> keep) {
        if (entity == null) {
            return;
        }
        // 无论如何都保留 id（主键必须带）
        keep = new HashSet<>(keep);
        keep.add("id");
        // 使用 MyBatis-Plus 的 EntityFieldMap 太复杂，直接用反射清理 SysFile 声明的字段
        for (java.lang.reflect.Field f : SysFile.class.getDeclaredFields()) {
            String name = f.getName();
            if (keep.contains(name) || "serialVersionUID".equals(name)) {
                continue;
            }
            try {
                f.setAccessible(true);
                f.set(entity, null);
            } catch (IllegalAccessException ignore) {
                // 不可访问就跳过，不阻断
            }
        }
        // BaseEntity 继承来的 createBy / createTime / updateBy / updateTime 审计字段
        // 由自动填充器维护，也需要清理防止被篡改
        tryClearInherited(entity, "createBy");
        tryClearInherited(entity, "createTime");
        tryClearInherited(entity, "updateBy");
        // updateTime 不能清（自动填充器会写），只清非自动填充的业务字段
    }

    /**
     * 清理父类声明的字段（通过 getDeclaredField 向上冒泡，setAccessible 后置 null）。
     *
     * @param entity    实体
     * @param fieldName 字段名
     */
    private void tryClearInherited(SysFile entity, String fieldName) {
        try {
            Class<?> cls = entity.getClass();
            while (cls != null && cls != Object.class) {
                try {
                    java.lang.reflect.Field f = cls.getDeclaredField(fieldName);
                    f.setAccessible(true);
                    f.set(entity, null);
                    return;
                } catch (NoSuchFieldException ignore) {
                    cls = cls.getSuperclass();
                }
            }
        } catch (Exception ignore) {
            // 清不掉就算了，审计字段被普通前端篡改概率极低
        }
    }

    /**
     * 填充租户 ID：业务显式赋值优先（预留超管跨租户场景），
     * 为空时取当前租户上下文（ThreadLocal 优先，兜底 Sa-Token 会话）；
     * 普通用户只能写入当前租户，平台超管可指定任意租户。
     *
     * @param entity 待入库的文件记录
     */
    private void applyTenantForCreate(SysFile entity) {
        if (entity == null) {
            return;
        }
        if (StringUtils.isObjectBlank(entity.getTenantId())) {
            entity.setTenantId(TenantContextHolder.get());
        }
        if (!TenantContextHolder.canAccessTenant(entity.getTenantId())) {
            throw new BusinessException("无权操作其他租户的文件");
        }
    }

    /**
     * 删除存储中的文件（异常仅记录日志）。
     *
     * @param entity 文件记录
     */
    private void deleteStorageQuietly(SysFile entity) {
        if (entity == null || StringUtils.isObjectBlank(entity.getStoragePath())) {
            return;
        }
        try {
            fileUploadService.delete(resolveStorageType(entity), entity.getStoragePath());
        } catch (Exception e) {
            log.warn("文件存储删除失败，记录仍将逻辑删除：id={}, path={}, reason={}",
                    entity.getId(), entity.getStoragePath(), e.getMessage());
        }
    }

    /**
     * 按已知存储类型与路径删除存储文件（异常仅记录日志）。
     * <p>替换文件时旧记录已被覆盖，必须用暂存的旧存储位置调用本方法。</p>
     *
     * @param storageType 旧存储类型
     * @param storagePath 旧存储路径
     */
    private void deleteStorageQuietly(StorageType storageType, String storagePath) {
        if (storageType == null || StringUtils.isObjectBlank(storagePath)) {
            return;
        }
        try {
            fileUploadService.delete(storageType, storagePath);
        } catch (Exception e) {
            log.warn("旧文件存储删除失败，记录已完成替换：path={}, reason={}",
                    storagePath, e.getMessage());
        }
    }

    /**
     * 解析目标存储类型：参数为空时返回默认值，非法值抛出异常。
     *
     * @param storageType 存储类型参数（value 或枚举名）
     * @param defaultValue 参数为空时的默认存储类型
     * @return 存储类型
     */
    private StorageType parseStorageType(String storageType, StorageType defaultValue) {
        if (StringUtils.isObjectBlank(storageType)) {
            return defaultValue;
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

    /**
     * 按 ID 查询文件记录，不存在时抛出异常。
     *
     * @param id 文件记录 ID
     * @return 文件记录
     */
    private SysFile getFileOrThrow(String id) {
        if (StringUtils.isObjectBlank(id)) {
            throw BusinessException.badRequest("文件ID不能为空");
        }
        SysFile entity = getById(id);
        if (entity == null) {
            throw new BusinessException(ResponseCode.FILE_NOT_FOUND);
        }
        return entity;
    }

    /**
     * 将文件信息转换为文件记录实体。
     *
     * @param fileInfo     文件信息
     * @param businessType 业务类型
     * @return 文件记录实体
     */
    private SysFile toEntity(FileInfo fileInfo, String businessType) {
        SysFile entity = new SysFile();
        entity.setBusinessType(businessType);
        entity.setOriginalName(fileInfo.getOriginalName());
        entity.setStoredName(fileInfo.getStoredName());
        entity.setExtension(fileInfo.getExtension());
        entity.setMimeType(fileInfo.getMimeType());
        entity.setFileSize(fileInfo.getSize());
        entity.setStorageType(fileInfo.getStorageType() != null
                ? fileInfo.getStorageType().getValue() : null);
        entity.setBucket(fileInfo.getBucket());
        entity.setStoragePath(fileInfo.getStoragePath());
        entity.setAccessUrl(fileInfo.getAccessUrl());
        entity.setMd5(fileInfo.getMd5());
        return entity;
    }

    /**
     * 用文件记录中的元数据补全下载结果。
     *
     * @param fileInfo 下载返回的文件信息
     * @param entity   文件记录
     */
    private void fillFileInfo(FileInfo fileInfo, SysFile entity) {
        fileInfo.setId(entity.getId());
        fileInfo.setOriginalName(entity.getOriginalName());
        fileInfo.setStoredName(entity.getStoredName());
        fileInfo.setExtension(entity.getExtension());
        fileInfo.setMimeType(entity.getMimeType());
        fileInfo.setSize(entity.getFileSize());
        fileInfo.setAccessUrl(entity.getAccessUrl());
        fileInfo.setMd5(entity.getMd5());
        if (StringUtils.isObjectBlank(fileInfo.getBucket())) {
            fileInfo.setBucket(entity.getBucket());
        }
    }

    /**
     * 解析文件记录中的存储类型。
     *
     * @param entity 文件记录
     * @return 存储类型
     */
    private StorageType resolveStorageType(SysFile entity) {
        StorageType type = BaseEnum.fromValue(StorageType.class, entity.getStorageType());
        if (type == null && StringUtils.isObjectNotBlank(entity.getStorageType())) {
            type = BaseEnum.resolve(StorageType.class, entity.getStorageType().trim().toUpperCase());
        }
        if (type == null) {
            throw new BusinessException("未知的文件存储类型：" + entity.getStorageType());
        }
        return type;
    }

    /**
     * 更新最后预览时间 + 预览次数自增（预览 / 下载 / 查询文件信息时调用）。
     * <p>使用 setSql 做原子 +1，避免先 select 再 update 的竞态；失败只记录日志，
     * 不影响文件预览 / 下载结果。</p>
     *
     * @param entity 文件记录
     */
    private void touchPreviewStats(SysFile entity) {
        if (entity == null || StringUtils.isObjectBlank(entity.getId())) {
            return;
        }
        try {
            LambdaUpdateWrapper<SysFile> w = new LambdaUpdateWrapper<>();
            w.eq(SysFile::getId, entity.getId())
             .set(SysFile::getLastPreviewTime, LocalDateTime.now())
             .setSql("preview_count = COALESCE(preview_count, 0) + 1");
            baseMapper.update(null, w);
        } catch (Exception e) {
            log.warn("更新预览统计失败：id={}, reason={}", entity.getId(), e.getMessage());
        }
    }
}
