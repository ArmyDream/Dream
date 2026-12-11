package com.dream.common.tool.utils.http;

/**
 * User-Agent 解析结果。
 * <p>浏览器包含版本号，无法识别的属性为 {@code null}。</p>
 *
 * @author dream
 */
public class UserAgentInfo {

    private final String browser;

    private final String os;

    private final String platform;

    public UserAgentInfo(String browser, String os, String platform) {
        this.browser = browser;
        this.os = os;
        this.platform = platform;
    }

    /**
     * 浏览器名称与版本，如 {@code Chrome 120.0.0.0}。
     *
     * @return 浏览器信息；无法识别时为 {@code null}
     */
    public String getBrowser() {
        return browser;
    }

    /**
     * 操作系统名称，如 {@code Windows 10}、{@code Android}。
     *
     * @return 操作系统；无法识别时为 {@code null}
     */
    public String getOs() {
        return os;
    }

    /**
     * 平台标识：PC / APP / H5 / MINI。
     *
     * @return 平台标识；未提供 User-Agent 时为 {@code null}
     */
    public String getPlatform() {
        return platform;
    }
}
