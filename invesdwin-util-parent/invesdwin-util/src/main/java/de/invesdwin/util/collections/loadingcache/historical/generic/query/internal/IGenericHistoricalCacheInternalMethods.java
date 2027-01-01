package de.invesdwin.util.collections.loadingcache.historical.generic.query.internal;

import de.invesdwin.util.collections.loadingcache.ILoadingCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.AGenericHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.interceptor.IGenericHistoricalCacheNextQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.generic.interceptor.IGenericHistoricalCachePreviousKeysQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.generic.interceptor.IGenericHistoricalCacheRangeQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.generic.interceptor.IGenericHistoricalCacheSizeQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.IGenericHistoricalCacheAdjustKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.IGenericHistoricalCachePutProvider;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core.IGenericHistoricalCacheQueryCore;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;

public interface IGenericHistoricalCacheInternalMethods<V> {

    IGenericHistoricalCacheRangeQueryInterceptor<V> getRangeQueryInterceptor();

    IGenericHistoricalCachePreviousKeysQueryInterceptor getPreviousKeysQueryInterceptor();

    IGenericHistoricalCacheNextQueryInterceptor<V> getNextQueryInterceptor();

    IGenericHistoricalCacheSizeQueryInterceptor getSizeQueryInterceptor();

    FDate calculatePreviousKey(FDate key);

    FDate calculateNextKey(FDate key);

    ILoadingCache<FDate, IGenericHistoricalEntry<V>> getValuesMap();

    FDate adjustKey(FDate key);

    FDate getHighestAllowedKey(boolean update);

    boolean isAdjustedKey(FDate key);

    void remove(FDate key);

    FDate extractKey(FDate key, V value);

    boolean isThreadSafe();

    boolean isHighConcurrency();

    Integer getMaximumSize();

    void increaseMaximumSize(int maximumSize, String reason);

    IGenericHistoricalCacheQuery<?> newKeysQueryInterceptor();

    IEvaluateGenericFDate<IGenericHistoricalEntry<V>> newComputeEntry();

    IGenericHistoricalCachePutProvider<V> getPutProvider();

    IGenericHistoricalCacheQueryCore<V> getQueryCore();

    IEvaluateGenericFDate<V> newLoadValue();

    FDate innerCalculatePreviousKey(FDate key);

    FDate innerCalculateNextKey(FDate key);

    void invokeRefreshIfRequested();

    void putDirectly(FDate key, IGenericHistoricalEntry<V> value);

    IGenericHistoricalCacheAdjustKeyProvider getAdjustKeyProvider();

    AGenericHistoricalCache<V> getParent();

    boolean isAlignKeys();

    int getParentIdentityHashCode();

}
