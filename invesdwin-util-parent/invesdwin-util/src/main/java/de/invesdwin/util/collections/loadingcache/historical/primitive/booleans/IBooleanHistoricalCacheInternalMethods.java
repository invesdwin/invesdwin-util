package de.invesdwin.util.collections.loadingcache.historical.primitive.booleans;

import de.invesdwin.util.collections.loadingcache.historical.key.IHistoricalCacheAdjustKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.query.internal.IBooleanHistoricalCacheQueryCore;
import de.invesdwin.util.math.expression.lambda.IEvaluateBooleanNullableFDate;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;

public interface IBooleanHistoricalCacheInternalMethods {

    IBooleanHistoricalCacheQueryCore getQueryCore();

    IBooleanHistoricalCacheShiftKeyProvider getShiftKeyProvider();

    IBooleanHistoricalCachePutProvider getPutProvider();

    IBooleanHistoricalValuesMap getValuesMap();

    IBooleanHistoricalCacheRangeQueryInterceptor getRangeQueryInterceptor();

    IBooleanHistoricalCacheNextQueryInterceptor getNextQueryInterceptor();

    IBooleanHistoricalCacheSizeQueryInterceptor getSizeQueryInterceptor();

    IEvaluateBooleanNullableFDate newLoadValue();

    IEvaluateGenericFDate<IBooleanHistoricalEntry> newComputeEntry();

    FDate calculatePreviousKey(FDate key);

    FDate calculateNextKey(FDate key);

    FDate innerCalculatePreviousKey(FDate key);

    FDate innerCalculateNextKey(FDate key);

    FDate adjustKey(FDate key);

    FDate getHighestAllowedKey(boolean update);

    boolean isAdjustedKey(FDate key);

    FDate extractKey(FDate key, boolean value);

    void remove(FDate key);

    void putDirectly(FDate key, IBooleanHistoricalEntry value);

    void invokeRefreshIfRequested();

    boolean isThreadSafe();

    boolean isHighConcurrency();

    Integer getMaximumSize();

    void increaseMaximumSize(int maximumSize, String reason);

    IHistoricalCacheAdjustKeyProvider getAdjustKeyProvider();

    boolean isAlignKeys();

    int getParentIdentityHashCode();

    ABooleanHistoricalCache getParent();

}
