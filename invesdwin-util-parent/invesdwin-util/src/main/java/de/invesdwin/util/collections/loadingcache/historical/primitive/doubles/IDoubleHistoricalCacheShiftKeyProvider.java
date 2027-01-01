package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles;

import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCacheShiftKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCacheQuery;
import de.invesdwin.util.time.date.FDate;

public interface IDoubleHistoricalCacheShiftKeyProvider extends IBaseHistoricalCacheShiftKeyProvider {

    FDate calculatePreviousKey(FDate key);

    FDate calculateNextKey(FDate key);

    void clear();

    IBaseHistoricalCache getParent();

    IBaseHistoricalCacheQuery newKeysQueryInterceptor();

    boolean hasKeysQueryInterceptor();

    IDoubleHistoricalEntry maybeWrap(FDate key, double value);

    IDoubleHistoricalEntry maybeWrap(FDate key, IDoubleHistoricalEntry value);

    IDoubleHistoricalEntry maybeWrapLoadedNull(FDate key);

    IDoubleHistoricalEntry put(FDate previousKey, FDate valueKey, double value, IDoubleHistoricalEntry shiftKeyValueEntry,
            FDate nextKey);

    IDoubleHistoricalEntry put(FDate key, IDoubleHistoricalEntry value);

    IDoubleHistoricalEntry put(FDate key, double value);
    IDoubleHistoricalEntry putEmpty(FDate previousKey, FDate valueKey, IDoubleHistoricalEntry shiftKeyValueEntry,
            FDate nextKey);

}
