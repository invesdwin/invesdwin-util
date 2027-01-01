package de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.query;

import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCacheQueryWithFuture;
import de.invesdwin.util.collections.iterable.IBooleanIterable;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanEntry;
import de.invesdwin.util.time.date.FDate;

public interface IBooleanHistoricalCacheQueryWithFuture
        extends IBaseHistoricalCacheQueryWithFuture, IBooleanHistoricalCacheQuery {

    @Override
    IBooleanHistoricalCacheQueryWithFuture setElementFilter(IBooleanHistoricalCacheQueryElementFilter elementFilter);

    /**
     * Warning: throws an exception since withFuture() was already called
     */
    @Deprecated
    @Override
    IBooleanHistoricalCacheQueryWithFuture setFutureNullEnabled();

    @Override
    IBooleanHistoricalCacheQueryWithFuture setFutureEnabled();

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
    IGenericIterable<FDate> getNextKeys(FDate key, int shiftForwardUnits);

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
    IBooleanEntry getNextEntry(FDate key, int shiftForwardUnits);

    /**
     * WARNING: getNextXyzCached should be preferred as that is normally faster. This variant of the query directly goes
     * against the database (if possible) without any caching, thus being slower on average for next queries.
     * 
     * Jumps the specified shiftForwardUnits to the future instead of only one unit. Null values are skipped.
     * 
     * key is inclusive
     */
    IBooleanIterable getNextValues(FDate key, int shiftForwardUnits);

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
    IGenericIterable<IBooleanEntry> getNextEntries(FDate key, int shiftForwardUnits);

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
    boolean getNextValue(FDate key, int shiftForwardUnits);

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
    IGenericIterable<FDate> getNextKeysCached(FDate key, int shiftForwardUnits);

    /**
     * Jumps the specified shiftForwardUnits to the future instead of only one unit.
     * 
     * key is inclusive
     * 
     * index 0 is the current value (above or equal to key), index 1 the next value and so on
     */
    IBooleanEntry getNextEntryCached(FDate key, int shiftForwardUnits);

    /**
     * Jumps the specified shiftForwardUnits to the future instead of only one unit. Null values are skipped.
     * 
     * key is inclusive
     */
    IBooleanIterable getNextValuesCached(FDate key, int shiftForwardUnits);

    /**
     * Skips null values for keys.
     * 
     * Fills the list with values from the future.
     * 
     * key is inclusive
     */
    IGenericIterable<IBooleanEntry> getNextEntriesCached(FDate key, int shiftForwardUnits);

    /**
     * Jumps the specified shiftForwardUnits to the future instead of only one unit.
     * 
     * key is inclusive
     * 
     * index 0 is the current value (above or equal to key), index 1 the next value and so on
     */
    boolean getNextValueCached(FDate key, int shiftForwardUnits);

}
