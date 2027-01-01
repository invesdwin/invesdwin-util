package de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.list.Lists;
import de.invesdwin.util.collections.loadingcache.historical.generic.AGenericGapHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.IGenericHistoricalCacheInternalMethods;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDateBuilder;

//CHECKSTYLE:OFF
@NotThreadSafe
public class TrailingCacheOwnershipTest {
    //CHECKSTYLE:ON

    private static final long DAY_MILLIS = 24L * 60L * 60L * 1000L;
    private static final long BASE_MILLIS = FDateBuilder.newDate(2000, 1, 1).millisValue();

    @Test
    public void defaultFallbackPopulatesOnlyTrailingWindow() {
        final TrailingFixture fixture = new TrailingFixture();
        final List<FDate> actual = Lists.toListWithoutHasNext(fixture.query().getPreviousValues(day(5), 3));
        assertMatchesOracle(actual, 5, 3);
        assertDelegateWindowEmpty(fixture.core);
        Assertions.assertThat(fixture.core.cachedPreviousEntries).hasSize(3);
    }

    @Test
    public void middleFallbackUsesTrailingCacheAndKeepsDelegateEmpty() {
        final TrailingFixture fixture = new TrailingFixture();
        final List<FDate> seeded = Lists.toListWithoutHasNext(fixture.query().getPreviousValues(day(4), 3));
        assertMatchesOracle(seeded, 4, 3);
        assertDelegateWindowEmpty(fixture.core);
        final List<FDate> actual = Lists.toListWithoutHasNext(fixture.query().getPreviousValues(day(3), 4));
        assertMatchesOracle(actual, 3, 4);
        assertDelegateWindowEmpty(fixture.core);
        Assertions.assertThat(fixture.core.cachedPreviousEntries.size()).isGreaterThan(3);
    }

    @Test
    public void newerFallbackReplacesTrailingWindowAndKeepsDelegateEmpty() {
        final TrailingFixture fixture = new TrailingFixture();
        final List<FDate> seeded = Lists.toListWithoutHasNext(fixture.query().getPreviousValues(day(2), 2));
        assertMatchesOracle(seeded, 2, 2);
        assertDelegateWindowEmpty(fixture.core);
        final List<FDate> actual = Lists.toListWithoutHasNext(fixture.query().getPreviousValues(day(7), 3));
        assertMatchesOracle(actual, 7, 3);
        assertDelegateWindowEmpty(fixture.core);
        Assertions.assertThat(fixture.core.cachedPreviousEntries).hasSize(3);
    }

    @Test
    public void tooOldFallbackKeepsTrailingWindowAndDelegateEmpty() {
        final TrailingFixture fixture = new TrailingFixture();
        final List<FDate> seeded = Lists.toListWithoutHasNext(fixture.query().getPreviousValues(day(7), 2));
        assertMatchesOracle(seeded, 7, 2);
        assertDelegateWindowEmpty(fixture.core);
        final List<FDate> actual = Lists.toListWithoutHasNext(fixture.query().getPreviousValues(day(2), 2));
        assertMatchesOracle(actual, 2, 2);
        assertDelegateWindowEmpty(fixture.core);
        Assertions.assertThat(fixture.core.cachedPreviousEntries).hasSize(2);
        Assertions.assertThat(fixture.core.cachedPreviousEntries.get(0).getKey()).isEqualTo(day(6));
    }

