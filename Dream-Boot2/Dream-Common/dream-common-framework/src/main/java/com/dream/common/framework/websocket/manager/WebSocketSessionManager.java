package com.dream.common.framework.websocket.manager;

import com.dream.common.framework.cache.CachesUtils;
import com.dream.common.framework.websocket.model.WebSocketSessionInfo;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.socket.WebSocketSession;

import javax.annotation.PreDestroy;
import java.io.Serializable;
import java.net.InetSocketAddress;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * WebSocket 会话管理器（共享版）。
 * <p>
 * <b>可共享的状态全部放 {@link CachesUtils}</b>：会话描述（{@code SessionRecord}，纯
 * String/long 字段）与待投递消息（共享信箱 key）。单机缓存底层是 Caffeine，集群把缓存切到
 * REDIS 后，在线状态、会话列表、消息即被所有实例共享。
 * </p>
 * <p>
 * <b>为什么 {@link WebSocketSession} 不放缓存</b>：它是活的连接句柄，持有 TCP socket 与
 * 发送缓冲，不可序列化。Redis 侧是 JSON 序列化，取回来的只是数据副本，没有 socket，
 * {@code sendMessage} 无法执行；即便 Caffeine 能存对象引用，也只是 JVM 内引用，和本地
 * Map 等价，反而会因为缓存 TTL / 淘汰 / 熔断降级把连接句柄弄丢。因此这里只保留一张
 * 「本实例连接句柄表」用于实际推送，所有跨实例可见的状态都在缓存里。
 * </p>
 * <p>
 * 会话记录带 TTL，由「访问时按需、带节流的续约」保活，<b>不启动任何后台线程</b>：
 * 实例宕机来不及注销时，TTL 到期由缓存自动回收。跨实例消息按目标实例写入共享信箱，
 * 由连接建立 / 收到客户端消息事件按需取出，同样是事件驱动。
 * </p>
 *
 * @author dream
 */
@Slf4j
public class WebSocketSessionManager {

    /** 共享会话元数据 key 前缀 */
    private static final String SESSION_KEY_PREFIX = "dream:ws:session:";

    /** 共享消息信箱 key 前缀：prefix + 目标实例ID + 用户ID + 时间戳 + 序号 + uuid */
    private static final String MESSAGE_KEY_PREFIX = "dream:ws:inbox:";

    /**
     * 信箱门闸 key 前缀：prefix + 目标实例ID + 用户ID。enqueue 时立起，drain 前先查它，
     * 无消息（如高频心跳触发）时只花一次 GET，不做 SCAN。
     */
    private static final String MESSAGE_FLAG_PREFIX = "dream:ws:inbox:flag:";

    /** 待投递消息存活时间（秒），未被取走的消息自动回收 */
    private static final long MESSAGE_TTL_SECONDS = 86400L;

    /** 会话记录 TTL（秒）：实例宕机后由缓存自动回收，无需后台清理 */
    private static final long SESSION_TTL_SECONDS = 900L;

    /** 按需续约节流（毫秒）：避免每次在线判断都刷一遍本实例会话 */
    private static final long RENEW_THROTTLE_MILLIS = 60_000L;

    /** 会话列表快照有效期（毫秒）：同一次广播/分组推送内的多次查询复用，避免反复全库 SCAN */
    private static final long SNAPSHOT_MILLIS = 250L;

    /** 本实例标识（区分本机连接与其它实例连接） */
    private final String instanceId = UUID.randomUUID().toString().replace("-", "");

    /**
     * sessionId → 本实例持有的真实连接句柄，仅用于 {@code sendMessage}。
     * 不可序列化、不进缓存；跨实例可见的会话状态由 {@code dream:ws:session:*} 承担。
     */
    private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();

    /** 最近一次按需续约时间（仅本实例读写） */
    private volatile long lastRenewAt = 0L;

    /** 会话记录短快照：只在 250ms 窗口内复用，add/remove 会主动失效 */
    private volatile List<SessionRecord> snapshot = Collections.emptyList();

