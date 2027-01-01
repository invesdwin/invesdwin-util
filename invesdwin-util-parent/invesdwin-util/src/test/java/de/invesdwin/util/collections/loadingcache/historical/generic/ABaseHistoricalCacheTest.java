package de.invesdwin.util.collections.loadingcache.historical.generic;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import javax.annotation.concurrent.NotThreadSafe;
import javax.annotation.concurrent.ThreadSafe;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.bean.tuple.Pair;
import de.invesdwin.util.collections.Collections;
import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.iterable.WrapperCloseableIterable;
import de.invesdwin.util.collections.iterable.buffer.BufferingIterator;
import de.invesdwin.util.collections.list.Lists;
import de.invesdwin.util.collections.loadingcache.historical.generic.interceptor.GenericHistoricalCacheRangeQueryInterceptorSupport;
import de.invesdwin.util.collections.loadingcache.historical.generic.interceptor.IGenericHistoricalCacheRangeQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.APullingGenericHistoricalCacheAdjustKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.APushingGenericHistoricalCacheAdjustKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.IGenericHistoricalCacheAdjustKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQuery;
import de.invesdwin.util.math.Integers;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.math.random.PseudoRandomGenerator;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDateBuilder;
import de.invesdwin.util.time.date.FDates;

// CHECKSTYLE:OFF
@ThreadSafe
public abstract class ABaseHistoricalCacheTest {
    //CHECKSTYLE:ON

    //marker object
    protected final List<FDate> entities;

    protected int countReadAllValuesAscendingFrom;
    protected int countReadNewestValueTo;
    protected int countInnerExtractKey;
    protected int countAdjustKey;
    protected boolean returnNullInReadNewestValueTo;
    protected boolean returnAllInReadAllValuesAscendingFrom;
    protected Integer returnMaxResults;
    protected final int testReturnMaxResultsValue = 2;
    protected final ATestGapHistoricalCache cache = newTestGapHistoricalCache();

    public ABaseHistoricalCacheTest() {
        this.entities = new ArrayList<FDate>();
        entities.add(FDateBuilder.newDate(1990, 1, 1));
        entities.add(FDateBuilder.newDate(1991, 1, 1));
        entities.add(FDateBuilder.newDate(1992, 1, 1));
        entities.add(FDateBuilder.newDate(1993, 1, 1));
        entities.add(FDateBuilder.newDate(1994, 1, 1));
        entities.add(FDateBuilder.newDate(1995, 1, 1));
    }

    protected abstract ATestGapHistoricalCache newTestGapHistoricalCache();

    /**
     * Makes the cache state explicit for every test method: the very first query that a JVM process runs against a
     * given cache class performs one more underlying read than every later query, and the junit discovery order used to
     * decide which of the tests pays for it - making exact read counter expectations dependent on that order. Warming
     * the concrete test's cache class with two in-range queries before the test method runs, and resetting the counters
     * to zero right after that warmup, keeps those exact expectations stable independent of method order and JVM
     * startup - also when a single method runs in isolation or inside the junit runner of an IDE. The nested cache
     * classes carry process-unique names on purpose: this first-query state is keyed by the cache class' simple name,
     * so warming it must not consume state other caches rely on.
     */
    @BeforeEach
    protected final void warmUpCacheSingletons() {
        final ATestGapHistoricalCache warmupCache = newTestGapHistoricalCache();
        warmupCache.query().getValue(entities.get(0));
        warmupCache.query().getValue(entities.get(1).addDays(1));
        countReadAllValuesAscendingFrom = 0;
        countReadNewestValueTo = 0;
        countInnerExtractKey = 0;
        countAdjustKey = 0;
    }

    @Test
    public final void testGetPreviousAndNextValue() {
        for (int i = 0; i < entities.size(); i++) {
            final FDate value = cache.query().getPreviousValue(entities.get(entities.size() - 1), i);
            final FDate expectedValue = entities.get(entities.size() - i - 1);
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }
        for (int i = 0; i < entities.size(); i++) {
            final FDate value = cache.query().getPreviousValue(FDates.MAX_DATE, i);
            final FDate expectedValue = entities.get(entities.size() - i - 1);
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }
        for (int i = 0; i < entities.size(); i++) {
            final FDate value = cache.query().setFutureEnabled().getPreviousValue(FDates.MIN_DATE, i);
            final FDate expectedValue = null; //filtering query removes the result because it is not a previous result
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }

        for (int i = 0; i < entities.size(); i++) {
            final FDate value = cache.query().setFutureEnabled().getNextValue(entities.get(0), i);
            final FDate expectedValue = entities.get(i);
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }
        for (int i = 0; i < entities.size(); i++) {
            final FDate value = cache.query().setFutureEnabled().getNextValue(FDates.MIN_DATE, i);
            final FDate expectedValue = entities.get(i);
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }
        for (int i = 0; i < entities.size(); i++) {
            final FDate value = cache.query().setFutureEnabled().getNextValue(FDates.MAX_DATE, i);
            final FDate expectedValue = null; //filtering query removes the result because it is not a previous result
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }
    }

