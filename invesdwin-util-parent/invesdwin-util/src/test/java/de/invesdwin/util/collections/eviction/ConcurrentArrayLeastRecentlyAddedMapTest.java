package de.invesdwin.util.collections.eviction;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.Collections;
import de.invesdwin.util.collections.loadingcache.ALoadingCache;
import de.invesdwin.util.collections.loadingcache.ILoadingCache;
import de.invesdwin.util.collections.loadingcache.map.EvictionMapLoadingCache;
import de.invesdwin.util.collections.loadingcache.map.SynchronizedEvictionMapLoadingCache;
import de.invesdwin.util.concurrent.lock.ILock;
import de.invesdwin.util.lang.reflection.Reflections;

@NotThreadSafe
public class ConcurrentArrayLeastRecentlyAddedMapTest {

    private static final int STRESS_MAXIMUM_SIZE = 64;
    private static final int STRESS_WRITERS = 8;
    private static final int OPERATIONS_PER_WRITER = 4096;
    private static final int STRESS_READERS = 2;

    @Test
    public void evictsInGroupsLikeUnsafeArrayMap() {
        final ConcurrentArrayLeastRecentlyAddedMap<String, Integer> map = new ConcurrentArrayLeastRecentlyAddedMap<>(3);
        for (int i = 1; i <= 6; i++) {
            map.put(String.valueOf(i), Integer.valueOf(i));
        }
        Assertions.assertThat(map).hasSize(6);
        map.put("7", Integer.valueOf(7));
        Assertions.assertThat(map).hasSize(3);
        Assertions.assertThat(map.containsKey("1")).isFalse();
        Assertions.assertThat(map.containsKey("2")).isFalse();
        Assertions.assertThat(map.containsKey("3")).isFalse();
        Assertions.assertThat(map.containsKey("4")).isFalse();
        Assertions.assertThat(map.containsKey("5")).isTrue();
        Assertions.assertThat(map.containsKey("6")).isTrue();
        Assertions.assertThat(map.containsKey("7")).isTrue();
    }

    @Test
    public void concurrentBackendRejectsNullKeysAndValues() {
        final ConcurrentArrayLeastRecentlyAddedMap<String, Integer> map = new ConcurrentArrayLeastRecentlyAddedMap<>(2);
        Assertions.assertThrows(NullPointerException.class, () -> map.put(null, Integer.valueOf(1)));
        Assertions.assertThrows(NullPointerException.class, () -> map.put("nullValue", null));
        Assertions.assertThrows(NullPointerException.class,
                () -> map.putIfAbsent(null, Integer.valueOf(1)));
        Assertions.assertThrows(NullPointerException.class, () -> map.putIfAbsent("nullValue", null));
    }

    @Test
    public void selectsConcurrentBackendByDirectHighConcurrencyDecision() {
        final IEvictionMap<String, Integer> safeMap = EvictionMode.LeastRecentlyAdded.newMap(4, true, true);
        Assertions.assertThat(safeMap).isInstanceOf(ConcurrentArrayLeastRecentlyAddedMap.class);
        Assertions.assertThat(safeMap.isThreadSafe()).isTrue();
        Assertions.assertThat((ILock) Reflections.getFieldValue(safeMap, "lock")).isNotNull();
        Assertions.assertThat(((ILock) Reflections.getFieldValue(safeMap, "lock")).isDisabled()).isFalse();

        final IEvictionMap<String, Integer> lowThreadSafeMap = EvictionMode.LeastRecentlyAdded.newMap(4, true, false);
        Assertions.assertThat(lowThreadSafeMap.getClass()).isEqualTo(ArrayLeastRecentlyAddedMap.class);
        Assertions.assertThat(lowThreadSafeMap.isThreadSafe()).isFalse();
        Assertions.assertThat(Reflections.findDeclaredField(lowThreadSafeMap.getClass(), "lock")).isNull();

        final IEvictionMap<String, Integer> unsafeMap = EvictionMode.LeastRecentlyAdded.newMap(4, false, false);
        Assertions.assertThat(unsafeMap.getClass()).isEqualTo(ArrayLeastRecentlyAddedMap.class);
        Assertions.assertThat(unsafeMap.isThreadSafe()).isFalse();

        final IEvictionMap<String, Integer> highWithoutThreadBound =
                EvictionMode.LeastRecentlyAdded.newMap(4, false, true);
        Assertions.assertThat(highWithoutThreadBound).isInstanceOf(ConcurrentArrayLeastRecentlyAddedMap.class);
        Assertions.assertThat(highWithoutThreadBound.isThreadSafe()).isTrue();

        final IEvictionMap<String, Integer> legacyMap = EvictionMode.LeastRecentlyAdded.newMap(4);
        Assertions.assertThat(legacyMap.getClass()).isEqualTo(ArrayLeastRecentlyAddedMap.class);
        Assertions.assertThat(legacyMap.isThreadSafe()).isFalse();
    }

