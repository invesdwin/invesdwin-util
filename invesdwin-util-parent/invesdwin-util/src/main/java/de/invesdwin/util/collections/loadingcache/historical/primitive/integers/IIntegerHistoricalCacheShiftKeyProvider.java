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

    IIntegerEntry maybeWrap(FDate key, int value);

    IIntegerEntry maybeWrap(FDate key, IIntegerEntry value);

    IIntegerEntry maybeWrapMissing(FDate key);

    IIntegerEntry put(FDate previousKey, FDate valueKey, int value, IIntegerEntry shiftKeyValueEntry,
            FDate nextKey);

    IIntegerEntry put(FDate key, IIntegerEntry value);

    IIntegerEntry put(FDate key, int value);
    IIntegerEntry putMissing(FDate previousKey, FDate valueKey, IIntegerEntry shiftKeyValueEntry,
            FDate nextKey);

}
