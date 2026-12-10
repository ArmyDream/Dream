package com.dream.common.data.utils;

import com.dream.common.core.exception.BusinessException;
import com.dream.common.data.entity.BaseIdEntity;

/**
 * 请求体统一校验工具：供 Controller 层校验 {@code @RequestBody} 非空，
 * 避免空 body 直接访问字段导致 NPE。
 *
 * <p>{@link com.dream.common.data.controller.CommonController} 的 protected 方法
 * 与本工具类共用同一套提示文案；未继承 CommonController 的独立 Controller
 * 可直接调用本类静态方法。</p>
 *
 * @author dream
 */
public final class RequestBodyUtils {

    private RequestBodyUtils() {
    }

    /**
     * 校验请求体非空。
     *
     * @param body 请求体
     * @param <E>  请求体类型
     * @return 原请求体（非空）
     * @throws BusinessException 请求体为空时抛出 400
     */
    public static <E> E requireBody(E body) {
        if (body == null) {
            throw BusinessException.badRequest("请求参数不能为空");
        }
        return body;
    }

    /**
     * 从请求体中取主键 ID：先校验 body 非空，再校验 id 非空。
     *
     * @param query 请求体（继承 {@link BaseIdEntity}）
     * @return 非空主键 ID
     * @throws BusinessException 请求体或 id 为空时抛出 400
     */
    public static String requireId(BaseIdEntity query) {
        requireBody(query);
        String id = query.getId();
        if (id == null || id.trim().isEmpty()) {
            throw BusinessException.badRequest("主键ID不能为空");
        }
        return id;
    }
}