    @Test
    public void loadingCacheUsesSynchronizedCompactBackingByDefault() {
        final ILoadingCache<?, ?> safeDelegate = loadedDelegate(true);
        Assertions.assertThat(safeDelegate).isInstanceOf(SynchronizedEvictionMapLoadingCache.class);
        final IEvictionMap<?, ?> safeBacking = loadedBackingMap(true);
        Assertions.assertThat(safeBacking.getClass()).isEqualTo(ArrayLeastRecentlyAddedMap.class);
        Assertions.assertThat(safeBacking.isThreadSafe()).isFalse();
        Assertions.assertThat(Reflections.findDeclaredField(safeBacking.getClass(), "lock")).isNull();

        final ILoadingCache<?, ?> unsafeDelegate = loadedDelegate(false);
        Assertions.assertThat(unsafeDelegate).isInstanceOf(EvictionMapLoadingCache.class);
        final IEvictionMap<?, ?> unsafeBacking = loadedBackingMap(false);
        Assertions.assertThat(unsafeBacking.getClass()).isEqualTo(ArrayLeastRecentlyAddedMap.class);
        Assertions.assertThat(unsafeBacking.isThreadSafe()).isFalse();
    }

    @Test
    public void writeAndManagementOperationsBlockOnLockWhileReadsRemainLockFree() throws Exception {
        final ConcurrentArrayLeastRecentlyAddedMap<String, Integer> map = new ConcurrentArrayLeastRecentlyAddedMap<>(4);
        map.put("existing", Integer.valueOf(1));
        final ILock lock = (ILock) Reflections.getFieldValue(map, "lock");
        Assertions.assertThat(lock.isDisabled()).isFalse();

        final CountDownLatch putStarted = new CountDownLatch(1);
        final CountDownLatch putDone = new CountDownLatch(1);
        final AtomicReference<Throwable> failure = new AtomicReference<>();
        lock.lock();
        final Thread writer = new Thread(() -> {
            putStarted.countDown();
            try {
                map.put("blocked", Integer.valueOf(2));
            } catch (final Throwable t) {
                failure.compareAndSet(null, t);
            } finally {
                putDone.countDown();
            }
        }, "concurrent-map-blocked-writer");
        writer.start();
        try {
            Assertions.checkTrue(putStarted.await(10L, TimeUnit.SECONDS), "writer never started");
            Assertions.checkTrue(!putDone.await(250L, TimeUnit.MILLISECONDS),
                    "put must block while the write lock is held");
            final AtomicReference<Integer> readValue = new AtomicReference<>();
            final CountDownLatch readDone = new CountDownLatch(1);
            final Thread reader = new Thread(() -> {
                readValue.set(map.get("existing"));
                readDone.countDown();
            }, "concurrent-map-lock-free-reader");
            reader.start();
            Assertions.checkTrue(readDone.await(10L, TimeUnit.SECONDS),
                    "read must complete without acquiring the write lock");
            Assertions.assertThat(readValue.get()).isEqualTo(1);
            reader.join(10L * 1000L);
        } finally {
            lock.unlock();
        }
        Assertions.checkTrue(putDone.await(10L, TimeUnit.SECONDS), "writer did not finish after unlock");
        writer.join(10L * 1000L);
        Assertions.assertThat(writer.isAlive()).isFalse();
        Assertions.assertThat(failure.get()).isNull();
        Assertions.assertThat(map.get("blocked")).isEqualTo(2);

        assertBlocksWhileLockHeld(lock, () -> map.putIfAbsent("absent", Integer.valueOf(3)), "putIfAbsent");
        assertBlocksWhileLockHeld(lock,
                () -> map.putAll(Collections.singletonMap("bulk", Integer.valueOf(4))), "putAll");
        assertBlocksWhileLockHeld(lock, () -> map.remove("blocked"), "remove");
        assertBlocksWhileLockHeld(lock, () -> map.setMaximumSize(8), "setMaximumSize");
        assertBlocksWhileLockHeld(lock, map::getMaximumSize, "getMaximumSize");
        map.put("bulk", Integer.valueOf(4));
        assertBlocksWhileLockHeld(lock, map::clear, "clear");
        Assertions.assertThat(map).isEmpty();
        assertBlocksWhileLockHeld(lock, () -> map.keySet().remove("absent"), "keySet.remove");
    }

