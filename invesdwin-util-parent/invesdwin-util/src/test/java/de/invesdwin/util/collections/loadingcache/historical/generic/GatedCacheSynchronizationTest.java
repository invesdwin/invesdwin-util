package de.invesdwin.util.collections.loadingcache.historical.generic;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.eviction.ArrayLeastRecentlyAddedMap;
import de.invesdwin.util.collections.eviction.ConcurrentArrayLeastRecentlyAddedMap;
import de.invesdwin.util.collections.eviction.IEvictionMap;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.AdjustedFDate;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.internal.ANonRecursivePullingGenericHistoricalCacheAdjustKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.index.IndexedFDate;
import de.invesdwin.util.collections.loadingcache.map.ConcurrentMapLoadingCache;
import de.invesdwin.util.collections.loadingcache.map.EvictionMapLoadingCache;
import de.invesdwin.util.collections.loadingcache.map.NoCachingLoadingCache;
import de.invesdwin.util.collections.loadingcache.map.SynchronizedEvictionMapLoadingCache;
import de.invesdwin.util.concurrent.lock.ILock;
import de.invesdwin.util.concurrent.lock.IReentrantLock;
import de.invesdwin.util.lang.reflection.Reflections;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDateBuilder;

//CHECKSTYLE:OFF
@NotThreadSafe
public class GatedCacheSynchronizationTest {
    //CHECKSTYLE:ON

    private static final long DAY_MILLIS = 24L * 60L * 60L * 1000L;
    private static final long BASE_MILLIS = FDateBuilder.newDate(2000, 1, 1).millisValue();

    @Test
    public void indexedEntryAndKeyLocksFollowCacheThreadSafetyFlag() {
        final ThreadSafeHistoryFixture threadSafe = new ThreadSafeHistoryFixture();
        final NonThreadSafeHistoryFixture threadUnsafe = new NonThreadSafeHistoryFixture();

        final ILock threadSafeEntryLock = entryLock(threadSafe, 2);
        Assertions.assertThat(threadSafeEntryLock.isDisabled()).isFalse();
        final ILock threadUnsafeEntryLock = entryLock(threadUnsafe, 2);
        Assertions.assertThat(threadUnsafeEntryLock.isDisabled()).isTrue();

        final IndexedFDate threadSafeKey = IndexedFDate.maybeWrap(day(5), true);
        threadSafeKey.putQueryCoreIndex(threadSafe.internalMethods.getQueryCore(), 1, 2);
        Assertions.assertThat(keyLock(threadSafeKey).isDisabled()).isFalse();

        final IndexedFDate threadUnsafeKey = IndexedFDate.maybeWrap(day(6), false);
        threadUnsafeKey.putQueryCoreIndex(threadUnsafe.internalMethods.getQueryCore(), 1, 2);
        Assertions.assertThat(keyLock(threadUnsafeKey)).isNull();
    }

    @Test
    public void adjustKeyProviderLockFollowsCacheThreadSafetyFlag() {
        final ThreadSafeHistoryFixture threadSafe = new ThreadSafeHistoryFixture();
        final NonThreadSafeHistoryFixture threadUnsafe = new NonThreadSafeHistoryFixture();

        final ILock threadSafeLock = adjustKeyLock(threadSafe);
        Assertions.assertThat(threadSafeLock.isDisabled()).isFalse();
        final ILock threadUnsafeLock = adjustKeyLock(threadUnsafe);
        Assertions.assertThat(threadUnsafeLock.isDisabled()).isTrue();
    }

