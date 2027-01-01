package de.invesdwin.util.collections.loadingcache.historical.primitive.booleans;

import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCacheShiftKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCacheQuery;
import de.invesdwin.util.time.date.FDate;

public interface IBooleanHistoricalCacheShiftKeyProvider extends IBaseHistoricalCacheShiftKeyProvider {

    FDate calculatePreviousKey(FDate key);

    FDate calculateNextKey(FDate key);

    void clear();

    IBaseHistoricalCache getParent();

    IBaseHistoricalCacheQuery newKeysQueryInterceptor();

    boolean hasKeysQueryInterceptor();

    IBooleanEntry maybeWrap(FDate key, boolean value);

    IBooleanEntry maybeWrap(FDate key, IBooleanEntry value);

    IBooleanEntry maybeWrapMissing(FDate key);

    IBooleanEntry put(FDate previousKey, FDate valueKey, boolean value, IBooleanEntry shiftKeyValueEntry,
            FDate nextKey);

    IBooleanEntry put(FDate key, IBooleanEntry value);

    IBooleanEntry put(FDate key, boolean value);
    IBooleanEntry putMissing(FDate previousKey, FDate valueKey, IBooleanEntry shiftKeyValueEntry,
            FDate nextKey);

}
