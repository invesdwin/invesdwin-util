package de.invesdwin.util.collections.loadingcache.historical.primitive.integers.query;

import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCacheQuery;
import de.invesdwin.util.collections.iterable.IIntegerIterable;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.query.internal.IIntegerHistoricalCacheQueryInternalMethods;
import de.invesdwin.util.math.expression.lambda.IEvaluateIntegerFDate;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;

public interface IIntegerHistoricalCacheQuery
        extends IBaseHistoricalCacheQuery, IIntegerHistoricalCacheQueryInternalMethods {

    IIntegerHistoricalCacheQuery setElementFilter(IIntegerHistoricalCacheQueryElementFilter elementFilter);

    IIntegerHistoricalCacheQuery setFutureNullEnabled();

    IIntegerHistoricalCacheQueryWithFuture setFutureEnabled();

    IIntegerEntry getEntry(FDate key);

    /**
     * Gets the entry only if it is available in cache, otherwise returns null if it would require computation.
     */
    IIntegerEntry getEntryIfPresent(FDate key);

    int getValue(FDate key);

    IEvaluateIntegerFDate newGetValue();

    IEvaluateGenericFDate<FDate> newGetKey();

    IEvaluateGenericFDate<IIntegerEntry> newGetEntry();

    IGenericIterable<IIntegerEntry> getEntries(Iterable<FDate> keys);

    IIntegerIterable getValues(Iterable<FDate> keys);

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
    IGenericIterable<FDate> getPreviousKeys(FDate key, int shiftBackUnits);

    /**
     * Jumps the specified shiftBackUnits to the past instead of only one unit. 0 results in current value.
     * 
     * key is inclusive
     * 
     * index 0 is the current value (below or equal to key), index 1 the previous value and so on
     */
    IIntegerEntry getPreviousEntry(FDate key, int shiftBackUnits);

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
    IGenericIterable<IIntegerEntry> getPreviousEntries(FDate key, int shiftBackUnits);

    /**
     * key is inclusive. Null values are skipped.
     */
    IIntegerIterable getPreviousValues(FDate key, int shiftBackUnits);

    /**
     * from and to are inclusive
     */
    IGenericIterable<FDate> getKeys(FDate from, FDate to);

    /**
     * from and to are inclusive
     */
    IGenericIterable<IIntegerEntry> getEntries(FDate from, FDate to);

    /**
     * from and to are inclusive. Null values are skipped.
     */
    IIntegerIterable getValues(FDate from, FDate to);

    /**
     * WARNING: getXyz range queries without "Cached" should be preferred as that is normally faster for large numbers
     * of results or if they are far away from the current last tick time. That uncached variant of the query directly
     * goes against the database (if possible) without any caching, this is faster for large numbers of results since
     * they don't have to be inserted into the cache. Though for other cases where recent fewer values are requested in
     * a higher frequency, the cached variant of the range query is normally faster.
     * 
     * from and to are inclusive
     */
    IGenericIterable<FDate> getKeysCached(FDate from, FDate to);

    /**
     * WARNING: getXyz range queries without "Cached" should be preferred as that is normally faster for large numbers
     * of results or if they are far away from the current last tick time. That uncached variant of the query directly
     * goes against the database (if possible) without any caching, this is faster for large numbers of results since
     * they don't have to be inserted into the cache. Though for other cases where recent fewer values are requested in
     * a higher frequency, the cached variant of the range query is normally faster.
     * 
     * from and to are inclusive
     */
    IGenericIterable<IIntegerEntry> getEntriesCached(FDate from, FDate to);

    /**
     * WARNING: getXyz range queries without "Cached" should be preferred as that is normally faster for large numbers
     * of results or if they are far away from the current last tick time. That uncached variant of the query directly
     * goes against the database (if possible) without any caching, this is faster for large numbers of results since
     * they don't have to be inserted into the cache. Though for other cases where recent fewer values are requested in
     * a higher frequency, the cached variant of the range query is normally faster.
     * 
     * from and to are inclusive. Null values are skipped.
     */
    IIntegerIterable getValuesCached(FDate from, FDate to);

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
    IIntegerEntry getPreviousEntryWithSameValueBetween(FDate from, FDate to, int value);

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
    IIntegerEntry getPreviousEntryWithDifferentValueBetween(FDate from, FDate to, int value);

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
    IIntegerEntry getPreviousEntryWithSameValue(FDate key, int maxShiftBackUnits, int value);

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
    IIntegerEntry getPreviousEntryWithDifferentValue(FDate key, int maxShiftBackUnits, int value);

    @SuppressWarnings("rawtypes")
    void copyQuerySettings(IIntegerHistoricalCacheQuery copyFrom);

    void resetQuerySettings();

    /**
     * This method bypasses the cache and directly computes the entry.
     */
    IIntegerEntry computeEntry(FDate key);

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
