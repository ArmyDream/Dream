package com.dream.standalone.system.post.controller;

import com.dream.common.core.annotation.Log;
import com.dream.common.core.annotation.Permission;
import com.dream.common.core.config.ControllerConfig;
import com.dream.common.core.enums.OperationType;
import com.dream.common.core.enums.PermissionType;
import com.dream.common.core.utils.R;
import com.dream.common.data.controller.CommonController;
import com.dream.standalone.system.post.entity.SysPost;
import com.dream.standalone.system.post.service.SysPostService;
import com.dream.standalone.system.user.entity.SysUser;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 岗位管理。
 * <p>
 * 通用 CRUD 由父类 {@link CommonController} 提供；
 * 业务特有：分配岗位 / 查询岗位ID / 查询用户。
 * </p>
 *
 * @author dream
 */
@RestController
@RequestMapping("/system/post")
public class SysPostController extends CommonController<SysPostService, SysPost> {

    public SysPostController(SysPostService baseService) {
        super(baseService);
    }

    @Override
    protected ControllerConfig getControllerConfig() {
        return new ControllerConfig("sys:post", "岗位管理", true);
    }

    // ==================== 业务特有接口 ====================

    /** 查询岗位下的所有用户 ID */
    @PostMapping("/listUserIdsByPost")
    public R<List<String>> listUserIdsByPost(@RequestBody SysPost query) {
        return R.ok(baseService.listUserIdsByPostId(requireBodyId(query)));
    }

    /** 查询用户已分配的岗位 ID */
    @PostMapping("/listPostIdsByUser")
    public R<List<String>> listPostIdsByUser(@RequestBody SysUser query) {
        return R.ok(baseService.listPostIdsByUserId(requireBodyId(query)));
    }

    /** 分配岗位（业务关联表写操作） */
    @Permission(value = "edit", type = PermissionType.EDIT)
    @Log(title = "岗位管理", operationType = OperationType.GRANT)
    @PostMapping("/assignPosts")
    public R<Void> assignPosts(@RequestBody AssignBody body) {
        requireBody(body);
        baseService.assignPosts(body.getUserId(), body.getPostIds());
        return R.ok("分配成功");
    }

    @lombok.Data
    public static class AssignBody {
        private String userId;
        private List<String> postIds;
    }
}
