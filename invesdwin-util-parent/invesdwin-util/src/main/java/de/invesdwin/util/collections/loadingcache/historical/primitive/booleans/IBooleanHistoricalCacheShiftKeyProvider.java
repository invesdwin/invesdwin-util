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

    IBooleanHistoricalEntry maybeWrap(FDate key, boolean value);

    IBooleanHistoricalEntry maybeWrap(FDate key, IBooleanHistoricalEntry value);

    IBooleanHistoricalEntry maybeWrapLoadedNull(FDate key);

    IBooleanHistoricalEntry put(FDate previousKey, FDate valueKey, boolean value, IBooleanHistoricalEntry shiftKeyValueEntry,
            FDate nextKey);

    IBooleanHistoricalEntry put(FDate key, IBooleanHistoricalEntry value);

    IBooleanHistoricalEntry put(FDate key, boolean value);
    IBooleanHistoricalEntry putEmpty(FDate previousKey, FDate valueKey, IBooleanHistoricalEntry shiftKeyValueEntry,
            FDate nextKey);

}
