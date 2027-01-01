package de.invesdwin.util.collections.loadingcache.historical.generic;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.list.Lists;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQueryElementFilter;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.IGenericHistoricalCacheInternalMethods;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core.CachedGenericHistoricalCacheQueryCore;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core.IGenericHistoricalCacheQueryCore;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core.IGenericHistoricalCacheQueryInternalMethods;
import de.invesdwin.util.math.random.PseudoRandomGenerator;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDateBuilder;

//CHECKSTYLE:OFF
@NotThreadSafe
public class HistoricalCacheResetStressTest {
    //CHECKSTYLE:ON

    private static final int SOURCE_SIZE = 400;

    @Test
    public void fuzzSparseIrregular() {
        final List<FDate> rawSource = newSource();
        final List<FDate> uniqueSource = dedupSorted(rawSource);
        final AProbeCache[] caches = new AProbeCache[] { new ProbeDefault(rawSource), new ProbeTrailing(rawSource),
                new ProbeLowOne(rawSource), new ProbeLimited(rawSource), new ProbeUnlimited(rawSource) };
        for (int c = 0; c < caches.length; c++) {
            final AProbeCache cache = caches[c];
            final PseudoRandomGenerator random = new PseudoRandomGenerator(20261226L);
            final List<FDate> source = uniqueSource;
            for (int i = 0; i < 20000; i++) {
                final int sourceIndex = random.nextInt(0, source.size());
                final FDate base = source.get(sourceIndex);
                final FDate key = random.nextInt(0, 3) == 0 ? base.addMinutes(-17) : base.addHours(3);
                final int shift = random.nextInt(1, 12);
                final int op = random.nextInt(0, 7);
                final int floorIndex = floorIndex(source, key);
                if (floorIndex < 0) {
                    continue;
                }
                if (op == 0) {
                    final List<FDate> actual = Lists
                            .toListWithoutHasNext(cache.query().getPreviousValues(key, shift));
                    final List<FDate> expected = expectedPreviousValues(source, floorIndex, shift);
                    Assertions.assertThat(actual).as(cache.getClass().getSimpleName() + " values i=" + i + " key="
                            + key + " shift=" + shift).isEqualTo(expected);
                } else if (op == 1) {
                    final int steps = shift - 1;
                    final FDate actual = cache.query().getPreviousValue(key, steps);
                    final FDate expected = steps <= floorIndex ? source.get(floorIndex - steps) : source.get(0);
                    Assertions.assertThat(actual).as(cache.getClass().getSimpleName() + " value i=" + i + " steps="
                            + steps + " key=" + key).isEqualTo(expected);
                } else if (op == 2) {
                    final List<FDate> actual = Lists.toListWithoutHasNext(cache.query().getPreviousKeys(key, shift));
                    final List<FDate> expected = expectedPreviousValues(source, floorIndex, shift);
                    Assertions.assertThat(actual).as(cache.getClass().getSimpleName() + " keys i=" + i + " key="
                            + key + " shift=" + shift).isEqualTo(expected);
                } else if (op == 3) {
                    final List<IGenericHistoricalEntry<FDate>> entries = Lists
                            .toListWithoutHasNext(cache.query().getPreviousEntries(key, shift));
                    final List<FDate> actual = new ArrayList<>(entries.size());
                    for (final IGenericHistoricalEntry<FDate> entry : entries) {
                        actual.add(entry.getKey());
                    }
                    final List<FDate> expected = expectedPreviousValues(source, floorIndex, shift);
                    Assertions.assertThat(actual).as(cache.getClass().getSimpleName() + " entries i=" + i + " key="
                            + key + " shift=" + shift).isEqualTo(expected);
                } else if (op == 4) {
                    final int steps = shift - 1;
                    final FDate actual = cache.query().getPreviousKey(key, steps);
                    final FDate expected = steps <= floorIndex ? source.get(floorIndex - steps) : source.get(0);
                    Assertions.assertThat(actual).as(cache.getClass().getSimpleName() + " key i=" + i + " steps="
                            + steps + " key=" + key).isEqualTo(expected);
                } else if (op == 5) {
                    final FDate actual = cache.query().getValue(key);
                    Assertions.assertThat(actual).as(cache.getClass().getSimpleName() + " valueNow i=" + i + " key="
                            + key).isEqualTo(source.get(floorIndex));
                } else if (op == 6 && i % 619 == 0) {
                    cache.clear();
                }
            }
        }
    }

