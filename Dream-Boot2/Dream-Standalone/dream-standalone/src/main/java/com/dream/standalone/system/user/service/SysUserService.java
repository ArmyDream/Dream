package com.dream.standalone.system.user.service;

import com.dream.common.data.service.CommonService;
import com.dream.common.core.vo.sys.UserProfileVo;
import com.dream.standalone.system.user.entity.SysUser;

import java.util.List;

/**
 * 用户 Service。
 *
 * @author dream
 */
public interface SysUserService extends CommonService<SysUser> {

    /**
     * 根据登录账号查询用户。
     *
     * @param account 登录账号（sys_user.account）
     * @return 用户实体（可为 null）
     */
    SysUser getByAccount(String account);

    /**
     * 验证登录账号 + 密码（密码已加盐 MD5）。
     *
     * @param account 登录账号（sys_user.account）
     * @param rawPwd  原始密码（未加盐）
     * @return 用户实体（密码校验失败 / 用户不存在 / 停用 时抛业务异常）
     */
    SysUser authenticate(String account, String rawPwd);

    /**
     * 组装用户档案 VO（含角色列表、权限标识、所在部门）。
     *
     * @param userId 用户 ID
     * @return 完整档案 VO
     */
    UserProfileVo buildProfile(String userId);

    /**
     * 给用户分配角色（先清后加）。
     *
     * @param userId  用户 ID
     * @param roleIds 角色 ID 列表
     */
    void assignRoles(String userId, List<String> roleIds);

    /**
     * 批量追加角色授权：保留用户已有角色，再追加本次选中的角色。
     *
     * @param userIds 用户 ID 列表
     * @param roleIds 追加的角色 ID 列表
     */
    void assignRolesBatch(List<String> userIds, List<String> roleIds);

    /**
     * 查询指定用户拥有的全部角色 ID。
     *
     * @param userId 用户 ID
     * @return 角色 ID 列表
     */
    List<String> listRoleIdsByUserId(String userId);

    /**
     * 重置用户密码。
     *
     * @param userId 用户 ID
     * @param newPwd 新密码（原始值，Service 内部自动加盐加密）
     */
    void resetPassword(String userId, String newPwd);

    /**
     * 加密密码（MD5(rawPwd + salt)）。
     *
     * @param rawPwd 原始密码
     * @param salt   盐值
     * @return 加盐后的 MD5 密文（32 位小写）
     */
    String encryptPassword(String rawPwd, String salt);

    /**
     * 生成随机盐（16 位十六进制）。
     *
     * @return 盐值字符串
     */
    String generateSalt();

    /**
     * 更新当前登录用户个人资料（昵称/手机/邮箱/性别/头像），并刷新档案缓存。
     * <p>
     * 只允许本人修改自己的基础资料，租户/部门/角色/状态等管理字段不在此处开放；
     * 直接走 baseMapper 更新，绕过管理端「超级管理员不允许修改」的更新钩子
     * （该钩子约束的是管理端编辑他人，本人自助修改不受限）。
     * </p>
     *
     * @param patch 待更新字段（仅 userName/phone/email/gender/avatar 生效）
     * @return 最新用户档案
     */
    UserProfileVo updateOwnProfile(SysUser patch);

    /**
     * 修改当前登录用户密码：校验旧密码，重新生成盐并加密，记录密码修改时间。
     *
     * @param oldPassword 旧密码（原始值）
     * @param newPassword 新密码（原始值）
     */
    void changeOwnPassword(String oldPassword, String newPassword);
}
