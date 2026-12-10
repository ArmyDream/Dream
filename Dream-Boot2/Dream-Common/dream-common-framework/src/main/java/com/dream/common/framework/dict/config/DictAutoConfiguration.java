package com.dream.common.framework.dict.config;

import com.dream.common.framework.dict.CompositeDictProvider;
import com.dream.common.tool.utils.dict.DictProvider;
import com.dream.common.tool.utils.dict.DictSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 字典能力自动装配。
 * <p>
 * 框架层统一装配复合 Provider；业务模块只需注册 {@link DictSource} Bean
 * （可用 {@code BeanDictSource} / {@code LookupDictSource} 声明式创建）。
 * 没有任何 DictSource 时仍可正常启动，字典注解静默回退显示原值。
 * </p>
 *
 * @author dream
 */
@Configuration
public class DictAutoConfiguration {

    /**
     * 装配唯一的复合字典入口。
     * <p>
     * 仅当业务未自定义 {@link DictProvider} 时生效；构造器内部会把自身注册到
     * {@code DictUtils.setProvider}，因此这里只需返回实例。
     * </p>
     *
     * @param sources 容器中所有字典数据源的可选依赖（允许为空）
     * @return 复合字典 Provider
     */
    @Bean
    @ConditionalOnMissingBean(DictProvider.class)
    public CompositeDictProvider compositeDictProvider(ObjectProvider<DictSource> sources) {
        return new CompositeDictProvider(sources);
    }
}