    @Test
    public void deterministicDecrementThenReturnToSeededKey() {
        final List<FDate> source = dedupSorted(newSource());
        final AProbeCache cache = new ProbeDefault(source);
        final List<FDate> seeded = Lists.toListWithoutHasNext(cache.query().getPreviousValues(source.get(5), 4));
        Assertions.assertThat(seeded)
                .isEqualTo(new ArrayList<>(source.subList(2, 6)));
        final List<FDate> decremented = Lists.toListWithoutHasNext(cache.query().getPreviousValues(source.get(4), 3));
        Assertions.assertThat(decremented)
                .isEqualTo(new ArrayList<>(source.subList(2, 5)));
        final List<FDate> actual = Lists.toListWithoutHasNext(cache.query().getPreviousValues(source.get(5), 3));
        final List<FDate> expected = new ArrayList<>(source.subList(3, 6));
        Assertions.assertThat(actual).as("seeded-key query after decrement").isEqualTo(expected);
    }

    //CHECKSTYLE:OFF
    @Test
    public void fuzzFutureFilterAndPut() {
        final List<FDate> rawSource = newSource();
        final List<FDate> source = dedupSorted(rawSource);
        final AProbeCache[] caches = new AProbeCache[] { new ProbeDefault(rawSource), new ProbeTrailing(rawSource),
                new ProbeLowOne(rawSource), new ProbeLimited(rawSource), new ProbeUnlimited(rawSource) };
        for (final AProbeCache cache : caches) {
            final PseudoRandomGenerator random = new PseudoRandomGenerator(20261226L);
            final List<FDate> filteredSource = filterSource(source, 3);
            for (int i = 0; i < 30000; i++) {
                final int sourceIndex = random.nextInt(1, source.size());
                final FDate base = source.get(sourceIndex);
                final FDate key = random.nextInt(0, 5) == 0 ? source.get(0).addDays(-2)
                        : random.nextInt(0, 3) == 0 ? base.addHours(3) : base;
                final int shift = random.nextInt(1, 12);
                final int mode = random.nextInt(0, 4);
                final IGenericHistoricalCacheQuery<FDate> query;
                if (mode == 0) {
                    query = cache.query();
                } else if (mode == 1) {
                    query = cache.query().setFutureEnabled();
                } else if (mode == 2) {
                    query = cache.query().setFutureNullEnabled();
                } else {
                    query = cache.query().setElementFilter(new IGenericHistoricalCacheQueryElementFilter<FDate>() {

                        @Override
                        public boolean isValid(final FDate valueKey, final FDate value) {
                            final long dayOffset = valueKey.millisValue() / 86400000L
                                    - source.get(0).millisValue() / 86400000L;
                            return (dayOffset % 3) != 0;
                        }
                    });
                }
                final List<FDate> oracleSource = mode == 3 ? filteredSource : source;
                final int floorIndex = floorIndex(oracleSource, key);
                final boolean keyBeforeFirst = mode != 3 && floorIndex(source, key) < 0;
                final String label = cache.getClass().getSimpleName() + " mode=" + mode + " i=" + i + " key=" + key
                        + " shift=" + shift;
                final int op = random.nextInt(0, 8);
                if (op == 0) {
                    if (keyBeforeFirst && mode == 0) {
                        try {
                            query.getPreviousValues(key, shift).iterator().close();
                            Assertions.fail(label + " expected future rejection");
                        } catch (final IllegalArgumentException e) {
                            //expected default query rejects a future value
                        }
                    } else if (keyBeforeFirst) {
                        final List<FDate> actual = Lists.toListWithoutHasNext(query.getPreviousValues(key, shift));
                        Assertions.assertThat(actual).as(label + " values").isEmpty();
                    } else if (floorIndex >= 0) {
                        final List<FDate> actual = Lists.toListWithoutHasNext(query.getPreviousValues(key, shift));
                        final List<FDate> expected = expectedPreviousValues(oracleSource, floorIndex, shift);
                        Assertions.assertThat(actual).as(label + " values").isEqualTo(expected);
                    } else if (mode == 3) {
                        final List<FDate> actual = Lists.toListWithoutHasNext(query.getPreviousValues(key, shift));
                        Assertions.assertThat(actual).as(label + " filtered values").isEmpty();
                    }
                } else if (op == 1) {
                    final int steps = shift - 1;
                    if (keyBeforeFirst && mode == 0) {
                        try {
                            query.getPreviousValue(key, steps);
                            Assertions.fail(label + " expected future rejection");
                        } catch (final IllegalArgumentException e) {
                            //expected
                        }
                    } else if (keyBeforeFirst) {
                        Assertions.assertThat(query.getPreviousValue(key, steps)).as(label + " value").isNull();
                    } else if (floorIndex >= 0) {
                        final FDate expected = steps <= floorIndex ? oracleSource.get(floorIndex - steps)
                                : oracleSource.get(0);
                        Assertions.assertThat(query.getPreviousValue(key, steps)).as(label + " value")
                                .isEqualTo(expected);
                    } else if (mode == 3) {
                        Assertions.assertThat(query.getPreviousValue(key, steps)).as(label + " filtered value")
                                .isNull();
                    }
                } else if (op == 2) {
                    if (keyBeforeFirst && mode == 0) {
                        try {
                            Lists.toListWithoutHasNext(query.getPreviousKeys(key, shift));
                            Assertions.fail(label + " expected future rejection");
                        } catch (final IllegalArgumentException e) {
                            //expected
                        }
                    } else if (keyBeforeFirst) {
                        final List<FDate> actual = Lists.toListWithoutHasNext(query.getPreviousKeys(key, shift));
                        Assertions.assertThat(actual).as(label + " keys").isEmpty();
                    } else if (floorIndex >= 0) {
                        final List<FDate> actual = Lists.toListWithoutHasNext(query.getPreviousKeys(key, shift));
                        final List<FDate> expected = expectedPreviousValues(oracleSource, floorIndex, shift);
                        Assertions.assertThat(actual).as(label + " keys").isEqualTo(expected);
                    }
                } else if (op == 3) {
                    final int steps = shift - 1;
                    if (keyBeforeFirst && mode == 0) {
                        try {
                            query.getPreviousKey(key, steps);
                            Assertions.fail(label + " expected future rejection");
                        } catch (final IllegalArgumentException e) {
                            //expected
                        }
                    } else if (keyBeforeFirst) {
                        Assertions.assertThat(query.getPreviousKey(key, steps)).as(label + " key").isEqualTo(key);
                    } else if (floorIndex >= 0) {
                        final FDate expected = steps <= floorIndex ? oracleSource.get(floorIndex - steps)
                                : oracleSource.get(0);
                        Assertions.assertThat(query.getPreviousKey(key, steps)).as(label + " key").isEqualTo(expected);
                    }
                } else if (op == 4) {
                    if (keyBeforeFirst) {
                        if (mode == 0) {
                            try {
                                Lists.toListWithoutHasNext(query.getPreviousEntries(key, shift));
                                Assertions.fail(label + " expected future rejection");
                            } catch (final IllegalArgumentException e) {
                                //expected
                            }
                        } else {
                            final List<IGenericHistoricalEntry<FDate>> actual = Lists
                                    .toListWithoutHasNext(query.getPreviousEntries(key, shift));
                            Assertions.assertThat(actual).as(label + " entries").isEmpty();
                        }
                    } else if (floorIndex >= 0) {
                        final List<IGenericHistoricalEntry<FDate>> entries = Lists
                                .toListWithoutHasNext(query.getPreviousEntries(key, shift));
                        final List<FDate> actual = new ArrayList<>(entries.size());
                        for (final IGenericHistoricalEntry<FDate> entry : entries) {
                            actual.add(entry.getKey());
                        }
                        final List<FDate> expected = expectedPreviousValues(oracleSource, floorIndex, shift);
                        Assertions.assertThat(actual).as(label + " entries").isEqualTo(expected);
                    }
                } else if (op == 5) {
                    if (keyBeforeFirst && mode == 0) {
                        try {
                            query.getValue(key);
                            Assertions.fail(label + " expected future rejection");
                        } catch (final IllegalArgumentException e) {
                            //expected
                        }
                    } else if (keyBeforeFirst && mode == 1) {
                        Assertions.assertThat(query.getValue(key)).as(label + " future value")
                                .isEqualTo(source.get(0));
                    } else if (keyBeforeFirst && mode == 2) {
                        Assertions.assertThat(query.getValue(key)).as(label + " null value").isNull();
                    } else if (floorIndex >= 0) {
                        Assertions.assertThat(query.getValue(key)).as(label + " value now")
                                .isEqualTo(oracleSource.get(floorIndex));
                    }
                } else if (op == 6) {
                    if (keyBeforeFirst && mode == 0) {
                        try {
                            query.getEntry(key);
                            Assertions.fail(label + " expected future rejection");
                        } catch (final IllegalArgumentException e) {
                            //expected
                        }
                    } else if (keyBeforeFirst && mode == 1) {
                        Assertions.assertThat(query.getEntry(key)).as(label + " future entry").isNotNull();
                        Assertions.assertThat(query.getEntry(key).getValue()).as(label + " future entry value")
                                .isEqualTo(source.get(0));
                    } else if (keyBeforeFirst && mode == 2) {
                        Assertions.assertThat(query.getEntry(key)).as(label + " null entry").isNull();
                    } else if (floorIndex >= 0) {
                        Assertions.assertThat(query.getEntry(key)).as(label + " entry").isNotNull();
                        Assertions.assertThat(query.getEntry(key).getKey()).as(label + " entry key")
                                .isEqualTo(oracleSource.get(floorIndex));
                    }
                } else if (op == 7) {
                    final int idx = random.nextInt(0, source.size() - 1);
                    cache.putPreviousKey(source.get(idx), source.get(idx + 1));
                    final FDate actual = cache.query().getPreviousValue(source.get(idx + 1), 0);
                    Assertions.assertThat(actual).as(label + " put value").isEqualTo(source.get(idx + 1));
                }
            }
        }
    }
    //CHECKSTYLE:ON

