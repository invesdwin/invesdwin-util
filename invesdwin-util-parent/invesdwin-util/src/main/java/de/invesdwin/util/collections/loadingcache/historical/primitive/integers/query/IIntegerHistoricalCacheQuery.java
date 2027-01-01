package de.invesdwin.util.collections.loadingcache.historical.primitive.integers.query;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerCloseableIterable;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.query.internal.IIntegerHistoricalCacheQueryInternalMethods;
import de.invesdwin.util.math.expression.lambda.IEvaluateIntegerFDate;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;

public interface IIntegerHistoricalCacheQuery
        extends IBaseHistoricalCacheQuery, IIntegerHistoricalCacheQueryInternalMethods {

    IIntegerHistoricalCacheQuery setElementFilter(IIntegerHistoricalCacheQueryElementFilter elementFilter);

    IIntegerHistoricalCacheQuery setFutureNullEnabled();

    IIntegerHistoricalCacheQueryWithFuture setFutureEnabled();

    IIntegerHistoricalEntry getEntry(FDate key);

    /**
     * Gets the entry only if it is available in cache, otherwise returns null if it would require computation.
     */
    IIntegerHistoricalEntry getEntryIfPresent(FDate key);

    int getValue(FDate key);

    IEvaluateIntegerFDate newGetValue();

    IEvaluateGenericFDate<FDate> newGetKey();

    IEvaluateGenericFDate<IIntegerHistoricalEntry> newGetEntry();

    ICloseableIterable<IIntegerHistoricalEntry> getEntries(Iterable<FDate> keys);

    IIntegerCloseableIterable getValues(Iterable<FDate> keys);

    FDate getKey(FDate key);

    /**
     * Jumps the specified shiftBackUnits to the past instead of only one unit. 0 results in current value.
     * 
     * key is inclusive
     * 
     * index 0 is the current value (below or equal to key), index 1 the previous value and so on
     */
    FDate getPreviousKey(FDate key, int shiftBackUnits);

    /**
     * key is inclusive
     */
    ICloseableIterable<FDate> getPreviousKeys(FDate key, int shiftBackUnits);

    /**
     * Jumps the specified shiftBackUnits to the past instead of only one unit. 0 results in current value.
     * 
     * key is inclusive
     * 
     * index 0 is the current value (below or equal to key), index 1 the previous value and so on
     */
    IIntegerHistoricalEntry getPreviousEntry(FDate key, int shiftBackUnits);

    /**
     * Jumps the specified shiftBackUnits to the past instead of only one unit. 0 results in current value.
     * 
     * key is inclusive
     * 
     * index 0 is the current value (below or equal to key), index 1 the previous value and so on
     */
    int getPreviousValue(FDate key, int shiftBackUnits);

    /**
     * key is inclusive
     */
    ICloseableIterable<IIntegerHistoricalEntry> getPreviousEntries(FDate key, int shiftBackUnits);

    /**
     * key is inclusive. Null values are skipped.
     */
    IIntegerCloseableIterable getPreviousValues(FDate key, int shiftBackUnits);

    /**
     * from and to are inclusive
     */
    ICloseableIterable<FDate> getKeys(FDate from, FDate to);

    /**
     * from and to are inclusive
     */
    ICloseableIterable<IIntegerHistoricalEntry> getEntries(FDate from, FDate to);

    /**
     * from and to are inclusive. Null values are skipped.
     */
    IIntegerCloseableIterable getValues(FDate from, FDate to);

    /**
     * WARNING: getXyz range queries without "Cached" should be preferred as that is normally faster for large numbers
     * of results or if they are far away from the current last tick time. That uncached variant of the query directly
     * goes against the database (if possible) without any caching, this is faster for large numbers of results since
     * they don't have to be inserted into the cache. Though for other cases where recent fewer values are requested in
     * a higher frequency, the cached variant of the range query is normally faster.
     * 
     * from and to are inclusive
     */
    ICloseableIterable<FDate> getKeysCached(FDate from, FDate to);

    /**
     * WARNING: getXyz range queries without "Cached" should be preferred as that is normally faster for large numbers
     * of results or if they are far away from the current last tick time. That uncached variant of the query directly
     * goes against the database (if possible) without any caching, this is faster for large numbers of results since
     * they don't have to be inserted into the cache. Though for other cases where recent fewer values are requested in
     * a higher frequency, the cached variant of the range query is normally faster.
     * 
     * from and to are inclusive
     */
    ICloseableIterable<IIntegerHistoricalEntry> getEntriesCached(FDate from, FDate to);

    /**
     * WARNING: getXyz range queries without "Cached" should be preferred as that is normally faster for large numbers
     * of results or if they are far away from the current last tick time. That uncached variant of the query directly
     * goes against the database (if possible) without any caching, this is faster for large numbers of results since
     * they don't have to be inserted into the cache. Though for other cases where recent fewer values are requested in
     * a higher frequency, the cached variant of the range query is normally faster.
     * 
     * from and to are inclusive. Null values are skipped.
     */
    IIntegerCloseableIterable getValuesCached(FDate from, FDate to);

    /**
     * from and to are inclusive
     */
    FDate getPreviousKeyWithSameValueBetween(FDate from, FDate to, int value);

    /**
     * from and to are inclusive
     */
    int getPreviousValueWithSameValueBetween(FDate from, FDate to, int value);

    /**
     * from and to are inclusive
     */
    IIntegerHistoricalEntry getPreviousEntryWithSameValueBetween(FDate from, FDate to, int value);

    /**
     * from and to are inclusive
     */
    FDate getPreviousKeyWithDifferentValueBetween(FDate from, FDate to, int value);

    /**
     * from and to are inclusive
     */
    int getPreviousValueWithDifferentValueBetween(FDate from, FDate to, int value);

    /**
     * from and to are inclusive
     */
    IIntegerHistoricalEntry getPreviousEntryWithDifferentValueBetween(FDate from, FDate to, int value);

    /**
     * key is inclusive
     */
    FDate getPreviousKeyWithSameValue(FDate key, int maxShiftBackUnits, int value);

    /**
     * key is inclusive
     */
    int getPreviousValueWithSameValue(FDate key, int maxShiftBackUnits, int value);

    /**
     * key is inclusive
     */
    IIntegerHistoricalEntry getPreviousEntryWithSameValue(FDate key, int maxShiftBackUnits, int value);

    /**
     * key is inclusive
     */
    FDate getPreviousKeyWithDifferentValue(FDate key, int maxShiftBackUnits, int value);

    /**
     * key is inclusive
     */
    int getPreviousValueWithDifferentValue(FDate key, int maxShiftBackUnits, int value);

    /**
     * key is inclusive
     */
    IIntegerHistoricalEntry getPreviousEntryWithDifferentValue(FDate key, int maxShiftBackUnits, int value);

    @SuppressWarnings("rawtypes")
    void copyQuerySettings(IIntegerHistoricalCacheQuery copyFrom);

    void resetQuerySettings();

    /**
     * This method bypasses the cache and directly computes the entry.
     */
    IIntegerHistoricalEntry computeEntry(FDate key);

    /**
     * This method bypasses the cache and directly computes the key.
     */
    FDate computeKey(FDate key);

    /**
     * This method bypasses the cache and directly computes the value.
     */
    int computeValue(FDate key);

    long size(FDate from, FDate to);

    long sizeCached(FDate from, FDate to);

}
