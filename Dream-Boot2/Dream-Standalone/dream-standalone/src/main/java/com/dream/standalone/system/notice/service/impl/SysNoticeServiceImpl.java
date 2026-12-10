package com.dream.standalone.system.notice.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.dream.common.core.exception.BusinessException;
import com.dream.common.data.entity.CommonPageQuery;
import com.dream.common.data.entity.CommonQuery;
import com.dream.common.data.service.impl.CommonServiceImpl;
import com.dream.common.data.utils.SqlIdentifierUtils;
import com.dream.common.security.utils.SecurityUtils;
import com.dream.common.tool.utils.StringUtils;
import com.dream.standalone.system.dept.entity.SysDept;
import com.dream.standalone.system.dept.service.SysDeptService;
import com.dream.standalone.system.file.entity.SysFile;
import com.dream.standalone.system.file.service.SysFileService;
import com.dream.standalone.system.notice.entity.SysNotice;
import com.dream.standalone.system.notice.entity.SysNoticeReadLog;
import com.dream.standalone.system.notice.mapper.SysNoticeMapper;
import com.dream.standalone.system.notice.service.SysNoticeReadLogService;
import com.dream.standalone.system.notice.service.SysNoticeService;
import com.dream.standalone.system.notice.vo.NoticeDetailVo;
import com.dream.standalone.system.notice.vo.NoticeUnreadVo;
import com.dream.standalone.system.user.entity.SysUser;
import com.dream.standalone.system.user.service.SysUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 通知公告 Service 实现。
 * <p>
 * 租户语义：tenant_id 为 NULL = 所有租户所有用户可见（仅超管可发布）；非空 = 仅该租户可见。
 * 表在 {@code DreamTenantLineHandler.IGNORE_TABLES} 名单里，租户条件由本类手动拼接：
 * 非管理员查询/阅读时附加 {@code (tenant_id IS NULL OR tenant_id = 当前租户)}。
 * </p>
 * <p>
 * 数据权限（不走角色 data scope，以公告自身的最小可见单元为准）：
 * <ul>
 *   <li>超级管理员：所有租户所有数据；</li>
 *   <li>租户管理员：当前租户 + tenant_id 为 NULL 的全局公告，不受可见范围限制；</li>
 *   <li>其他角色：当前租户 + 全局公告范围内，满足「指定机构命中 OR 指定用户命中 OR 本人创建」即可见。</li>
 * </ul>
 * 新增时非超管显式赋当前租户（{@link TenantOptional} 跳过自动填充）；
 * 修改时非超管清空 tenantId，避免误改租户归属。
 * </p>
 *
 * @author dream
 * @since 2026-12-04
 */
