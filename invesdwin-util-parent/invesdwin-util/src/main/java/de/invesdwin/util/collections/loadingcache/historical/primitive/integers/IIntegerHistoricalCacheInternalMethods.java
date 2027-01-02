package de.invesdwin.util.collections.loadingcache.historical.primitive.integers;

import de.invesdwin.util.collections.loadingcache.historical.primitive.IPrimitiveHistoricalCacheInternalMethods;
import de.invesdwin.util.collections.loadingcache.historical.key.IHistoricalCacheAdjustKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.query.core.IIntegerHistoricalCacheQueryCore;
import de.invesdwin.util.math.expression.lambda.IEvaluateIntegerFDate;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;

public interface IIntegerHistoricalCacheInternalMethods
        extends IPrimitiveHistoricalCacheInternalMethods<IIntegerEntry> {

    IIntegerHistoricalCacheQueryCore getQueryCore();

    IIntegerHistoricalCacheShiftKeyProvider getShiftKeyProvider();

    IIntegerHistoricalCachePutProvider getPutProvider();

    IIntegerHistoricalValuesMap getValuesMap();

    IIntegerHistoricalCacheRangeQueryInterceptor getRangeQueryInterceptor();

    IIntegerHistoricalCacheNextQueryInterceptor getNextQueryInterceptor();

    IIntegerHistoricalCacheSizeQueryInterceptor getSizeQueryInterceptor();

    IEvaluateIntegerFDate newLoadValue();

    IEvaluateGenericFDate<IIntegerEntry> newComputeEntry();

    FDate calculatePreviousKey(FDate key);

    FDate calculateNextKey(FDate key);

    FDate innerCalculatePreviousKey(FDate key);

    FDate innerCalculateNextKey(FDate key);

    FDate adjustKey(FDate key);

    FDate getHighestAllowedKey(boolean update);

    boolean isAdjustedKey(FDate key);

    FDate extractKey(FDate key, int value);

    void remove(FDate key);

    void putDirectly(FDate key, IIntegerEntry value);

    void invokeRefreshIfRequested();

    boolean isThreadSafe();

    boolean isHighConcurrency();

    Integer getMaximumSize();

    void increaseMaximumSize(int maximumSize, String reason);

    IHistoricalCacheAdjustKeyProvider getAdjustKeyProvider();

    boolean isAlignKeys();

    int getParentIdentityHashCode();

    AIntegerHistoricalCache getParent();

}
