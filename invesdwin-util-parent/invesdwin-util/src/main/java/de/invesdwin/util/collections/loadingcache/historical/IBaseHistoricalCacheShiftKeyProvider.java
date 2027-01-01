package de.invesdwin.util.collections.loadingcache.historical;

import de.invesdwin.util.time.date.FDate;

public interface IBaseHistoricalCacheShiftKeyProvider {

    FDate calculatePreviousKey(FDate key);

    FDate calculateNextKey(FDate key);

    void clear();

    IBaseHistoricalCache getParent();

    IBaseHistoricalCacheQuery newKeysQueryInterceptor();

    /**
     * Non-allocating capability check answering whether {@link #newKeysQueryInterceptor()} would provide a query.
     */
    boolean hasKeysQueryInterceptor();

}
