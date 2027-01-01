package de.invesdwin.util.collections.loadingcache.historical.generic.query.recursive.internal;

import java.util.NavigableMap;

import javax.annotation.concurrent.GuardedBy;
import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.eviction.EvictionMode;
import de.invesdwin.util.collections.factory.ILockCollectionFactory;
import de.invesdwin.util.collections.iterable.buffer.BufferingIterator;
import de.invesdwin.util.collections.iterable.buffer.IBufferingIterator;
import de.invesdwin.util.collections.loadingcache.ALoadingCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.AGenericHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.IGenericHistoricalCacheAdjustKeyProvider;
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
import de.invesdwin.util.time.date.FTimeUnit;
import de.invesdwin.util.time.duration.Duration;
import de.invesdwin.util.time.range.TimeRange;
import io.netty.util.concurrent.FastThreadLocal;

/**
 * This variation calculates the values continuously when possible by using the previous value from the cache thus
 * making the queries faster than the unstable variation.
 */
@ThreadSafe
public abstract class AGenericContinuousRecursiveHistoricalCacheQuery<V> implements IGenericRecursiveHistoricalCacheQuery<V> {

    public static final Duration RETRY_SLEEP = Duration.ONE_SECOND;
    public static final int MAX_TRIES = 10;
    /**
     * we should use 10 times the lookback period (bars count) in order to get 7 decimal points of accuracy against
     * calculating from the beginning of history (measured on lowpass indicator)
     */
    private static final int RECURSION_COUNT_LOOKBACK_MULTIPLICATOR = 10;

    /**
     * Zorro has UnstablePeriod at a default of 40
     * 
     * http://zorro-trader.com/manual/en/lookback.htm
     * 
     * talib suggests 100 for most indicators
     * 
     * https://ta-lib.org/d_api/ta_setunstableperiod.html
     */
    private static final int MIN_RECURSION_LOOKBACK = 100;
    /**
     * Don't multiply by 10 or very large recursion lookbacks.
     */
    private static final Integer MAX_RECURSION_MULTIPLIED_LOOKBACK = 10000;
    private static final Integer MAX_RECURSION_LOOKBACK_LIMIT = 20000;
    private static final int LARGE_RECALCULATION_WARNING_THRESHOLD = 10;

    private static final FastThreadLocal<FDate> OUTER_FIRST_RECURSION_KEY = new FastThreadLocal<>();

    private static final org.apache.logging.log4j.Logger LOG = org.apache.logging.log4j.LogManager
            .getLogger(AGenericContinuousRecursiveHistoricalCacheQuery.class);
    private static final Object NULL_VALUE = new Object();

    private final AGenericHistoricalCache<V> parent;
    private final int recursionCount;
    @GuardedBy("parent")
    private boolean recursionInProgress = false;
    @GuardedBy("parent")
    private FDate firstRecursionKey;
    @GuardedBy("parent")
    private boolean outerFirstRecursionKeySet;
    @GuardedBy("parent")
    private FDate lastRecursionKey;
    //BTreeMap has problems with removing first entry so we use TreeMap
    @GuardedBy("parent")
    private final NavigableMap<FDate, V> highestRecursionResultsAsc = ILockCollectionFactory.getInstance(false)
            .newTreeMap(FDate.COMPARATOR.asNotNullSafe());
    private final int maxHighestRecursionResultsCount;
    @GuardedBy("parent")
    private boolean shouldAppendHighestRecursionResults;
    @GuardedBy("parent")
    private FDate firstAvailableKey;
    @GuardedBy("parent")
    private boolean firstAvailableKeyRequested;
    @GuardedBy("parent")
    private int countResets = 0;

    //cache separately since the parent could encounter more evictions than this internal cache
    @GuardedBy("parent")
    private final ALoadingCache<FDate, V> cachedRecursionResults;
    @GuardedBy("parent")
    private int largeRecalculationsCount = 0;

    private final IGenericHistoricalCacheQuery<V> parentQuery;
    private final IGenericHistoricalCacheQueryWithFuture<V> parentQueryWithFuture;

