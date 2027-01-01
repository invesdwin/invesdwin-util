package de.invesdwin.util.collections.loadingcache.historical.generic;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.Arrays;
import de.invesdwin.util.collections.list.Lists;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.FilterDuplicateKeysList;
import de.invesdwin.util.collections.loadingcache.historical.refresh.HistoricalCacheRefreshManager;
import de.invesdwin.util.collections.loadingcache.historical.generic.interceptor.AGenericHistoricalCachePreviousKeysQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.generic.interceptor.IGenericHistoricalCachePreviousKeysQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.APushingGenericHistoricalCacheAdjustKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.internal.ANonRecursivePullingGenericHistoricalCacheAdjustKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.listener.IHistoricalCacheIncreaseMaximumSizeListener;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDateBuilder;

//CHECKSTYLE:OFF
@NotThreadSafe
public class HistoricalCacheLookupOptimizationTest {
    //CHECKSTYLE:ON

    @Test
    public void previousKeysInterceptorEmptyOptionalFallsBackToGenericQuery() {
        final List<FDate> timeline = timeline();
        final EmptyOptionalInterceptorCache cache = new EmptyOptionalInterceptorCache(timeline);
        final List<FDate> actual = Lists.toListWithoutHasNext(cache.query().getPreviousKeys(timeline.get(2), 2));
        Assertions.assertThat(actual).isEqualTo(timeline.subList(1, 3));
    }

    @Test
    public void registeringNullMaxListenerOnUnlimitedCacheDoesNotThrow() {
        final UnlimitedCache cache = new UnlimitedCache(timeline());
        final IHistoricalCacheIncreaseMaximumSizeListener listener = new IHistoricalCacheIncreaseMaximumSizeListener() {
            @Override
            public void increaseMaximumSize(final int maximumSize, final String reason) {}

            @Override
            public Integer getMaximumSize() {
                return null;
            }

            @Override
            public int getMaximumSizeLimit() {
                return AGenericHistoricalCache.DEFAULT_MAXIMUM_SIZE_LIMIT;
            }

            @Override
            public boolean isCachingEnabled() {
                return true;
            }
        };
        Assertions.assertThat(cache.registerIncreaseMaximumSizeListener(listener)).isTrue();
    }

