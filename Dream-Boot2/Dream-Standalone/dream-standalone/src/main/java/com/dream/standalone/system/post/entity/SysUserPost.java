package com.dream.standalone.system.post.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.dream.common.data.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 用户-岗位关联实体。
 *
 * @author dream
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_user_post")
public class SysUserPost extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 用户ID */
    private String userId;

    /** 岗位ID */
    private String postId;
}
