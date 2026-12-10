package com.dream.common.tool.utils.http;

import cn.hutool.http.useragent.Browser;
import cn.hutool.http.useragent.OS;
import cn.hutool.http.useragent.UserAgent;
import cn.hutool.http.useragent.UserAgentUtil;
import com.dream.common.tool.utils.StringUtils;

import java.util.Locale;

/**
 * User-Agent 解析工具。
 * <p>浏览器输出名称 + 版本；平台归并为 PC / APP / H5 / MINI。</p>
 *
 * @author dream
 */
public final class UserAgentUtils {

    /** 登录平台：PC */
    private static final String PLATFORM_PC = "PC";

    /** 登录平台：App */
    private static final String PLATFORM_APP = "APP";

    /** 登录平台：H5 */
    private static final String PLATFORM_H5 = "H5";

    /** 登录平台：小程序 */
    private static final String PLATFORM_MINI = "MINI";

    /** 小程序 UA 标识 */
    private static final String UA_MINI_PROGRAM = "miniprogram";

    /** 自有 App UA 标识 */
    private static final String UA_DREAM_APP = "dreamapp";

    private UserAgentUtils() {
        throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
    }

    /**
     * 解析 User-Agent。
     *
     * @param userAgent 请求 User-Agent
     * @return 解析结果，不会为 {@code null}；UA 为空时各属性均为 {@code null}
     */
    public static UserAgentInfo parse(String userAgent) {
        if (StringUtils.isObjectBlank(userAgent)) {
            return new UserAgentInfo(null, null, null);
        }
        UserAgent agent = UserAgentUtil.parse(userAgent);
        if (agent == null) {
            return new UserAgentInfo(null, null, null);
        }
        return new UserAgentInfo(resolveBrowser(agent), resolveOs(agent), resolvePlatform(agent, userAgent));
    }

    /**
     * 浏览器名称 + 版本，如 {@code Chrome 120.0.0.0}。
     */
    private static String resolveBrowser(UserAgent agent) {
        Browser browser = agent.getBrowser();
        if (browser == null || browser.isUnknown()) {
            return null;
        }
        String version = agent.getVersion();
        return StringUtils.isObjectBlank(version) ? browser.getName() : browser.getName() + " " + version;
    }

    private static String resolveOs(UserAgent agent) {
        OS os = agent.getOs();
        return os == null || os.isUnknown() ? null : os.getName();
    }

    /**
     * 小程序 → App → 移动端 H5 → PC。
     */
    private static String resolvePlatform(UserAgent agent, String userAgent) {
        String ua = userAgent.toLowerCase(Locale.ROOT);
        if (ua.contains(UA_MINI_PROGRAM)) {
            return PLATFORM_MINI;
        }
        if (ua.contains(UA_DREAM_APP) || ua.contains("dream-app")) {
            return PLATFORM_APP;
        }
        return agent.isMobile() ? PLATFORM_H5 : PLATFORM_PC;
    }
}