    @Test
    public void historicalValuesLoadingCacheBackendFollowsThreadSafetyAndHighConcurrencyOptions() {
        final ThreadSafeHistoryFixture threadSafe = new ThreadSafeHistoryFixture();
        Assertions.assertThat(threadSafe.isHighConcurrency()).isFalse();
        final Object synchronizedBackend = valuesLoadingBackend(threadSafe);
        Assertions.assertThat(synchronizedBackend).isInstanceOf(SynchronizedEvictionMapLoadingCache.class);
        final IEvictionMap<?, ?> threadSafeMap = valuesEvictionMap(threadSafe);
        Assertions.assertThat(threadSafeMap.getClass()).isEqualTo(ArrayLeastRecentlyAddedMap.class);
        Assertions.assertThat(threadSafeMap.isThreadSafe()).isFalse();
        Assertions.assertThat(Reflections.findDeclaredField(threadSafeMap.getClass(), "lock")).isNull();

        final HighConcurrencyHistoryFixture highConcurrency = new HighConcurrencyHistoryFixture();
        Assertions.assertThat(highConcurrency.isHighConcurrency()).isTrue();
        final Object concurrentBackend = valuesLoadingBackend(highConcurrency);
        Assertions.assertThat(concurrentBackend).isInstanceOf(EvictionMapLoadingCache.class);
        final IEvictionMap<?, ?> concurrentMap = valuesEvictionMap(highConcurrency);
        Assertions.assertThat(concurrentMap).isInstanceOf(ConcurrentArrayLeastRecentlyAddedMap.class);
        Assertions.assertThat(concurrentMap.isThreadSafe()).isTrue();
        Assertions.assertThat((ILock) Reflections.getFieldValue(concurrentMap, "lock")).isNotNull();
        Assertions.assertThat(((ILock) Reflections.getFieldValue(concurrentMap, "lock")).isDisabled()).isFalse();

        final HighConcurrencyThreadUnsafeHistoryFixture highThreadUnsafe =
                new HighConcurrencyThreadUnsafeHistoryFixture();
        Assertions.assertThat(highThreadUnsafe.isThreadSafe()).as("high concurrency must not require enabled locks").isFalse();
        Assertions.assertThat(highThreadUnsafe.isHighConcurrency()).isTrue();
        final Object directHighThreadUnsafeBackend = valuesLoadingBackend(highThreadUnsafe);
        Assertions.assertThat(directHighThreadUnsafeBackend).isInstanceOf(EvictionMapLoadingCache.class);
        final IEvictionMap<?, ?> directHighThreadUnsafeMap = valuesEvictionMap(highThreadUnsafe);
        Assertions.assertThat(directHighThreadUnsafeMap)
                .isInstanceOf(ConcurrentArrayLeastRecentlyAddedMap.class);
        Assertions.assertThat(directHighThreadUnsafeMap.isThreadSafe()).isTrue();

        final NonThreadSafeHistoryFixture threadUnsafe = new NonThreadSafeHistoryFixture();
        final Object unsafeBackend = valuesLoadingBackend(threadUnsafe);
        Assertions.assertThat(unsafeBackend).isInstanceOf(EvictionMapLoadingCache.class);
        final IEvictionMap<?, ?> threadUnsafeMap = valuesEvictionMap(threadUnsafe);
        Assertions.assertThat(threadUnsafeMap.getClass()).isEqualTo(ArrayLeastRecentlyAddedMap.class);
        Assertions.assertThat(threadUnsafeMap.isThreadSafe()).isFalse();
        Assertions.assertThat(Reflections.findDeclaredField(threadUnsafeMap.getClass(), "lock")).isNull();
    }

    @Test
    public void historicalHighConcurrencyUnlimitedAndDisabledHonorMaximumSizeSemantics() {
        final HighConcurrencyUnlimitedHistoryFixture unlimited = new HighConcurrencyUnlimitedHistoryFixture();
        Assertions.assertThat(unlimited.isHighConcurrency()).isTrue();
        Assertions.assertThat(unlimited.getMaximumSize()).isNull();
        Assertions.assertThat(valuesLoadingBackend(unlimited)).isInstanceOf(ConcurrentMapLoadingCache.class);

        final HighConcurrencyDisabledHistoryFixture disabled = new HighConcurrencyDisabledHistoryFixture();
        Assertions.assertThat(disabled.isHighConcurrency()).isTrue();
        Assertions.assertThat(disabled.getMaximumSize()).isEqualTo(AGenericHistoricalCache.DISABLED_MAXIMUM_SIZE);
        Assertions.assertThat(valuesLoadingBackend(disabled)).isInstanceOf(NoCachingLoadingCache.class);
    }

