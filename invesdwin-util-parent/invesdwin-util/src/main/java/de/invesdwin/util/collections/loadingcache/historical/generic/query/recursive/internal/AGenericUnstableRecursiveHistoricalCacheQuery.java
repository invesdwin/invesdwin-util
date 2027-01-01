
package de.invesdwin.util.collections.loadingcache.historical.generic.query.recursive.internal;

import java.util.Iterator;

import javax.annotation.concurrent.GuardedBy;
import javax.annotation.concurrent.ThreadSafe;

import com.google.common.collect.PeekingIterator;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.Iterators;
import de.invesdwin.util.collections.eviction.EvictionMode;
import de.invesdwin.util.collections.eviction.IEvictionMap;
import de.invesdwin.util.collections.loadingcache.ALoadingCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.AGenericHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.listener.IHistoricalCacheOnClearListener;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQueryWithFuture;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.error.ResetCacheException;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.error.ResetCacheRuntimeException;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.recursive.AGenericRecursiveHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.recursive.IGenericRecursiveHistoricalCacheQuery;
import de.invesdwin.util.error.Throwables;
import de.invesdwin.util.math.Integers;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDates;

/**
 * This variation calculates the values according to recursionCount+unstableRecursionCount for each request. This makes
 * the calculation independent of the actual available history. The unstableRecursionCount should be chosen as small as
 * possible to not become a too large hit on performance.
 */
@ThreadSafe
public abstract class AGenericUnstableRecursiveHistoricalCacheQuery<V> implements IGenericRecursiveHistoricalCacheQuery<V> {

    private static final org.apache.logging.log4j.Logger LOG = org.apache.logging.log4j.LogManager
            .getLogger(AGenericUnstableRecursiveHistoricalCacheQuery.class);
    private static final Object NULL_VALUE = new Object();

    private final AGenericHistoricalCache<V> parent;
    private final int recursionCount;
    private final int unstableRecursionCount;

    private final IGenericHistoricalCacheQuery<V> parentQuery;
    private final IGenericHistoricalCacheQueryWithFuture<V> parentQueryWithFuture;

    private final AGenericHistoricalCache<FullRecursionKeysResult> fullRecursionKeysResults;
    private final IGenericHistoricalCacheQuery<FullRecursionKeysResult> fullRecursionKeysResultsQueryWithFutureNull;

    @GuardedBy("parent")
    private FDate fromRecursionKey;
    @GuardedBy("parent")
    private FDate firstAvailableKey;
    @GuardedBy("parent")
    private boolean firstAvailableKeyRequested;
    @GuardedBy("parent")
    private boolean recursionInProgress = false;
    @GuardedBy("parent")
    private FDate firstRecursionKey;
    @GuardedBy("parent")
    private FDate lastRecursionKey;
    @GuardedBy("parent")
    private int countResets = 0;

    //cache separately since the parent could encounter more evictions than this internal cache
    private ALoadingCache<FDate, V> cachedResults;
    private final IEvictionMap<FDate, V> cachedRecursionResults;

    public AGenericUnstableRecursiveHistoricalCacheQuery(final AGenericHistoricalCache<V> parent, final int recursionCount,
            final int unstableRecursionCount) {
        this.parent = parent;
        this.parent.setAlignKeys(true);
        if (recursionCount <= 0) {
            throw new IllegalArgumentException("recursionCount should be greater than zero: " + recursionCount);
        }
        this.recursionCount = recursionCount;
        if (unstableRecursionCount < 0) {
            throw new IllegalArgumentException(
                    "unstableRecursionCount should not be negative: " + unstableRecursionCount);
        }
        this.unstableRecursionCount = unstableRecursionCount;
        this.parentQuery = parent.query().setFutureNullEnabled();
        this.parentQueryWithFuture = parent.query().setFutureEnabled();
        this.cachedResults = new ALoadingCache<FDate, V>() {

            @Override
            protected boolean isThreadSafe() {
                return false;
            }

            @Override
            protected V loadValue(final FDate key) {
                return wrapNullableValue(internalGetPreviousValueByRecursion(key));
            }

            @Override
            protected Integer getInitialMaximumSize() {
                return Integers.max(recursionCount, parent.getMaximumSize());
            }

            @Override
            protected EvictionMode getEvictionMode() {
                return AGenericHistoricalCache.EVICTION_MODE;
            }

        };
        this.cachedRecursionResults = AGenericHistoricalCache.EVICTION_MODE
                .newMap(Integers.max(recursionCount, parent.getMaximumSize()));
        Assertions.checkTrue(parent.registerOnClearListener(new IHistoricalCacheOnClearListener() {
            @Override
            public void onClear() {
                synchronized (AGenericUnstableRecursiveHistoricalCacheQuery.this.parent) {
                    if (!recursionInProgress) {
                        clear();
                    }
                }
            }
        }));

        final int fullRecursionCount = recursionCount + unstableRecursionCount;
        this.fullRecursionKeysResults = new FullRecursionKeysCache(parent.getShiftKeyProvider().getParent(),
                fullRecursionCount);
        fullRecursionKeysResults.enableTrailingQueryCore();
        this.fullRecursionKeysResultsQueryWithFutureNull = fullRecursionKeysResults.query().setFutureNullEnabled();
        parent.increaseMaximumSize(fullRecursionCount * 2, "fullRecursionCount");
        parent.getPutProvider().registerPutListener(fullRecursionKeysResults);
    }

