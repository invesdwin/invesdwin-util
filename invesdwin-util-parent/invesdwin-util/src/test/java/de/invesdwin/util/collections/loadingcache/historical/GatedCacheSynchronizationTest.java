package de.invesdwin.util.collections.loadingcache.historical;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.loadingcache.historical.key.internal.ANonRecursivePullingHistoricalCacheAdjustKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.key.internal.DelegateHistoricalCacheShiftKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.query.index.IndexedFDate;
import de.invesdwin.util.concurrent.lock.ILock;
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
    public void delegateShiftKeyMemoLocksFollowCacheThreadSafetyFlag() {
        final ThreadSafeHistoryFixture threadSafe = new ThreadSafeHistoryFixture();
        threadSafe.configureDelegate(new ThreadSafeHistoryFixture());
        final DelegateHistoricalCacheShiftKeyProvider<?> threadSafeProvider = shiftKeyProvider(threadSafe);
        Assertions.assertThat(prevMemoLock(threadSafeProvider).isDisabled()).isFalse();
        Assertions.assertThat(nextMemoLock(threadSafeProvider).isDisabled()).isFalse();
        Assertions.assertThat(threadSafe.previous(day(4))).isEqualTo(day(3));

        final NonThreadSafeHistoryFixture threadUnsafe = new NonThreadSafeHistoryFixture();
        threadUnsafe.configureDelegate(new ThreadSafeHistoryFixture());
        final DelegateHistoricalCacheShiftKeyProvider<?> threadUnsafeProvider = shiftKeyProvider(threadUnsafe);
        Assertions.assertThat(prevMemoLock(threadUnsafeProvider).isDisabled()).isTrue();
        Assertions.assertThat(nextMemoLock(threadUnsafeProvider).isDisabled()).isTrue();
        Assertions.assertThat(threadUnsafe.previous(day(4))).isEqualTo(day(3));
    }

    @Test
    public void iterableDelegateSnapshotLockFollowsCacheThreadSafetyFlag() {
        final ThreadSafeIterableFixture threadSafe = new ThreadSafeIterableFixture(timeline(4));
        Assertions.assertThat(latestSnapshotLock(threadSafe, day(2)).isDisabled()).isFalse();

        final NonThreadSafeIterableFixture threadUnsafe = new NonThreadSafeIterableFixture(timeline(4));
        Assertions.assertThat(latestSnapshotLock(threadUnsafe, day(2)).isDisabled()).isTrue();
    }

    private static ILock entryLock(final HistoryFixture cache, final int day) {
        final IHistoricalEntry<FDate> entry = IndexedHistoricalEntry.maybeExtractKey(cache.internalMethods, day(day),
                day(day + 10));
        return (ILock) Reflections.getFieldValue(entry, "lock");
    }

    private static ILock keyLock(final IndexedFDate key) {
        final AtomicReference<?> lockRef = (AtomicReference<?>) Reflections.getFieldValue(key, "lockRef");
        return (ILock) lockRef.get();
    }

    private static ILock adjustKeyLock(final HistoryFixture cache) {
        final ANonRecursivePullingHistoricalCacheAdjustKeyProvider adjustKeyProvider = new AdjustKeyFixture(cache);
        return (ILock) Reflections.getFieldValue(adjustKeyProvider, "highestAllowedKeyLock");
    }

    private static DelegateHistoricalCacheShiftKeyProvider<?> shiftKeyProvider(final HistoryFixture cache) {
        final Object shiftKeyProvider = Reflections.getFieldValue(cache, "shiftKeyProvider");
        Assertions.assertThat(shiftKeyProvider).isInstanceOf(DelegateHistoricalCacheShiftKeyProvider.class);
        return (DelegateHistoricalCacheShiftKeyProvider<?>) shiftKeyProvider;
    }

    private static ILock prevMemoLock(final DelegateHistoricalCacheShiftKeyProvider<?> provider) {
        return (ILock) Reflections.getFieldValue(provider, "prevKeyMemoLock");
    }

    private static ILock nextMemoLock(final DelegateHistoricalCacheShiftKeyProvider<?> provider) {
        return (ILock) Reflections.getFieldValue(provider, "nextKeyMemoLock");
    }

    private static ILock latestSnapshotLock(final IterableFixture fixture, final FDate key) {
        Assertions.assertThat(fixture.latest(key)).isNotNull();
        final AtomicReference<?> lockRef = (AtomicReference<?>) Reflections.getFieldValue(fixture,
                "delegateSnapshotLockRef");
        return (ILock) lockRef.get();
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

    private static class HistoryFixture extends AHistoricalCache<FDate> {

        void configureDelegate(final IHistoricalCache<FDate> delegate) {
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

    private static final class NonThreadSafeHistoryFixture extends HistoryFixture {
        @Override
        public boolean isThreadSafe() {
            return false;
        }
    }

    private static final class AdjustKeyFixture extends ANonRecursivePullingHistoricalCacheAdjustKeyProvider {
        AdjustKeyFixture(final AHistoricalCache<?> parent) {
            super(parent);
        }

        @Override
        protected FDate innerGetHighestAllowedKey() {
            return null;
        }
    }

    private static final class TimedEntry {
        private final FDate key;

        TimedEntry(final FDate key) {
            this.key = key;
        }
    }

    private static class IterableFixture extends AIterableGapHistoricalCache<TimedEntry> {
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
