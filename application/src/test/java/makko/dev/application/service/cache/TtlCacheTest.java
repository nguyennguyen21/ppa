package makko.dev.application.service.cache;

import makko.dev.application.support.ExamFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests cho {@link TtlCache} — cache doc in-memory dung cho actor va ket
 * qua tuong dong.
 *
 * <p>Du lieu test lay tu 10 bai C++ cua De 2 / De 3 (TH4): moi bai duoc cache
 * theo khoa {@code exam:<id>} de kiem tra hit/miss/TTL ma van dung noi dung
 * that cua de bai.</p>
 */
class TtlCacheTest {

    private TtlCache cache;

    @BeforeEach
    void setUp() {
        cache = new TtlCache();
    }

    @Test
    @DisplayName("Lan doc dau la miss, lan sau la hit va chi load 1 lan")
    void get_missThenHit_loadsOnce() {
        ExamFixture.Problem problem = ExamFixture.get("de02-c1");
        AtomicInteger loads = new AtomicInteger();

        String first = cache.get("exam:de02-c1", 60, counting(problem.code(), loads));
        String second = cache.get("exam:de02-c1", 60, counting(problem.code(), loads));

        assertThat(first).isEqualTo(problem.code());
        assertThat(second).isSameAs(first);
        assertThat(loads).hasValue(1);
        assertThat(cache.stats().misses()).isEqualTo(1);
        assertThat(cache.stats().hits()).isEqualTo(1);
        assertThat(cache.stats().loads()).isEqualTo(1);
        assertThat(cache.stats().size()).isEqualTo(1);
    }

    @Test
    @DisplayName("ttlSeconds <= 0 thi khong cache, moi lan deu goi loader")
    void get_ttlZero_neverCaches() {
        AtomicInteger loads = new AtomicInteger();
        Supplier<String> loader = counting(ExamFixture.get("de02-c2").code(), loads);

        cache.get("exam:de02-c2", 0, loader);
        cache.get("exam:de02-c2", 0, loader);

        assertThat(loads).hasValue(2);
        assertThat(cache.stats().size()).isZero();
    }

    @Test
    @DisplayName("Loader tra ve null thi khong ghi cache")
    void get_nullValue_notCached() {
        AtomicInteger loads = new AtomicInteger();

        String first = cache.get("exam:de03-c1", 60, () -> {
            loads.incrementAndGet();
            return null;
        });
        String second = cache.get("exam:de03-c1", 60, () -> {
            loads.incrementAndGet();
            return null;
        });

        assertThat(first).isNull();
        assertThat(second).isNull();
        assertThat(loads).hasValue(2);
        assertThat(cache.stats().size()).isZero();
    }

    @Test
    @DisplayName("Entry het TTL duoc tai lai thay vi tra gia tri cu")
    void get_expiredEntry_reloads() throws InterruptedException {
        ExamFixture.Problem problem = ExamFixture.get("de02-c3");
        cache.put("exam:de02-c3", "old-value", 1);

        Thread.sleep(1_100L);

        String reloaded = cache.get("exam:de02-c3", 60, () -> problem.code());

        assertThat(reloaded).isEqualTo(problem.code());
        assertThat(cache.stats().loads()).isEqualTo(1);
    }

    @Test
    @DisplayName("invalidate xoa dung mot khoa")
    void invalidate_removesOnlyThatKey() {
        AtomicInteger reloads = new AtomicInteger();
        cache.put("exam:de02-c4", "cached-has-cycle", 60);
        cache.put("exam:de02-c5", "cached-sort-stable", 60);

        cache.invalidate("exam:de02-c4");

        String hasCycle = cache.get("exam:de02-c4", 60, () -> {
            reloads.incrementAndGet();
            return ExamFixture.get("de02-c4").code();
        });
        String sortStable = cache.get("exam:de02-c5", 60, () -> {
            reloads.incrementAndGet();
            return "should-not-be-called";
        });

        assertThat(hasCycle).contains("bool hasCycle(Node* head)");
        assertThat(sortStable).isEqualTo("cached-sort-stable");
        assertThat(reloads).hasValue(1);
        assertThat(cache.stats().invalidations()).isEqualTo(1);
    }