    @Test
    public void stalePreviousResultUpdateTriggersResetAndRecovery() {
        final List<FDate> source = dedupSorted(newSource());
        final CountingProbeCache cache = new CountingProbeCache(source);
        final List<FDate> seeded = Lists.toListWithoutHasNext(cache.query().getPreviousValues(source.get(5), 4));
        Assertions.assertThat(seeded).isEqualTo(new ArrayList<>(source.subList(2, 6)));
        cache.core().suppressCachedPreviousResultReset(true);
        final List<FDate> actual = Lists.toListWithoutHasNext(cache.query().getPreviousValues(source.get(5), 5));
        Assertions.assertThat(actual).isEqualTo(new ArrayList<>(source.subList(1, 6)));
        Assertions.assertThat(cache.core().getResetCount()).isEqualTo(1);
    }

    @Test
    public void mismatchedPreviousResultTailKeyTriggersResetAndRecovery() {
        final List<FDate> source = dedupSorted(newSource());
        final CountingProbeCache cache = new CountingProbeCache(source);
        final List<FDate> seeded = Lists.toListWithoutHasNext(cache.query().getPreviousValues(source.get(5), 4));
        Assertions.assertThat(seeded).isEqualTo(new ArrayList<>(source.subList(2, 6)));
        cache.core().corruptPreviousResultLastKey(source.get(0));
        final List<FDate> actual = Lists.toListWithoutHasNext(cache.query().getPreviousValues(source.get(5), 2));
        Assertions.assertThat(actual).isEqualTo(new ArrayList<>(source.subList(4, 6)));
        Assertions.assertThat(cache.core().getResetCount()).isEqualTo(1);
    }