    @Test
    public void iterableDelegateSnapshotLockFollowsCacheThreadSafetyFlag() {
        final ThreadSafeIterableFixture threadSafe = new ThreadSafeIterableFixture(timeline(4));
        Assertions.assertThat(latestSnapshotLock(threadSafe, day(2)).isDisabled()).isFalse();

        final NonThreadSafeIterableFixture threadUnsafe = new NonThreadSafeIterableFixture(timeline(4));
        Assertions.assertThat(latestSnapshotLock(threadUnsafe, day(2)).isDisabled()).isTrue();
    }

    private static ILock entryLock(final HistoryFixture cache, final int day) {
        final IGenericHistoricalEntry<FDate> entry = IndexedGenericHistoricalEntry.maybeExtractKey(cache.internalMethods, day(day),
                day(day + 10));
        return (ILock) Reflections.getFieldValue(entry, "lock");
    }

    @Test
    public void indexedEntrySetValueBlocksOnEntryLock() throws InterruptedException {
        final ThreadSafeHistoryFixture threadSafe = new ThreadSafeHistoryFixture();
        final IndexedGenericHistoricalEntry<FDate> entry = new IndexedGenericHistoricalEntry<>(threadSafe.internalMethods, day(2));
        final ILock lock = (ILock) Reflections.getFieldValue(entry, "lock");
        Assertions.assertThat(lock.isDisabled()).isFalse();
        lock.lock();
        final CountDownLatch done = new CountDownLatch(1);
        final Thread setter = new Thread(() -> {
            entry.setValue(threadSafe.internalMethods, day(2), day(2));
            done.countDown();
        }, "indexed-entry-set-value");
        setter.start();
        try {
            Assertions.assertThat(done.await(100L, TimeUnit.MILLISECONDS))
                    .as("setValue must block while the entry lock is held")
                    .isFalse();
        } finally {
            lock.unlock();
        }
        Assertions.assertThat(done.await(10L, TimeUnit.SECONDS))
                .as("setValue must complete once the entry lock is released")
                .isTrue();
        setter.join();
        Assertions.assertThat(entry.getValueIfPresent()).isEqualTo(day(2));
    }

    @Test
    public void indexedEntryLazyLoadAndSetValueDoNotDeadlockAcrossCacheMonitor() throws Exception {
        final CountDownLatch loaderEntered = new CountDownLatch(1);
        final CountDownLatch setterFinished = new CountDownLatch(1);
        final BlockingLoadHistoryFixture fixture = new BlockingLoadHistoryFixture(loaderEntered, setterFinished);
        final IndexedGenericHistoricalEntry<FDate> entry = new IndexedGenericHistoricalEntry<>(fixture.internalMethods, day(2));
        final Object cacheMonitor = new Object();
        final AtomicReference<Throwable> failure = new AtomicReference<>();
        final CountDownLatch done = new CountDownLatch(2);

        final Thread loader = new Thread(() -> {
            try {
                entry.getValue();
            } catch (final Throwable t) {
                failure.compareAndSet(null, t);
            } finally {
                done.countDown();
            }
        }, "indexed-entry-deadlock-loader");
        final Thread setter = new Thread(() -> {
            try {
                Assertions.checkTrue(loaderEntered.await(10L, TimeUnit.SECONDS),
                        "the loader never entered its callback");
                synchronized (cacheMonitor) {
                    entry.setValue(fixture.internalMethods, day(2), day(3));
                    setterFinished.countDown();
                }
            } catch (final Throwable t) {
                failure.compareAndSet(null, t);
            } finally {
                done.countDown();
            }
        }, "indexed-entry-deadlock-setter");
        loader.setDaemon(true);
        setter.setDaemon(true);
        loader.start();
        setter.start();

        Assertions.checkTrue(done.await(10L, TimeUnit.SECONDS),
                "lazy loading and a setter holding the cache monitor must not deadlock each other");
        Assertions.assertThat(failure.get()).isNull();
        Assertions.assertThat(entry.getValueIfPresent())
                .as("the concurrent setter's value wins over the stale lazy-load candidate")
                .isEqualTo(day(3));
        loader.join(10L * 1000L);
        setter.join(10L * 1000L);
    }

