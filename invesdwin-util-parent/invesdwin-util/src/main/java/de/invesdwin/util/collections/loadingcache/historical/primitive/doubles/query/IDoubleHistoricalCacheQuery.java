package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query;

import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCacheQuery;
import de.invesdwin.util.collections.iterable.IDoubleIterable;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query.internal.IDoubleHistoricalCacheQueryInternalMethods;
import de.invesdwin.util.math.expression.lambda.IEvaluateDoubleFDate;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;

public interface IDoubleHistoricalCacheQuery
        extends IBaseHistoricalCacheQuery, IDoubleHistoricalCacheQueryInternalMethods {

    IDoubleHistoricalCacheQuery setElementFilter(IDoubleHistoricalCacheQueryElementFilter elementFilter);

    IDoubleHistoricalCacheQuery setFutureNullEnabled();

    IDoubleHistoricalCacheQueryWithFuture setFutureEnabled();

    IDoubleEntry getEntry(FDate key);

    /**
     * Gets the entry only if it is available in cache, otherwise returns null if it would require computation.
     */
    IDoubleEntry getEntryIfPresent(FDate key);

    double getValue(FDate key);

    IEvaluateDoubleFDate newGetValue();

    IEvaluateGenericFDate<FDate> newGetKey();

    IEvaluateGenericFDate<IDoubleEntry> newGetEntry();

    IGenericIterable<IDoubleEntry> getEntries(Iterable<FDate> keys);

    IDoubleIterable getValues(Iterable<FDate> keys);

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
    IDoubleEntry getPreviousEntry(FDate key, int shiftBackUnits);

    /**
     * Jumps the specified shiftBackUnits to the past instead of only one unit. 0 results in current value.
     * 
     * key is inclusive
     * 
     * index 0 is the current value (below or equal to key), index 1 the previous value and so on
     */
    double getPreviousValue(FDate key, int shiftBackUnits);

    /**
     * key is inclusive
     */
    IGenericIterable<IDoubleEntry> getPreviousEntries(FDate key, int shiftBackUnits);

    /**
     * key is inclusive. Null values are skipped.
     */
    IDoubleIterable getPreviousValues(FDate key, int shiftBackUnits);

    /**
     * from and to are inclusive
     */
    IGenericIterable<FDate> getKeys(FDate from, FDate to);

    /**
     * from and to are inclusive
     */
    IGenericIterable<IDoubleEntry> getEntries(FDate from, FDate to);

    /**
     * from and to are inclusive. Null values are skipped.
     */
    IDoubleIterable getValues(FDate from, FDate to);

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
    IGenericIterable<IDoubleEntry> getEntriesCached(FDate from, FDate to);

    /**
     * WARNING: getXyz range queries without "Cached" should be preferred as that is normally faster for large numbers
     * of results or if they are far away from the current last tick time. That uncached variant of the query directly
     * goes against the database (if possible) without any caching, this is faster for large numbers of results since
     * they don't have to be inserted into the cache. Though for other cases where recent fewer values are requested in
     * a higher frequency, the cached variant of the range query is normally faster.
     * 
     * from and to are inclusive. Null values are skipped.
     */
    IDoubleIterable getValuesCached(FDate from, FDate to);

    /**
     * from and to are inclusive
     */
    FDate getPreviousKeyWithSameValueBetween(FDate from, FDate to, double value);

    /**
     * from and to are inclusive
     */
    double getPreviousValueWithSameValueBetween(FDate from, FDate to, double value);

    /**
     * from and to are inclusive
     */
    IDoubleEntry getPreviousEntryWithSameValueBetween(FDate from, FDate to, double value);

    /**
     * from and to are inclusive
     */
    FDate getPreviousKeyWithDifferentValueBetween(FDate from, FDate to, double value);

    /**
     * from and to are inclusive
     */
    double getPreviousValueWithDifferentValueBetween(FDate from, FDate to, double value);

    /**
     * from and to are inclusive
     */
    IDoubleEntry getPreviousEntryWithDifferentValueBetween(FDate from, FDate to, double value);

    /**
     * key is inclusive
     */
    FDate getPreviousKeyWithSameValue(FDate key, int maxShiftBackUnits, double value);

    /**
     * key is inclusive
     */
    double getPreviousValueWithSameValue(FDate key, int maxShiftBackUnits, double value);

    /**
     * key is inclusive
     */
    IDoubleEntry getPreviousEntryWithSameValue(FDate key, int maxShiftBackUnits, double value);

    /**
     * key is inclusive
     */
    FDate getPreviousKeyWithDifferentValue(FDate key, int maxShiftBackUnits, double value);

    /**
     * key is inclusive
     */
    double getPreviousValueWithDifferentValue(FDate key, int maxShiftBackUnits, double value);

    /**
     * key is inclusive
     */
    IDoubleEntry getPreviousEntryWithDifferentValue(FDate key, int maxShiftBackUnits, double value);

    @SuppressWarnings("rawtypes")
    void copyQuerySettings(IDoubleHistoricalCacheQuery copyFrom);

    void resetQuerySettings();

    /**
     * This method bypasses the cache and directly computes the entry.
     */
    IDoubleEntry computeEntry(FDate key);

    /**
     * This method bypasses the cache and directly computes the key.
     */
    FDate computeKey(FDate key);

    /**
     * This method bypasses the cache and directly computes the value.
     */
    double computeValue(FDate key);

    long size(FDate from, FDate to);

    long sizeCached(FDate from, FDate to);

}
