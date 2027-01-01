package de.invesdwin.util.collections.loadingcache.historical.generic.query;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCacheQueryWithFuture;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.time.date.FDate;

public interface IGenericHistoricalCacheQueryWithFuture<V>
        extends IBaseHistoricalCacheQueryWithFuture, IGenericHistoricalCacheQuery<V> {

    @Override
    IGenericHistoricalCacheQueryWithFuture<V> setElementFilter(IGenericHistoricalCacheQueryElementFilter<V> elementFilter);

    /**
     * Warning: throws an exception since withFuture() was already called
     */
    @Deprecated
    @Override
    IGenericHistoricalCacheQueryWithFuture<V> setFutureNullEnabled();

    @Override
    IGenericHistoricalCacheQueryWithFuture<V> setFutureEnabled();

    /**
     * WARNING: getNextXyzCached should be preferred as that is normally faster. This variant of the query directly goes
     * against the database (if possible) without any caching, thus being slower on average for next queries.
     * 
     * Jumps the specified shiftForwardUnits to the future instead of only one unit.
     * 
     * key is inclusive
     * 
     * index 0 is the current value (above or equal to key), index 1 the next value and so on
     */
    FDate getNextKey(FDate key, int shiftForwardUnits);

    /**
     * WARNING: getNextXyzCached should be preferred as that is normally faster. This variant of the query directly goes
     * against the database (if possible) without any caching, thus being slower on average for next queries.
     * 
     * Skips null values for keys.
     * 
     * Fills the list with keys from the future.
     * 
     * key is inclusive
     */
    ICloseableIterable<FDate> getNextKeys(FDate key, int shiftForwardUnits);

    /**
     * WARNING: getNextXyzCached should be preferred as that is normally faster. This variant of the query directly goes
     * against the database (if possible) without any caching, thus being slower on average for next queries.
     * 
     * Jumps the specified shiftForwardUnits to the future instead of only one unit.
     * 
     * key is inclusive
     * 
     * index 0 is the current value (above or equal to key), index 1 the next value and so on
     */
    IGenericHistoricalEntry<V> getNextEntry(FDate key, int shiftForwardUnits);

    /**
     * WARNING: getNextXyzCached should be preferred as that is normally faster. This variant of the query directly goes
     * against the database (if possible) without any caching, thus being slower on average for next queries.
     * 
     * Jumps the specified shiftForwardUnits to the future instead of only one unit. Null values are skipped.
     * 
     * key is inclusive
     */
    ICloseableIterable<V> getNextValues(FDate key, int shiftForwardUnits);

    /**
     * WARNING: getNextXyzCached should be preferred as that is normally faster. This variant of the query directly goes
     * against the database (if possible) without any caching, thus being slower on average for next queries.
     * 
     * Skips null values for keys.
     * 
     * Fills the list with values from the future.
     * 
     * key is inclusive
     */
    ICloseableIterable<IGenericHistoricalEntry<V>> getNextEntries(FDate key, int shiftForwardUnits);

    /**
     * WARNING: getNextXyzCached should be preferred as that is normally faster. This variant of the query directly goes
     * against the database (if possible) without any caching, thus being slower on average for next queries.
     * 
     * Jumps the specified shiftForwardUnits to the future instead of only one unit.
     * 
     * key is inclusive
     * 
     * index 0 is the current value (above or equal to key), index 1 the next value and so on
     */
    V getNextValue(FDate key, int shiftForwardUnits);

    /**
     * Jumps the specified shiftForwardUnits to the future instead of only one unit.
     * 
     * key is inclusive
     * 
     * index 0 is the current value (above or equal to key), index 1 the next value and so on
     */
    FDate getNextKeyCached(FDate key, int shiftForwardUnits);

    /**
     * Skips null values for keys.
     * 
     * Fills the list with keys from the future.
     * 
     * key is inclusive
     */
    ICloseableIterable<FDate> getNextKeysCached(FDate key, int shiftForwardUnits);

    /**
     * Jumps the specified shiftForwardUnits to the future instead of only one unit.
     * 
     * key is inclusive
     * 
     * index 0 is the current value (above or equal to key), index 1 the next value and so on
     */
    IGenericHistoricalEntry<V> getNextEntryCached(FDate key, int shiftForwardUnits);

    /**
     * Jumps the specified shiftForwardUnits to the future instead of only one unit. Null values are skipped.
     * 
     * key is inclusive
     */
    ICloseableIterable<V> getNextValuesCached(FDate key, int shiftForwardUnits);

    /**
     * Skips null values for keys.
     * 
     * Fills the list with values from the future.
     * 
     * key is inclusive
     */
    ICloseableIterable<IGenericHistoricalEntry<V>> getNextEntriesCached(FDate key, int shiftForwardUnits);

    /**
     * Jumps the specified shiftForwardUnits to the future instead of only one unit.
     * 
     * key is inclusive
     * 
     * index 0 is the current value (above or equal to key), index 1 the next value and so on
     */
    V getNextValueCached(FDate key, int shiftForwardUnits);

}
