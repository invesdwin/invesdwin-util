package de.invesdwin.util.collections.loadingcache.historical.generic;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.IGenericHistoricalCacheInternalMethods;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core.CachedGenericHistoricalCacheQueryCore;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core.IGenericHistoricalCacheQueryCore;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core.IGenericHistoricalCacheQueryInternalMethods;
import de.invesdwin.util.lang.Objects;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDateBuilder;

//CHECKSTYLE:OFF
@NotThreadSafe
public class HistoricalCachePreviousScanTest {
    //CHECKSTYLE:ON

    private static final long DAY_MILLIS = 24L * 60L * 60L * 1000L;
    private static final long BASE_MILLIS = FDateBuilder.newDate(2000, 1, 1).millisValue();

    @Test
    public void sameValueBetweenStepsFromTheHeldPredecessor() {
        final ScanCache scan = new ScanCache(-1);
        final IGenericHistoricalEntry<ScanValue> entry = scan.query()
                .getPreviousEntryWithSameValueBetween(day(2), day(6), new ScanValue("diff"));
        assertSingleCandidateStep(scan, entry);
    }

    @Test
    public void differentValueBetweenStepsFromTheHeldPredecessor() {
        final ScanCache scan = new ScanCache(-1);
        final IGenericHistoricalEntry<ScanValue> entry = scan.query()
                .getPreviousEntryWithDifferentValueBetween(day(2), day(6), new ScanValue("same"));
        assertSingleCandidateStep(scan, entry);
    }

    @Test
    public void sameValueMaxStepsFromTheHeldPredecessor() {
        final ScanCache scan = new ScanCache(-1);
        final IGenericHistoricalEntry<ScanValue> entry = scan.query().getPreviousEntryWithSameValue(day(6), 3,
                new ScanValue("diff"));
        assertSingleCandidateStep(scan, entry);
    }

    @Test
    public void differentValueMaxStepsFromTheHeldPredecessor() {
        final ScanCache scan = new ScanCache(-1);
        final IGenericHistoricalEntry<ScanValue> entry = scan.query().getPreviousEntryWithDifferentValue(day(6), 3,
                new ScanValue("same"));
        assertSingleCandidateStep(scan, entry);
    }

    @Test
    public void nonDescendingPredecessorStillStopsTheScan() {
        final ScanCache scan = new ScanCache(5);
        Assertions.assertThat(scan.query().getPreviousEntryWithSameValueBetween(day(2), day(6), new ScanValue("diff")))
                .isNull();
        Assertions.assertThat(scan.query().getPreviousEntryWithSameValue(day(6), 3, new ScanValue("diff"))).isNull();
    }

    @Test
    public void futurePredecessorAssertionSemanticsStillApply() {
        final ScanCache rejecting = new ScanCache(-1, true);
        try {
            rejecting.query().getPreviousEntryWithSameValueBetween(day(2), day(6), new ScanValue("diff"));
            Assertions.fail("future predecessor should be rejected by the default assertion");
        } catch (final IllegalArgumentException e) {
            Assertions.assertThat(e.getMessage()).contains("Value key");
        }
        final ScanCache nulling = new ScanCache(-1, true);
        Assertions.assertThat(nulling.query().setFutureNullEnabled()
                .getPreviousEntryWithSameValueBetween(day(2), day(6), new ScanValue("diff"))).isNull();
    }

    private static void assertSingleCandidateStep(final ScanCache scan, final IGenericHistoricalEntry<ScanValue> entry) {
        Assertions.assertThat(entry).isNotNull();
        Assertions.assertThat(entry.getKey()).isEqualTo(day(3));
        Assertions.assertThat(entry.getValue().getCategory()).isEqualTo("diff");
        Assertions.assertThat(scan.core().shiftPositivePreviousEntryCalls).isZero();
        Assertions.assertThat(scan.valuesMapGetCalls).isEqualTo(4);
    }

    private static FDate day(final int day) {
        return new FDate(BASE_MILLIS + day * DAY_MILLIS, 0);
    }