    @Test
    public void adjustedFDateConstructionFollowsParentThreadSafetyFlag() throws Exception {
        final NonThreadSafeHistoryFixture threadUnsafe = new NonThreadSafeHistoryFixture();
        final AdjustKeyFixture provider = new AdjustKeyFixture(threadUnsafe);
        final IndexedFDate unsafeKey = IndexedFDate.maybeWrap(day(6), false);
        Assertions.assertThat(keyLock(unsafeKey)).isNull();
        final FDate adjustedKey = provider.newAlreadyAdjustedKey(unsafeKey);
        Assertions.assertThat(adjustedKey).isInstanceOf(AdjustedFDate.class);
        Assertions.assertThat(keyLock((IndexedFDate) adjustedKey))
                .as("thread-unsafe adjusted construction must stay lock-free")
                .isNull();
        Assertions.assertThat((ILock) Reflections.getFieldValue(unsafeKey, "lock"))
                .as("copying an unsafe key must not initialize its lock")
                .isNull();

        final ILock extensionLock = extensionLock();
        extensionLock.lock();
        final AtomicReference<FDate> created = new AtomicReference<>();
        final CountDownLatch done = new CountDownLatch(1);
        final Thread creator = new Thread(() -> {
            created.set(provider.newAlreadyAdjustedKey(day(7)));
            done.countDown();
        }, "adjusted-fdate-unsafe-creator");
        creator.start();
        try {
            Assertions.assertThat(done.await(100L, TimeUnit.MILLISECONDS))
                    .as("thread-unsafe raw-key adjusted creation must not acquire EXTENSION_LOCK")
                    .isTrue();
        } finally {
            extensionLock.unlock();
        }
        Assertions.assertThat(done.await(10L, TimeUnit.SECONDS)).isTrue();
        creator.join();
        Assertions.assertThat(keyLock((IndexedFDate) created.get())).isNull();
    }

    @Test
    public void adjustKeyPullCallbacksRunOutsideHighestAllowedKeyLock() throws Exception {
        final RecordingClearHistoryFixture cache = new RecordingClearHistoryFixture();
        final CallbackAdjustProvider provider = new CallbackAdjustProvider(cache);
        cache.setProvider(provider);
        provider.setBound(day(3));
        Assertions.assertThat(provider.registerHistoricalCache(cache)).isTrue();
        Assertions.assertThat(provider.getHighestAllowedKey(true)).isEqualTo(day(3));
        Assertions.assertThat(provider.getMaxCallbackLockHoldCount())
                .as("innerGetHighestAllowedKey must run without highestAllowedKeyLock")
                .isZero();
        Assertions.assertThat(cache.getClearLockHoldCount())
                .as("registered cache clear must run without highestAllowedKeyLock")
                .isZero();
        Assertions.assertThat(provider.adjustKey(day(10))).isEqualTo(day(3));
        Assertions.assertThat(provider.getMaxCallbackLockHoldCount())
                .as("adjustKey pull callback must also stay lock-free")
                .isZero();
    }

    @Test
    public void adjustKeyPullCallbackDoesNotBlockPeerHighestAllowedLookup() throws Exception {
        final ThreadSafeHistoryFixture cache = new ThreadSafeHistoryFixture();
        final CallbackAdjustProvider provider = new CallbackAdjustProvider(cache);
        provider.setBound(day(2));
        provider.armPeerCompletionBarrier();

        final Thread first = new Thread(() -> provider.getHighestAllowedKey(true), "adjust-pull-first");
        first.start();
        Assertions.assertThat(provider.getEntered().await(10L, TimeUnit.SECONDS)).isTrue();
        final Thread peer = new Thread(() -> {
            provider.getHighestAllowedKey(false);
            provider.getPeerDone().countDown();
        }, "adjust-pull-peer");
        peer.start();
        first.join(10L * 1000L);
        Assertions.assertThat(first.isAlive()).as("first pull must finish after its peer").isFalse();
        Assertions.assertThat(provider.isPeerCompleted())
                .as("concurrent getHighestAllowedKey(false) must finish while the first pull callback awaits")
                .isTrue();
        Assertions.assertThat(provider.getMaxCallbackLockHoldCount()).isZero();
        peer.join(10L * 1000L);
        Assertions.assertThat(provider.getInvocationCount()).isEqualTo(2);
    }