    @Test
    public void invalidPrependBoundaryTriggersResetAndRecovery() {
        final List<FDate> source = dedupSorted(newSource());
        final CountingProbeCache cache = new CountingProbeCache(source);
        final List<FDate> seeded = Lists.toListWithoutHasNext(cache.query().getPreviousValues(source.get(5), 2));
        Assertions.assertThat(seeded).isEqualTo(new ArrayList<>(source.subList(4, 6)));
        cache.core().faultFirstCachedEntryKey(source.get(0));
        final List<FDate> actual = Lists.toListWithoutHasNext(cache.query().getPreviousValues(source.get(4), 4));
        Assertions.assertThat(actual).isEqualTo(new ArrayList<>(source.subList(1, 5)));
        Assertions.assertThat(cache.core().getResetCount()).isEqualTo(1);
    }

    @Test
    public void runtimeFailureReleasesActiveQueryLock() {
        final List<FDate> source = dedupSorted(newSource());
        final CountingProbeCache cache = new CountingProbeCache(source);
        cache.core().injectRuntimeFailureOnce();
        try {
            Lists.toListWithoutHasNext(cache.query().getPreviousValues(source.get(5), 4));
            Assertions.fail("injected runtime failure should escape the cached query");
        } catch (final IllegalStateException e) {
            Assertions.assertThat(e.getMessage()).isEqualTo("injected runtime failure");
        }
        cache.core().clear();
        Assertions.assertThat(cache.core().getResetCount()).isEqualTo(1);
    }