    private static int dayIndex(final FDate key) {
        return (int) ((key.millisValue() - BASE_MILLIS) / DAY_MILLIS);
    }

    private static final class ScanValue {
        private final FDate key;
        private final String category;

        ScanValue(final String category) {
            this(null, category);
        }

        ScanValue(final FDate key, final String category) {
            this.key = key;
            this.category = category;
        }

        String getCategory() {
            return category;
        }

        @Override
        public boolean equals(final Object obj) {
            if (obj instanceof ScanValue) {
                final ScanValue cObj = (ScanValue) obj;
                return Objects.equals(category, cObj.category);
            }
            return false;
        }

        @Override
        public int hashCode() {
            return Objects.hashCode(category);
        }
    }

    private static class ScanCache extends AGenericHistoricalCache<ScanValue> {
        private final int duplicatePrevKeyDay;
        private final boolean futurePrevKeyAtBoundary;
        private CountingCore core;
        private int valuesMapGetCalls;

        ScanCache(final int duplicatePrevKeyDay) {
            this(duplicatePrevKeyDay, false);
        }

        ScanCache(final int duplicatePrevKeyDay, final boolean futurePrevKeyAtBoundary) {
            this.duplicatePrevKeyDay = duplicatePrevKeyDay;
            this.futurePrevKeyAtBoundary = futurePrevKeyAtBoundary;
        }

        @Override
        protected IGenericHistoricalCacheQueryCore<ScanValue> newQueryCore() {
            final CountingCore newCore = new CountingCore(internalMethods);
            this.core = newCore;
            return newCore;
        }

        @Override
        protected IGenericHistoricalValuesMap<ScanValue> newValuesMap() {
            return new CountingValuesMap();
        }

        CountingCore core() {
            return core;
        }

        @Override
        protected IEvaluateGenericFDate<ScanValue> newLoadValue() {
            return pKey -> {
                final FDate key = pKey.asFDate();
                if (key == null) {
                    return null;
                }
                final int dayIndex = dayIndex(key);
                if (dayIndex < 0 || dayIndex > 10) {
                    return null;
                }
                if (futurePrevKeyAtBoundary && dayIndex == 5) {
                    return new ScanValue(day(7), categoryForDay(dayIndex));
                }
                return new ScanValue(day(dayIndex), categoryForDay(dayIndex));
            };
        }

        @Override
        protected FDate innerExtractKey(final ScanValue value) {
            return value.key;
        }

        @Override
        protected FDate innerCalculatePreviousKey(final FDate key) {
            final int dayIndex = dayIndex(key);
            if (duplicatePrevKeyDay >= 0 && dayIndex == duplicatePrevKeyDay) {
                return key;
            }
            if (futurePrevKeyAtBoundary && dayIndex == 5) {
                return key;
            }
            return key.addDays(-1);
        }

        @Override
        protected FDate innerCalculateNextKey(final FDate key) {
            return key.addDays(1);
        }

        private static String categoryForDay(final int dayIndex) {
            if (dayIndex == 6 || dayIndex == 5 || dayIndex == 4) {
                return "same";
            }
            return "diff";
        }

        private final class CountingValuesMap extends ValuesMap {
            @Override
            public IGenericHistoricalEntry<ScanValue> get(final FDate key) {
                valuesMapGetCalls++;
                return super.get(key);
            }
        }

        private final class CountingCore extends CachedGenericHistoricalCacheQueryCore<ScanValue> {
            private int shiftPositivePreviousEntryCalls;

            CountingCore(final IGenericHistoricalCacheInternalMethods<ScanValue> parent) {
                super(parent);
            }

            @Override
            public IGenericHistoricalEntry<ScanValue> getPreviousEntry(final IGenericHistoricalCacheQueryInternalMethods<ScanValue> query,
                    final FDate key, final int shiftBackUnits) {
                if (shiftBackUnits > 0) {
                    shiftPositivePreviousEntryCalls++;
                }
                return super.getPreviousEntry(query, key, shiftBackUnits);
            }
        }
    }
}