    @Test
    @DisplayName("invalidatePrefix chi xoa cac khoa cung tien to")
    void invalidatePrefix_removesMatchingKeysOnly() {
        AtomicInteger loads = new AtomicInteger();
        cache.put("exam:DE_02:de02-c1", "de02-push", 60);
        cache.put("exam:DE_03:de03-c1", "de03-binary-search", 60);

        cache.invalidatePrefix("exam:DE_02:");

        String de02 = cache.get("exam:DE_02:de02-c1", 60, () -> {
            loads.incrementAndGet();
            return "de02-push-reloaded";
        });
        String de03 = cache.get("exam:DE_03:de03-c1", 60, () -> {
            loads.incrementAndGet();
            return "de03-should-not-be-called";
        });

        assertThat(de02).isEqualTo("de02-push-reloaded");
        assertThat(de03).isEqualTo("de03-binary-search");
        assertThat(loads).hasValue(1);
    }

    @Test
    @DisplayName("clear xoa toan bo entry")
    void clear_removesEverything() {
        cache.put("exam:DE_02:de02-c1", "push", 60);
        cache.put("exam:DE_03:de03-c5", "multi-level-queue", 60);

        cache.clear();

        assertThat(cache.stats().size()).isZero();
        assertThat(cache.stats().invalidations()).isEqualTo(1);
    }

    @Test
    @DisplayName("evictExpired chi xoa entry da het han")
    void evictExpired_removesOnlyExpired() throws InterruptedException {
        cache.put("exam:DE_02:de02-c1", "short-lived", 1);
        cache.put("exam:DE_03:de03-c1", "long-lived", 60);

        Thread.sleep(1_100L);
        cache.evictExpired();

        assertThat(cache.stats().size()).isEqualTo(1);
        assertThat(cache.get("exam:DE_03:de03-c1", 60, () -> "reloaded"))
                .isEqualTo("long-lived");
    }

    @Test
    @DisplayName("Nhieu thread doc cung khoa chi load mot lan")
    void get_concurrentSameKey_loadsOnce() throws Exception {
        ExamFixture.Problem problem = ExamFixture.get("de03-c3");
        AtomicInteger loads = new AtomicInteger();
        int threads = 8;

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<String>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    start.await(5, TimeUnit.SECONDS);
                    return cache.get("exam:DE_03:de03-c3", 60, () -> {
                        loads.incrementAndGet();
                        sleepQuietly(80L);
                        return problem.code();
                    });
                }));
            }

            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            for (Future<String> future : futures) {
                assertThat(future.get(10, TimeUnit.SECONDS)).isEqualTo(problem.code());
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(loads).hasValue(1);
        assertThat(cache.stats().loads()).isEqualTo(1);
        assertThat(cache.stats().hits()).isGreaterThanOrEqualTo(threads - 1);
    }

    @Test
    @DisplayName("hit rate duoc tinh dung sau 1 miss va 1 hit")
    void stats_hitRate() {
        cache.get("exam:DE_02:de02-c5", 60, () -> "first");
        cache.get("exam:DE_02:de02-c5", 60, () -> "second");

        TtlCache.Stats stats = cache.stats();

        assertThat(stats.hits()).isEqualTo(1);
        assertThat(stats.misses()).isEqualTo(1);
        assertThat(stats.hitRate()).isEqualTo(0.5);
    }

    @Test
    @DisplayName("Gia tri cache giu nguyen noi dung C++ cua ca 10 bai thi")
    void cache_preservesAllExamSources() {
        for (ExamFixture.Problem problem : ExamFixture.all()) {
            String key = "exam:" + problem.assignmentId() + ":" + problem.id();
            cache.put(key, problem.code(), 60);
        }

        for (ExamFixture.Problem problem : ExamFixture.all()) {
            String key = "exam:" + problem.assignmentId() + ":" + problem.id();
            String cached = cache.get(key, 60, () -> "unexpected-reload");
            assertThat(cached)
                    .as("cached source of %s", problem.id())
                    .isEqualTo(problem.code());
        }

        assertThat(cache.stats().size()).isEqualTo(10);
        assertThat(cache.get("exam:DE_02:de02-c1", 60, () -> "x"))
                .contains("void push(Stack* s, int x)");
        assertThat(cache.get("exam:DE_03:de03-c1", 60, () -> "x"))
                .contains("int binarySearch(int arr[], int l, int r, int x)");
    }

    private static Supplier<String> counting(String value, AtomicInteger loads) {
        return () -> {
            loads.incrementAndGet();
            return value;
        };
    }

    private static void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