    private static List<FDate> filterSource(final List<FDate> source, final int modulus) {
        final List<FDate> filtered = new ArrayList<>();
        final long firstDay = source.get(0).millisValue() / 86400000L;
        for (final FDate date : source) {
            final long dayOffset = date.millisValue() / 86400000L - firstDay;
            if ((dayOffset % modulus) != 0) {
                filtered.add(date);
            }
        }
        return filtered;
    }

    private static List<FDate> newSource() {
        final List<FDate> list = new ArrayList<>();
        long millis = FDateBuilder.newDate(2000, 1, 1).millisValue();
        for (int i = 0; i < SOURCE_SIZE; i++) {
            final long stepDays = 1 + (i % 5) + (i % 11 == 0 ? 4 : 0);
            millis += stepDays * 24L * 60L * 60L * 1000L;
            final FDate date = new FDate(millis, 0);
            list.add(date);
            if (i % 29 == 0) {
                list.add(date);
            }
        }
        return list;
    }

    private static List<FDate> dedupSorted(final List<FDate> raw) {
        final List<FDate> sorted = new ArrayList<>(raw);
        sorted.sort(FDate.COMPARATOR);
        final List<FDate> unique = new ArrayList<>();
        FDate previous = null;
        for (final FDate date : sorted) {
            if (previous == null || !previous.equals(date)) {
                unique.add(date);
            }
            previous = date;
        }
        return unique;
    }

    private static int floorIndex(final List<FDate> source, final FDate key) {
        int result = -1;
        for (int i = 0; i < source.size(); i++) {
            if (!source.get(i).isAfterNotNullSafe(key)) {
                result = i;
            } else {
                break;
            }
        }
        return result;
    }

    private static List<FDate> expectedPreviousValues(final List<FDate> source, final int floorIndex, final int shift) {
        final int fromIndex = Integer.max(0, floorIndex - shift + 1);
        return new ArrayList<>(source.subList(fromIndex, floorIndex + 1));
    }

    private static class CountingProbeCache extends AProbeCache {

        private InspectableCore override;

        CountingProbeCache(final List<FDate> source) {
            super(source);
        }

        @Override
        protected IGenericHistoricalCacheQueryCore<FDate> newQueryCore() {
            return new CountingCore(internalMethods);
        }

        public InspectableCore core() {
            return override;
        }