    @Test
    public void removeRangeRemovesFromDetachedRootListOfDelegateList() {
        final List<FDate> dates = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            dates.add(FDateBuilder.newDate(2000, 1, 1).addDays(i));
        }
        final FilterDuplicateKeysList<FDate> delegateList = new FilterDuplicateKeysList<>(10);
        for (final FDate date : dates) {
            delegateList.add(ImmutableGenericHistoricalEntry.of(date, date));
        }
        Assertions.checkEquals(4, Lists.removeRange(delegateList, 2, 6));
        Assertions.assertThat(delegateList).hasSize(6);
        Assertions.assertThat(delegateList.get(2).getKey()).isEqualTo(dates.get(6));
        Assertions.assertThat(delegateList.get(5).getKey()).isEqualTo(dates.get(9));
    }

    @Test
    public void iterableKeyQueriesSkipNullEntriesAndValues() {
        final EmptyValueCache cache = new EmptyValueCache();
        final Iterable<FDate> keys = Arrays.asList(FDateBuilder.newDate(2000, 1, 1),
                FDateBuilder.newDate(2000, 1, 2), FDateBuilder.newDate(2000, 1, 3));
        final List<IGenericHistoricalEntry<FDate>> entries = Lists
                .toListWithoutHasNext(cache.query().setFutureNullEnabled().getEntries(keys));
        Assertions.assertThat(entries).isEmpty();
        final List<FDate> values = Lists.toListWithoutHasNext(cache.query().setFutureNullEnabled().getValues(keys));
        Assertions.assertThat(values).isEmpty();
    }

    @Test
    public void shrinkingPullKeepsMonotonicHighestAllowedBound() {
        final TimelineCache parent = new TimelineCache(timeline());
        final ShrinkingProvider provider = new ShrinkingProvider(parent);
        final FDate day2 = timeline().get(1);
        final FDate day3 = timeline().get(2);
        final FDate day4 = timeline().get(3);
        provider.setNextHighestAllowedKey(day3);
        Assertions.assertThat(provider.adjustKey(day4)).isEqualTo(day3);
        provider.setNextHighestAllowedKey(day2);
        Assertions.assertThat(provider.adjustKey(day4)).isEqualTo(day3);
        Assertions.assertThat(provider.getHighestAllowedKey(false)).isEqualTo(day3);
        Assertions.assertThat(provider.getPreviousHighestAllowedKey()).isNull();
    }

    @Test
    public void explicitNullLinksInvalidateMemoizedComputedLinks() {
        final TimelineCache cache = new TimelineCache(timeline());
        final IndexedGenericHistoricalEntry<FDate> beforeEntry = new IndexedGenericHistoricalEntry<>(cache.internalMethods,
                FDateBuilder.newDate(1999, 12, 30));
        Assertions.assertThat(beforeEntry.getPrevKey(cache.internalMethods)).isNull();
        Assertions.assertThat(cache.getPreviousKeyCalculationCount()).isEqualTo(1);
        Assertions.assertThat(beforeEntry.isPrevKeyComputed()).isFalse();
        beforeEntry.setPrevKey(cache.internalMethods, null);
        Assertions.assertThat(beforeEntry.isPrevKeyComputed())
                .as("explicit setPrevKey(null) must invalidate instead of caching the null")
                .isFalse();
        Assertions.assertThat(beforeEntry.getPrevKey(cache.internalMethods)).isNull();
        Assertions.assertThat(cache.getPreviousKeyCalculationCount()).isEqualTo(2);
        Assertions.assertThat(beforeEntry.isPrevKeyComputed()).isFalse();
        beforeEntry.setPrevKey(cache.internalMethods, timeline().get(timeline().size() - 1).addDays(3));
        Assertions.assertThat(beforeEntry.getMemoizedPrevKey()).isNull();
        Assertions.assertThat(beforeEntry.isPrevKeyComputed())
                .as("an invalid-order predecessor null must remain recomputable")
                .isFalse();

        final FDate tail = timeline().get(timeline().size() - 1);
        final IndexedGenericHistoricalEntry<FDate> afterEntry = new IndexedGenericHistoricalEntry<>(cache.internalMethods,
                tail.addDays(2));
        Assertions.assertThat(afterEntry.getNextKey(cache.internalMethods)).isNull();
        Assertions.assertThat(cache.getNextKeyCalculationCount()).isEqualTo(1);
        Assertions.assertThat(afterEntry.isNextKeyComputed()).isFalse();
        afterEntry.setNextKey(cache.internalMethods, null);
        Assertions.assertThat(afterEntry.isNextKeyComputed())
                .as("explicit setNextKey(null) must invalidate instead of caching the null")
                .isFalse();
        Assertions.assertThat(afterEntry.getNextKey(cache.internalMethods)).isNull();
        Assertions.assertThat(cache.getNextKeyCalculationCount()).isEqualTo(2);
        Assertions.assertThat(afterEntry.isNextKeyComputed()).isFalse();
        afterEntry.setNextKey(cache.internalMethods, timeline().get(0));
        Assertions.assertThat(afterEntry.getMemoizedNextKey()).isNull();
        Assertions.assertThat(afterEntry.isNextKeyComputed())
                .as("an invalid-order successor null must remain recomputable")
                .isFalse();
    }

    @Test
    public void setValueWithChangedKeyInvalidatesMemoizedLinks() {
        final TimelineCache cache = new TimelineCache(timeline());
        final IndexedGenericHistoricalEntry<FDate> entry = new IndexedGenericHistoricalEntry<>(cache.internalMethods,
                timeline().get(1));
        Assertions.assertThat(entry.getPrevKey(cache.internalMethods)).isNotNull();
        Assertions.assertThat(entry.getNextKey(cache.internalMethods)).isNotNull();
        Assertions.assertThat(entry.isPrevKeyComputed()).isTrue();
        Assertions.assertThat(entry.isNextKeyComputed()).isTrue();
        entry.setValue(cache.internalMethods, timeline().get(2), timeline().get(2));
        Assertions.assertThat(entry.isPrevKeyComputed()).as("key change discards previous link").isFalse();
        Assertions.assertThat(entry.isNextKeyComputed()).as("key change discards next link").isFalse();
        Assertions.assertThat(entry.getMemoizedPrevKey()).isNull();
        Assertions.assertThat(entry.getMemoizedNextKey()).isNull();
        Assertions.assertThat(entry.getValueIfPresent()).isEqualTo(timeline().get(2));
    }

    @Test
    public void boundaryGrowthRefreshesNullSuccessorWithoutDuplicateTail() {
        final List<FDate> timeline = timeline();
        final GrowableTimelineCache cache = new GrowableTimelineCache(timeline);
        final APushingGenericHistoricalCacheAdjustKeyProvider provider = new APushingGenericHistoricalCacheAdjustKeyProvider(
                cache) {
            @Override
            protected FDate getInitialHighestAllowedKey() {
                return null;
            }

            @Override
            protected boolean isPullingRecursive() {
                return false;
            }
        };
        cache.setAdjustKeyProvider(provider);
        provider.pushHighestAllowedKey(timeline.get(timeline.size() - 1));
        Assertions.assertThat(cache.query().getValue(timeline.get(timeline.size() - 1)))
                .isEqualTo(timeline.get(timeline.size() - 1));

        final FDate day5 = FDateBuilder.newDate(2000, 1, 5);
        final FDate day6 = FDateBuilder.newDate(2000, 1, 6);
        timeline.add(day5);
        timeline.add(day6);
        provider.pushHighestAllowedKey(day6);
        Assertions.assertThat(cache.query().getValue(day5))
                .as("the reloaded successor must be the newly pushed day, never the duplicated tail")
                .isEqualTo(day5);
        Assertions.assertThat(cache.query().getValue(day6)).isEqualTo(day6);
    }

    @Test
    public void computedNullBoundaryLinksRecomputeWhenTimelineGainsPredecessor() throws InterruptedException {
        final List<FDate> timeline = timeline();
        final TimelineCache cache = new TimelineCache(timeline);
        final IndexedGenericHistoricalEntry<FDate> beforeEntry = new IndexedGenericHistoricalEntry<>(cache.internalMethods,
                FDateBuilder.newDate(1999, 12, 30));
        Assertions.assertThat(beforeEntry.getPrevKey(cache.internalMethods)).isNull();
        Assertions.assertThat(cache.getPreviousKeyCalculationCount()).isEqualTo(1);
        Assertions.assertThat(beforeEntry.isPrevKeyComputed()).isFalse();

        final FDate addedPredecessor = FDateBuilder.newDate(1999, 12, 29);
        timeline.add(0, addedPredecessor);
        Thread.sleep(5L);
        HistoricalCacheRefreshManager.forceRefresh();
        Assertions.assertThat(beforeEntry.getPrevKey(cache.internalMethods))
                .as("an uncomputed-null link must refresh and see the added predecessor")
                .isEqualTo(addedPredecessor);
        Assertions.assertThat(cache.getPreviousKeyCalculationCount()).isEqualTo(2);
        Assertions.assertThat(beforeEntry.isPrevKeyComputed()).isTrue();

        cache.clear();
        Assertions.assertThat(beforeEntry.getPrevKey(cache.internalMethods))
                .as("clearing the owning cache keeps the external entry's computed predecessor link")
                .isEqualTo(addedPredecessor);
        final IndexedGenericHistoricalEntry<FDate> refreshedEntry = new IndexedGenericHistoricalEntry<>(cache.internalMethods,
                FDateBuilder.newDate(1999, 12, 30));
        Assertions.assertThat(refreshedEntry.getPrevKey(cache.internalMethods))
                .as("a rebuilt entry resolves the same added predecessor")
                .isEqualTo(addedPredecessor);
        Assertions.assertThat(cache.getPreviousKeyCalculationCount()).isEqualTo(3);
        Assertions.assertThat(refreshedEntry.isPrevKeyComputed()).isTrue();
    }

    @Test
    public void computedNullBoundaryLinksRecomputeWhileUnresolved() {
        final List<FDate> timeline = timeline();
        final TimelineCache cache = new TimelineCache(timeline);
        final IndexedGenericHistoricalEntry<FDate> beforeEntry = new IndexedGenericHistoricalEntry<>(cache.internalMethods,
                FDateBuilder.newDate(1999, 12, 30));
        Assertions.assertThat(beforeEntry.getPrevKey(cache.internalMethods)).isNull();
        Assertions.assertThat(beforeEntry.getPrevKey(cache.internalMethods)).isNull();
        Assertions.assertThat(cache.getPreviousKeyCalculationCount()).isEqualTo(2);
        Assertions.assertThat(beforeEntry.isPrevKeyComputed()).isFalse();
        final IndexedGenericHistoricalEntry<FDate> afterEntry = new IndexedGenericHistoricalEntry<>(cache.internalMethods,
                timeline.get(timeline.size() - 1).addDays(2));
        Assertions.assertThat(afterEntry.getNextKey(cache.internalMethods)).isNull();
        Assertions.assertThat(afterEntry.getNextKey(cache.internalMethods)).isNull();
        Assertions.assertThat(cache.getNextKeyCalculationCount()).isEqualTo(2);
        Assertions.assertThat(afterEntry.isNextKeyComputed()).isFalse();
        final FDate addedSuccessor = FDateBuilder.newDate(2000, 1, 7);
        timeline.add(addedSuccessor);
        Assertions.assertThat(afterEntry.getNextKey(cache.internalMethods))
                .as("an uncomputed-null successor must see a later-added successor")
                .isEqualTo(addedSuccessor);
        Assertions.assertThat(cache.getNextKeyCalculationCount()).isEqualTo(3);
        Assertions.assertThat(afterEntry.isNextKeyComputed()).isTrue();
    }

    private static List<FDate> timeline() {
        final List<FDate> timeline = new ArrayList<>();
        timeline.add(FDateBuilder.newDate(2000, 1, 1));
        timeline.add(FDateBuilder.newDate(2000, 1, 2));
        timeline.add(FDateBuilder.newDate(2000, 1, 3));
        timeline.add(FDateBuilder.newDate(2000, 1, 4));
        return timeline;
    }

    private static final class GrowableTimelineCache extends TimelineCache {
        GrowableTimelineCache(final List<FDate> timeline) {
            super(timeline);
        }
    }

    private static class TimelineCache extends AGenericGapHistoricalCache<FDate> {
        private final List<FDate> timeline;
        private int previousKeyCalculationCount;
        private int nextKeyCalculationCount;

        TimelineCache(final List<FDate> timeline) {
            this.timeline = timeline;
        }

        @Override
        protected Iterable<FDate> readAllValuesAscendingFrom(final FDate key) {
            final List<FDate> result = new ArrayList<>();
            for (final FDate date : timeline) {
                if (!date.isBeforeNotNullSafe(key)) {
                    result.add(date);
                }
            }
            return result;
        }

        @Override
        protected FDate readLatestValueFor(final FDate key) {
            FDate previous = null;
            for (final FDate date : timeline) {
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
            previousKeyCalculationCount++;
            if (key.isBeforeNotNullSafe(timeline.get(0))) {
                return null;
            }
            return key.addDays(-1);
        }

        @Override
        protected FDate innerCalculateNextKey(final FDate key) {
            nextKeyCalculationCount++;
            if (key.isAfterNotNullSafe(timeline.get(timeline.size() - 1))) {
                return null;
            }
            return key.addDays(1);
        }

        int getPreviousKeyCalculationCount() {
            return previousKeyCalculationCount;
        }

        int getNextKeyCalculationCount() {
            return nextKeyCalculationCount;
        }
    }

    private static class ShrinkingProvider extends ANonRecursivePullingGenericHistoricalCacheAdjustKeyProvider {
        private FDate nextHighestAllowedKey;

        ShrinkingProvider(final AGenericHistoricalCache<?> parent) {
            super(parent);
        }

        void setNextHighestAllowedKey(final FDate nextHighestAllowedKey) {
            this.nextHighestAllowedKey = nextHighestAllowedKey;
        }

        @Override
        protected FDate innerGetHighestAllowedKey() {
            return nextHighestAllowedKey;
        }
    }

    private static class EmptyOptionalInterceptorCache extends TimelineCache {
        EmptyOptionalInterceptorCache(final List<FDate> timeline) {
            super(timeline);
        }

        @Override
        protected IGenericHistoricalCachePreviousKeysQueryInterceptor newPreviousKeysQueryInterceptor() {
            return new AGenericHistoricalCachePreviousKeysQueryInterceptor(query()) {
                @Override
                public Optional<FDate> getPreviousKey(final FDate key, final int shiftBackUnits) {
                    return Optional.empty();
                }
            };
        }
    }

    private static class UnlimitedCache extends TimelineCache {
        UnlimitedCache(final List<FDate> timeline) {
            super(timeline);
        }

        @Override
        protected Integer getInitialMaximumSize() {
            return null;
        }
    }

    private static class EmptyValueCache extends AGenericHistoricalCache<FDate> {
        EmptyValueCache() {
            super();
        }

        @Override
        protected Integer getInitialMaximumSize() {
            return 0;
        }

        @Override
        protected IEvaluateGenericFDate<FDate> newLoadValue() {
            return pKey -> null;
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
}