@Slf4j
@Service
public class SysNoticeServiceImpl
        extends CommonServiceImpl<SysNoticeMapper, SysNotice>
        implements SysNoticeService {

    /** 状态：启用（字典 sys_enable_status） */
    private static final String STATUS_ENABLED = "0";

    private final SysNoticeReadLogService readLogService;
    private final SysDeptService deptService;
    private final SysUserService userService;
    private final SysFileService fileService;

    public SysNoticeServiceImpl(SysNoticeReadLogService readLogService,
                                SysDeptService deptService,
                                SysUserService userService,
                                SysFileService fileService) {
        this.readLogService = readLogService;
        this.deptService = deptService;
        this.userService = userService;
        this.fileService = fileService;
    }

    // ==================== 查询 ====================

    @Override
    public IPage<SysNotice> findPage(CommonPageQuery<SysNotice> pageQuery) {
        // 默认按创建时间倒序（未指定排序字段时）
        if (pageQuery.getOrderFields() == null || pageQuery.getOrderFields().isEmpty()) {
            pageQuery.addOrder("create_time", false);
        }
        // 仅超级管理员走通用流程（所有租户所有数据）；
        // 租户管理员与其他角色走自建 wrapper：租户作用域（管理员）+ 可见范围（其他角色）
        if (SecurityUtils.isSuperAdmin()) {
            return super.findPage(pageQuery);
        }
        QueryWrapper<SysNotice> wrapper = buildQueryWrapper(pageQuery.getParams());
        applyReadableScope(wrapper);
        // 排序与基类 findPage 同一套逻辑（驼峰转下划线 + 白名单防注入）：
        // toPage() 不携带排序，自建 wrapper 分支必须手动落 ORDER BY，
        // 否则默认排序（上方兜底的 create_time）与前端排序都不生效
        for (CommonQuery.OrderField orderField : pageQuery.getOrderFields()) {
            String column = orderField.getColumn();
            if (pageQuery.getCamelToUnderscore()) {
                column = camelToUnderline(column);
            }
            column = SqlIdentifierUtils.qualifyColumn(orderField.getTableAlias(), column);
            column = validateColumnName(column);
            wrapper.orderBy(true, orderField.isAsc(), column);
        }
        IPage<SysNotice> result = page(pageQuery.toPage(), wrapper);
        processPageResult(result, pageQuery);
        return result;
    }

    /**
     * 非超管可读范围过滤（SQL 层，参数化防注入）：
     * 租户作用域（tenant_id 为 NULL=全局，或等于当前租户）对租户管理员与其他角色一致；
     * 租户管理员不受可见范围限制（可读本租户全部公告），其他角色再叠加可见范围。
     */
    private void applyReadableScope(QueryWrapper<SysNotice> wrapper) {
        wrapper.and(scope -> scope
                .apply("(tenant_id IS NULL OR tenant_id = {0})", SecurityUtils.getTenantId()));
        if (SecurityUtils.isTenantAdmin()) {
            return;
        }
        applyVisibility(wrapper);
    }

    /**
     * 其他角色可见范围过滤（SQL 层，不走角色 data scope）：
     * 范围全空=全部可见；否则「本人创建 OR FIND_IN_SET 机构命中 OR FIND_IN_SET 用户命中」（并集，最小单元为准）。
     */
    private void applyVisibility(QueryWrapper<SysNotice> wrapper) {
        String userId = SecurityUtils.getUserId();
        String orgId = SecurityUtils.getOrgId();
        boolean hasOrg = StringUtils.isObjectNotBlank(orgId);
        boolean hasUser = StringUtils.isObjectNotBlank(userId);
        if (!hasOrg && !hasUser) {
            return;
        }
        boolean orgScope = hasOrg;
        boolean userScope = hasUser;
        wrapper.and(w -> w
                // 本人创建的公告始终可见
                .apply("create_by = {0}", userId)
                .or(all -> all
                        .apply("(target_org_ids IS NULL OR target_org_ids = '')")
                        .apply("(target_user_ids IS NULL OR target_user_ids = '')"))
                .or(hit -> {
                    if (orgScope) {
                        hit.apply("FIND_IN_SET({0}, target_org_ids)", orgId);
                    }
                    if (orgScope && userScope) {
                        hit.or();
                    }
                    if (userScope) {
                        hit.apply("FIND_IN_SET({0}, target_user_ids)", userId);
                    }
                }));
    }

    /** 应用层租户作用域判定：tenant_id 为 NULL（全局）或等于当前租户 */
    private boolean isTenantVisibleTo(SysNotice notice) {
        String tenantId = notice.getTenantId();
        return StringUtils.isObjectBlank(tenantId) || tenantId.equals(SecurityUtils.getTenantId());
    }

    /**
     * 应用层可读判定 = 租户作用域 + 可见范围（供详情/阅读记录使用）；
     * 租户管理员不受可见范围限制（仅租户作用域约束）。
     */
    private boolean isReadableTo(SysNotice notice, String userId, String orgId) {
        if (!isTenantVisibleTo(notice)) {
            return false;
        }
        return SecurityUtils.isTenantAdmin() || isVisibleTo(notice, userId, orgId);
    }

    /** 应用层可见判定：本人创建 OR 范围全空 OR 机构/用户命中（并集，最小单元为准） */
    private boolean isVisibleTo(SysNotice notice, String userId, String orgId) {
        // 本人创建的公告始终可见
        if (StringUtils.isNotBlank(userId) && userId.equals(notice.getCreateBy())) {
            return true;
        }
        boolean noOrgScope = StringUtils.isObjectBlank(notice.getTargetOrgIds());
        boolean noUserScope = StringUtils.isObjectBlank(notice.getTargetUserIds());
        if (noOrgScope && noUserScope) {
            return true;
        }
        if (!noOrgScope && StringUtils.isNotBlank(orgId)
                && Arrays.asList(StringUtils.splitComma(notice.getTargetOrgIds())).contains(orgId)) {
            return true;
        }
        return !noUserScope && StringUtils.isNotBlank(userId)
                && Arrays.asList(StringUtils.splitComma(notice.getTargetUserIds())).contains(userId);
    }

    @Override
    public NoticeDetailVo detail(String id) {
        SysNotice notice = getById(id);
        if (notice == null) {
            throw BusinessException.badRequest("公告不存在或已删除");
        }
        if (!SecurityUtils.isSuperAdmin() && !isReadableTo(notice,
                SecurityUtils.getUserId(), SecurityUtils.getOrgId())) {
            throw BusinessException.badRequest("您不在该公告的可见范围内");
        }
        NoticeDetailVo vo = new NoticeDetailVo();
        vo.setNotice(notice);
        vo.setOrgNames(resolveNames(notice.getTargetOrgIds(),
                ids -> deptService.listByIds(ids).stream()
                        .collect(Collectors.toMap(SysDept::getId, SysDept::getDeptName, (a, b) -> a))));
        vo.setUserNames(resolveNames(notice.getTargetUserIds(),
                ids -> userService.listByIds(ids).stream()
                        .collect(Collectors.toMap(SysUser::getId, SysUser::getUserName, (a, b) -> a))));
        vo.setAttachments(resolveAttachments(notice.getAttachmentIds()));
        vo.setReadCount(readLogService.count(
                new LambdaQueryWrapper<SysNoticeReadLog>().eq(SysNoticeReadLog::getNoticeId, id)));
        return vo;
    }

    /** 逗号分隔 ID 翻译为名称列表，未命中的保留原 ID；输入为空返回 null（全部可见） */
    private List<String> resolveNames(String idCsv, Function<List<String>, Map<String, String>> loader) {
        if (StringUtils.isObjectBlank(idCsv)) {
            return null;
        }
        List<String> ids = Arrays.asList(StringUtils.splitComma(idCsv));
        Map<String, String> resolved;
        try {
            resolved = loader.apply(ids);
        } catch (Exception e) {
            log.warn("resolveNames failed, keep raw ids", e);
            resolved = Collections.emptyMap();
        }
        final Map<String, String> nameMap = resolved;
        return ids.stream().map(id -> nameMap.getOrDefault(id, id)).collect(Collectors.toList());
    }

    /** 附件 ID 翻译为展示项，已删除/不存在的文件自动剔除 */
    private List<NoticeDetailVo.Attachment> resolveAttachments(String idCsv) {
        if (StringUtils.isObjectBlank(idCsv)) {
            return Collections.emptyList();
        }
        List<String> ids = Arrays.asList(StringUtils.splitComma(idCsv));
        Map<String, String> nameMap = fileService.listByIds(ids).stream()
                .collect(Collectors.toMap(SysFile::getId, SysFile::getOriginalName, (a, b) -> a));
        return ids.stream().filter(nameMap::containsKey).map(id -> {
            NoticeDetailVo.Attachment item = new NoticeDetailVo.Attachment();
            item.setId(id);
            item.setOriginalName(nameMap.get(id));
            return item;
        }).collect(Collectors.toList());
    }

    // ==================== 阅读日志 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean recordRead(String id) {
        SysNotice notice = getById(id);
        if (notice == null) {
            throw BusinessException.badRequest("公告不存在或已删除");
        }
        if (!STATUS_ENABLED.equals(notice.getStatus())) {
            throw BusinessException.badRequest("公告已停用，无法记录阅读");
        }
        String userId = SecurityUtils.getUserId();
        String orgId = SecurityUtils.getOrgId();
        if (!SecurityUtils.isSuperAdmin() && !isReadableTo(notice, userId, orgId)) {
            throw BusinessException.badRequest("您不在该公告的可见范围内");
        }
        // 幂等：一人一公告仅一条
        SysNoticeReadLog exist = readLogService.getOne(
                new LambdaQueryWrapper<SysNoticeReadLog>()
                        .eq(SysNoticeReadLog::getNoticeId, id)
                        .eq(SysNoticeReadLog::getUserId, userId), false);
        if (exist != null) {
            return false;
        }
        SysUser user = userService.getById(userId);
        SysNoticeReadLog readLog = new SysNoticeReadLog();
        readLog.setNoticeId(id);
        readLog.setUserId(userId);
        readLog.setUserName(user != null ? user.getUserName() : null);
        readLog.setReadTime(LocalDateTime.now());
        readLogService.save(readLog);
        return true;
    }

    @Override
    public IPage<SysNoticeReadLog> findReaders(CommonPageQuery<SysNoticeReadLog> pageQuery) {
        SysNoticeReadLog params = pageQuery.getParams();
        QueryWrapper<SysNoticeReadLog> wrapper = new QueryWrapper<>();
        if (params != null && StringUtils.isObjectNotBlank(params.getNoticeId())) {
            wrapper.eq("notice_id", params.getNoticeId());
        }
        wrapper.orderByDesc("read_time");
        return readLogService.page(pageQuery.toPage(), wrapper);
    }

    // ==================== 保存（租户归属由业务决定） ====================

    /**
     * 新增：非超管显式赋当前租户（TenantOptional 跳过自动填充，必须在此落值）；
     * 超管保持原值——tenant_id 为空即「所有租户可见」。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public SysNotice addEntity(SysNotice entity) {
        if (!SecurityUtils.isPrivileged()) {
            entity.setTenantId(SecurityUtils.getTenantId());
        } else if (StringUtils.isObjectBlank(entity.getTenantId())) {
            // 超管发布全局公告：租户传空串归一化为 NULL（'' 会让 (tenant_id IS NULL OR tenant_id=?) 匹配不到）
            entity.setTenantId(null);
        }
        return super.addEntity(entity);
    }

    /**
     * 修改：非超管清空 tenantId（MyBatis-Plus 默认策略不更新 null 字段），
     * 防止普通角色把公告的租户归属改掉；超管可调整（含改为 NULL=全局）。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public SysNotice updateEntity(SysNotice entity) {
        if (!SecurityUtils.isPrivileged()) {
            entity.setTenantId(null);
        } else if (StringUtils.isObjectBlank(entity.getTenantId())) {
            // 超管改为全局可见：租户清空串归一化为 NULL
            entity.setTenantId(null);
        }
        return super.updateEntity(entity);
    }

    // ==================== 未读消息（顶栏铃铛） ====================

    @Override
    public NoticeUnreadVo unread() {
        List<SysNotice> unreadNotices = findUnreadNotices();
        NoticeUnreadVo vo = new NoticeUnreadVo();
        vo.setCount(unreadNotices.size());
        vo.setNotices(unreadNotices);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int readAll() {
        List<SysNotice> unreadNotices = findUnreadNotices();
        if (unreadNotices.isEmpty()) {
            return 0;
        }
        String userId = SecurityUtils.getUserId();
        SysUser user = userService.getById(userId);
        String userName = user != null ? user.getUserName() : null;
        LocalDateTime now = LocalDateTime.now();
        List<SysNoticeReadLog> logs = unreadNotices.stream().map(notice -> {
            SysNoticeReadLog log0 = new SysNoticeReadLog();
            log0.setNoticeId(notice.getId());
            log0.setUserId(userId);
            log0.setUserName(userName);
            log0.setReadTime(now);
            return log0;
        }).collect(Collectors.toList());
        readLogService.saveBatch(logs);
        return logs.size();
    }

    /**
     * 当前用户未读公告：启用状态 + 可读（租户/范围）+ 本人未读过，按发布时间倒序。
     */
    private List<SysNotice> findUnreadNotices() {
        boolean superAdmin = SecurityUtils.isSuperAdmin();
        String userId = SecurityUtils.getUserId();
        QueryWrapper<SysNotice> wrapper = new QueryWrapper<>();
        wrapper.eq("status", STATUS_ENABLED);
        if (!superAdmin) {
            applyReadableScope(wrapper);
        }
        List<String> readIds = readLogService.list(
                        new LambdaQueryWrapper<SysNoticeReadLog>()
                                .eq(SysNoticeReadLog::getUserId, userId)
                                .select(SysNoticeReadLog::getNoticeId))
                .stream()
                .map(SysNoticeReadLog::getNoticeId)
                .collect(Collectors.toList());
        if (!readIds.isEmpty()) {
            wrapper.notIn("id", readIds);
        }
        wrapper.orderByDesc("create_time");
        return list(wrapper);
    }
}