    private static ILock extensionLock() throws Exception {
        final Field field = Reflections.findDeclaredField(IndexedFDate.class, "EXTENSION_LOCK");
        Assertions.assertThat(field).isNotNull();
        field.setAccessible(true);
        return (ILock) field.get(null);
    }

    private static ILock keyLock(final IndexedFDate key) {
        return (ILock) Reflections.getFieldValue(key, "lock");
    }

    private static ILock adjustKeyLock(final HistoryFixture cache) {
        final ANonRecursivePullingGenericHistoricalCacheAdjustKeyProvider adjustKeyProvider = new AdjustKeyFixture(cache);
        return (ILock) Reflections.getFieldValue(adjustKeyProvider, "highestAllowedKeyLock");
    }

    private static ILock latestSnapshotLock(final IterableFixture fixture, final FDate key) {
        Assertions.assertThat(fixture.latest(key)).isNotNull();
        final AtomicReference<?> lockRef = (AtomicReference<?>) Reflections.getFieldValue(fixture,
                "delegateSnapshotLockRef");
        return (ILock) lockRef.get();
    }

    private static IEvictionMap<?, ?> valuesEvictionMap(final AGenericHistoricalCache<?> cache) {
        return (IEvictionMap<?, ?>) Reflections.getFieldValue(valuesLoadingBackend(cache), "map");
    }

    private static Object valuesLoadingBackend(final AGenericHistoricalCache<?> cache) {
        cache.getEntryIfPresentUnadjusted(day(2));
        final Object valuesMap = Reflections.getFieldValue(cache, "valuesMap");
        final Object loadingCache = Reflections.getFieldValue(valuesMap, "delegate");
        return Reflections.getFieldValue(loadingCache, "delegate");
    }

    private static FDate day(final int day) {
        return new FDate(BASE_MILLIS + day * DAY_MILLIS, 0);
    }

    private static List<TimedEntry> timeline(final int size) {
        final List<TimedEntry> entries = new ArrayList<>(size);
        for (int day = 0; day < size; day++) {
            entries.add(new TimedEntry(day(day)));
        }
        return entries;
    }

    private static class HistoryFixture extends AGenericHistoricalCache<FDate> {

        void configureDelegate(final IGenericHistoricalCache<FDate> delegate) {
            setShiftKeyDelegate(delegate, false);
        }

        FDate previous(final FDate key) {
            return calculatePreviousKey(key);
        }

        @Override
        protected IEvaluateGenericFDate<FDate> newLoadValue() {
            return pKey -> pKey.asFDate();
        }

        @Override
        protected FDate innerExtractKey(final FDate value) {
            return value;
        }

        @Override
        protected FDate innerCalculatePreviousKey(final FDate key) {
            return key.addDays(-1);
        }

        @Override
        protected FDate innerCalculateNextKey(final FDate key) {
            return key.addDays(1);
        }
    }

    private static final class ThreadSafeHistoryFixture extends HistoryFixture {
    }

    private static class HighConcurrencyHistoryFixture extends HistoryFixture {
        @Override
        public boolean isHighConcurrency() {
            return true;
        }
    }

    private static final class HighConcurrencyUnlimitedHistoryFixture extends HighConcurrencyHistoryFixture {
        @Override
        protected Integer getInitialMaximumSize() {
            return AGenericHistoricalCache.UNLIMITED_MAXIMUM_SIZE;
        }
    }

    private static final class HighConcurrencyDisabledHistoryFixture extends HighConcurrencyHistoryFixture {
        @Override
        protected Integer getInitialMaximumSize() {
            return AGenericHistoricalCache.DISABLED_MAXIMUM_SIZE;
        }
    }

    private static final class BlockingLoadHistoryFixture extends HistoryFixture {
        private final CountDownLatch loaderEntered;
        private final CountDownLatch setterFinished;

        BlockingLoadHistoryFixture(final CountDownLatch loaderEntered, final CountDownLatch setterFinished) {
            this.loaderEntered = loaderEntered;
            this.setterFinished = setterFinished;
        }

        @Override
        protected IEvaluateGenericFDate<FDate> newLoadValue() {
            return pKey -> {
                loaderEntered.countDown();
                try {
                    Assertions.checkTrue(setterFinished.await(10L, TimeUnit.SECONDS),
                            "the setter holding the cache monitor never finished");
                } catch (final InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException(e);
                }
                return pKey.asFDate();
            };
        }
    }

