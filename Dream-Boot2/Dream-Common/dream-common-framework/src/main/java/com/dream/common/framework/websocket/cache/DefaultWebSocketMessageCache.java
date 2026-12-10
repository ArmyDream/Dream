package com.dream.common.framework.websocket.cache;

import com.alibaba.fastjson2.JSON;
import com.dream.common.framework.cache.CachesUtils;
import com.dream.common.framework.websocket.api.WebSocketMessageCache;
import com.dream.common.framework.websocket.model.WebSocketMessage;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 基于 {@link CachesUtils} 的默认消息缓存实现。
 * <p>
 * <b>一条消息一个 key</b>：早期实现把整个 {@code List<WebSocketMessage>} 存在一个 key 下，
 * 「读-改-写」在多个实例/线程并发给同一用户存消息时必然互相覆盖，加分布式短锁也只是把
 * 冲突后移，抢不到锁仍要降级。改成一消息一键后写入是一次 {@code set}，天然并发安全，
 * 不需要锁，也不需要读改写；读取按 key 前缀批量取回、按时间排序、截断到上限。
 * </p>
 * <ul>
 *   <li>value 只放 fastjson2 序列化后的字符串，不直接放 {@link WebSocketMessage} ——
 *       后者含 {@code LocalDateTime timestamp} 与 {@code Object extra}，Redis 侧默认的
 *       {@code GenericJackson2JsonRedisSerializer} 未注册 JavaTimeModule，直接序列化容易失败。</li>
 *   <li>默认过期时间 24 小时；key 前缀带 13 位毫秒时间戳，字典序即时间序，UUID 保证同毫秒不冲突。</li>
 *   <li>单用户最多返回 1000 条（读取时截断，超出部分由 TTL 自动回收）。</li>
 * </ul>
 *
 * <h2>缓存 Key 规则</h2>
 * <p>{@code ws:msg:<group>:<userId>:<timestamp>:<uuid>}</p>
 *
 * @author dream
 */
@Slf4j
public class DefaultWebSocketMessageCache implements WebSocketMessageCache {

    /** 缓存 Key 前缀 */
    private static final String KEY_PREFIX = "ws:msg:";

    /** 默认过期时间：24 小时（单位：秒） */
    private static final long EXPIRE_SECONDS = 86400L;

    /** 单用户最多返回的消息条数 */
    private static final int MAX_MESSAGES = 1000;

    @Override
    public void save(String group, String userId, WebSocketMessage message) {
        if (group == null || userId == null || message == null) {
            return;
        }
        String key = keyPrefix(group, userId)
                + System.currentTimeMillis() + ":"
                + UUID.randomUUID().toString().replace("-", "");
        CachesUtils.set(key, JSON.toJSONString(message), EXPIRE_SECONDS, TimeUnit.SECONDS);
    }

    @Override
    public List<WebSocketMessage> getMessages(String group, String userId) {
        if (group == null || userId == null) {
            return Collections.emptyList();
        }
        Collection<String> keys = CachesUtils.getKeys(keyPrefix(group, userId));
        if (keys == null || keys.isEmpty()) {
            return new ArrayList<>();
        }
        Map<String, String> values = CachesUtils.batchGet(keys);
        if (values == null || values.isEmpty()) {
            return new ArrayList<>();
        }
        List<String> sorted = new ArrayList<>(values.keySet());
        Collections.sort(sorted);
        int from = Math.max(0, sorted.size() - MAX_MESSAGES);
        List<WebSocketMessage> result = new ArrayList<>(sorted.size() - from);
        for (int i = from; i < sorted.size(); i++) {
            try {
                WebSocketMessage message = JSON.parseObject(values.get(sorted.get(i)), WebSocketMessage.class);
                if (message != null) {
                    result.add(message);
                }
            } catch (Exception e) {
                log.warn("[WebSocketMessageCache] 离线消息解析失败，跳过 | key={} | err={}",
                        sorted.get(i), e.getMessage());
            }
        }
        return result;
    }

    @Override
    public void removeMessages(String group, String userId) {
        if (group == null || userId == null) {
            return;
        }
        CachesUtils.deletePrefix(keyPrefix(group, userId));
    }

    @Override
    public int count(String group, String userId) {
        return getMessages(group, userId).size();
    }

    private static String keyPrefix(String group, String userId) {
        return KEY_PREFIX + group + ":" + userId + ":";
    }
}