    @Test
    public final void testGetPreviousAndNextValues() {
        for (int i = 1; i < entities.size(); i++) {
            final List<FDate> value = Lists
                    .toListWithoutHasNext(cache.query().getPreviousValues(entities.get(entities.size() - 1), i));
            final List<FDate> expectedValue = entities.subList(entities.size() - i, entities.size());
            Assertions.checkEquals(expectedValue.size(), i);
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }
        for (int i = 1; i < entities.size(); i++) {
            final List<FDate> value = Lists.toListWithoutHasNext(cache.query().getPreviousValues(FDates.MAX_DATE, i));
            final List<FDate> expectedValue = entities.subList(entities.size() - i, entities.size());
            Assertions.checkEquals(expectedValue.size(), i);
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }
        for (int i = 1; i < entities.size(); i++) {
            final List<FDate> value = Lists
                    .toListWithoutHasNext(cache.query().setFutureEnabled().getPreviousValues(FDates.MIN_DATE, i));
            final List<FDate> expectedValue = Collections.emptyList(); //filtering query removes the result because it is not a previous result
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }

        for (int i = 1; i < entities.size(); i++) {
            final List<FDate> value = Lists
                    .toListWithoutHasNext(cache.query().setFutureEnabled().getNextValues(entities.get(0), i));
            final List<FDate> expectedValue = entities.subList(0, i);
            Assertions.checkEquals(expectedValue.size(), i);
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }
        for (int i = 1; i < entities.size(); i++) {
            final List<FDate> value = Lists
                    .toListWithoutHasNext(cache.query().setFutureEnabled().getNextValues(FDates.MIN_DATE, i));
            final List<FDate> expectedValue = entities.subList(0, i);
            Assertions.checkEquals(expectedValue.size(), i);
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }
        for (int i = 1; i < entities.size(); i++) {
            final List<FDate> value = Lists
                    .toListWithoutHasNext(cache.query().setFutureEnabled().getNextValues(FDates.MAX_DATE, i));
            final List<FDate> expectedValue = Collections.emptyList(); //filtering query removes the result because it is not a previous result
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }
    }

    @Test
    public final void testGetPreviousAndNextKeys() {
        for (int i = 1; i < entities.size(); i++) {
            final List<FDate> value = Lists
                    .toListWithoutHasNext(cache.query().getPreviousKeys(entities.get(entities.size() - 1), i));
            final List<FDate> expectedValue = entities.subList(entities.size() - i, entities.size());
            Assertions.checkEquals(expectedValue.size(), i);
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }
        for (int i = 1; i < entities.size(); i++) {
            final List<FDate> value = Lists.toListWithoutHasNext(cache.query().getPreviousKeys(FDates.MAX_DATE, i));
            final List<FDate> expectedValue = entities.subList(entities.size() - i, entities.size());
            Assertions.checkEquals(expectedValue.size(), i);
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }
        for (int i = 1; i < entities.size(); i++) {
            final List<FDate> value = Lists
                    .toListWithoutHasNext(cache.query().setFutureEnabled().getPreviousKeys(FDates.MIN_DATE, i));
            final List<FDate> expectedValue = Collections.emptyList(); //filtering query removes the result because it is not a previous result
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }

        for (int i = 1; i < entities.size(); i++) {
            final List<FDate> value = Lists
                    .toListWithoutHasNext(cache.query().setFutureEnabled().getNextKeys(entities.get(0), i));
            final List<FDate> expectedValue = entities.subList(0, i);
            Assertions.checkEquals(expectedValue.size(), i);
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }
        for (int i = 1; i < entities.size(); i++) {
            final List<FDate> value = Lists
                    .toListWithoutHasNext(cache.query().setFutureEnabled().getNextKeys(FDates.MIN_DATE, i));
            final List<FDate> expectedValue = entities.subList(0, i);
            Assertions.checkEquals(expectedValue.size(), i);
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }
        for (int i = 1; i < entities.size(); i++) {
            final List<FDate> value = Lists
                    .toListWithoutHasNext(cache.query().setFutureEnabled().getNextKeys(FDates.MAX_DATE, i));
            final List<FDate> expectedValue = Collections.emptyList(); //filtering query removes the result because it is not a previous result
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }
    }

    @Test
    public final void testGetPreviousAndNextEntries() {
        for (int i = 1; i < entities.size(); i++) {
            final List<FDate> value = Lists.toListWithoutHasNext(IGenericHistoricalEntry
                    .unwrapEntryValues(cache.query().getPreviousEntries(entities.get(entities.size() - 1), i)));
            final List<FDate> expectedValue = entities.subList(entities.size() - i, entities.size());
            Assertions.checkEquals(expectedValue.size(), i);
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }
        for (int i = 1; i < entities.size(); i++) {
            final List<FDate> value = Lists.toListWithoutHasNext(
                    IGenericHistoricalEntry.unwrapEntryValues(cache.query().getPreviousEntries(FDates.MAX_DATE, i)));
            final List<FDate> expectedValue = entities.subList(entities.size() - i, entities.size());
            Assertions.checkEquals(expectedValue.size(), i);
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }
        for (int i = 1; i < entities.size(); i++) {
            final List<FDate> value = Lists.toListWithoutHasNext(IGenericHistoricalEntry
                    .unwrapEntryValues(cache.query().setFutureEnabled().getPreviousEntries(FDates.MIN_DATE, i)));
            final List<FDate> expectedValue = Collections.emptyList(); //filtering query removes the result because it is not a previous result
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }

        for (int i = 1; i < entities.size(); i++) {
            final List<FDate> value = Lists.toListWithoutHasNext(IGenericHistoricalEntry
                    .unwrapEntryValues(cache.query().setFutureEnabled().getNextEntries(entities.get(0), i)));
            final List<FDate> expectedValue = entities.subList(0, i);
            Assertions.checkEquals(expectedValue.size(), i);
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }
        for (int i = 1; i < entities.size(); i++) {
            final List<FDate> value = Lists.toListWithoutHasNext(IGenericHistoricalEntry
                    .unwrapEntryValues(cache.query().setFutureEnabled().getNextEntries(FDates.MIN_DATE, i)));
            final List<FDate> expectedValue = entities.subList(0, i);
            Assertions.checkEquals(expectedValue.size(), i);
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }
        for (int i = 1; i < entities.size(); i++) {
            final List<FDate> value = Lists.toListWithoutHasNext(IGenericHistoricalEntry
                    .unwrapEntryValues(cache.query().setFutureEnabled().getNextEntries(FDates.MAX_DATE, i)));
            final List<FDate> expectedValue = Collections.emptyList(); //filtering query removes the result because it is not a previous result
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }
    }

