package de.invesdwin.util.collections.loadingcache.historical.generic.query;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core.IGenericHistoricalCacheQueryInternalMethods;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;

public interface IGenericHistoricalCacheQuery<V>
        extends IBaseHistoricalCacheQuery, IGenericHistoricalCacheQueryInternalMethods<V> {

    IGenericHistoricalCacheQuery<V> setElementFilter(IGenericHistoricalCacheQueryElementFilter<V> elementFilter);

    IGenericHistoricalCacheQuery<V> setFutureNullEnabled();

    IGenericHistoricalCacheQueryWithFuture<V> setFutureEnabled();

    IGenericHistoricalEntry<V> getEntry(FDate key);

    /**
     * Gets the entry only if it is available in cache, otherwise returns null if it would require computation.
     */
    IGenericHistoricalEntry<V> getEntryIfPresent(FDate key);

    V getValue(FDate key);

    IEvaluateGenericFDate<V> newGetValue();

    IEvaluateGenericFDate<FDate> newGetKey();

    IEvaluateGenericFDate<IGenericHistoricalEntry<V>> newGetEntry();

    ICloseableIterable<IGenericHistoricalEntry<V>> getEntries(Iterable<FDate> keys);

    ICloseableIterable<V> getValues(Iterable<FDate> keys);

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
    IGenericHistoricalEntry<V> getPreviousEntry(FDate key, int shiftBackUnits);

    /**
     * Jumps the specified shiftBackUnits to the past instead of only one unit. 0 results in current value.
     * 
     * key is inclusive
     * 
     * index 0 is the current value (below or equal to key), index 1 the previous value and so on
     */
    V getPreviousValue(FDate key, int shiftBackUnits);

    /**
     * key is inclusive
     */
    ICloseableIterable<IGenericHistoricalEntry<V>> getPreviousEntries(FDate key, int shiftBackUnits);

    /**
     * key is inclusive. Null values are skipped.
     */
    ICloseableIterable<V> getPreviousValues(FDate key, int shiftBackUnits);

    /**
     * from and to are inclusive
     */
    ICloseableIterable<FDate> getKeys(FDate from, FDate to);

    /**
     * from and to are inclusive
     */
    ICloseableIterable<IGenericHistoricalEntry<V>> getEntries(FDate from, FDate to);

    /**
     * from and to are inclusive. Null values are skipped.
     */
    ICloseableIterable<V> getValues(FDate from, FDate to);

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
    ICloseableIterable<IGenericHistoricalEntry<V>> getEntriesCached(FDate from, FDate to);

    /**
     * WARNING: getXyz range queries without "Cached" should be preferred as that is normally faster for large numbers
     * of results or if they are far away from the current last tick time. That uncached variant of the query directly
     * goes against the database (if possible) without any caching, this is faster for large numbers of results since
     * they don't have to be inserted into the cache. Though for other cases where recent fewer values are requested in
     * a higher frequency, the cached variant of the range query is normally faster.
     * 
     * from and to are inclusive. Null values are skipped.
     */
    ICloseableIterable<V> getValuesCached(FDate from, FDate to);

    /**
     * from and to are inclusive
     */
    FDate getPreviousKeyWithSameValueBetween(FDate from, FDate to, V value);

    /**
     * from and to are inclusive
     */
    V getPreviousValueWithSameValueBetween(FDate from, FDate to, V value);

    /**
     * from and to are inclusive
     */
    IGenericHistoricalEntry<V> getPreviousEntryWithSameValueBetween(FDate from, FDate to, V value);

    /**
     * from and to are inclusive
     */
    FDate getPreviousKeyWithDifferentValueBetween(FDate from, FDate to, V value);

    /**
     * from and to are inclusive
     */
    V getPreviousValueWithDifferentValueBetween(FDate from, FDate to, V value);

    /**
     * from and to are inclusive
     */
    IGenericHistoricalEntry<V> getPreviousEntryWithDifferentValueBetween(FDate from, FDate to, V value);

    /**
     * key is inclusive
     */
    FDate getPreviousKeyWithSameValue(FDate key, int maxShiftBackUnits, V value);

    /**
     * key is inclusive
     */
    V getPreviousValueWithSameValue(FDate key, int maxShiftBackUnits, V value);

    /**
     * key is inclusive
     */
    IGenericHistoricalEntry<V> getPreviousEntryWithSameValue(FDate key, int maxShiftBackUnits, V value);

    /**
     * key is inclusive
     */
    FDate getPreviousKeyWithDifferentValue(FDate key, int maxShiftBackUnits, V value);

    /**
     * key is inclusive
     */
    V getPreviousValueWithDifferentValue(FDate key, int maxShiftBackUnits, V value);

    /**
     * key is inclusive
     */
    IGenericHistoricalEntry<V> getPreviousEntryWithDifferentValue(FDate key, int maxShiftBackUnits, V value);

    @SuppressWarnings("rawtypes")
    void copyQuerySettings(IGenericHistoricalCacheQuery copyFrom);

    void resetQuerySettings();

    /**
     * This method bypasses the cache and directly computes the entry.
     */
    IGenericHistoricalEntry<V> computeEntry(FDate key);

    /**
     * This method bypasses the cache and directly computes the key.
     */
    FDate computeKey(FDate key);

    /**
     * This method bypasses the cache and directly computes the value.
     */
    V computeValue(FDate key);

    long size(FDate from, FDate to);

    long sizeCached(FDate from, FDate to);

}