    private volatile long snapshotAt = 0L;

    public WebSocketSessionManager() {
        // 无后台调度器：会话保活由访问事件驱动，见 renewLocalLeasesOnDemand()
    }

    /** @return 本实例 ID */
    public String getInstanceId() {
        return instanceId;
    }

    /**
     * 连接事件驱动的会话保活（由 WS 的连接建立 / 收到客户端消息事件调用）。
     * <p>
     * 只做一件事：按节流刷新本实例会话记录的 TTL。这样即使某个实例长时间没有任何
     * 在线状态查询，只要客户端还有消息/心跳，共享缓存里的在线状态就不会过期；
     * 真正宕机的实例无人续约，900 秒后由缓存自动回收。
     * </p>
     *
     * @param sessionId 会话 ID
     */
    public void touchSession(String sessionId) {
        if (sessionId == null) {
            return;
        }
        WebSocketSession session = sessions.get(sessionId);
        if (session == null || !session.isOpen()) {
            return;
        }
        renewLocalLeasesOnDemand();
    }

    /**
     * 注册会话
     *
     * @param session WebSocket 会话
     * @param group   分组
     * @param userId  用户标识
     */
    public void addSession(WebSocketSession session, String group, String userId) {
        String sessionId = session.getId();
        sessions.put(sessionId, session);

        SessionRecord record = new SessionRecord();
        record.setSessionId(sessionId);
        record.setGroup(group);
        record.setUserId(userId);
        record.setInstanceId(instanceId);
        record.setConnectTimeMillis(System.currentTimeMillis());
        record.setRemoteAddress(getRemoteAddress(session));
        record.setUri(session.getUri() != null ? session.getUri().toString() : null);
        CachesUtils.set(sessionKey(sessionId), record, SESSION_TTL_SECONDS, TimeUnit.SECONDS);
        invalidateSnapshot();

        log.debug("会话已注册: group={}, userId={}, sessionId={}, instance={}", group, userId, sessionId, instanceId);
    }

    /**
     * 移除会话
     *
     * @param sessionId 会话 ID
     */
    public void removeSession(String sessionId) {
        sessions.remove(sessionId);
        CachesUtils.delete(sessionKey(sessionId));
        invalidateSnapshot();
        log.debug("会话已移除: sessionId={}", sessionId);
    }

    /**
     * 获取单个会话（仅本实例持有的连接对象）
     *
     * @param sessionId 会话 ID
     * @return WebSocketSession；不存在返回 null
     */
    public WebSocketSession getSession(String sessionId) {
        return sessions.get(sessionId);
    }

    /**
     * 获取本实例可推送的用户会话（其它实例上的连接由共享消息信箱在目标实例投递）
     */
    public Collection<WebSocketSession> getSessions(String group, String userId) {
        return localSessions(allRecords().stream()
                .filter(r -> eq(group, r.getGroup()) && eq(userId, r.getUserId()))
                .collect(java.util.stream.Collectors.toList()));
    }

    /**
     * 获取本实例可推送的分组会话
     */
    public Collection<WebSocketSession> getSessionsByGroup(String group) {
        return localSessions(allRecords().stream()
                .filter(r -> eq(group, r.getGroup()))
                .collect(java.util.stream.Collectors.toList()));
    }

    /**
     * 获取该用户在本实例的<b>全部</b>连接（不区分分组）。
     * <p>
     * 共享信箱的消息按「用户」入箱（跨实例时不区分分组），取出后必须推给该用户在本实例
     * 的所有连接；若只推触发事件的那个分组，用户跨分组多端登录时会出现错投/漏投。
     * </p>
     */
    public Collection<WebSocketSession> getLocalSessionsByUser(String userId) {
        return localSessions(allRecords().stream()
                .filter(r -> instanceId.equals(r.getInstanceId()) && eq(userId, r.getUserId()))
                .collect(java.util.stream.Collectors.toList()));
    }

