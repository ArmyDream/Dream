package com.dream.standalone;

import com.dream.common.advice.config.AdviceAutoConfiguration;
import com.dream.common.framework.config.OperationLogAutoConfiguration;
import com.dream.common.security.config.SecurityAutoConfiguration;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

/**
 * Dream 单机启动类。
 *
 * @author dream
 */
@Slf4j
@SpringBootApplication
@Import({
        // 全局异常处理器 + 统一 R<T> 响应包装（dream-common-advice）
        AdviceAutoConfiguration.class,
        // Sa-Token 安全配置 + PermissionAspect（dream-common-security）
        // 独立 @Import 确保 com.dream.common.security 包被扫描到
        SecurityAutoConfiguration.class,
        // 操作日志切面：@Log 注解生效（dream-common-framework）
        OperationLogAutoConfiguration.class
})
public class DreamStandaloneApplication {

    public static void main(String[] args) {
        long t0 = System.currentTimeMillis();
        SpringApplication.run(DreamStandaloneApplication.class, args);

        long t1 = System.currentTimeMillis();

        log.info("启动耗时：{} ms", t1 - t0);
    }
}
