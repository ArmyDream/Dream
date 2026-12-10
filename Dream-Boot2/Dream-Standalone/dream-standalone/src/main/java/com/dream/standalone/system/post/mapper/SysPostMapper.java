package com.dream.standalone.system.post.mapper;

import com.dream.common.data.mapper.CommonMapper;
import com.dream.standalone.system.post.entity.SysPost;
import com.dream.standalone.system.post.entity.SysUserPost;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 岗位 Mapper。
 *
 * @author dream
 */
@Mapper
public interface SysPostMapper extends CommonMapper<SysPost> {

    /**
     * 根据岗位编码查询岗位。
     * <p>不用 {@code LIMIT 1} 方言：命中多行时由调用方取首行。</p>
     *
     * @param postCode 岗位编码
     * @return 命中的岗位
     */
    List<SysPost> selectByPostCode(@Param("postCode") String postCode);

    /**
     * 查询指定用户拥有的全部岗位 ID（JOIN sys_user 传递租户隔离）。
     *
     * @param userId 用户 ID
     * @return 岗位 ID 列表
     */
    List<String> selectPostIdsByUserId(@Param("userId") String userId);

    /**
     * 查询指定岗位下的全部用户 ID（JOIN sys_user 传递租户隔离）。
     *
     * @param postId 岗位 ID
     * @return 用户 ID 列表
     */
    List<String> selectUserIdsByPostId(@Param("postId") String postId);

    /**
     * 统计岗位已分配的用户数（用于判断岗位是否已投入业务使用）。
     *
     * @param postId 岗位 ID
     * @return 关联用户数
     */
    int countUsersByPostId(@Param("postId") String postId);

    /**
     * 批量给用户分配岗位（tenant_id 由 Service 层确保 userId 属于当前租户）。
     *
     * @param userId  用户 ID
     * @param postIds 岗位 ID 列表
     */
    void insertUserPosts(@Param("userId") String userId, @Param("postIds") List<String> postIds);

    /**
     * 删除用户的全部岗位关联（用 tenantId 防跨租户误删）。
     *
     * @param userId  用户 ID
     * @param tenantId 当前租户 ID
     */
    void deleteUserPosts(@Param("userId") String userId, @Param("tenantId") String tenantId);

    /**
     * 查询全部用户-岗位关联（用于批量清理）。
     */
    List<SysUserPost> selectAllUserPosts();
}
