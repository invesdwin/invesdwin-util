package de.invesdwin.util.collections.loadingcache.historical;

import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.time.date.FDate;

public interface IBaseHistoricalCacheQuery {

    IBaseHistoricalCacheQuery setFutureNullEnabled();

    IBaseHistoricalCacheQueryWithFuture setFutureEnabled();


    FDate getKey(FDate key);

    FDate getPreviousKey(FDate key, int shiftBackUnits);

    IGenericIterable<FDate> getPreviousKeys(FDate key, int shiftBackUnits);

    IGenericIterable<FDate> getKeys(FDate from, FDate to);

    IGenericIterable<FDate> getKeysCached(FDate from, FDate to);

    /**
     * This method bypasses the cache and directly computes the key.
     */
    FDate computeKey(FDate key);

    long size(FDate from, FDate to);

    long sizeCached(FDate from, FDate to);

}
