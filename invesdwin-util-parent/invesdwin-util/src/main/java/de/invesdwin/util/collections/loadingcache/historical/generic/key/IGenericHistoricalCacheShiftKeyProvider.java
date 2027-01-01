package de.invesdwin.util.collections.loadingcache.historical.generic.key;

import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCacheShiftKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQuery;
import de.invesdwin.util.time.date.FDate;

public interface IGenericHistoricalCacheShiftKeyProvider<V> extends IBaseHistoricalCacheShiftKeyProvider {

    FDate calculatePreviousKey(FDate key);

    FDate calculateNextKey(FDate key);

    void clear();

    IGenericHistoricalCache<?> getParent();

    IGenericHistoricalCacheQuery<?> newKeysQueryInterceptor();

    /**
     * Non-allocating capability check answering whether {@link #newKeysQueryInterceptor()} would provide a query.
     */
    boolean hasKeysQueryInterceptor();

    IGenericHistoricalEntry<V> maybeWrap(FDate key, V value);

    IGenericHistoricalEntry<V> maybeWrap(FDate key, IGenericHistoricalEntry<V> value);

    IGenericHistoricalEntry<V> put(FDate previousKey, FDate valueKey, V value, IGenericHistoricalEntry<V> shiftKeyValueEntry,
            FDate nextKey);

    IGenericHistoricalEntry<V> put(FDate key, IGenericHistoricalEntry<V> value);

    IGenericHistoricalEntry<V> put(FDate key, V value);

}
