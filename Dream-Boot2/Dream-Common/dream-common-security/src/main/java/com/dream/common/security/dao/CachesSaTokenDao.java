package com.dream.common.security.dao;

import cn.dev33.satoken.dao.SaTokenDao;
import cn.dev33.satoken.dao.auto.SaTokenDaoByStringFollowObject;
import cn.dev33.satoken.util.SaFoxUtil;
import com.dream.common.framework.cache.CachesUtils;
import lombok.extern.slf4j.Slf4j;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.util.Base64;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 基于 {@link CachesUtils} 的 Sa-Token 会话存储。
 * <p>
 * Sa-Token 默认的 {@code SaTokenDaoDefaultImpl} 把「token → loginId」「SaSession」「踢人索引」
 * 全放在单 JVM 的 ConcurrentHashMap 里，多实例负载均衡时 A 实例签发的 token 在 B 实例不认，
 * 登出 / 踢人 / 会话属性也只在签发实例生效。本实现把这些状态统一交给 {@link CachesUtils}：
 * </p>
 * <ul>
 *   <li>单机：底层仍是 Caffeine，行为与默认 Dao 一致，无需 Redis；</li>
 *   <li>集群：把 {@code dream.cache.type} 切到 REDIS 并引入 Redis 依赖后，
 *       同一份会话数据即被所有实例共享，无需改动任何业务代码与 Sa-Token 配置。</li>
 * </ul>
 * <p>
 * <b>为什么做一层 JDK 序列化：</b>{@link CachesUtils} 的 Redis 实现用 Jackson JSON 序列化 value，
 * 而 {@code SaSession} / 权限集合等 Sa-Token 内部类型带接口字段、无默认构造，直接交给 JSON
 * 序列化容易在反序列化时丢类型。这里统一把「值 + 绝对过期时间」用 JDK 序列化成 byte[] 再 Base64
 * 成字符串，落到缓存里的永远是普通字符串 —— Caffeine 存对象引用、Redis 存 JSON 字符串都没问题，
 * 也让 TTL 查询（{@code getObjectTimeout}）不依赖底层是否提供 expire/getExpire 命令。
 * 数据来源是自身缓存、非外部输入，反序列化范围可控。
 * </p>
 *
 * @author dream
 */
@Slf4j
public class CachesSaTokenDao implements SaTokenDaoByStringFollowObject {

    /** 绝对过期时间取该值时表示永不过期 */
    private static final long NEVER_EXPIRE_AT = -1L;

    /**
     * 值为 null 时视为删除；timeout 会以绝对过期时间戳一并保存，供读取时兜底校验。
     */
    @Override
    public void setObject(String key, Object object, long timeout) {
        write(key, object, timeout);
    }

    /**
     * 只更新值、不改变原有过期时间（Sa-Token 要求 key 不存在时不做任何事）。
     */
    @Override
    public void updateObject(String key, Object object) {
        CacheEntry old = read(key);
        if (old == null) {
            return;
        }
        if (old.expireAt == NEVER_EXPIRE_AT) {
            write(key, object, SaTokenDao.NEVER_EXPIRE);
        } else {
            long remainSeconds = Math.max(1L, (old.expireAt - System.currentTimeMillis() + 999L) / 1000L);
            write(key, object, remainSeconds);
        }
    }

    @Override
    public Object getObject(String key) {
        CacheEntry entry = read(key);
        return entry == null ? null : entry.value;
    }

    @Override
    public <T> T getObject(String key, Class<T> classType) {
        Object value = getObject(key);
        return classType != null && classType.isInstance(value) ? classType.cast(value) : null;
    }

    @Override
    public void deleteObject(String key) {
        CachesUtils.delete(key);
    }

    /**
     * @return 剩余秒数；key 不存在返回 {@link SaTokenDao#NOT_VALUE_EXPIRE}，永不过期返回 {@link SaTokenDao#NEVER_EXPIRE}
     */
    @Override
    public long getObjectTimeout(String key) {
        CacheEntry entry = read(key);
        if (entry == null) {
            return SaTokenDao.NOT_VALUE_EXPIRE;
        }
        if (entry.expireAt == NEVER_EXPIRE_AT) {
            return SaTokenDao.NEVER_EXPIRE;
        }
        return Math.max(0L, (entry.expireAt - System.currentTimeMillis() + 999L) / 1000L);
    }

