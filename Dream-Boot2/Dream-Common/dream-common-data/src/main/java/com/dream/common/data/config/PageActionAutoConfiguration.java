package com.dream.common.data.config;

import com.dream.common.data.provider.MenuButtonProvider;
import com.dream.common.data.support.PageActionSupport;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

/**
 * 页面动作按钮支持自动装配。
 *
 * <p>注册 {@link PageActionSupport}，供通用分页接口与业务自定义分页接口复用。
 * 按钮提供者 {@link MenuButtonProvider} 由业务模块自行实现，未实现时按钮为空。</p>
 *
 * @author dream
 * @since 2026-11-20
 */
@AutoConfiguration
@ConditionalOnClass(ObjectMapper.class)
public class PageActionAutoConfiguration {

    /**
     * 注册页面动作按钮支持组件。
     *
     * @param menuButtonProviders 按钮提供者（可选）
     * @param objectMappers       JSON 序列化器（可选，缺失时使用默认实例）
     * @return 页面动作按钮支持组件
     */
    @Bean
    @ConditionalOnMissingBean
    public PageActionSupport pageActionSupport(ObjectProvider<MenuButtonProvider> menuButtonProviders,
                                               ObjectProvider<ObjectMapper> objectMappers) {
        return new PageActionSupport(menuButtonProviders, objectMappers.getIfAvailable(ObjectMapper::new));
    }
}