    public AGenericContinuousRecursiveHistoricalCacheQuery(final AGenericHistoricalCache<V> parent, final int recursionCount) {
        this.parent = parent;
        this.parent.setAlignKeys(true);
        if (recursionCount <= 0) {
            throw new IllegalArgumentException("recursionCount should be greater than zero: " + recursionCount);
        }
        this.recursionCount = newContinuousUnstablePeriod(recursionCount,
                shouldUseInitialValueInsteadOfFullRecursion());
        this.maxHighestRecursionResultsCount = Integer.max(recursionCount, MIN_RECURSION_LOOKBACK);
        this.parentQuery = parent.query().setFutureNullEnabled();
        this.parentQueryWithFuture = parent.query().setFutureEnabled();
        this.cachedRecursionResults = new ALoadingCache<FDate, V>() {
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
        Assertions.checkTrue(parent.registerOnClearListener(new IHistoricalCacheOnClearListener() {
            @Override
            public void onClear() {
                synchronized (AGenericContinuousRecursiveHistoricalCacheQuery.this.parent) {
                    if (!recursionInProgress) {
                        clear();
                    }
                }
            }
        }));
        parent.increaseMaximumSize(this.recursionCount, "recursionCount");
    }

    @Override
    public FDate getKey(final FDate key) {
        return parentQuery.getKey(key);
    }

    public static int newContinuousUnstablePeriod(final int recursionCount,
            final boolean shouldUseInitialValueInsteadOfFullRecursion) {
        if (shouldUseInitialValueInsteadOfFullRecursion) {
            final int atLeastMin;
            if (recursionCount > 1) {
                atLeastMin = Integers.max(recursionCount, MIN_RECURSION_LOOKBACK);
            } else {
                atLeastMin = 1;
            }
            final Integer limited = Integers.min(MAX_RECURSION_LOOKBACK_LIMIT, atLeastMin);
            return limited;
        } else {
            final int usedRecursionCount = Integers.max(recursionCount, 1);
            final int multiplied = usedRecursionCount * RECURSION_COUNT_LOOKBACK_MULTIPLICATOR;
            final Integer multipliedLimit = Integers.max(usedRecursionCount, MAX_RECURSION_MULTIPLIED_LOOKBACK);
            final Integer multipliedLimited = Integers.min(multiplied, multipliedLimit);
            final int atLeastMin = Integers.max(multipliedLimited, MIN_RECURSION_LOOKBACK);
            final Integer limited = Integers.min(MAX_RECURSION_LOOKBACK_LIMIT, atLeastMin);
            return limited;
        }
    }

    @Override
    public void clear() {
        synchronized (parent) {
            resetForRetry();
            countResets = 0;
        }
    }

    protected void resetForRetry() {
        synchronized (parent) {
            cachedRecursionResults.clear();
            highestRecursionResultsAsc.clear();
            firstAvailableKey = null;
            firstAvailableKeyRequested = false;
            shouldAppendHighestRecursionResults = false;
        }
    }

    @Override
    public int getRecursionCount() {
        return recursionCount;
    }

    @Override
    public Integer getUnstableRecursionCount() {
        return null;
    }

    @Override
    public V getPreviousValue(final FDate key, final FDate previousKey) {
        validatePreviousKey(key, previousKey);
        boolean previousKeyEntryPresent = false;
        if (previousKey != null) {
            final IGenericHistoricalEntry<V> entry = parent.getEntryIfPresentUnadjusted(previousKey);
            if (entry != null) {
                previousKeyEntryPresent = true;
                final V value = entry.getValueIfPresent();
                if (value != null) {
                    return value;
                }
            }
        }
        return getPreviousValueByRecursion(key, previousKey, previousKeyEntryPresent);
    }

    @Override
    public V getPreviousValueIfPresent(final FDate key, final FDate previousKey) {
        validatePreviousKey(key, previousKey);
        if (previousKey != null) {
            final IGenericHistoricalEntry<V> entry = parent.getEntryIfPresentUnadjusted(previousKey);
            if (entry != null) {
                final V value = entry.getValueIfPresent();
                if (value != null) {
                    return value;
                }
            }
        }
        return null;
    }

    private V getPreviousValueByRecursion(final FDate key, final FDate previousKey,
            final boolean previousKeyEntryPresent) {
        return getPreviousValueByRecusionTry(key, previousKey, 0, previousKeyEntryPresent);
    }

    private void validatePreviousKey(final FDate key, final FDate previousKey) {
        if (key != null && previousKey != null && previousKey.isAfterNotNullSafe(key)) {
            throw new IllegalArgumentException(
                    parent + ": previousKey [" + previousKey + "] cannot be after key [" + key + "]");
        }
    }

    private V getPreviousValueByRecusionTry(final FDate key, final FDate previousKey, final int tries,
            final boolean previousKeyEntryPresent) {
        try {
            synchronized (parent) {
                final FDate firstAvailableKey = getFirstAvailableKey();
                if (firstAvailableKey == null) {
                    //no data found
                    return null;
                }
                if (previousKey == null || previousKey.isBeforeOrEqualToNotNullSafe(firstAvailableKey)) {
                    return getInitialValue(previousKey);
                }

                if (recursionInProgress) {
                    final V highestRecursionResult = highestRecursionResultsAsc.get(previousKey);
                    if (highestRecursionResult != null) {
                        return highestRecursionResult;
                    } else {
                        final V cachedResult = cachedRecursionResults.getIfPresent(previousKey);
                        if (cachedResult != null) {
                            return unwrapNullableValue(cachedResult);
                        } else if (firstRecursionKey == null
                                || previousKey.isBeforeOrEqualToNotNullSafe(firstRecursionKey)
                                || lastRecursionKey == null || lastRecursionKey.equalsNotNullSafe(firstAvailableKey)
                                || key.equalsNotNullSafe(previousKey)) {
                            return getInitialValue(previousKey);
                        } else {
                            throw new ResetCacheRuntimeException(parent + ": the values between " + firstRecursionKey
                                    + " and " + lastRecursionKey
                                    + " should have been cached, maybe you are mixing an attachToNode and an indicator previous key query with different time frames: "
                                    + previousKey);
                        }
                    }
                }
                recursionInProgress = true;
                try {
                    return retryGetPreviousValueByRecursion(previousKey, previousKeyEntryPresent);
                } finally {
                    recursionInProgress = false;
                }
            }
        } catch (final ResetCacheException e) {
            final int newTries = tries + 1;
            if (newTries <= MAX_TRIES) {
                //CHECKSTYLE:OFF
                LOG.warn("{}: Trying {}. recovery from: {}", parent.toString(), newTries, e.toString());
                //CHECKSTYLE:ON
                try {
                    //give it some time, might be initializing
                    sleepForRetry(newTries);
                } catch (final InterruptedException e1) {
                    throw new RuntimeException(e1);
                }
                return getPreviousValueByRecusionTry(key, previousKey, newTries, false);
            } else {
                throw new RuntimeException(
                        parent.toString() + ": Unable to recover after " + newTries + " tries, giving up", e);
            }
        }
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
        RETRY_SLEEP.sleep();
    }

    private V retryGetPreviousValueByRecursion(final FDate previousKey, final boolean previousKeyEntryPresent)
            throws ResetCacheException {
        try {
            //need to fetch adj previous key inside retry, since that is sometimes wrong
            final FDate adjPreviousKey = resolveRecursionPreviousKey(previousKey, previousKeyEntryPresent);
            if (adjPreviousKey == null) {
                return null;
            }
            return unwrapNullableValue(cachedRecursionResults.get(adjPreviousKey));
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
                    if (adjPreviousKey == null) {
                        return null;
                    }
                    return unwrapNullableValue(cachedRecursionResults.get(adjPreviousKey));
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

    /**
     * Skips the query-stack getKey traversal only when the caller passed a present parent entry whose key is already
     * adjusted for this parent and the current highest-allowed bounds resolve it unchanged; raw, unadjusted, weekend
     * and clamped keys still go through parentQueryWithFuture.getKey. Reset recovery always re-resolves the key.
     */
    private FDate resolveRecursionPreviousKey(final FDate previousKey, final boolean previousKeyEntryPresent) {
        if (!previousKeyEntryPresent || previousKey == null
                || parent.getShiftKeyProvider().hasKeysQueryInterceptor()) {
            return parentQueryWithFuture.getKey(previousKey);
        }
        final IGenericHistoricalCacheAdjustKeyProvider adjustKeyProvider = parent.getAdjustKeyProvider();
        if (!adjustKeyProvider.isAdjustedKey(previousKey)) {
            return parentQueryWithFuture.getKey(previousKey);
        }
        if (adjustKeyProvider.isAlreadyAdjustingKey()) {
            return previousKey;
        }
        final FDate highestAllowedKey = adjustKeyProvider.getHighestAllowedKey(true);
        if (highestAllowedKey != null) {
            if (previousKey.isAfterOrEqualToNotNullSafe(highestAllowedKey)) {
                return previousKey.equalsNotNullSafe(highestAllowedKey) ? previousKey
                        : parentQueryWithFuture.getKey(previousKey);
            }
            final FDate previousHighestAllowedKey = adjustKeyProvider.getPreviousHighestAllowedKey();
            if (previousHighestAllowedKey != null
                    && previousKey.isAfterOrEqualToNotNullSafe(previousHighestAllowedKey)) {
                return previousKey.equalsNotNullSafe(previousHighestAllowedKey) ? previousKey
                        : parentQueryWithFuture.getKey(previousKey);
            }
        }
        final FDate adjustedKey = adjustKeyProvider.adjustKey(previousKey);
        if (adjustedKey == null || !previousKey.equalsNotNullSafe(adjustedKey)) {
            return parentQueryWithFuture.getKey(previousKey);
        }
        return previousKey;
    }

    private V internalGetPreviousValueByRecursion(final FDate previousKey) {
        try {
            lastRecursionKey = previousKey;
            //check again if lastRecursionKey is already available as cached value
            final V highestRecursionResult = highestRecursionResultsAsc.get(lastRecursionKey);
            if (highestRecursionResult != null) {
                return highestRecursionResult;
            }
            final IBufferingIterator<FDate> recursionKeysIterator = newRecursionKeysIterator(previousKey);
            if (firstRecursionKey == null || firstRecursionKey.isAfterOrEqualToNotNullSafe(previousKey)) {
                return getInitialValue(previousKey);
            }
            FDate curRecursionKey = null;
            V value = null;
            while (recursionKeysIterator.hasNext()) {
                //fill up the missing values
                curRecursionKey = recursionKeysIterator.next();
                value = parentQuery.getValue(curRecursionKey);
                appendHighestRecursionResult(curRecursionKey, value);
                cachedRecursionResults.put(curRecursionKey, wrapNullableValue(value));
            }
            if (!lastRecursionKey.equals(curRecursionKey)) {
                throw new ResetCacheRuntimeException("lastRecursionKey[" + lastRecursionKey
                        + "] should be equal to curRecursionKey[" + curRecursionKey + "]");
            }
            return value;
        } finally {
            firstRecursionKey = null;
            if (outerFirstRecursionKeySet) {
                OUTER_FIRST_RECURSION_KEY.remove();
                outerFirstRecursionKeySet = false;
            }
            lastRecursionKey = null;
            shouldAppendHighestRecursionResults = false;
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

    private void appendHighestRecursionResult(final FDate key, final V value) {
        if (shouldAppendHighestRecursionResults) {
            if (!highestRecursionResultsAsc.isEmpty()) {
                final FDate highestRecursionKey = highestRecursionResultsAsc.lastKey();
                if (highestRecursionKey != null && highestRecursionKey.isAfterNotNullSafe(key)) {
                    return;
                }
            }
            highestRecursionResultsAsc.put(key, value);
            while (highestRecursionResultsAsc.size() > maxHighestRecursionResultsCount) {
                highestRecursionResultsAsc.pollFirstEntry();
            }
        }
    }

    private IBufferingIterator<FDate> newRecursionKeysIterator(final FDate previousKey) {
        if (highestRecursionResultsAsc.isEmpty()) {
            shouldAppendHighestRecursionResults = true;
        }
        if (cachedRecursionResults.isEmpty()) {
            //nothing here yet, have to go the full range
            return getFullRecursionKeysIterator(previousKey);
        }
        //we seem to have started somewhere in the middle, thus try to continue from somewhere we left off before
        FDate curPreviousKey = lastRecursionKey;
        int minRecursionIdx = recursionCount;
        final IBufferingIterator<FDate> recursionKeys = new BufferingIterator<FDate>();
        while (minRecursionIdx > 0) {
            final FDate newPreviousKey = parentQueryWithFuture.getPreviousKey(curPreviousKey, 1);
            firstRecursionKey = newPreviousKey;
            if (recursionKeys.isEmpty() && !previousKey.equalsNotNullSafe(newPreviousKey)) {
                recursionKeys.add(previousKey);
            }
            if (newPreviousKey.isAfterOrEqualToNotNullSafe(previousKey)) {
                //start or end reached
                break;
            } else if (highestRecursionResultsAsc.containsKey(newPreviousKey)) {
                shouldAppendHighestRecursionResults = true;
                //point to continue from reached
                break;
            } else if (parent.containsKey(newPreviousKey) || cachedRecursionResults.containsKey(newPreviousKey)) {
                //point to continue from reached
                recursionKeys.prepend(newPreviousKey);
                break;
            } else {
                //search further for a match to begin from
                minRecursionIdx--;
                recursionKeys.prepend(newPreviousKey);
                curPreviousKey = newPreviousKey;
                /*
                 * checking highest key and going with range query could lead to more values being recalculated than
                 * allowed by maxRecursionCount. Also going with the range query directly against the file system might
                 * be slower than continuing with the search here
                 */
            }
        }
        if (minRecursionIdx < 0 || recursionKeys.isEmpty()) {
            //we did not find any previous value to continue from, so start over from scratch
            return getFullRecursionKeysIterator(previousKey);
        } else {
            final FDate tailRecursionKey = recursionKeys.getTail();
            if (!lastRecursionKey.equals(tailRecursionKey)) {
                throw new IllegalStateException("lastRecursionKey[" + lastRecursionKey
                        + "] should be equal to tailRecursionKey[" + tailRecursionKey + "]");
            }
            return recursionKeys;
        }
    }

    private IBufferingIterator<FDate> getFullRecursionKeysIterator(final FDate from) {
        final IBufferingIterator<FDate> iterator = newFullRecursionKeysIterator(from);
        if (iterator == null) {
            firstRecursionKey = null;
            return null;
        }
        if (!iterator.hasNext()) {
            firstRecursionKey = null;
            if (outerFirstRecursionKeySet) {
                OUTER_FIRST_RECURSION_KEY.remove();
                outerFirstRecursionKeySet = false;
            }
            return null;
        }
        firstRecursionKey = iterator.getHead();
        final FDate outerFirstRecursionKey = OUTER_FIRST_RECURSION_KEY.get();
        if (outerFirstRecursionKey == null) {
            OUTER_FIRST_RECURSION_KEY.set(firstRecursionKey);
            outerFirstRecursionKeySet = true;
        } else if (outerFirstRecursionKey.isAfterNotNullSafe(firstRecursionKey)) {
            //don't exceed outer first recursion key, instead use initial value
            firstRecursionKey = null;
            return null;
        }
        final TimeRange timeRange = new TimeRange(firstRecursionKey, from);
        if (timeRange.getDuration().intValue(FTimeUnit.YEARS) > 1) {
            largeRecalculationsCount++;
            if (largeRecalculationsCount % LARGE_RECALCULATION_WARNING_THRESHOLD == 0) {
                //CHECKSTYLE:OFF
                LOG.warn(
                        "{}: Recalculating recursively for the {}. time over more than a year [{}]. If this happens too often this might have a negative impact on performance.",
                        parent, timeRange, largeRecalculationsCount);
                //CHECKSTYLE:ON
            }
        }
        return iterator;
    }

    protected BufferingIterator<FDate> newFullRecursionKeysIterator(final FDate from) {
        if (shouldUseInitialValueInsteadOfFullRecursion()) {
            return null;
        } else {
            //keep lock open as short as possible
            return new BufferingIterator<FDate>(parentQueryWithFuture.getPreviousKeys(from, recursionCount));
        }
    }

    protected FDate getFirstAvailableKey() {
        if (firstAvailableKey == null && !firstAvailableKeyRequested) {
            this.firstAvailableKey = parentQueryWithFuture.getKey(FDates.MIN_DATE);
            firstAvailableKeyRequested = true;
        }
        return firstAvailableKey;
    }

    protected boolean shouldUseInitialValueInsteadOfFullRecursion() {
        return AGenericRecursiveHistoricalCacheQuery.DEFAULT_SHOULD_USE_INITIAL_VALUE_INSTEAD_OF_FULL_RECURSION;
    }

    protected abstract V getInitialValue(FDate previousKey);

    @Override
    public FDate getOuterFirstRecursionKey() {
        return OUTER_FIRST_RECURSION_KEY.get();
    }

}