    /** 获取用户所在的所有分组（跨实例） */
    public Set<String> getGroupsByUser(String userId) {
        Set<String> groups = new LinkedHashSet<>();
        for (SessionRecord record : allRecords()) {
            if (eq(userId, record.getUserId())) {
                groups.add(record.getGroup());
            }
        }
        return Collections.unmodifiableSet(groups);
    }

    /** 判断用户是否在线（跨实例） */
    public boolean isOnline(String group, String userId) {
        for (SessionRecord record : allRecords()) {
            if (eq(group, record.getGroup()) && eq(userId, record.getUserId())) {
                return true;
            }
        }
        return false;
    }

    /** 获取所有在线用户 ID（跨实例去重） */
    public Set<String> getAllOnlineUserIds() {
        Set<String> userIds = new LinkedHashSet<>();
        for (SessionRecord record : allRecords()) {
            if (record.getUserId() != null) {
                userIds.add(record.getUserId());
            }
        }
        return Collections.unmodifiableSet(userIds);
    }

    /** 本实例持有连接的用户 ID（广播时避免对其它实例用户逐个点发；基于快照，无逐会话 GET） */
    public Set<String> getLocalOnlineUserIds() {
        Set<String> userIds = new LinkedHashSet<>();
        for (SessionRecord record : allRecords()) {
            if (instanceId.equals(record.getInstanceId()) && record.getUserId() != null) {
                userIds.add(record.getUserId());
            }
        }
        return Collections.unmodifiableSet(userIds);
    }

    /** 获取会话信息（跨实例） */
    public WebSocketSessionInfo getSessionInfo(String sessionId) {
        return toInfo(CachesUtils.get(sessionKey(sessionId)));
    }

    /** 获取用户的所有会话信息（跨实例） */
    public List<WebSocketSessionInfo> getSessionInfosByUser(String userId) {
        List<WebSocketSessionInfo> result = new ArrayList<>();
        for (SessionRecord record : allRecords()) {
            if (eq(userId, record.getUserId())) {
                result.add(toInfo(record));
            }
        }
        return result;
    }

    /** 获取所有会话信息（跨实例，用于监控/管理） */
    public List<WebSocketSessionInfo> getAllSessionInfos() {
        List<WebSocketSessionInfo> result = new ArrayList<>();
        for (SessionRecord record : allRecords()) {
            result.add(toInfo(record));
        }
        return Collections.unmodifiableList(result);
    }

    /** 是否存在其它实例上的连接（决定是否要走共享消息信箱） */
    public boolean hasRemoteSessions() {
        for (SessionRecord record : allRecords()) {
            if (!instanceId.equals(record.getInstanceId())) {
                return true;
            }
        }
        return false;
    }

    // ==================== 共享消息信箱（CachesUtils，事件驱动） ====================

    /**
     * 把消息写入共享信箱。
     * <p>
     * 按「该用户当前所在的其它实例」各写一条（key 带目标实例 ID），多实例 / 多端登录都能
     * 各自取到；各实例只扫描自己前缀的 key，不需要抢占其它实例的数据，也没有后台轮询线程。
     * 单机（无远端实例）时不产生任何缓存写入。
     * </p>
     *
     * @param userId      目标用户
     * @param messageJson 已序列化的消息 JSON
     */
    public void enqueueMessage(String userId, String messageJson) {
        if (userId == null || messageJson == null) {
            return;
        }
        long now = System.currentTimeMillis();
        int seq = 0;
        for (String target : remoteInstanceIdsOf(userId)) {
            String key = MESSAGE_KEY_PREFIX + target + ":" + userId + ":"
                    + now + ":" + (seq++) + ":" + UUID.randomUUID().toString().replace("-", "");
            CachesUtils.set(key, messageJson, MESSAGE_TTL_SECONDS, TimeUnit.SECONDS);
            // 立起门闸：目标实例 drain 前只查这一个 key，无消息时不做 SCAN
            CachesUtils.set(flagKey(target, userId), Boolean.TRUE, MESSAGE_TTL_SECONDS, TimeUnit.SECONDS);
        }
    }