    @Test
    public final void testGetPreviousAndNextKey() {
        for (int i = 0; i < entities.size(); i++) {
            final FDate value = cache.query().getPreviousKey(entities.get(entities.size() - 1), i);
            final FDate expectedValue = entities.get(entities.size() - i - 1);
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }
        for (int i = 0; i < entities.size(); i++) {
            final FDate value = cache.query().getPreviousKey(FDates.MAX_DATE, i);
            final FDate expectedValue = entities.get(entities.size() - i - 1);
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }
        for (int i = 0; i < entities.size(); i++) {
            final FDate value = cache.query().setFutureEnabled().getPreviousKey(FDates.MIN_DATE, i);
            final FDate expectedValue = FDates.MIN_DATE; //filtering query removes the result because it is not a previous result
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }

        for (int i = 0; i < entities.size(); i++) {
            final FDate value = cache.query().setFutureEnabled().getNextKey(entities.get(0), i);
            final FDate expectedValue = entities.get(i);
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }
        for (int i = 0; i < entities.size(); i++) {
            final FDate value = cache.query().setFutureEnabled().getNextKey(FDates.MIN_DATE, i);
            final FDate expectedValue = entities.get(i);
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }
        for (int i = 0; i < entities.size(); i++) {
            final FDate value = cache.query().setFutureEnabled().getNextKey(FDates.MAX_DATE, i);
            final FDate expectedValue = null; //filtering query removes the result because it is not a previous result
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }
    }

    @Test
    public final void testGetPreviousAndNextEntry() {
        for (int i = 0; i < entities.size(); i++) {
            final FDate value = IGenericHistoricalEntry
                    .unwrapEntryValue(cache.query().getPreviousEntry(entities.get(entities.size() - 1), i));
            final FDate expectedValue = entities.get(entities.size() - i - 1);
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }
        for (int i = 0; i < entities.size(); i++) {
            final FDate value = IGenericHistoricalEntry.unwrapEntryValue(cache.query().getPreviousEntry(FDates.MAX_DATE, i));
            final FDate expectedValue = entities.get(entities.size() - i - 1);
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }
        for (int i = 0; i < entities.size(); i++) {
            final FDate value = IGenericHistoricalEntry
                    .unwrapEntryValue(cache.query().setFutureEnabled().getPreviousEntry(FDates.MIN_DATE, i));
            final FDate expectedValue = null; //filtering query removes the result because it is not a previous result
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }

        for (int i = 0; i < entities.size(); i++) {
            final FDate value = IGenericHistoricalEntry
                    .unwrapEntryValue(cache.query().setFutureEnabled().getNextEntry(entities.get(0), i));
            final FDate expectedValue = entities.get(i);
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }
        for (int i = 0; i < entities.size(); i++) {
            final FDate value = IGenericHistoricalEntry
                    .unwrapEntryValue(cache.query().setFutureEnabled().getNextEntry(FDates.MIN_DATE, i));
            final FDate expectedValue = entities.get(i);
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }
        for (int i = 0; i < entities.size(); i++) {
            final FDate value = IGenericHistoricalEntry
                    .unwrapEntryValue(cache.query().setFutureEnabled().getNextEntry(FDates.MAX_DATE, i));
            final FDate expectedValue = null; //filtering query removes the result because it is not a previous result
            Assertions.checkEquals(expectedValue, value, i + ": expected [" + expectedValue + "] got [" + value + "]");
        }
    }

    @Test
    public final void testInconsistentGapKey() {
        FDate searchedKey = entities.get(0);
        FDate value = cache.query().getValue(searchedKey);
        Assertions.assertThat(value).isEqualTo(searchedKey);

        searchedKey = entities.get(1);
        value = cache.query().getValue(searchedKey.addDays(1));
        Assertions.assertThat(value).isEqualTo(searchedKey);
    }

    protected final <T> List<T> asList(final Iterable<T> iterable) {
        return Lists.toListWithoutHasNext(iterable);
    }

    @Test
    public final void testPreviousValueKeyBetweenReverse() {
        for (int i = entities.size() - 1; i >= 0; i--) {
            final FDate entity = entities.get(i);
            final FDate foundKey = cache.query()
                    .getPreviousKeyWithSameValueBetween(FDates.MIN_DATE, FDates.MAX_DATE, entity);
            Assertions.assertThat(foundKey).isEqualTo(entity);
        }
    }

