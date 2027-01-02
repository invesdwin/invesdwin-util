package de.invesdwin.util.collections.loadingcache.historical.generic.query.recursive.pushing;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.loadingcache.historical.generic.AGenericHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.recursive.AGenericRecursiveHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.recursive.IGenericRecursiveHistoricalCacheQuery;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;

@ThreadSafe
public abstract class AGenericPushingRecursiveHistoricalCache<R extends AGenericPushingRecursiveHistoricalResult<?, ?, R>>
        extends AGenericHistoricalCache<R> {
    protected final IGenericHistoricalCache<?> parent;
    protected final int fullRecursionCount;
    protected final IGenericHistoricalCacheQuery<?> parentQuery;
    protected final IGenericRecursiveHistoricalCacheQuery<R> recursiveQuery;

    public AGenericPushingRecursiveHistoricalCache(final IGenericHistoricalCache<?> parent, final int fullRecursionCount) {
        this.parent = parent;
        this.fullRecursionCount = fullRecursionCount;
        this.parentQuery = parent.query().setFutureNullEnabled();
        setShiftKeyDelegate(parent, true);
        setAdjustKeyProvider(parent.getAdjustKeyProvider());
        this.recursiveQuery = new AGenericRecursiveHistoricalCacheQuery<R>(this, fullRecursionCount, null) {

            @Override
            protected R getInitialValue(final FDate previousKey) {
                final R result = newResult(previousKey, null, recursiveQuery);
                result.maybeInit();
                return result;
            }

            @Override
            protected boolean shouldUseInitialValueInsteadOfFullRecursion() {
                //calculate the initial value
                return true;
            }
        };
    }

    @Override
    public boolean isThreadSafe() {
        return parent.isThreadSafe();
    }

    @Override
    public boolean isHighConcurrency() {
        return parent.isHighConcurrency();
    }

    protected abstract R newResult(FDate key, FDate previousKey, IGenericRecursiveHistoricalCacheQuery<R> recursiveQuery);

    @Override
    protected IEvaluateGenericFDate<R> newLoadValue() {
        return pKey -> {
            final FDate key = pKey.asFDate();
            final FDate previousKey = parentQuery.getPreviousKey(key, 1);
            if (previousKey == null) {
                return newResult(key, previousKey, recursiveQuery);
            } else {
                final R previousValue = recursiveQuery.getPreviousValue(key, previousKey);
                return previousValue.pushToNext(key, previousKey);
            }
        };
    }

}