    @Override
    public void updateObjectTimeout(String key, long timeout) {
        CacheEntry entry = read(key);
        if (entry != null) {
            write(key, entry.value, timeout);
        }
    }

    /**
     * 会话检索（Sa-Token 踢人、在线 token 查询依赖）：按 prefix 直接取键，再交给官方工具按
     * keyword / 分页 / 排序过滤，语义与 {@code SaTokenDaoDefaultImpl} 完全一致。
     * <p>
     * 这里不能用 {@code getKeys("")}：Sa-Token 的踢人 / 注销接口会反复调用本方法，
     * 扫全库会把业务缓存、离线消息等一起扫出来，Redis 下尤其昂贵。
     * </p>
     */
    @Override
    public List<String> searchData(String prefix, String keyword, int start, int size, boolean sortType) {
        String keyPrefix = prefix == null ? "" : prefix;
        Collection<String> keys = CachesUtils.getKeys(keyPrefix);
        return SaFoxUtil.searchList(keys, keyPrefix, keyword, start, size, sortType);
    }

    // ==================== 内部：值 + TTL 的读写 ====================

    private void write(String key, Object value, long timeout) {
        if (key == null || key.isEmpty()) {
            return;
        }
        if (value == null) {
            CachesUtils.delete(key);
            return;
        }
        boolean never = timeout == SaTokenDao.NEVER_EXPIRE || timeout < 0;
        long expireAt = NEVER_EXPIRE_AT;
        if (!never) {
            long deltaMillis = timeout > Long.MAX_VALUE / 1000L ? Long.MAX_VALUE / 4 : timeout * 1000L;
            expireAt = System.currentTimeMillis() + deltaMillis;
            if (expireAt < 0) {
                expireAt = Long.MAX_VALUE / 2;
            }
        }
        String encoded = encode(new CacheEntry(value, expireAt));
        if (never) {
            CachesUtils.setNever(key, encoded);
        } else {
            CachesUtils.set(key, encoded, Math.max(1L, timeout), TimeUnit.SECONDS);
        }
    }

    private CacheEntry read(String key) {
        if (key == null || key.isEmpty()) {
            return null;
        }
        String encoded = CachesUtils.get(key);
        if (encoded == null) {
            return null;
        }
        CacheEntry entry = decode(encoded);
        if (entry == null) {
            CachesUtils.delete(key);
            return null;
        }
        // 底层 TTL 未及时清理时的兜底，避免已过期的会话被继续读取
        if (entry.expireAt != NEVER_EXPIRE_AT && entry.expireAt <= System.currentTimeMillis()) {
            CachesUtils.delete(key);
            return null;
        }
        return entry;
    }

    private static String encode(CacheEntry entry) {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ObjectOutputStream oos = new ObjectOutputStream(bos)) {
            oos.writeObject(entry);
        } catch (IOException e) {
            throw new IllegalStateException("Sa-Token 会话数据序列化失败", e);
        }
        return Base64.getEncoder().encodeToString(bos.toByteArray());
    }

    private static CacheEntry decode(String encoded) {
        try (ObjectInputStream ois = new ObjectInputStream(
                new ByteArrayInputStream(Base64.getDecoder().decode(encoded)))) {
            return (CacheEntry) ois.readObject();
        } catch (Exception e) {
            log.warn("[SaTokenDao] 会话数据反序列化失败，按缓存未命中处理 | err={}", e.getMessage());
            return null;
        }
    }

    /** 缓存条目：值 + 绝对过期时间（毫秒），-1 表示永久 */
    private static final class CacheEntry implements Serializable {

        private static final long serialVersionUID = 1L;

        private final Object value;

        private final long expireAt;

        private CacheEntry(Object value, long expireAt) {
            this.value = value;
            this.expireAt = expireAt;
        }
    }
}