    @Test
    public final void testNewEntityIncomingPullingAdjustKeyProvider() {
        cache.setAdjustKeyProvider(new APullingGenericHistoricalCacheAdjustKeyProvider(cache) {
            @Override
            protected FDate innerGetHighestAllowedKey() {
                return entities.get(entities.size() - 1);
            }

            @Override
            protected boolean isPullingRecursive() {
                return false;
            }
        });
        final List<FDate> newEntities = new ArrayList<FDate>(entities);
        final FDate newEntity = FDateBuilder.newDate(1996, 1, 1);
        newEntities.add(newEntity);
        for (final FDate entity : newEntities) {
            final FDate value = cache.query().getValue(entity);
            if (newEntity.equals(entity)) {
                Assertions.assertThat(value).isNotEqualTo(newEntity);
                Assertions.assertThat(value).isEqualTo(entities.get(entities.size() - 1));
            } else {
                Assertions.assertThat(value).isEqualTo(entity);
            }
        }
        entities.add(newEntity);
        final FDate correctValue = cache.query().getValue(newEntity);
        Assertions.assertThat(correctValue).isEqualTo(newEntity);
    }

    /**
     * A query armed with the null-future mode must still serve a range read.
     * <p>
     * {@code getEntries(from,to)} falls through to {@code getEntriesCached} for every cache without a real range query
     * interceptor - which is the default, {@code AGenericHistoricalCache.newRangeQueryInterceptor()} answers
     * {@code DisabledGenericHistoricalCacheRangeQueryInterceptor.getInstance()} - and that iterator needs values past the
     * window end. It used to obtain them by calling {@code setFutureEnabled()} on itself, so the mode landed on the
     * caller's object and the next null-mode use of that object threw
     * "Either withFuture() or withFutureNull() can be used, but not both!". Nothing about the caller's intent changed;
     * only the object's state did, and no caller can see it.
     */
    @Test
    public final void testNullFutureModeQueryServesLoadingRange() {
        final List<FDate> keys = new ArrayList<FDate>(entities);
        final IGenericHistoricalCacheQuery<FDate> nullModeQuery = cache.query().setFutureNullEnabled();
        final List<FDate> loaded = asList(nullModeQuery.getValues(keys.get(0), keys.get(2)));
        //the size guard is what keeps this from going vacuous if both sides ever come back empty
        Assertions.assertThat(loaded).as("the window holds three entities").hasSize(3);
        Assertions.assertThat(loaded)
                .as("a null-mode query must be able to serve a loading range read at all")
                .isEqualTo(asList(cache.query().getValues(keys.get(0), keys.get(2))));
    }

    @Test
    public final void testNullFutureModeQueryServesCachedRange() {
        final List<FDate> keys = new ArrayList<FDate>(entities);
        final IGenericHistoricalCacheQuery<FDate> nullModeQuery = cache.query().setFutureNullEnabled();
        final List<FDate> cached = asList(nullModeQuery.getValuesCached(keys.get(0), keys.get(2)));
        Assertions.assertThat(cached)
                .as("a null-mode query must be able to serve a cached range read, and the range walk itself must not"
                        + " change the values it yields")
                .isEqualTo(asList(cache.query().getValuesCached(keys.get(0), keys.get(2))));
    }

    @Test
    public final void testNullFutureModePointReadThenRangeReadOnOneQuery() {
        final List<FDate> keys = new ArrayList<FDate>(entities);
        final IGenericHistoricalCacheQuery<FDate> nullModeQuery = cache.query().setFutureNullEnabled();
        Assertions.assertThat(nullModeQuery.getValue(keys.get(1))).isEqualTo(keys.get(1));
        final List<FDate> loaded = asList(nullModeQuery.getValues(keys.get(0), keys.get(2)));
        Assertions.assertThat(loaded)
                .as("one null-mode query used for a point read and then a range read must serve both - the range path"
                        + " re-armed the same object with the future mode")
                .isEqualTo(asList(cache.query().getValues(keys.get(0), keys.get(2))));
    }

    /**
     * The other direction of the same leak: a range read must not arm the caller's query, or the caller can never
     * switch to the null mode afterwards.
     */
    @Test
    public final void testRangeReadLeavesTheCallersModeAlone() {
        final List<FDate> keys = new ArrayList<FDate>(entities);
        final IGenericHistoricalCacheQuery<FDate> query = cache.query();
        asList(query.getValuesCached(keys.get(0), keys.get(2)));
        asList(query.getValues(keys.get(0), keys.get(2)));
        Assertions.assertThat(asList(query.setFutureNullEnabled().getValues(keys.get(0), keys.get(2))))
                .as("a query used for range reads must still accept the null mode - reading a range is not a"
                        + " statement about what the caller wants next")
                .isEqualTo(asList(cache.query().getValues(keys.get(0), keys.get(2))));
    }

