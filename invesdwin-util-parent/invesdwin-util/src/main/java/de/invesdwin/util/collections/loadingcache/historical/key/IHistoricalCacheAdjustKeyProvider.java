package de.invesdwin.util.collections.loadingcache.historical.key;

import de.invesdwin.util.time.date.FDate;

public interface IHistoricalCacheAdjustKeyProvider {

    boolean isAdjustedKey(FDate key);

    FDate adjustKey(FDate key);

    FDate maybeAdjustKey(FDate key);

    FDate newAlreadyAdjustedKey(FDate key);

    void clear();

    FDate getHighestAllowedKey(boolean update);

    FDate getPreviousHighestAllowedKey();

    boolean isAlreadyAdjustingKey();

}
