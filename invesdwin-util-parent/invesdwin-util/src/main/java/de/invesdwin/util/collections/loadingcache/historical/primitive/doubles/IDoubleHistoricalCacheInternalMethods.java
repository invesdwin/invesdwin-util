package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles;

import de.invesdwin.util.collections.loadingcache.historical.primitive.IPrimitiveHistoricalCacheInternalMethods;
import de.invesdwin.util.collections.loadingcache.historical.key.IHistoricalCacheAdjustKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query.core.IDoubleHistoricalCacheQueryCore;
import de.invesdwin.util.math.expression.lambda.IEvaluateDoubleFDate;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;

public interface IDoubleHistoricalCacheInternalMethods
        extends IPrimitiveHistoricalCacheInternalMethods<IDoubleEntry> {

    IDoubleHistoricalCacheQueryCore getQueryCore();

    IDoubleHistoricalCacheShiftKeyProvider getShiftKeyProvider();

    IDoubleHistoricalCachePutProvider getPutProvider();

    IDoubleHistoricalValuesMap getValuesMap();

    IDoubleHistoricalCacheRangeQueryInterceptor getRangeQueryInterceptor();

    IDoubleHistoricalCacheNextQueryInterceptor getNextQueryInterceptor();

    IDoubleHistoricalCacheSizeQueryInterceptor getSizeQueryInterceptor();

    IEvaluateDoubleFDate newLoadValue();

    IEvaluateGenericFDate<IDoubleEntry> newComputeEntry();

    FDate calculatePreviousKey(FDate key);

    FDate calculateNextKey(FDate key);

    FDate innerCalculatePreviousKey(FDate key);

    FDate innerCalculateNextKey(FDate key);

    FDate adjustKey(FDate key);

    FDate getHighestAllowedKey(boolean update);

    boolean isAdjustedKey(FDate key);

    FDate extractKey(FDate key, double value);

    void remove(FDate key);

    void putDirectly(FDate key, IDoubleEntry value);

    void invokeRefreshIfRequested();

    boolean isThreadSafe();

    boolean isHighConcurrency();

    Integer getMaximumSize();

    void increaseMaximumSize(int maximumSize, String reason);

    IHistoricalCacheAdjustKeyProvider getAdjustKeyProvider();

    boolean isAlignKeys();

    int getParentIdentityHashCode();

    ADoubleHistoricalCache getParent();

}