    /**
     * The semantics the mode-leak fix newly exposes, pinned rather than asserted in prose.
     * <p>
     * Before the fix, a range read armed the caller's own query with {@code ASSERT_VALUE_WITH_FUTURE} on its way
     * through {@code getEntriesCached}. That is the only reason a later {@code getKey(FDates.MIN_DATE)} on the same
     * object answered: asking for the first key necessarily resolves to an entry whose key is AFTER the requested
     * {@code MIN_DATE}, which is precisely what the without-future assertion rejects. With the leak gone, that
     * sequence behaves as the mode contract says it should - so any consumer that had come to depend on the implicit
     * arming now sees the exception, and this cell is where that consequence is measured instead of argued.
     */
    @Test
    public final void testRangeReadNoLongerArmsTheDefaultQueryForAMinDateProbe() {
        final List<FDate> keys = new ArrayList<FDate>(entities);
        final IGenericHistoricalCacheQuery<FDate> query = cache.query();
        Assertions.assertThat(asList(query.getValuesCached(keys.get(0), keys.get(2))))
                .as("the range read itself must still work on an un-armed query")
                .isNotEmpty();
        Assertions.assertThatExceptionOfType(IllegalArgumentException.class)
                .as("a DEFAULT-mode query must not answer a MIN_DATE probe after a range read - the entry it would"
                        + " return is strictly after the requested key, and the without-future assertion exists to"
                        + " refuse exactly that; before the fix the range read armed the same object and hid it")
                .isThrownBy(() -> query.getKey(FDates.MIN_DATE));
    }

    /**
     * The branch on which a range interceptor and a cached read disagree permanently - pinned because a consumer of it
     * blames the watermark clamp, which is not what bounds the empty answer here.
     * <p>
     * {@code GenericHistoricalCacheQuery.getEntries} consults the range query interceptor and returns before the
     * {@code getEntriesCached} fall-through whenever the interceptor answers non-null. Nothing on that path writes to
     * the values map that {@code getEntriesCached} reads through {@code getNextEntryCached}, so for an
     * interceptor-backed cache the loading view is served by the interceptor while the cached view stays empty for the
     * life of the cache: not once, not until a push arrives, but structurally. A demand wrapper that reads "cached
     * empty while loading not empty" as a transient disagreement therefore falls back on every single demand, and a
     * report line saying the clamp bounds the cached read is misleading for this shape.
     */
    @Test
    public final void testRangeInterceptorNeverFillsTheCachedViewItIsComparedAgainst() {
        final TestInterceptingCache intercepting = new TestInterceptingCache();
        Assertions.assertThat(asList(intercepting.query().getValues(entities.get(1), entities.get(3))))
                .as("the loading read is served by the interceptor")
                .hasSize(3);
        Assertions.assertThat(intercepting.interceptorHits)
                .as("the interceptor really was the supplier")
                .isGreaterThan(0);
        for (int i = 0; i < 3; i++) {
            Assertions.assertThat(asList(intercepting.query().getValues(entities.get(0), entities.get(5))))
                    .as("repeated loading reads keep going through the interceptor")
                    .hasSize(entities.size());
        }
        Assertions.assertThat(asList(intercepting.query().getValuesCached(entities.get(1), entities.get(3))))
                .as("the cached view is still empty after those reads: the interceptor path never populates the map"
                        + " that getEntriesCached consults, so this is not a lag to wait out")
                .isEmpty();
        Assertions.assertThat(intercepting.storeReads)
                .as("the store IS consulted elsewhere in the query (measured: 8 reads for the sequence above) - and"
                        + " none of it reaches the map, which is the point: the empty cached view is structural, not"
                        + " a fill that has not happened yet")
                .isGreaterThan(0);
    }

    /**
     * Which setting actually empties a cached range read - measured after two candidate explanations failed.
     * <p>
     * Retention is not it: an {@code AGenericHistoricalCache} with {@code getInitialMaximumSize() == 0} still answers a cached
     * range read, because that walk resolves through {@code newLoadValue()} plus the key calculators rather than
     * scanning a populated map. What does empty it is the cache's own supplier answering null - and the same query then
     * succeeds through the range interceptor, which composes over a different supplier entirely. That is the production
     * shape of the trading composed cache's disagreement: not the watermark clamp, not retention, not timing, but two
     * read paths backed by two suppliers.
     */
    @Test
    public final void testCachedRangeReadFollowsTheCacheSupplierNotTheRetentionSetting() {
        final TestNoRetainBaseCache base = new TestNoRetainBaseCache();
        Assertions.assertThat(base.query().getValue(entities.get(2)))
                .as("a point read computes through newLoadValue - nothing is retained, so nothing can be stale")
                .isNotNull();
        Assertions.assertThat(asList(base.query().getValuesCached(entities.get(1), entities.get(3))))
                .as("retention OFF does not empty the cached range read on the AGenericHistoricalCache base")
                .hasSize(3);

        final TestNoSupplierBaseCache noSupplier = new TestNoSupplierBaseCache();
        Assertions.assertThat(noSupplier.query().getValue(entities.get(2)))
                .as("the point read is null - the supplier knows nothing")
                .isNull();
        Assertions.assertThat(asList(noSupplier.query().getValuesCached(entities.get(1), entities.get(3))))
                .as("and the cached range read is empty for the same reason")
                .isEmpty();
        Assertions.assertThat(asList(noSupplier.query().getValues(entities.get(1), entities.get(3))))
                .as("while the range interceptor over the same window answers values - the disagreement, reproduced"
                        + " offline with neither the clamp nor retention involved")
                .hasSize(3);
    }