        private final class CountingCore extends InspectableCore {
            CountingCore(final IGenericHistoricalCacheInternalMethods<FDate> parent) {
                super(parent);
                CountingProbeCache.this.override = this;
            }
        }
    }

    private static class InspectableCore extends CachedGenericHistoricalCacheQueryCore<FDate> {

        private final AtomicInteger resetCount = new AtomicInteger();
        private boolean suppressCachedPreviousResultReset;
        private boolean faultRuntimeExceptionOnce;
        private FDate faultFirstCachedEntryKey;

        InspectableCore(final IGenericHistoricalCacheInternalMethods<FDate> parent) {
            super(parent);
        }

        public void injectRuntimeFailureOnce() {
            faultRuntimeExceptionOnce = true;
        }

        @Override
        public List<IGenericHistoricalEntry<FDate>> getPreviousEntriesListUnlocked(
                final IGenericHistoricalCacheQueryInternalMethods<FDate> query, final FDate key, final int shiftBackUnits) {
            if (faultRuntimeExceptionOnce) {
                faultRuntimeExceptionOnce = false;
                throw new IllegalStateException("injected runtime failure");
            }
            return super.getPreviousEntriesListUnlocked(query, key, shiftBackUnits);
        }

        public void suppressCachedPreviousResultReset(final boolean suppress) {
            this.suppressCachedPreviousResultReset = suppress;
        }

        @Override
        protected void resetCachedPreviousResult() {
            if (!suppressCachedPreviousResultReset) {
                super.resetCachedPreviousResult();
            }
        }

        @Override
        protected void resetForRetry() {
            suppressCachedPreviousResultReset = false;
            faultRuntimeExceptionOnce = false;
            faultFirstCachedEntryKey = null;
            resetCount.incrementAndGet();
            super.resetForRetry();
        }

        public int getResetCount() {
            return resetCount.intValue();
        }

        public void faultFirstCachedEntryKey(final FDate key) {
            this.faultFirstCachedEntryKey = key;
        }

        @Override
        protected IGenericHistoricalEntry<FDate> getFirstCachedEntry() {
            final IGenericHistoricalEntry<FDate> first = super.getFirstCachedEntry();
            if (faultFirstCachedEntryKey == null) {
                return first;
            }
            return ImmutableGenericHistoricalEntry.of(faultFirstCachedEntryKey, first.getValue());
        }

        public void corruptPreviousResultLastKey(final FDate key) {
            final int last = cachedPreviousResult_filteringDuplicates.size() - 1;
            final IGenericHistoricalEntry<FDate> lastEntry = cachedPreviousResult_filteringDuplicates.get(last);
            cachedPreviousResult_filteringDuplicates.set(last, ImmutableGenericHistoricalEntry.of(key, lastEntry.getValue()));
        }
    }

    private abstract static class AProbeCache extends AGenericGapHistoricalCache<FDate> {

        protected final List<FDate> source;

        AProbeCache(final List<FDate> source) {
            this.source = source;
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

    private static class ProbeDefault extends AProbeCache {
        ProbeDefault(final List<FDate> source) {
            super(source);
        }
    }

    private static class ProbeTrailing extends AProbeCache {
        ProbeTrailing(final List<FDate> source) {
            super(source);
            enableTrailingQueryCore();
        }
    }

    private static class ProbeLowOne extends AProbeCache {
        ProbeLowOne(final List<FDate> source) {
            super(source);
            enableTrailingQueryCore();
        }

        @Override
        protected Integer getInitialMaximumSize() {
            return 1;
        }
    }

    private static class ProbeLimited extends AProbeCache {
        ProbeLimited(final List<FDate> source) {
            super(source);
            enableTrailingQueryCore();
        }

        @Override
        protected Integer getInitialMaximumSize() {
            return 4;
        }
    }

    private static class ProbeUnlimited extends AProbeCache {
        ProbeUnlimited(final List<FDate> source) {
            super(source);
            enableTrailingQueryCore();
        }

        @Override
        protected Integer getInitialMaximumSize() {
            return null;
        }
    }
}