    @Test
    public void injectedTrailingFailureReleasesActiveQueryStateForCrossThreadClear() throws InterruptedException {
        final TrailingFixture fixture = new TrailingFixture();
        fixture.core.armCompatibilityFailureOnce();
        try {
            Lists.toListWithoutHasNext(fixture.query().getPreviousValues(day(5), 4));
            Assertions.fail("injected trailing failure should escape the cached query");
        } catch (final IllegalStateException e) {
            Assertions.assertThat(e.getMessage()).isEqualTo("injected trailing failure");
        }
        Assertions.assertThat(fixture.core.getResetCount()).isZero();
        final Thread clearThread = new Thread(() -> fixture.core.clear(), "trailing-clear-after-failure");
        clearThread.start();
        clearThread.join(10_000L);
        Assertions.assertThat(clearThread.isAlive()).isFalse();
        Assertions.assertThat(fixture.core.getResetCount()).isEqualTo(1);
        final List<FDate> recovered = Lists.toListWithoutHasNext(fixture.query().getPreviousValues(day(5), 3));
        assertMatchesOracle(recovered, 5, 3);
        Assertions.assertThat(fixture.core.getResetCount()).isEqualTo(1);
    }

    private static void assertMatchesOracle(final List<FDate> actual, final int keyIndex, final int shift) {
        final int from = Integer.max(0, keyIndex - shift + 1);
        final List<FDate> expected = new ArrayList<>(timeline().subList(from, keyIndex + 1));
        Assertions.assertThat(actual).isEqualTo(expected);
    }

    private static void assertDelegateWindowEmpty(final TrailingGenericHistoricalCacheQueryCore<FDate> core) {
        final CachedGenericHistoricalCacheQueryCore<FDate> delegate = (CachedGenericHistoricalCacheQueryCore<FDate>) core
                .getDelegate();
        Assertions.assertThat(delegate.cachedPreviousEntries).isEmpty();
        Assertions.assertThat(delegate.cachedPreviousResult_shiftBackUnits).isNull();
        Assertions.assertThat(delegate.cachedPreviousResult_filteringDuplicates).isNull();
    }

    private static List<FDate> timeline() {
        final List<FDate> timeline = new ArrayList<>();
        for (int day = 0; day < 10; day++) {
            timeline.add(day(day));
        }
        return timeline;
    }

    private static FDate day(final int day) {
        return new FDate(BASE_MILLIS + day * DAY_MILLIS, 0);
    }

    private static class TrailingFixture extends AGenericGapHistoricalCache<FDate> {
        private final List<FDate> source = timeline();
        private TrailingProbeCore core;

        TrailingFixture() {
        }

        @Override
        protected IGenericHistoricalCacheQueryCore<FDate> newQueryCore() {
            final TrailingProbeCore newCore = new TrailingProbeCore(internalMethods);
            this.core = newCore;
            return newCore;
        }

        @Override
        protected Iterable<FDate> readAllValuesAscendingFrom(final FDate key) {
            final List<FDate> result = new ArrayList<>(source.size());
            for (final FDate date : source) {
                if (!date.isBeforeNotNullSafe(key)) {
                    result.add(date);
                }
            }
            return result;
        }

        @Override
        protected FDate readLatestValueFor(final FDate key) {
            FDate previous = null;
            for (final FDate date : source) {
                if (previous == null) {
                    previous = date;
                } else if (key.isAfterNotNullSafe(date)) {
                    previous = date;
                } else {
                    break;
                }
            }
            return previous;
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

    private static final class TrailingProbeCore extends TrailingGenericHistoricalCacheQueryCore<FDate> {
        private final AtomicInteger resetCount = new AtomicInteger();
        private boolean compatibilityFailureOnce;

        TrailingProbeCore(final IGenericHistoricalCacheInternalMethods<FDate> parent) {
            super(parent);
        }

        void armCompatibilityFailureOnce() {
            compatibilityFailureOnce = true;
        }

        int getResetCount() {
            return resetCount.intValue();
        }

        @Override
        protected boolean isQueryCacheCompatible(final IGenericHistoricalCacheQueryInternalMethods<FDate> query) {
            if (compatibilityFailureOnce) {
                compatibilityFailureOnce = false;
                throw new IllegalStateException("injected trailing failure");
            }
            return super.isQueryCacheCompatible(query);
        }

        @Override
        protected void resetForRetry() {
            resetCount.incrementAndGet();
            super.resetForRetry();
        }
    }
}
