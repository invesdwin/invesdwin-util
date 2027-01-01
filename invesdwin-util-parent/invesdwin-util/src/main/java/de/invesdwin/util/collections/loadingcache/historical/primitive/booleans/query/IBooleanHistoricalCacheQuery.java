package de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.query;

import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCacheQuery;
import de.invesdwin.util.collections.iterable.IBooleanIterable;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.query.internal.IBooleanHistoricalCacheQueryInternalMethods;
import de.invesdwin.util.math.expression.lambda.IEvaluateBooleanFDate;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;

public interface IBooleanHistoricalCacheQuery
        extends IBaseHistoricalCacheQuery, IBooleanHistoricalCacheQueryInternalMethods {

    IBooleanHistoricalCacheQuery setElementFilter(IBooleanHistoricalCacheQueryElementFilter elementFilter);

    IBooleanHistoricalCacheQuery setFutureNullEnabled();

    IBooleanHistoricalCacheQueryWithFuture setFutureEnabled();

    IBooleanEntry getEntry(FDate key);

    /**
     * Gets the entry only if it is available in cache, otherwise returns null if it would require computation.
     */
    IBooleanEntry getEntryIfPresent(FDate key);

    boolean getValue(FDate key);

    IEvaluateBooleanFDate newGetValue();

    IEvaluateGenericFDate<FDate> newGetKey();

    IEvaluateGenericFDate<IBooleanEntry> newGetEntry();

    IGenericIterable<IBooleanEntry> getEntries(Iterable<FDate> keys);

    IBooleanIterable getValues(Iterable<FDate> keys);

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
    IBooleanEntry getPreviousEntry(FDate key, int shiftBackUnits);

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
    IGenericIterable<IBooleanEntry> getPreviousEntries(FDate key, int shiftBackUnits);

    /**
     * key is inclusive. Null values are skipped.
     */
    IBooleanIterable getPreviousValues(FDate key, int shiftBackUnits);

    /**
     * from and to are inclusive
     */
    IGenericIterable<FDate> getKeys(FDate from, FDate to);

    /**
     * from and to are inclusive
     */
    IGenericIterable<IBooleanEntry> getEntries(FDate from, FDate to);

    /**
     * from and to are inclusive. Null values are skipped.
     */
    IBooleanIterable getValues(FDate from, FDate to);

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
    IGenericIterable<IBooleanEntry> getEntriesCached(FDate from, FDate to);

    /**
     * WARNING: getXyz range queries without "Cached" should be preferred as that is normally faster for large numbers
     * of results or if they are far away from the current last tick time. That uncached variant of the query directly
     * goes against the database (if possible) without any caching, this is faster for large numbers of results since
     * they don't have to be inserted into the cache. Though for other cases where recent fewer values are requested in
     * a higher frequency, the cached variant of the range query is normally faster.
     * 
     * from and to are inclusive. Null values are skipped.
     */
    IBooleanIterable getValuesCached(FDate from, FDate to);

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
    IBooleanEntry getPreviousEntryWithSameValueBetween(FDate from, FDate to, boolean value);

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
    IBooleanEntry getPreviousEntryWithDifferentValueBetween(FDate from, FDate to, boolean value);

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
    IBooleanEntry getPreviousEntryWithSameValue(FDate key, int maxShiftBackUnits, boolean value);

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
    IBooleanEntry getPreviousEntryWithDifferentValue(FDate key, int maxShiftBackUnits, boolean value);

    @SuppressWarnings("rawtypes")
    void copyQuerySettings(IBooleanHistoricalCacheQuery copyFrom);

    void resetQuerySettings();

    /**
     * This method bypasses the cache and directly computes the entry.
     */
    IBooleanEntry computeEntry(FDate key);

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
