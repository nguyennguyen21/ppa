package makko.dev.application.service.cache;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/**
 * Cache doc don gian trong bo nho (in-memory, TTL) dung cho cac endpoint doc
 * nong: danh sach/chi tiet actor va ket qua tuong dong cua assignment.
 *
 * <p>Muc tieu: giam so lan tinh toan/DB query cho cung mot du lieu duoc doc lap
 * lai trong thoi gian ngan. Cache KHONG xoa hay thay doi logic nghiep vu: khi
 * miss hoac het TTL, loader duoc goi y nguyen va ket qua duoc dua vao cache.</p>
 *
 * <p>Thiet ke:</p>
 * <ul>
 *   <li>Khoa la {@code String}, gia tri bat ky (thuong la DTO immutable).</li>
 *   <li>Moi khoa co TTL rieng (giay) truyen vao luc doc/ghi.</li>
 *   <li>Co khoa theo tung key de tranh nhieu request dong thoi cung loader
 *       nang (vi du tinh tuong dong) chay trung nhau.</li>
 *   <li>Don entry het han dinh ky bang {@code @Scheduled}.</li>
 * </ul>
 */
@Service
public class TtlCache {

    private static final Logger log = LoggerFactory.getLogger(TtlCache.class);

    /** Thoi gian don dep mac dinh (ms) cho entry het han. */
    private static final long CLEANUP_DELAY_MS = 60_000L;

    private final Map<String, Entry> store = new ConcurrentHashMap<>();
    private final Map<String, Object> locks = new ConcurrentHashMap<>();
    private final AtomicLong hits = new AtomicLong();
    private final AtomicLong misses = new AtomicLong();
    private final AtomicLong loads = new AtomicLong();
    private final AtomicLong invalidations = new AtomicLong();

    /**
     * Doc gia tri theo khoa; neu chua co hoac het han thi goi {@code loader},
     * luu lai voi TTL tuong ung roi tra ve.
     *
     * @param key        khoa cache
     * @param ttlSeconds thoi gian song cua entry (giay); {@code <= 0} = khong cache
     * @param loader     ham tai du lieu (khong duoc tra ve null neu muon cache)
     * @param <T>        kieu du lieu
     * @return gia tri cache hoac gia tri vua tai
     */
    @SuppressWarnings("unchecked")
    public <T> T get(String key, long ttlSeconds, Supplier<T> loader) {
        Entry current = store.get(key);
        if (current != null && !current.isExpired()) {
            hits.incrementAndGet();
            return (T) current.value;
        }

        // Khoa theo tung key: tranh 2 request dong thoi cung tai/dua vao cache.
        Object lock = locks.computeIfAbsent(key, ignored -> new Object());
        synchronized (lock) {
            current = store.get(key);
            if (current != null && !current.isExpired()) {
                hits.incrementAndGet();
                return (T) current.value;
            }

            misses.incrementAndGet();
            T value = loader.get();
            loads.incrementAndGet();
            if (value != null && ttlSeconds > 0) {
                store.put(key, new Entry(value, System.currentTimeMillis() + ttlSeconds * 1000L));
            }
            return value;
        }
    }

    /** Ghi/gia han mot gia tri vao cache. */
    public void put(String key, Object value, long ttlSeconds) {
        if (key == null || value == null || ttlSeconds <= 0) {
            return;
        }
        store.put(key, new Entry(value, System.currentTimeMillis() + ttlSeconds * 1000L));
    }

    /** Xoa mot khoa cu the. */
    public void invalidate(String key) {
        if (key == null) {
            return;
        }
        store.remove(key);
        invalidations.incrementAndGet();
    }

    /** Xoa tat ca khoa bat dau bang {@code prefix} (vi du {@code "actors:"}). */
    public void invalidatePrefix(String prefix) {
        if (prefix == null || prefix.isEmpty()) {
            return;
        }
        store.keySet().removeIf(key -> key.startsWith(prefix));
        locks.keySet().removeIf(key -> key.startsWith(prefix));
        invalidations.incrementAndGet();
        log.debug("Invalidated cache entries with prefix '{}'", prefix);
    }

    /** Xoa toan bo cache (dung khi can dong bo lai tu dau). */
    public void clear() {
        int size = store.size();
        store.clear();
        locks.clear();
        invalidations.incrementAndGet();
        log.info("Cleared {} cache entries", size);
    }

    /** So lieu thong ke de quan sat (hit rate, so lan tai...). */
    public Stats stats() {
        long h = hits.get();
        long m = misses.get();
        long total = h + m;
        double hitRate = total == 0 ? 0.0 : (double) h / total;
        return new Stats(store.size(), h, m, loads.get(), invalidations.get(), hitRate);
    }

    /**
     * Don cac entry da het han dinh ky de khong giu tham chieu den DTO cu.
     */
    @Scheduled(fixedDelay = CLEANUP_DELAY_MS)
    public void evictExpired() {
        int before = store.size();
        store.entrySet().removeIf(entry -> entry.getValue().isExpired());
        locks.keySet().removeIf(key -> !store.containsKey(key));
        int removed = before - store.size();
        if (removed > 0) {
            log.debug("Evicted {} expired cache entries", removed);
        }
    }

    private static final class Entry {
        private final Object value;
        private final long expiresAt;

        private Entry(Object value, long expiresAt) {
            this.value = value;
            this.expiresAt = expiresAt;
        }

        private boolean isExpired() {
            return System.currentTimeMillis() >= expiresAt;
        }
    }

    /** Snapshot thong ke cache. */
    public record Stats(long size, long hits, long misses, long loads, long invalidations, double hitRate) {
    }
}