    @Test
    public void concurrentReadersAndWritersPreserveEvictionBound() throws Exception {
        final String[] keys = new String[STRESS_WRITERS * OPERATIONS_PER_WRITER];
        for (int writer = 0; writer < STRESS_WRITERS; writer++) {
            final int offset = writer * OPERATIONS_PER_WRITER;
            for (int i = 0; i < OPERATIONS_PER_WRITER; i++) {
                keys[offset + i] = writer + "-" + i;
            }
        }
        final ConcurrentArrayLeastRecentlyAddedMap<String, Integer> map =
                new ConcurrentArrayLeastRecentlyAddedMap<>(STRESS_MAXIMUM_SIZE);
        final int threadCount = STRESS_WRITERS + STRESS_READERS;
        final CountDownLatch ready = new CountDownLatch(threadCount);
        final CountDownLatch start = new CountDownLatch(1);
        final CountDownLatch writersDone = new CountDownLatch(STRESS_WRITERS);
        final AtomicReference<Throwable> failure = new AtomicReference<>();
        final AtomicLong reads = new AtomicLong();
        final Thread[] workers = new Thread[threadCount];

        for (int writerIndex = 0; writerIndex < STRESS_WRITERS; writerIndex++) {
            final int index = writerIndex;
            workers[writerIndex] = new Thread(() -> {
                ready.countDown();
                try {
                    Assertions.checkTrue(start.await(10L, TimeUnit.SECONDS), "start latch never opened");
                    final int offset = index * OPERATIONS_PER_WRITER;
                    for (int i = 0; i < OPERATIONS_PER_WRITER; i++) {
                        map.put(keys[offset + i], Integer.valueOf(i));
                    }
                } catch (final Throwable t) {
                    failure.compareAndSet(null, t);
                } finally {
                    writersDone.countDown();
                }
            }, "concurrent-map-writer-" + index);
        }
        for (int readerIndex = 0; readerIndex < STRESS_READERS; readerIndex++) {
            final int index = STRESS_WRITERS + readerIndex;
            workers[index] = new Thread(() -> {
                ready.countDown();
                try {
                    Assertions.checkTrue(start.await(10L, TimeUnit.SECONDS), "start latch never opened");
                    int cursor = 0;
                    while (writersDone.getCount() > 0) {
                        map.get(keys[cursor]);
                        cursor = cursor + 79;
                        if (cursor >= keys.length) {
                            cursor -= keys.length;
                        }
                        reads.incrementAndGet();
                    }
                } catch (final Throwable t) {
                    failure.compareAndSet(null, t);
                }
            }, "concurrent-map-reader-" + index);
        }
        for (final Thread worker : workers) {
            worker.start();
        }
        Assertions.checkTrue(ready.await(10L, TimeUnit.SECONDS), "workers never became ready");
        start.countDown();
        for (final Thread worker : workers) {
            worker.join(10L * 1000L);
            Assertions.checkFalse(worker.isAlive(), "worker did not finish: " + worker.getName());
        }
        Assertions.assertThat(failure.get()).isNull();
        Assertions.checkTrue(reads.get() > 1_000L, "readers did not observe concurrent writes");
        Assertions.checkTrue(map.size() >= STRESS_MAXIMUM_SIZE,
                "concurrent writes should retain the configured working set, got " + map.size());
        Assertions.checkTrue(map.size() <= STRESS_MAXIMUM_SIZE * 2,
                "concurrent writes must respect the soft eviction bound, got " + map.size());
        Assertions.assertThat(map.keySet().size()).isEqualTo(map.size());
    }

    private static void assertBlocksWhileLockHeld(final ILock lock, final Runnable operation, final String label)
            throws Exception {
        final CountDownLatch started = new CountDownLatch(1);
        final CountDownLatch done = new CountDownLatch(1);
        final AtomicReference<Throwable> failure = new AtomicReference<>();
        final Thread worker = new Thread(() -> {
            started.countDown();
            try {
                operation.run();
            } catch (final Throwable t) {
                failure.compareAndSet(null, t);
            } finally {
                done.countDown();
            }
        }, "concurrent-map-locked-" + label);
        lock.lock();
        worker.start();
        try {
            Assertions.checkTrue(started.await(10L, TimeUnit.SECONDS), label + " worker never started");
            Assertions.checkTrue(!done.await(250L, TimeUnit.MILLISECONDS),
                    label + " must block while the write lock is held");
        } finally {
            lock.unlock();
        }
        Assertions.checkTrue(done.await(10L, TimeUnit.SECONDS), label + " did not finish after unlock");
        worker.join(10L * 1000L);
        Assertions.assertThat(worker.isAlive()).isFalse();
        Assertions.assertThat(failure.get()).isNull();
    }

    @SuppressWarnings("unchecked")
    private static IEvictionMap<?, ?> loadedBackingMap(final boolean threadSafe) {
        final Object delegate = loadedDelegate(threadSafe);
        return (IEvictionMap<?, ?>) Reflections.getFieldValue(delegate, "map");
    }

    private static ILoadingCache<?, ?> loadedDelegate(final boolean threadSafe) {
        final ALoadingCache<String, Integer> cache = new ALoadingCache<String, Integer>() {
            @Override
            protected Integer getInitialMaximumSize() {
                return 4;
            }

            @Override
            protected boolean isThreadSafe() {
                return threadSafe;
            }

            @Override
            protected EvictionMode getEvictionMode() {
                return EvictionMode.LeastRecentlyAdded;
            }

            @Override
            protected Integer loadValue(final String key) {
                return Integer.valueOf(1);
            }
        };
        cache.put("probe", Integer.valueOf(1));
        return (ILoadingCache<?, ?>) Reflections.getFieldValue(cache, "delegate");
    }

}