    @Override
    public FDate getKey(final FDate key) {
        return parentQuery.getKey(key);
    }

    @Override
    public void clear() {
        synchronized (parent) {
            resetForRetry();
            countResets = 0;
        }
    }

    protected void resetForRetry() {
        cachedResults.clear();
        cachedRecursionResults.clear();
        firstAvailableKey = null;
        firstAvailableKeyRequested = false;
    }

    @Override
    public int getRecursionCount() {
        return recursionCount;
    }

    @Override
    public Integer getUnstableRecursionCount() {
        return unstableRecursionCount;
    }

    @Override
    public V getPreviousValue(final FDate key, final FDate previousKey) {
        final V previous = getPreviousValueByRecursion(key, previousKey);
        return previous;
    }

    @Override
    public V getPreviousValueIfPresent(final FDate key, final FDate previousKey) {
        validatePreviousKey(key, previousKey);
        //never present
        return null;
    }

    private V getPreviousValueByRecursion(final FDate key, final FDate previousKey) {
        return getPreviousValueByRecusionTry(key, previousKey, 0);
    }

    private void validatePreviousKey(final FDate key, final FDate previousKey) {
        if (key != null && previousKey != null && previousKey.isAfterNotNullSafe(key)) {
            throw new IllegalArgumentException(
                    parent + ": previousKey [" + previousKey + "] cannot be after key [" + key + "]");
        }
    }

