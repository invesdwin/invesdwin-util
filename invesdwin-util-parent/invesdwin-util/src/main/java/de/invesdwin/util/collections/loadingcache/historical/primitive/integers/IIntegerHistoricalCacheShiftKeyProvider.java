package de.invesdwin.util.collections.loadingcache.historical.primitive.integers;

import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCacheShiftKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCacheQuery;
import de.invesdwin.util.time.date.FDate;

public interface IIntegerHistoricalCacheShiftKeyProvider extends IBaseHistoricalCacheShiftKeyProvider {

    FDate calculatePreviousKey(FDate key);

    FDate calculateNextKey(FDate key);

    void clear();

    IBaseHistoricalCache getParent();

    IBaseHistoricalCacheQuery newKeysQueryInterceptor();

    boolean hasKeysQueryInterceptor();

    IIntegerHistoricalEntry maybeWrap(FDate key, int value);

    IIntegerHistoricalEntry maybeWrap(FDate key, IIntegerHistoricalEntry value);

    IIntegerHistoricalEntry maybeWrapLoadedNull(FDate key);

    IIntegerHistoricalEntry put(FDate previousKey, FDate valueKey, int value, IIntegerHistoricalEntry shiftKeyValueEntry,
            FDate nextKey);

    IIntegerHistoricalEntry put(FDate key, IIntegerHistoricalEntry value);

    IIntegerHistoricalEntry put(FDate key, int value);
    IIntegerHistoricalEntry putEmpty(FDate previousKey, FDate valueKey, IIntegerHistoricalEntry shiftKeyValueEntry,
            FDate nextKey);

}