    private static final class HighConcurrencyThreadUnsafeHistoryFixture extends HighConcurrencyHistoryFixture {
        @Override
        public boolean isThreadSafe() {
            return false;
        }
    }

    private static final class NonThreadSafeHistoryFixture extends HistoryFixture {
        @Override
        public boolean isThreadSafe() {
            return false;
        }
    }

    private static final class AdjustKeyFixture extends ANonRecursivePullingGenericHistoricalCacheAdjustKeyProvider {
        AdjustKeyFixture(final AGenericHistoricalCache<?> parent) {
            super(parent);
        }

        @Override
        protected FDate innerGetHighestAllowedKey() {
            return null;
        }
    }

    private static final class CallbackAdjustProvider extends ANonRecursivePullingGenericHistoricalCacheAdjustKeyProvider {
        private FDate bound;
        private boolean blockFirst;
        private CountDownLatch entered;
        private CountDownLatch peerDone;
        private boolean peerCompleted;
        private final AtomicInteger invocations = new AtomicInteger();
        private final AtomicInteger maxCallbackLockHoldCount = new AtomicInteger();

        CallbackAdjustProvider(final AGenericHistoricalCache<?> parent) {
            super(parent);
        }

        void setBound(final FDate bound) {
            this.bound = bound;
        }

        void armPeerCompletionBarrier() {
            this.blockFirst = true;
            this.entered = new CountDownLatch(1);
            this.peerDone = new CountDownLatch(1);
        }

        CountDownLatch getEntered() {
            return entered;
        }

        CountDownLatch getPeerDone() {
            return peerDone;
        }

        boolean isPeerCompleted() {
            return peerCompleted;
        }

        int getInvocationCount() {
            return invocations.intValue();
        }

        int getMaxCallbackLockHoldCount() {
            return maxCallbackLockHoldCount.intValue();
        }

        int lockHoldCount() {
            final IReentrantLock lock = (IReentrantLock) Reflections.getFieldValue(this, "highestAllowedKeyLock");
            return lock.getHoldCount();
        }

        private void recordCallbackLockHoldCount() {
            maxCallbackLockHoldCount.accumulateAndGet(lockHoldCount(), Math::max);
        }

        @Override
        protected FDate innerGetHighestAllowedKey() {
            final int invocation = invocations.incrementAndGet();
            recordCallbackLockHoldCount();
            if (blockFirst && invocation == 1) {
                entered.countDown();
                try {
                    peerCompleted = peerDone.await(3L, TimeUnit.SECONDS);
                } catch (final InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            return bound;
        }
    }

    private static final class RecordingClearHistoryFixture extends HistoryFixture {
        private CallbackAdjustProvider provider;
        private int clearLockHoldCount = -1;

        void setProvider(final CallbackAdjustProvider provider) {
            this.provider = provider;
        }

        int getClearLockHoldCount() {
            return clearLockHoldCount;
        }

        @Override
        public void clear() {
            super.clear();
            clearLockHoldCount = provider.lockHoldCount();
        }
    }

    private static final class TimedEntry {
        private final FDate key;

        TimedEntry(final FDate key) {
            this.key = key;
        }
    }

    private static class IterableFixture extends AIterableGenericGapHistoricalCache<TimedEntry> {
        private final List<TimedEntry> entries;

        IterableFixture(final List<TimedEntry> entries) {
            this.entries = entries;
        }

        TimedEntry latest(final FDate key) {
            return readLatestValueFor(key);
        }

        @Override
        protected Iterable<TimedEntry> createDelegate() {
            return entries;
        }

        @Override
        protected FDate innerExtractKey(final TimedEntry value) {
            return value.key;
        }
    }

    private static final class ThreadSafeIterableFixture extends IterableFixture {
        ThreadSafeIterableFixture(final List<TimedEntry> entries) {
            super(entries);
        }
    }

    private static final class NonThreadSafeIterableFixture extends IterableFixture {
        NonThreadSafeIterableFixture(final List<TimedEntry> entries) {
            super(entries);
        }

        @Override
        public boolean isThreadSafe() {
            return false;
        }
    }
}