    private V getPreviousValueByRecusionTry(final FDate key, final FDate previousKey, final int tries) {
        validatePreviousKey(key, previousKey);
        try {
            synchronized (parent) {
                final FDate firstAvailableKey = getFirstAvailableKey();
                if (firstAvailableKey == null) {
                    //no data found
                    return null;
                }
                if (previousKey == null || previousKey.isBeforeOrEqualToNotNullSafe(firstAvailableKey)
                        && key.equalsNotNullSafe(previousKey)) {
                    return getInitialValue(previousKey);
                }

                if (recursionInProgress) {
                    return duringRecursion(key, previousKey, firstAvailableKey);
                } else {
                    recursionInProgress = true;
                    try {
                        fromRecursionKey = key;
                        return retryGetPreviousValueByRecursion(previousKey);
                    } finally {
                        fromRecursionKey = null;
                        recursionInProgress = false;
                        cachedRecursionResults.clear();
                    }
                }
            }
        } catch (final ResetCacheException e) {
            final int newTries = tries + 1;
            if (newTries <= AGenericContinuousRecursiveHistoricalCacheQuery.MAX_TRIES) {
                //CHECKSTYLE:OFF
                LOG.warn("{}: Trying {}. recovery from: {}", parent.toString(), newTries, e.toString());
                //CHECKSTYLE:ON
                try {
                    //give it some time, might be initializing
                    sleepForRetry(newTries);
                } catch (final InterruptedException e1) {
                    throw new RuntimeException(e1);
                }
                return getPreviousValueByRecusionTry(key, previousKey, newTries);
            } else {
                throw new RuntimeException(
                        parent.toString() + ": Unable to recover after " + newTries + " tries, giving up", e);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T wrapNullableValue(final T value) {
        return value == null ? (T) NULL_VALUE : value;
    }

    @SuppressWarnings("unchecked")
    private static <T> T unwrapNullableValue(final T value) {
        return value == NULL_VALUE ? null : value;
    }

    private void incrementResets(final Throwable e) {
        countResets++;
        //CHECKSTYLE:OFF
        LOG.warn(
                "{}: resetting {} for the {}. time now and retrying after exception [{}: {}], if this happens too often we might encounter bad performance due to inefficient caching",
                parent, getClass().getSimpleName(), countResets, e.getClass().getSimpleName(), e.getMessage());
        //CHECKSTYLE:ON
    }

    /**
     * Recovery sleep seam; subclasses may override to bound or count retry sleeps deterministically.
     */
    protected void sleepForRetry(final int newTries) throws InterruptedException {
        //give it some time, might be initializing
        AGenericContinuousRecursiveHistoricalCacheQuery.RETRY_SLEEP.sleep();
    }

    private V retryGetPreviousValueByRecursion(final FDate previousKey) throws ResetCacheException {
        try {
            //need to fetch adj previous key inside retry, since that is sometimes wrong
            final FDate adjPreviousKey = parentQueryWithFuture.getKey(previousKey);
            return unwrapNullableValue(cachedResults.get(adjPreviousKey));
        } catch (final Throwable t) {
            if (Throwables.isCausedByType(t, ResetCacheRuntimeException.class)) {
                incrementResets(t);
                resetForRetry();
                /*
                 * also clear parent so that correct adjPreviousKey can be determined, sometimes it returns a non
                 * existent value for weekends
                 */
                parent.clear();
                try {
                    final FDate adjPreviousKey = parentQueryWithFuture.getKey(previousKey);
                    return unwrapNullableValue(cachedResults.get(adjPreviousKey));
                } catch (final Throwable t1) {
                    if (Throwables.isCausedByType(t1, ResetCacheRuntimeException.class)) {
                        incrementResets(t1);
                        resetForRetry();
                        throw new ResetCacheException("Follow up " + ResetCacheRuntimeException.class.getSimpleName()
                                + " on retry after:" + t.toString(), t1);
                    }
                    throw t1;
                }
            } else {
                throw t;
            }
        }
    }

    private V duringRecursion(final FDate key, final FDate previousKey, final FDate firstAvailableKey) {
        final V cachedResult = cachedRecursionResults.get(previousKey);
        if (cachedResult != null) {
            return unwrapNullableValue(cachedResult);
        } else if (firstRecursionKey == null || previousKey.isBeforeOrEqualToNotNullSafe(firstRecursionKey)
                || lastRecursionKey == null || lastRecursionKey.equalsNotNullSafe(firstAvailableKey)
                || key.equalsNotNullSafe(previousKey)) {
            return getInitialValue(previousKey);
        } else {
            throw new ResetCacheRuntimeException(parent + ": the values between " + firstRecursionKey + " and "
                    + lastRecursionKey
                    + " should have been cached, maybe you are mixing an attachToNode and an indicator previous key query with different time frames: "
                    + previousKey);
        }
    }

    private V internalGetPreviousValueByRecursion(final FDate previousKey) {
        try {
            lastRecursionKey = previousKey;
            final Iterator<FDate> recursionKeysIterator = getFullRecursionKeysIterator(previousKey);
            if (firstRecursionKey == null || (firstRecursionKey.isAfterOrEqualToNotNullSafe(previousKey)
                    && previousKey.equalsNotNullSafe(fromRecursionKey))) {
                return getInitialValue(previousKey);
            }
            FDate curRecursionKey = null;
            V value = null;
            while (recursionKeysIterator.hasNext()) {
                //fill up the missing values
                curRecursionKey = recursionKeysIterator.next();
                value = parentQuery.computeValue(curRecursionKey);
                cachedRecursionResults.put(curRecursionKey, wrapNullableValue(value));
            }
            if (!lastRecursionKey.equalsNotNullSafe(curRecursionKey)) {
                throw new ResetCacheRuntimeException("lastRecursionKey[" + lastRecursionKey
                        + "] should be equal to curRecursionKey[" + curRecursionKey + "]");
            }
            return value;
        } finally {
            firstRecursionKey = null;
            lastRecursionKey = null;
        }
    }

    protected FDate getFirstAvailableKey() {
        if (firstAvailableKey == null && !firstAvailableKeyRequested) {
            this.firstAvailableKey = parentQueryWithFuture.getKey(FDates.MIN_DATE);
            firstAvailableKeyRequested = true;
        }
        return firstAvailableKey;
    }

    private Iterator<FDate> getFullRecursionKeysIterator(final FDate from) {
        final Iterator<FDate> iterator = newFullRecursionKeysIterator(from);
        if (iterator == null) {
            firstRecursionKey = null;
            return null;
        }
        final PeekingIterator<FDate> peekingIterator = Iterators.peekingIterator(iterator);
        if (!peekingIterator.hasNext()) {
            firstRecursionKey = null;
            return null;
        }
        firstRecursionKey = peekingIterator.peek();
        return peekingIterator;
    }

    protected Iterator<FDate> newFullRecursionKeysIterator(final FDate from) {
        if (shouldUseInitialValueInsteadOfFullRecursion()) {
            return null;
        } else {
            return fullRecursionKeysResultsQueryWithFutureNull.getValue(from).getFullRecursionKeys();
        }
    }

    protected abstract V getInitialValue(FDate previousKey);

    protected boolean shouldUseInitialValueInsteadOfFullRecursion() {
        return AGenericRecursiveHistoricalCacheQuery.DEFAULT_SHOULD_USE_INITIAL_VALUE_INSTEAD_OF_FULL_RECURSION;
    }

    @Override
    public FDate getOuterFirstRecursionKey() {
        return null;
    }

}
