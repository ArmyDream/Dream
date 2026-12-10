package com.dream.standalone.system.post.service;

import com.dream.common.data.service.CommonService;
import com.dream.standalone.system.post.entity.SysPost;

import java.util.List;

/**
 * 岗位 Service。
 *
 * @author dream
 */
public interface SysPostService extends CommonService<SysPost> {

    /**
     * 根据岗位编码查询岗位。
     *
     * @param postCode 岗位编码
     * @return 岗位实体
     */
    SysPost getByPostCode(String postCode);

    /**
     * 给用户分配岗位（先清后加）。
     *
     * @param userId  用户 ID
     * @param postIds 岗位 ID 列表
     */
    void assignPosts(String userId, List<String> postIds);

    /**
     * 查询指定用户拥有的全部岗位 ID。
     *
     * @param userId 用户 ID
     * @return 岗位 ID 列表
     */
    List<String> listPostIdsByUserId(String userId);

    /**
     * 查询指定岗位下的全部用户 ID。
     *
     * @param postId 岗位 ID
     * @return 用户 ID 列表
     */
    List<String> listUserIdsByPostId(String postId);
}