    /**
     * 按需取出本实例待投递给该用户的消息（连接建立 / 收到客户端消息时调用）。
     * <p>
     * 先查门闸 key：绝大多数调用（心跳等）没有消息，只花一次 GET 即返回，不做 SCAN；
     * 门闸立着才 SCAN 本实例前缀，逐键 delete 抢占。不启动后台扫描、不反复检查缓存存在性。
     * </p>
     */
    public List<String> drainMessages(String userId) {
        if (userId == null) {
            return Collections.emptyList();
        }
        String flag = flagKey(instanceId, userId);
        if (!CachesUtils.contains(flag)) {
            return Collections.emptyList();
        }
        // 先拆门闸再扫描：扫描期间新入箱的消息会重新立起门闸，不会被漏掉
        CachesUtils.delete(flag);
        String prefix = MESSAGE_KEY_PREFIX + instanceId + ":" + userId + ":";
        Collection<String> keys = CachesUtils.getKeys(prefix);
        if (keys == null || keys.isEmpty()) {
            return Collections.emptyList();
        }
        Map<String, String> values = CachesUtils.batchGet(keys);
        if (values == null || values.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> sorted = new ArrayList<>(values.keySet());
        Collections.sort(sorted);
        List<String> result = new ArrayList<>(sorted.size());
        for (String key : sorted) {
            if (CachesUtils.delete(key)) {
                result.add(values.get(key));
            }
        }
        return result;
    }

    /** 其它实例上的在线用户 ID（去重） */
    public Set<String> getRemoteOnlineUserIds() {
        return remoteUserIds(null);
    }

    /** 指定分组内、其它实例上的在线用户 ID（去重） */
    public Set<String> getRemoteOnlineUserIds(String group) {
        return remoteUserIds(group);
    }

    private Set<String> remoteUserIds(String group) {
        Set<String> userIds = new LinkedHashSet<>();
        for (SessionRecord record : allRecords()) {
            if (instanceId.equals(record.getInstanceId()) || record.getUserId() == null) {
                continue;
            }
            if (group != null && !eq(group, record.getGroup())) {
                continue;
            }
            userIds.add(record.getUserId());
        }
        return userIds;
    }

    private Set<String> remoteInstanceIdsOf(String userId) {
        Set<String> ids = new LinkedHashSet<>();
        for (SessionRecord record : allRecords()) {
            if (eq(userId, record.getUserId())
                    && record.getInstanceId() != null
                    && !instanceId.equals(record.getInstanceId())) {
                ids.add(record.getInstanceId());
            }
        }
        return ids;
    }

    // ==================== 统计（跨实例口径） ====================

    /** 在线会话总数 */
    public int getSessionCount() {
        return allRecords().size();
    }

    /** 在线用户数量（所有分组去重） */
    public int getOnlineUserCount() {
        return getAllOnlineUserIds().size();
    }

    /** 分组数量 */
    public int getGroupCount() {
        Set<String> groups = new LinkedHashSet<>();
        for (SessionRecord record : allRecords()) {
            groups.add(record.getGroup());
        }
        return groups.size();
    }

    // ==================== 内部方法 ====================

    private static String sessionKey(String sessionId) {
        return SESSION_KEY_PREFIX + sessionId;
    }

    /** 信箱门闸 key：目标实例 + 用户，与消息 key（inbox:实例:用户:时间戳…）不同前缀，不会混入 SCAN */
    private static String flagKey(String targetInstanceId, String userId) {
        return MESSAGE_FLAG_PREFIX + targetInstanceId + ":" + userId;
    }

    private static boolean eq(String a, String b) {
        return a == null ? b == null : a.equals(b);
    }

    private List<SessionRecord> allRecords() {
        // 访问即续约（带节流）：取代原来的定时续租线程，空闲实例由缓存 TTL 自动回收
        renewLocalLeasesOnDemand();
        long now = System.currentTimeMillis();
        if (now - snapshotAt < SNAPSHOT_MILLIS) {
            return snapshot;
        }
        List<SessionRecord> records = loadRecords();
        snapshot = records;
        snapshotAt = now;
        return records;
    }

    private void invalidateSnapshot() {
        snapshotAt = 0L;
    }

    private List<SessionRecord> loadRecords() {
        Collection<String> keys = CachesUtils.getKeys(SESSION_KEY_PREFIX);
        List<SessionRecord> records = new ArrayList<>();
        if (keys == null || keys.isEmpty()) {
            return records;
        }
        // 一次批量读（Redis multiGet / Caffeine 批量取），避免在线判断按连接数逐次打缓存
        Map<String, SessionRecord> values = CachesUtils.batchGet(keys);
        if (values == null) {
            return records;
        }
        for (SessionRecord record : values.values()) {
            if (record != null) {
                records.add(record);
            }
        }
        return records;
    }

    private Collection<WebSocketSession> localSessions(List<SessionRecord> records) {
        List<WebSocketSession> result = new ArrayList<>();
        for (SessionRecord record : records) {
            WebSocketSession session = sessions.get(record.getSessionId());
            if (session != null && session.isOpen()) {
                result.add(session);
            }
        }
        return result;
    }

    private static WebSocketSessionInfo toInfo(SessionRecord record) {
        if (record == null) {
            return null;
        }
        WebSocketSessionInfo info = WebSocketSessionInfo.of(
                record.getSessionId(), record.getGroup(), record.getUserId());
        info.setInstanceId(record.getInstanceId());
        info.setRemoteAddress(record.getRemoteAddress());
        info.setUri(record.getUri());
        info.setConnectTime(LocalDateTime.ofInstant(
                Instant.ofEpochMilli(record.getConnectTimeMillis()), ZoneId.systemDefault()));
        return info;
    }

    /**
     * 访问驱动的会话续约：由 {@link #allRecords()} 在每次在线状态查询时调用，按节流间隔
     * 批量刷新本实例仍 open 的连接对应的会话记录 TTL；已关闭的连接顺手注销。
     * 无后台线程、无轮询；实例宕机时无人续约，TTL 到期由缓存自动回收。
     */
    private void renewLocalLeasesOnDemand() {
        long now = System.currentTimeMillis();
        if (now - lastRenewAt < RENEW_THROTTLE_MILLIS) {
            return;
        }
        lastRenewAt = now;
        try {
            for (Map.Entry<String, WebSocketSession> entry : sessions.entrySet()) {
                String key = sessionKey(entry.getKey());
                if (!entry.getValue().isOpen()) {
                    sessions.remove(entry.getKey());
                    CachesUtils.delete(key);
                    continue;
                }
                SessionRecord record = CachesUtils.get(key);
                if (record != null) {
                    CachesUtils.set(key, record, SESSION_TTL_SECONDS, TimeUnit.SECONDS);
                }
            }
        } catch (Exception e) {
            log.warn("[WebSocket] 会话按需续约异常 | err={}", e.getMessage());
        }
    }

    /**
     * 容器关闭时注销本实例所有会话，避免其它实例在 TTL 窗口内仍认为用户在线。
     * 无调度器需要关闭。
     */
    @PreDestroy
    public void destroy() {
        for (String sessionId : new ArrayList<>(sessions.keySet())) {
            CachesUtils.delete(sessionKey(sessionId));
        }
        log.info("[WebSocket] 会话管理器已关闭, cleaned={}", sessions.size());
    }

    private String getRemoteAddress(WebSocketSession session) {
        try {
            InetSocketAddress address = (InetSocketAddress) session.getRemoteAddress();
            return address != null ? address.getAddress().getHostAddress() : null;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 共享缓存里的会话记录：只保留 String / long 字段，避免 Redis 的 Jackson 序列化
     * 处理 {@link LocalDateTime} 等类型，也便于跨版本兼容。
     */
    @Data
    @NoArgsConstructor
    public static class SessionRecord implements Serializable {

        private static final long serialVersionUID = 1L;

        private String sessionId;

        private String group;

        private String userId;

        private String instanceId;

        private String remoteAddress;

        private String uri;

        private long connectTimeMillis;
    }
}
