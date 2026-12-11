package com.dream.common.data.provider;

import com.dream.common.core.vo.sys.MenuButtonVo;

import java.util.List;

/**
 * 页面按钮提供者 SPI。
 *
 * <p>由业务模块实现并注册为 Spring Bean 后，通用分页接口
 * {@code CommonController#page} 会按请求中的 {@code pageKey} 调用本接口，
 * 把页面头部按钮随分页结果一起下发。未实现时不分发按钮，行为保持不变。</p>
 *
 * @author dream
 * @since 2026-11-20
 */
public interface MenuButtonProvider {

    /**
     * 按页面标识加载可渲染按钮（需已按当前用户权限过滤）。
     *
     * @param pageKey 页面标识（如 {@code sys:user}）
     * @return 按钮列表，无数据返回空列表
     */
    List<MenuButtonVo> loadButtons(String pageKey);
}