    @Test
    public final void testNewEntityIncomingPushingAdjustKeyProvider() {
        final APushingGenericHistoricalCacheAdjustKeyProvider adjustKeyProvider = new APushingGenericHistoricalCacheAdjustKeyProvider(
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
        cache.setAdjustKeyProvider(adjustKeyProvider);
        adjustKeyProvider.pushHighestAllowedKey(entities.get(entities.size() - 1));
        final List<FDate> newEntities = new ArrayList<FDate>(entities);
        final FDate newEntity = FDateBuilder.newDate(1996, 1, 1);
        newEntities.add(newEntity);
        for (final FDate entity : newEntities) {
            final FDate value = cache.query().getValue(entity);
            if (newEntity.equals(entity)) {
                Assertions.assertThat(value).isNotEqualTo(newEntity);
                Assertions.assertThat(value).isEqualTo(entities.get(entities.size() - 1));
            } else {
                Assertions.assertThat(value).isEqualTo(entity);
            }
        }
        adjustKeyProvider.pushHighestAllowedKey(newEntity);
        entities.add(newEntity);
        final FDate correctValue = cache.query().getValue(newEntity);
        Assertions.assertThat(correctValue).isEqualTo(newEntity);
    }

    @Test
    public final void testNewEntityIncomingPushingAdjustKeyProviderWithoutInitialPush() {
        final APushingGenericHistoricalCacheAdjustKeyProvider adjustKeyProvider = new APushingGenericHistoricalCacheAdjustKeyProvider(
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
        cache.setAdjustKeyProvider(adjustKeyProvider);
        final List<FDate> newEntities = new ArrayList<FDate>(entities);
        final FDate newEntity = FDateBuilder.newDate(1996, 1, 1);
        newEntities.add(newEntity);
        for (final FDate entity : newEntities) {
            final FDate value = cache.query().getValue(entity);
            if (newEntity.equals(entity)) {
                Assertions.assertThat(value).isNotEqualTo(newEntity);
                Assertions.assertThat(value).isEqualTo(entities.get(entities.size() - 1));
            } else {
                Assertions.assertThat(value).isEqualTo(entity);
            }
        }
        adjustKeyProvider.pushHighestAllowedKey(newEntity);
        entities.add(newEntity);
        final FDate correctValue = cache.query().getValue(newEntity);
        Assertions.assertThat(correctValue).isEqualTo(newEntity);
    }

    @Test
    public final void testNewEntityIncomingPushingAdjustKeyProviderWithoutPush() {
        final APushingGenericHistoricalCacheAdjustKeyProvider adjustKeyProvider = new APushingGenericHistoricalCacheAdjustKeyProvider(
                cache) {
            @Override
            protected FDate getInitialHighestAllowedKey() {
                return entities.get(entities.size() - 1);
            }

            @Override
            protected boolean isPullingRecursive() {
                return false;
            }
        };
        cache.setAdjustKeyProvider(adjustKeyProvider);
        final List<FDate> newEntities = new ArrayList<FDate>(entities);
        final FDate newEntity = FDateBuilder.newDate(1996, 1, 1);
        newEntities.add(newEntity);
        for (final FDate entity : newEntities) {
            final FDate value = cache.query().getValue(entity);
            if (newEntity.equals(entity)) {
                Assertions.assertThat(value).isNotEqualTo(newEntity);
                Assertions.assertThat(value).isEqualTo(entities.get(entities.size() - 1));
            } else {
                Assertions.assertThat(value).isEqualTo(entity);
            }
        }
        adjustKeyProvider.pushHighestAllowedKey(newEntity);
        entities.add(newEntity);
        final FDate correctValue = cache.query().getValue(newEntity);
        Assertions.assertThat(correctValue).isEqualTo(newEntity);
    }

    @Test
    public final void testNotCorrectTime() {
        for (final FDate entity : entities.subList(1, entities.size() - 1)) {
            final FDate valueBefore = cache.query().getValue(entity.addHours(-3));
            Assertions.assertThat(valueBefore).isEqualTo(entity.addYears(-1));
            final FDate value = cache.query().getValue(entity);
            Assertions.assertThat(value).isEqualTo(entity);
            final FDate valueAfter = cache.query().getValue(entity.addHours(2));
            Assertions.assertThat(valueAfter).isEqualTo(entity);
        }
    }

    @Test
    public final void testRandomizedPreviousValues() {
        final List<Pair<Integer, Integer>> reproduce = new ArrayList<Pair<Integer, Integer>>();
        final PseudoRandomGenerator random = new PseudoRandomGenerator();
        try {
            for (int i = 0; i < 100000; i++) {
                final int keyIndex = random.nextInt(0, entities.size());
                final int shiftBackUnits = random.nextInt(1, Integers.max(1, keyIndex));
                reproduce.add(Pair.of(keyIndex, shiftBackUnits));
                final FDate key = entities.get(keyIndex);
                final Collection<FDate> previousValues = asList(cache.query().getPreviousValues(key, shiftBackUnits));
                final List<FDate> expectedValues = entities.subList(keyIndex - shiftBackUnits + 1, keyIndex + 1);
                Assertions.assertThat(previousValues).isEqualTo(expectedValues);
                if (i % 100 == 0) {
                    cache.clear();
                    reproduce.clear();
                }
            }
        } catch (final Throwable t) {
            reproduce(reproduce, t);
            throw t;
        }
    }

    protected final void reproduce(final List<Pair<Integer, Integer>> reproduce, final Throwable t) {
        //CHECKSTYLE:OFF
        System.out.println(reproduce.size() + ". step: " + t.toString());
        //CHECKSTYLE:ON
        cache.clear();
        for (int step = 1; step <= reproduce.size(); step++) {
            final Pair<Integer, Integer> keyIndex_shiftBackUnits = reproduce.get(step - 1);
            final int keyIndex = keyIndex_shiftBackUnits.getFirst();
            final int shiftBackUnits = keyIndex_shiftBackUnits.getSecond();
            final FDate key = entities.get(keyIndex);
            final List<FDate> expectedValues = entities.subList(keyIndex - shiftBackUnits + 1, keyIndex + 1);
            if (step == reproduce.size()) {
                //CHECKSTYLE:OFF
                System.out.println("now");
                //CHECKSTYLE:ON
            }
            final Collection<FDate> previousValues = asList(cache.query().getPreviousValues(key, shiftBackUnits));
            Assertions.assertThat(previousValues).isEqualTo(expectedValues);
        }
    }

    @Test
    public final void testRandomizedSize() {
        final List<Pair<Integer, Integer>> reproduce = new ArrayList<Pair<Integer, Integer>>();
        final PseudoRandomGenerator random = new PseudoRandomGenerator();
        try {
            for (int i = 0; i < 100000; i++) {
                final int keyIndex = random.nextInt(0, entities.size());
                final int shiftBackUnits = random.nextInt(1, Integers.max(1, keyIndex));
                reproduce.add(Pair.of(keyIndex, shiftBackUnits));
                final List<FDate> expectedValues = entities.subList(keyIndex - shiftBackUnits + 1, keyIndex + 1);
                final long size = cache.query()
                        .size(expectedValues.get(0), expectedValues.get(expectedValues.size() - 1));
                if (size != expectedValues.size()) {
                    Assertions.assertThat(size).isEqualTo(expectedValues.size());
                }
                if (i % 100 == 0) {
                    cache.clear();
                    reproduce.clear();
                }
            }
        } catch (final Throwable t) {
            reproduceSize(reproduce, t);
            throw t;
        }
    }

    protected final void reproduceSize(final List<Pair<Integer, Integer>> reproduce, final Throwable t) {
        //CHECKSTYLE:OFF
        System.out.println(reproduce.size() + ". step: " + t.toString());
        //CHECKSTYLE:ON
        cache.clear();
        for (int step = 1; step <= reproduce.size(); step++) {
            final Pair<Integer, Integer> keyIndex_shiftBackUnits = reproduce.get(step - 1);
            final int keyIndex = keyIndex_shiftBackUnits.getFirst();
            final int shiftBackUnits = keyIndex_shiftBackUnits.getSecond();
            final List<FDate> expectedValues = entities.subList(keyIndex - shiftBackUnits + 1, keyIndex + 1);
            if (step == reproduce.size()) {
                //CHECKSTYLE:OFF
                System.out.println("now");
                //CHECKSTYLE:ON
            }
            final long size = cache.query().size(expectedValues.get(0), expectedValues.get(expectedValues.size() - 1));
            if (size != expectedValues.size()) {
                Assertions.assertThat(size).isEqualTo(expectedValues.size());
            }
        }
    }

    public abstract class ATestGapHistoricalCache extends AGenericGapHistoricalCache<FDate> {

        @Override
        protected FDate adjustKey(final FDate key) {
            countAdjustKey++;
            return super.adjustKey(key);
        }

        @Override
        public void setAdjustKeyProvider(final IGenericHistoricalCacheAdjustKeyProvider adjustKeyProvider) {
            super.setAdjustKeyProvider(adjustKeyProvider);
        }

        @Override
        protected Iterable<FDate> readAllValuesAscendingFrom(final FDate key) {
            countReadAllValuesAscendingFrom++;
            if (returnMaxResults != null) {
                Assertions.assertThat(returnAllInReadAllValuesAscendingFrom).isFalse();
                Assertions.assertThat(returnNullInReadNewestValueTo).isFalse();
            }
            List<FDate> result;
            if (returnAllInReadAllValuesAscendingFrom && returnMaxResults == null) {
                result = new ArrayList<FDate>(entities);
            } else {
                final List<FDate> list = new ArrayList<FDate>();
                for (final FDate d : entities) {
                    if (!d.isBeforeNotNullSafe(key)) {
                        list.add(d);
                    }
                }
                result = list;
            }
            if (returnMaxResults != null && !result.isEmpty()) {
                result = result.subList(0, Integers.min(result.size(), returnMaxResults));
            }
            return new BufferingIterator<FDate>(result);
        }

        @Override
        protected FDate innerExtractKey(final FDate entity) {
            countInnerExtractKey++;
            return entity;
        }

        @Override
        protected FDate readLatestValueFor(final FDate key) {
            countReadNewestValueTo++;
            if (returnNullInReadNewestValueTo) {
                return null;
            } else {
                FDate previousE = null;
                for (final FDate e : entities) {
                    if (previousE == null) {
                        previousE = e;
                    } else {
                        if (key.isAfterNotNullSafe(e)) {
                            previousE = e;
                        } else {
                            break;
                        }
                    }
                }
                return previousE;
            }
        }

        @Override
        protected FDate innerCalculatePreviousKey(final FDate key) {
            return key.addDays(-1);
        }

        @Override
        protected FDate innerCalculateNextKey(final FDate key) {
            return key.addYears(1);
        }

    }

    /**
     * A cache whose only supplier is a range query interceptor: the store answers nothing, so any value a query receives
     * provably came through the interceptor rather than through a map fill.
     */
    @NotThreadSafe
    private class TestInterceptingCache extends AGenericGapHistoricalCache<FDate> {

        protected int interceptorHits;
        protected int storeReads;

        @Override
        protected IGenericHistoricalCacheRangeQueryInterceptor<FDate> newRangeQueryInterceptor() {
            return new GenericHistoricalCacheRangeQueryInterceptorSupport<FDate>() {

                @Override
                public ICloseableIterable<IGenericHistoricalEntry<FDate>> getEntries(final FDate from, final FDate to) {
                    interceptorHits++;
                    final List<IGenericHistoricalEntry<FDate>> entries = new ArrayList<IGenericHistoricalEntry<FDate>>();
                    for (final FDate entity : entities) {
                        if ((from == null || !entity.isBeforeNotNullSafe(from))
                                && (to == null || !entity.isAfterNotNullSafe(to))) {
                            entries.add(ImmutableGenericHistoricalEntry.of(entity, entity));
                        }
                    }
                    return WrapperCloseableIterable.maybeWrap(entries);
                }
            };
        }

        @Override
        protected Iterable<FDate> readAllValuesAscendingFrom(final FDate key) {
            storeReads++;
            return new BufferingIterator<FDate>(new ArrayList<FDate>());
        }

        @Override
        protected FDate readLatestValueFor(final FDate key) {
            storeReads++;
            return null;
        }

        @Override
        protected FDate innerExtractKey(final FDate entity) {
            return entity;
        }

        @Override
        protected FDate innerCalculateNextKey(final FDate key) {
            return key.addYears(1);
        }

        @Override
        protected FDate innerCalculatePreviousKey(final FDate key) {
            return key.addDays(-1);
        }
    }

    /**
     * The same shape with retention turned off - {@code getInitialMaximumSize() == 0}, which is what the trading
     * composed caches declare - and with a store that does hold the entities, so a cached range read cannot be blamed
     * on a missing store.
     */
    @NotThreadSafe
    private final class TestNoRetainInterceptingCache extends TestInterceptingCache {

        @Override
        protected Integer getInitialMaximumSize() {
            return 0;
        }

        @Override
        protected Iterable<FDate> readAllValuesAscendingFrom(final FDate key) {
            storeReads++;
            final List<FDate> result = new ArrayList<FDate>();
            for (final FDate entity : entities) {
                if (!entity.isBeforeNotNullSafe(key)) {
                    result.add(entity);
                }
            }
            return new BufferingIterator<FDate>(result);
        }

        @Override
        protected FDate readLatestValueFor(final FDate key) {
            storeReads++;
            FDate previous = null;
            for (final FDate entity : entities) {
                if (previous == null || entity.isBeforeNotNullSafe(key)) {
                    previous = entity;
                }
            }
            return previous;
        }
    }

    /**
     * The lineage the trading composed cache actually has - {@code AGenericHistoricalCache} base, retention off, values
     * supplied by {@code newLoadValue()} on demand, and a range interceptor as the only bulk supplier.
     */
    @NotThreadSafe
    private class TestNoRetainBaseCache extends AGenericHistoricalCache<FDate> {

        @Override
        protected Integer getInitialMaximumSize() {
            return 0;
        }

        @Override
        protected IEvaluateGenericFDate<FDate> newLoadValue() {
            return pKey -> {
                final FDate key = pKey.asFDate();
                FDate previous = null;
                for (final FDate entity : entities) {
                    if (entity.isAfterNotNullSafe(key)) {
                        break;
                    }
                    previous = entity;
                }
                return previous;
            };
        }

        @Override
        protected FDate innerCalculateNextKey(final FDate key) {
            return key.addYears(1);
        }

        @Override
        protected FDate innerCalculatePreviousKey(final FDate key) {
            return key.addDays(-1);
        }

        @Override
        protected IGenericHistoricalCacheRangeQueryInterceptor<FDate> newRangeQueryInterceptor() {
            return new GenericHistoricalCacheRangeQueryInterceptorSupport<FDate>() {

                @Override
                public ICloseableIterable<IGenericHistoricalEntry<FDate>> getEntries(final FDate from, final FDate to) {
                    final List<IGenericHistoricalEntry<FDate>> entries = new ArrayList<IGenericHistoricalEntry<FDate>>();
                    for (final FDate entity : entities) {
                        if (!entity.isBeforeNotNullSafe(from) && !entity.isAfterNotNullSafe(to)) {
                            entries.add(ImmutableGenericHistoricalEntry.of(entity, entity));
                        }
                    }
                    return WrapperCloseableIterable.maybeWrap(entries);
                }
            };
        }
    }

    /**
     * Same base, but the cache's own supplier knows nothing - the state a composed cache whose single-key as-of
     * composition cannot resolve an instant falls into, while its range interceptor still composes the window.
     */
    @NotThreadSafe
    private final class TestNoSupplierBaseCache extends TestNoRetainBaseCache {

        @Override
        protected IEvaluateGenericFDate<FDate> newLoadValue() {
            return pKey -> null;
        }
    }
}
