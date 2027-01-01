package de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.query;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanCloseableIterable;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.query.internal.IBooleanHistoricalCacheQueryInternalMethods;
import de.invesdwin.util.math.expression.lambda.IEvaluateBooleanFDate;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;

public interface IBooleanHistoricalCacheQuery
        extends IBaseHistoricalCacheQuery, IBooleanHistoricalCacheQueryInternalMethods {

    IBooleanHistoricalCacheQuery setElementFilter(IBooleanHistoricalCacheQueryElementFilter elementFilter);

    IBooleanHistoricalCacheQuery setFutureNullEnabled();

    IBooleanHistoricalCacheQueryWithFuture setFutureEnabled();

    IBooleanHistoricalEntry getEntry(FDate key);

    /**
     * Gets the entry only if it is available in cache, otherwise returns null if it would require computation.
     */
    IBooleanHistoricalEntry getEntryIfPresent(FDate key);

    boolean getValue(FDate key);

    IEvaluateBooleanFDate newGetValue();

    IEvaluateGenericFDate<FDate> newGetKey();

    IEvaluateGenericFDate<IBooleanHistoricalEntry> newGetEntry();

    ICloseableIterable<IBooleanHistoricalEntry> getEntries(Iterable<FDate> keys);

    IBooleanCloseableIterable getValues(Iterable<FDate> keys);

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
    IBooleanHistoricalEntry getPreviousEntry(FDate key, int shiftBackUnits);

    /**
     * Jumps the specified shiftBackUnits to the past instead of only one unit. 0 results in current value.
     * 
     * key is inclusive
     * 
     * index 0 is the current value (below or equal to key), index 1 the previous value and so on
     */
    boolean getPreviousValue(FDate key, int shiftBackUnits);

    /**
     * key is inclusive
     */
    ICloseableIterable<IBooleanHistoricalEntry> getPreviousEntries(FDate key, int shiftBackUnits);

    /**
     * key is inclusive. Null values are skipped.
     */
    IBooleanCloseableIterable getPreviousValues(FDate key, int shiftBackUnits);

    /**
     * from and to are inclusive
     */
    ICloseableIterable<FDate> getKeys(FDate from, FDate to);

    /**
     * from and to are inclusive
     */
    ICloseableIterable<IBooleanHistoricalEntry> getEntries(FDate from, FDate to);

    /**
     * from and to are inclusive. Null values are skipped.
     */
    IBooleanCloseableIterable getValues(FDate from, FDate to);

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
    ICloseableIterable<IBooleanHistoricalEntry> getEntriesCached(FDate from, FDate to);

    /**
     * WARNING: getXyz range queries without "Cached" should be preferred as that is normally faster for large numbers
     * of results or if they are far away from the current last tick time. That uncached variant of the query directly
     * goes against the database (if possible) without any caching, this is faster for large numbers of results since
     * they don't have to be inserted into the cache. Though for other cases where recent fewer values are requested in
     * a higher frequency, the cached variant of the range query is normally faster.
     * 
     * from and to are inclusive. Null values are skipped.
     */
    IBooleanCloseableIterable getValuesCached(FDate from, FDate to);

    /**
     * from and to are inclusive
     */
    FDate getPreviousKeyWithSameValueBetween(FDate from, FDate to, boolean value);

    /**
     * from and to are inclusive
     */
    boolean getPreviousValueWithSameValueBetween(FDate from, FDate to, boolean value);

    /**
     * from and to are inclusive
     */
    IBooleanHistoricalEntry getPreviousEntryWithSameValueBetween(FDate from, FDate to, boolean value);

    /**
     * from and to are inclusive
     */
    FDate getPreviousKeyWithDifferentValueBetween(FDate from, FDate to, boolean value);

    /**
     * from and to are inclusive
     */
    boolean getPreviousValueWithDifferentValueBetween(FDate from, FDate to, boolean value);

    /**
     * from and to are inclusive
     */
    IBooleanHistoricalEntry getPreviousEntryWithDifferentValueBetween(FDate from, FDate to, boolean value);

    /**
     * key is inclusive
     */
    FDate getPreviousKeyWithSameValue(FDate key, int maxShiftBackUnits, boolean value);

    /**
     * key is inclusive
     */
    boolean getPreviousValueWithSameValue(FDate key, int maxShiftBackUnits, boolean value);

    /**
     * key is inclusive
     */
    IBooleanHistoricalEntry getPreviousEntryWithSameValue(FDate key, int maxShiftBackUnits, boolean value);

    /**
     * key is inclusive
     */
    FDate getPreviousKeyWithDifferentValue(FDate key, int maxShiftBackUnits, boolean value);

    /**
     * key is inclusive
     */
    boolean getPreviousValueWithDifferentValue(FDate key, int maxShiftBackUnits, boolean value);

    /**
     * key is inclusive
     */
    IBooleanHistoricalEntry getPreviousEntryWithDifferentValue(FDate key, int maxShiftBackUnits, boolean value);

    @SuppressWarnings("rawtypes")
    void copyQuerySettings(IBooleanHistoricalCacheQuery copyFrom);

    void resetQuerySettings();

    /**
     * This method bypasses the cache and directly computes the entry.
     */
    IBooleanHistoricalEntry computeEntry(FDate key);

    /**
     * This method bypasses the cache and directly computes the key.
     */
    FDate computeKey(FDate key);

    /**
     * This method bypasses the cache and directly computes the value.
     */
    boolean computeValue(FDate key);

    long size(FDate from, FDate to);

    long sizeCached(FDate from, FDate to);

}
