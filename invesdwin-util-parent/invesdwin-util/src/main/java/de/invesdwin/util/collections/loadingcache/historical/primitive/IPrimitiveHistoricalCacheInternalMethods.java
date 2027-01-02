package de.invesdwin.util.collections.loadingcache.historical.primitive;

import de.invesdwin.util.collections.loadingcache.ILoadingCache;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;

public interface IPrimitiveHistoricalCacheInternalMethods<E extends IPrimitiveHistoricalEntry> {

    ILoadingCache<FDate, E> getValuesMap();

    IEvaluateGenericFDate<E> newComputeEntry();

    FDate calculatePreviousKey(FDate key);

    FDate calculateNextKey(FDate key);

    FDate getHighestAllowedKey(boolean update);

}
