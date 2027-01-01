package de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;

import javax.annotation.concurrent.GuardedBy;
import javax.annotation.concurrent.ThreadSafe;

import org.apache.commons.lang3.mutable.MutableBoolean;

import de.invesdwin.util.collections.Collections;
import de.invesdwin.util.collections.iterable.ACloseableIterator;
import de.invesdwin.util.collections.iterable.EmptyCloseableIterator;
import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.iterable.ICloseableIterator;
import de.invesdwin.util.collections.iterable.SingleValueIterable;
import de.invesdwin.util.collections.iterable.WrapperCloseableIterable;
import de.invesdwin.util.collections.list.Lists;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.ImmutableGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.error.ResetCacheException;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.index.IndexedFDate;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.index.QueryCoreIndex;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.IGenericHistoricalCacheInternalMethods;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core.impl.GetPreviousEntryQueryLoop;
import de.invesdwin.util.concurrent.lock.ILock;
import de.invesdwin.util.concurrent.lock.Locks;
import de.invesdwin.util.error.Throwables;
import de.invesdwin.util.error.UnknownArgumentException;
import de.invesdwin.util.lang.finalizer.AFinalizer;
import de.invesdwin.util.lang.string.description.TextDescription;
import de.invesdwin.util.math.Integers;
import de.invesdwin.util.time.date.FDate;

@ThreadSafe
public class CachedGenericHistoricalCacheQueryCore<V> extends ACachedResultGenericHistoricalCacheQueryCore<V> {

    private static final int INITIAL_MAX_CACHED_INDEX = 10000;
    private static final org.apache.logging.log4j.Logger LOG = org.apache.logging.log4j.LogManager
            .getLogger(CachedGenericHistoricalCacheQueryCore.class);
    private static final int REQUIRED_SIZE_MULTIPLICATOR = 2;

    private final DefaultGenericHistoricalCacheQueryCore<V> delegate;
    @GuardedBy("cachedQueryActiveLock")
    private int countResets = 0;
    private volatile int maxCachedIndex;
    private final ILock cachedQueryActiveLock;
    @GuardedBy("cachedQueryActiveLock")
    private MutableBoolean cachedQueryActive;

    public CachedGenericHistoricalCacheQueryCore(final IGenericHistoricalCacheInternalMethods<V> parent) {
        this(parent,
                //CHECKSTYLE:OFF no cycle detection needed because we always back off locks via tryLock
                Locks.maybeWrap(CachedGenericHistoricalCacheQueryCore.class.getSimpleName() + "_cachedQueryActiveLock",
                        new ReentrantLock()),
                //CHECKSTYLE:ON
                new MutableBoolean(false));
    }

    public CachedGenericHistoricalCacheQueryCore(final IGenericHistoricalCacheInternalMethods<V> parent,
            final ILock cachedQueryActiveLock, final MutableBoolean cachedQueryActive) {
        this.cachedQueryActiveLock = cachedQueryActiveLock;
        this.cachedQueryActive = cachedQueryActive;
        this.delegate = new DefaultGenericHistoricalCacheQueryCore<V>(parent);
        this.maxCachedIndex = Integers.max(INITIAL_MAX_CACHED_INDEX, parent.getMaximumSize());
    }

    @Override
    protected IGenericHistoricalCacheQueryCore<V> getDelegate() {
        return delegate;
    }

    @Override
    public Integer maybeIncreaseMaximumSize(final int requiredSize) {
        final int adjRequiredSize = requiredSize * REQUIRED_SIZE_MULTIPLICATOR;
        final Integer maximumSize = getParent().getMaximumSize();
        if (maximumSize != null && maximumSize < requiredSize) {
            getParent().increaseMaximumSize(adjRequiredSize, CachedGenericHistoricalCacheQueryCore.class.getSimpleName()
                    + " encountered higher shiftBackUnits of " + requiredSize);
        }
        maxCachedIndex = Integers.max(maxCachedIndex, adjRequiredSize);
        return getParent().getMaximumSize();
    }

    @Override
    public IGenericHistoricalEntry<V> getPreviousEntry(final IGenericHistoricalCacheQueryInternalMethods<V> query, final FDate key,
            final int shiftBackUnits) {
        if (shiftBackUnits == 0) {
            return getDelegate().getPreviousEntry(query, key, 0);
        } else {
            final int incrementedShiftBackUnits = shiftBackUnits + 1;
            try (ICloseableIterator<IGenericHistoricalEntry<V>> previousEntries = getPreviousEntriesList(query, key,
                    incrementedShiftBackUnits).iterator()) {
                if (previousEntries.hasNext()) {
                    return previousEntries.next();
                }
                return null;
            }
        }
    }

    @Override
    public ICloseableIterable<IGenericHistoricalEntry<V>> getPreviousEntries(
            final IGenericHistoricalCacheQueryInternalMethods<V> query, final FDate key, final int shiftBackUnits) {
        if (shiftBackUnits == 1) {
            final IGenericHistoricalEntry<V> entry = getDelegate().getPreviousEntry(query, key, 0);
            return new SingleValueIterable<IGenericHistoricalEntry<V>>(entry);
        } else {
            final ICloseableIterable<IGenericHistoricalEntry<V>> result = getPreviousEntriesList(query, key, shiftBackUnits);
            return result;
        }
    }

    private ICloseableIterable<IGenericHistoricalEntry<V>> getPreviousEntriesList(
            final IGenericHistoricalCacheQueryInternalMethods<V> query, final FDate key, final int shiftBackUnits) {
        final boolean cachedQueryActiveLocked = cachedQueryActiveLock.tryLock();
        /*
         * cachedQueryActive is only checked here for recursive queries where the lock is anyway already held but we
         * don't want to do another nested cache lookup. Because of that, cachedQueryActive does not need to be
         * volatile!
         */
        if (!cachedQueryActiveLocked || cachedQueryActive.booleanValue()) {
            if (cachedQueryActiveLocked) {
                cachedQueryActiveLock.unlock();
            }
            //prevent nested/recursive cached queries that might f**k up the cache
            final List<IGenericHistoricalEntry<V>> trailing = newEntriesList(shiftBackUnits);
            final List<IGenericHistoricalEntry<V>> result = queryPreviousEntries(query, key, shiftBackUnits, trailing);
            return WrapperCloseableIterable.maybeWrap(result);
        } else {
            cachedQueryActive.setTrue();
            boolean unlockDeferred = false;
            try {
                final List<IGenericHistoricalEntry<V>> result = getPreviousEntriesListUnlocked(query, key,
                        shiftBackUnits);
                final ICloseableIterable<IGenericHistoricalEntry<V>> unlockingResultIterable = new UnlockingResultIterable(
                        WrapperCloseableIterable.maybeWrap(result));
                unlockDeferred = true;
                return unlockingResultIterable;
            } finally {
                if (!unlockDeferred) {
                    cachedQueryActive.setFalse();
                    cachedQueryActiveLock.unlock();
                }
            }
        }
    }

    public List<IGenericHistoricalEntry<V>> getPreviousEntriesListUnlocked(final IGenericHistoricalCacheQueryInternalMethods<V> query,
            final FDate key, final int shiftBackUnits) {
        try {
            final List<IGenericHistoricalEntry<V>> result = tryCachedGetPreviousEntriesIfAvailable(query, key, shiftBackUnits);
            return result;
        } catch (final ResetCacheException e) {
            countResets++;
            //CHECKSTYLE:OFF
            LOG.warn(
                    "{}: resetting {} for the {}. time now and retrying after exception [{}: {}], if this happens too often we might encounter bad performance due to inefficient caching",
                    delegate.getParent(), getClass().getSimpleName(), countResets, e.getClass().getSimpleName(),
                    e.getMessage());
            //CHECKSTYLE:ON
            resetForRetry();
            try {
                final List<IGenericHistoricalEntry<V>> result = tryCachedGetPreviousEntriesIfAvailable(query, key,
                        shiftBackUnits);
                return result;
            } catch (final ResetCacheException e1) {
                //CHECKSTYLE:OFF
                LOG.warn(
                        "{}: retry after {} failed with a follow-up [{}: {}] after the first [{}: {}], giving up",
                        delegate.getParent(), ResetCacheException.class.getSimpleName(), e1.getClass().getSimpleName(),
                        e1.getMessage(), e.getClass().getSimpleName(), e.getMessage());
                //CHECKSTYLE:ON
                throw new RuntimeException(
                        "Follow up " + ResetCacheException.class.getSimpleName() + " on retry after:" + e.toString(),
                        e1);
            }
        }
    }

    /**
     * Runs the delegate query without consulting or updating this core's cached window. The trailing core owns the
     * cache for its fallback paths and must not maintain a duplicate window in this delegate.
     */
    public List<IGenericHistoricalEntry<V>> getPreviousEntriesListUncached(final IGenericHistoricalCacheQueryInternalMethods<V> query,
            final FDate key, final int shiftBackUnits) {
        final List<IGenericHistoricalEntry<V>> trailing = newEntriesList(shiftBackUnits);
        return queryPreviousEntries(query, key, shiftBackUnits, trailing);
    }

    private List<IGenericHistoricalEntry<V>> tryCachedGetPreviousEntriesIfAvailable(
            final IGenericHistoricalCacheQueryInternalMethods<V> query, final FDate key, final int shiftBackUnits)
            throws ResetCacheException {
        if (!isQueryCacheCompatible(query)) {
            final List<IGenericHistoricalEntry<V>> trailing = newEntriesList(shiftBackUnits);
            return queryPreviousEntries(query, key, shiftBackUnits, trailing);
        }
        final List<IGenericHistoricalEntry<V>> result;
        if (!cachedPreviousEntries.isEmpty()) {
            result = cachedGetPreviousEntries(query, key, shiftBackUnits);
        } else {
            final List<IGenericHistoricalEntry<V>> trailing = newEntriesList(shiftBackUnits);
            result = defaultGetPreviousEntries(query, key, shiftBackUnits, trailing);
            updateCachedPreviousResult(query, key, shiftBackUnits, result);
        }
        return result;
    }

    private List<IGenericHistoricalEntry<V>> cachedGetPreviousEntries(final IGenericHistoricalCacheQueryInternalMethods<V> query,
            final FDate key, final int shiftBackUnits) throws ResetCacheException {
        final IGenericHistoricalEntry<V> firstCachedEntry = getFirstCachedEntry();
        final IGenericHistoricalEntry<V> lastCachedEntry = getLastCachedEntry();
        if (key.equalsNotNullSafe(cachedPreviousEntriesKey) || key.equalsNotNullSafe(lastCachedEntry.getKey())) {
            final List<IGenericHistoricalEntry<V>> tryCachedPreviousResult = tryCachedPreviousResult_sameKey(query,
                    shiftBackUnits);
            if (tryCachedPreviousResult != null) {
                return tryCachedPreviousResult;
            } else {
                final List<IGenericHistoricalEntry<V>> trailing = newEntriesList(shiftBackUnits);
                final List<IGenericHistoricalEntry<V>> result = cachedGetPreviousEntries_sameKey(query, shiftBackUnits, key,
                        trailing);
                updateCachedPreviousResult(query, key, shiftBackUnits, result);
                return result;
            }
        } else if ((key.isAfterNotNullSafe(cachedPreviousEntriesKey)
                || key.isAfterNotNullSafe(lastCachedEntry.getKey()))
                /*
                 * when we go a higher key and only want to load 1 value, we can just go with direct map access since we
                 * won't hit cache anyway because first access will be against map anyway. we make sure to not replace
                 * the cached values in this case in the default query
                 */
                && shiftBackUnits > 1) {
            final List<IGenericHistoricalEntry<V>> tryCachedPreviousResult = tryCachedPreviousResult_incrementedKey(query,
                    shiftBackUnits, key);
            if (tryCachedPreviousResult != null) {
                return tryCachedPreviousResult;
            } else {
                final List<IGenericHistoricalEntry<V>> trailing = newEntriesList(shiftBackUnits);
                final List<IGenericHistoricalEntry<V>> result = cachedGetPreviousEntries_incrementedKey(query, shiftBackUnits,
                        key, trailing);
                updateCachedPreviousResult(query, key, shiftBackUnits, result);
                return result;
            }
        } else if (key.isBeforeOrEqualToNotNullSafe(cachedPreviousEntriesKey)
                && key.isAfterOrEqualToNotNullSafe(firstCachedEntry.getKey())
                && key.isBeforeOrEqualToNotNullSafe(lastCachedEntry.getKey())) {
            final List<IGenericHistoricalEntry<V>> trailing = newEntriesList(shiftBackUnits);
            return cachedGetPreviousEntries_decrementedKey(query, shiftBackUnits, key, trailing);
        } else {
            /*
             * value will not be found in cache (we are before the first cached entry), so we just go with the default
             * query and renew the cache if possible; jumping around wildly in the history is expensive right now
             */
            final List<IGenericHistoricalEntry<V>> trailing = newEntriesList(shiftBackUnits);
            final List<IGenericHistoricalEntry<V>> result = defaultGetPreviousEntries(query, key, shiftBackUnits, trailing);
            updateCachedPreviousResult(query, key, shiftBackUnits, result);
            return result;
        }
    }

    /**
     * Use sublist if possible to reduce memory footprint of transient array lists to reduce garbage collection overhead
     */

    private List<IGenericHistoricalEntry<V>> tryCachedPreviousResult_incrementedKey(
            final IGenericHistoricalCacheQueryInternalMethods<V> query, final int shiftBackUnits, final FDate key)
            throws ResetCacheException {
        if (cachedPreviousEntries.isEmpty() || cachedPreviousResult_shiftBackUnits == null) {
            return null;
        }
        if (shiftBackUnits > cachedPreviousResult_shiftBackUnits + 1) {
            resetCachedPreviousResult();
            return null;
        }
        final FDate lastCachedEntryKey = determineConsistentLastCachedEntryKey();

        //go through query as long as we found the first entry in the cache
        final GetPreviousEntryQueryLoop<V> loop = new GetPreviousEntryQueryLoop<V>(this, query, key, shiftBackUnits);
        IGenericHistoricalEntry<V> latestValue = null;
        while (!loop.iterationFinished()) {
            final IGenericHistoricalEntry<V> value = loop.getResult();
            if (value == null) {
                resetCachedPreviousResult();
                return null; //abort since we could not find any values
            } else {
                if (value.getKey().equalsNotNullSafe(lastCachedEntryKey)) {
                    break; //continue with tryCachedPreviousResult_sameKey
                } else {
                    if (latestValue == null) {
                        latestValue = value;
                    } else {
                        resetCachedPreviousResult();
                        return null; //abort since we could not find just one new value
                    }
                }
            }
        }

        appendCachedEntryAndResult(key, shiftBackUnits, latestValue);
        return tryCachedPreviousResult_sameKey(query, shiftBackUnits);
    }

    private List<IGenericHistoricalEntry<V>> cachedGetPreviousEntries_decrementedKey(
            final IGenericHistoricalCacheQueryInternalMethods<V> query, final int shiftBackUnits, final FDate key,
            final List<IGenericHistoricalEntry<V>> trailing) throws ResetCacheException {
        int unitsBack = shiftBackUnits - 1;
        unitsBack = fillFromCacheAsFarAsPossible(trailing, unitsBack, key);
        if (unitsBack == -1) {
            //we could satisfy the query completely with cached values
            //cached values don't have to be updated
            return trailing;
        } else {
            final int trailingCountFoundInCache = trailing.size();
            loadFurtherTrailingValuesViaQuery(query, trailing, unitsBack);
            prependCachedEntries(key, trailing, trailingCountFoundInCache);
            return trailing;
        }
    }

    private List<IGenericHistoricalEntry<V>> cachedGetPreviousEntries_incrementedKey(
            final IGenericHistoricalCacheQueryInternalMethods<V> query, final int shiftBackUnits, final FDate key,
            final List<IGenericHistoricalEntry<V>> trailing) {
        int unitsBack = fillFromQueryUntilCacheCanBeUsed(query, shiftBackUnits, key, trailing);

        if (unitsBack == -1) {
            //we were above the cache and did not find anything useful in the cache, so we filled everything from query
            return trailing;
        }

        final int trailingCountFoundInQuery = trailing.size();

        //then fill the rest from the cache as far as possible
        unitsBack = fillFromCacheAsFarAsPossible(trailing, unitsBack, null);

        if (unitsBack == -1) {
            //add elments from query since we found newer values and were able to use the cache
            appendCachedEntries(key, trailing, trailingCountFoundInQuery);

            //we could satisfy the query completely with cached values
            return trailing;
        } else {
            //and use the query again if there are missing elements at the end
            loadFurtherTrailingValuesViaQuery(query, trailing, unitsBack);
            //the caller updates the cache once after this result is returned
            return trailing;
        }
    }

    private int fillFromQueryUntilCacheCanBeUsed(final IGenericHistoricalCacheQueryInternalMethods<V> query,
            final int shiftBackUnits, final FDate key, final List<IGenericHistoricalEntry<V>> trailing) {
        int unitsBack = shiftBackUnits - 1;
        //go through query as long as we found the first entry in the cache
        final GetPreviousEntryQueryLoop<V> loop = new GetPreviousEntryQueryLoop<V>(this, query, key, shiftBackUnits);
        final FDate lastCachedEntryKey = getLastCachedEntry().getKey();
        final List<IGenericHistoricalEntry<V>> trailingReverse;
        if (trailing.isEmpty()) {
            trailingReverse = trailing;
        } else {
            trailingReverse = newEntriesList(shiftBackUnits);
        }
        while (unitsBack >= 0 && !loop.iterationFinished()) {
            final IGenericHistoricalEntry<V> value = loop.getResult();
            if (value != null) {
                if (value.getKey().equalsNotNullSafe(lastCachedEntryKey)) {
                    break; //continue with fillFromCacheAsFarAsPossible
                } else {
                    if (trailingReverse.add(value)) {
                        unitsBack--;
                    } else {
                        unitsBack = -1; //break
                    }
                }
            } else {
                unitsBack = -1; //break
            }
        }
        Collections.reverse(trailingReverse);
        if (trailing != trailingReverse) {
            trailing.addAll(0, trailingReverse);
        }
        return unitsBack;
    }

    private void prependCachedEntries(final FDate key, final List<IGenericHistoricalEntry<V>> trailing,
            final int trailingCountFoundInCache) throws ResetCacheException {
        final int prependLastIndex = trailing.size() - trailingCountFoundInCache - 1;
        final int prependCount = prependLastIndex + 1;
        final int newIncrementIndex = cachedPreviousEntries_modIncrementIndex.intValue() + prependCount;
        if (prependCount > 0) {
            final List<IGenericHistoricalEntry<V>> prepared = new ArrayList<>(prependCount);
            for (int i = 0; i < prependCount; i++) {
                final IGenericHistoricalEntry<V> prependEntry = trailing.get(i);
                if (i > 0 && !prependEntry.getKey().isAfterNotNullSafe(trailing.get(i - 1).getKey())) {
                    throw new ResetCacheException("prependEntry [" + trailing.get(i - 1).getKey()
                            + "] should be before firstCachedEntry [" + prependEntry.getKey() + "]");
                }
                final IndexedFDate indexedKey = IndexedFDate.maybeWrap(prependEntry.getKey(), getParent().isThreadSafe());
                indexedKey.putQueryCoreIndex(this, cachedPreviousEntries_modCount, i - newIncrementIndex);
                prepared.add(ImmutableGenericHistoricalEntry.of(indexedKey, prependEntry.getValue()));
            }
            if (prependLastIndex >= 0 && !cachedPreviousEntries.isEmpty()) {
                final IGenericHistoricalEntry<V> firstCachedEntry = getFirstCachedEntry();
                final IGenericHistoricalEntry<V> lastPrependEntry = prepared.get(prepared.size() - 1);
                if (!lastPrependEntry.getKey().isBeforeNotNullSafe(firstCachedEntry.getKey())) {
                    throw new ResetCacheException("prependEntry [" + lastPrependEntry.getKey()
                            + "] should be before firstCachedEntry [" + firstCachedEntry.getKey() + "]");
                }
            }
            cachedPreviousEntries.addAll(0, prepared);
            cachedPreviousEntries_modIncrementIndex.setValue(newIncrementIndex);
        }
        Integer maximumSize = getParent().getMaximumSize();
        if (maximumSize != null) {
            maximumSize = maybeIncreaseMaximumSize(trailing.size());
            //ensure we stay in size limit
            while (cachedPreviousEntries.size() > maximumSize) {
                /*
                 * since we are going further back in time, we have to remove current values. We expect to go further
                 * back and will live with the cost of loading again the current values next time
                 */
                cachedPreviousEntries.remove(cachedPreviousEntries.size() - 1);
            }
            //reset cached results and set new marker so that we don't go accidentally into sameKey algorithm
            resetCachedPreviousResult();
            cachedPreviousEntriesKey = (IndexedFDate) getLastCachedEntry().getKey();
        }
    }

    private void appendCachedEntries(final FDate key, final List<IGenericHistoricalEntry<V>> trailing,
            final int trailingCountFoundInQuery) {
        for (int i = trailing.size() - trailingCountFoundInQuery; i < trailing.size(); i++) {
            final IGenericHistoricalEntry<V> appendEntry = trailing.get(i);
            if (!cachedPreviousEntries.isEmpty()) {
                final IGenericHistoricalEntry<V> lastCachedEntry = getLastCachedEntry();
                if (!appendEntry.getKey().isAfterNotNullSafe(lastCachedEntry.getKey())) {
                    throw new IllegalStateException("appendEntry [" + appendEntry.getKey()
                            + "] should be after lastCachedEntry [" + lastCachedEntry.getKey() + "]");
                }
            }
            final IndexedFDate indexedKey = IndexedFDate.maybeWrap(appendEntry.getKey(), getParent().isThreadSafe());
            indexedKey.putQueryCoreIndex(this, cachedPreviousEntries_modCount,
                    cachedPreviousEntries.size() - cachedPreviousEntries_modIncrementIndex.intValue());
            final IGenericHistoricalEntry<V> indexedEntry = ImmutableGenericHistoricalEntry.of(indexedKey, appendEntry.getValue());
            cachedPreviousEntries.add(indexedEntry);
        }
        final IndexedFDate indexedKey = IndexedFDate.maybeWrap(key, getParent().isThreadSafe());
        indexedKey.putQueryCoreIndex(this, cachedPreviousEntries_modCount,
                cachedPreviousEntries.size() - 1 - cachedPreviousEntries_modIncrementIndex.intValue());
        cachedPreviousEntriesKey = indexedKey;
        Integer maximumSize = getParent().getMaximumSize();
        if (maximumSize != null) {
            maximumSize = maybeIncreaseMaximumSize(trailing.size());
            //ensure we stay in size limit
            final int removed = Lists.maybeTrimSizeStart(cachedPreviousEntries, maximumSize);
            cachedPreviousEntries_modIncrementIndex.subtract(removed);
        }
    }

    private List<IGenericHistoricalEntry<V>> cachedGetPreviousEntries_sameKey(
            final IGenericHistoricalCacheQueryInternalMethods<V> query, final int shiftBackUnits, final FDate key,
            final List<IGenericHistoricalEntry<V>> trailing) {
        int unitsBack = shiftBackUnits - 1;
        unitsBack = fillFromCacheAsFarAsPossible(trailing, unitsBack, null);
        if (unitsBack == -1) {
            //maybe cached previous result has smaller shift back
            resetCachedPreviousResult();
            //we could satisfy the query completely with cached values
            //cached values don't have to be updated
            return trailing;
        } else {
            loadFurtherTrailingValuesViaQuery(query, trailing, unitsBack);
            //the caller updates the cache once after this result is returned
            return trailing;
        }
    }

    private void loadFurtherTrailingValuesViaQuery(final IGenericHistoricalCacheQueryInternalMethods<V> query,
            final List<IGenericHistoricalEntry<V>> trailing, final int unitsBack) {
        assertUnitsBackNotExchausted(unitsBack);
        final FDate lastTrailingKey = trailing.get(0).getKey();
        //we need to load further values from the map
        final int skipFirstValueIncrement = 1;
        final GetPreviousEntryQueryLoop<V> loop = new GetPreviousEntryQueryLoop<V>(this, query, lastTrailingKey,
                unitsBack + skipFirstValueIncrement);
        loop.setIterations(skipFirstValueIncrement);
        int newUnitsBack = unitsBack;
        newUnitsBack = fillFromQuery(query, trailing, loop, newUnitsBack);
    }

    private int fillFromQuery(final IGenericHistoricalCacheQueryInternalMethods<V> query,
            final List<IGenericHistoricalEntry<V>> trailing, final GetPreviousEntryQueryLoop<V> impl, final int unitsBack) {
        int newUnitsBack = unitsBack;
        final List<IGenericHistoricalEntry<V>> trailingReverse;
        if (trailing.isEmpty()) {
            trailingReverse = trailing;
        } else {
            trailingReverse = newEntriesList(unitsBack);
        }
        while (newUnitsBack >= 0 && !impl.iterationFinished()) {
            final IGenericHistoricalEntry<V> value = impl.getResult();
            if (value != null) {
                if (!trailingReverse.add(value)) {
                    newUnitsBack = -1; //break
                    break;
                }
            } else {
                break;
            }
            newUnitsBack--;
        }
        Collections.reverse(trailingReverse);
        if (trailing != trailingReverse) {
            trailing.addAll(0, trailingReverse);
        }
        return newUnitsBack;
    }

    private void assertUnitsBackNotExchausted(final int unitsBack) {
        if (unitsBack < 0) {
            throw new IllegalStateException("unitsBack should not become smaller than -1: " + unitsBack);
        }
    }

    private List<IGenericHistoricalEntry<V>> defaultGetPreviousEntries(final IGenericHistoricalCacheQueryInternalMethods<V> query,
            final FDate key, final int shiftBackUnits, final List<IGenericHistoricalEntry<V>> trailing) {
        return queryPreviousEntries(query, key, shiftBackUnits, trailing);
    }

    private List<IGenericHistoricalEntry<V>> queryPreviousEntries(final IGenericHistoricalCacheQueryInternalMethods<V> query,
            final FDate key, final int shiftBackUnits, final List<IGenericHistoricalEntry<V>> trailing) {
        final GetPreviousEntryQueryLoop<V> loop = new GetPreviousEntryQueryLoop<V>(this, query, key, shiftBackUnits);
        int unitsBack = shiftBackUnits - 1;
        unitsBack = fillFromQuery(query, trailing, loop, unitsBack);
        return trailing;
    }

    private int fillFromCacheAsFarAsPossible(final List<IGenericHistoricalEntry<V>> trailing, final int unitsBack,
            final FDate skippingKeysAbove) {
        //prefill what is possible and add suffixes by query as needed
        final int cachedToIndex;
        if (skippingKeysAbove != null) {
            cachedToIndex = bisect(skippingKeysAbove, cachedPreviousEntries, unitsBack, this);
        } else {
            cachedToIndex = cachedPreviousEntries.size() - 1;
        }

        final int toIndex = cachedToIndex + 1;
        final int fromIndex = Integers.max(0, toIndex - unitsBack - 1);
        final int size = toIndex - fromIndex;
        final int newUnitsBack = unitsBack - size;
        final List<IGenericHistoricalEntry<V>> subList = cachedPreviousEntries.subList(fromIndex, toIndex);
        trailing.addAll(0, subList);

        return newUnitsBack;
    }

    @Override
    public int bisect(final FDate skippingKeysAbove, final List<IGenericHistoricalEntry<V>> list, final Integer unitsBack,
            final ACachedEntriesGenericHistoricalCacheQueryCore<V> useIndex) {
        int lo = 0;
        int hi = list.size();
        if (unitsBack != null) {
            final FDate loTime = list.get(lo).getKey();
            if (skippingKeysAbove.equalsNotNullSafe(loTime)) {
                return lo;
            }
            if (skippingKeysAbove.isBeforeNotNullSafe(loTime) && hi >= maxCachedIndex) {
                throw new IllegalStateException("Not enough data in cache for fillFromCacheAsFarAsPossible ["
                        + unitsBack + "/" + maxCachedIndex + "/" + (hi - 1) + "]");
            }
        }

        if (useIndex != null) {
            final IndexedFDate indexedSkippingKeysAbove = IndexedFDate.maybeUnwrap(skippingKeysAbove);
            if (indexedSkippingKeysAbove != null) {
                final QueryCoreIndex queryCoreIndex = indexedSkippingKeysAbove.getQueryCoreIndex(useIndex);
                if (queryCoreIndex != null && queryCoreIndex.getModCount() == useIndex.cachedPreviousEntries_modCount) {
                    final int index = queryCoreIndex.getIndex()
                            + useIndex.cachedPreviousEntries_modIncrementIndex.intValue();
                    if (index >= 0) {
                        return index;
                    }
                }
            }
        }

        //bisect
        while (lo < hi) {
            final int mid = (lo + hi) / 2;
            //if (x < list.get(mid)) {
            final FDate midKey = list.get(mid).getKey();
            final int compareTo = midKey.compareToNotNullSafe(skippingKeysAbove);
            switch (compareTo) {
            case -1:
                lo = mid + 1;
                break;
            case 0:
                registerIndex(skippingKeysAbove, mid, useIndex);
                return mid;
            case 1:
                hi = mid;
                break;
            default:
                throw UnknownArgumentException.newInstance(Integer.class, compareTo);
            }
        }
        if (lo <= 0) {
            registerIndex(skippingKeysAbove, 0, useIndex);
            return 0;
        }
        if (lo >= list.size()) {
            lo = lo - 1;
        }
        final FDate loTime = list.get(lo).getKey();
        if (loTime.isAfterNotNullSafe(skippingKeysAbove)) {
            final int index = lo - 1;
            registerIndex(skippingKeysAbove, index, useIndex);
            return index;
        } else {
            registerIndex(skippingKeysAbove, lo, useIndex);
            return lo;
        }
    }

    private void registerIndex(final FDate key, final int index,
            final ACachedEntriesGenericHistoricalCacheQueryCore<V> useIndex) {
        if (useIndex != null) {
            final IndexedFDate indexedKey = IndexedFDate.maybeWrap(key, getParent().isThreadSafe());
            indexedKey.putQueryCoreIndex(useIndex, useIndex.cachedPreviousEntries_modCount,
                    index - useIndex.cachedPreviousEntries_modIncrementIndex.intValue());
        }
    }

    @Override
    public void clear() {
        if (cachedQueryActiveLock.tryLock()) {
            try {
                if (cachedQueryActive.booleanValue()) {
                    return;
                }
                resetForRetry();
                countResets = 0;
            } finally {
                cachedQueryActiveLock.unlock();
            }
        } else {
            //Zero-wait ask: while a query window is being walked elsewhere, the clear is simply skipped, and the cache
            //keeps exactly the values the caller asked to drop. A bare no-else made that invisible - the next reader
            //could not tell "cleared" from "declined", and neither could a suite.
            ClearDeclineReport.declined("CachedGenericHistoricalCacheQueryCore");
        }
    }

    @Override
    public void increaseMaximumSize(final int maximumSize) {
        this.maxCachedIndex = Integers.max(maxCachedIndex, maximumSize);
    }

    @Override
    public void putPrevious(final FDate previousKey, final V value, final FDate valueKey) {
        if (!cachedQueryActiveLock.tryLock()) {
            return;
        }
        try {
            if (cachedQueryActive.booleanValue()) {
                return;
            }
            if (cachedPreviousEntries.isEmpty()) {
                return;
            }
            final IGenericHistoricalEntry<V> lastEntry = getLastCachedEntry();
            if (lastEntry == null) {
                return;
            }
            if (!lastEntry.getKey().equalsNotNullSafe(previousKey)) {
                return;
            }
            appendCachedEntryAndResult(valueKey, null, ImmutableGenericHistoricalEntry.of(valueKey, value));
        } finally {
            cachedQueryActiveLock.unlock();
        }
    }

    @Override
    public void putPreviousKey(final FDate previousKey, final FDate valueKey) {
        if (!cachedQueryActiveLock.tryLock()) {
            return;
        }
        try {
            if (cachedQueryActive.booleanValue()) {
                return;
            }
            if (cachedPreviousEntries.isEmpty()) {
                return;
            }
            final IGenericHistoricalEntry<V> lastEntry = getLastCachedEntry();
            if (lastEntry == null) {
                return;
            }
            if (!lastEntry.getKey().equalsNotNullSafe(previousKey)) {
                return;
            }
            final IGenericHistoricalEntry<V> newEntry = getParent().newComputeEntry().evaluateGeneric(valueKey);
            getParent().getPutProvider().put(newEntry, lastEntry, true);
        } finally {
            cachedQueryActiveLock.unlock();
        }
    }

    private final class UnlockingResultIterable implements ICloseableIterable<IGenericHistoricalEntry<V>> {
        private final ICloseableIterable<IGenericHistoricalEntry<V>> result;

        private UnlockingResultIterable(final ICloseableIterable<IGenericHistoricalEntry<V>> result) {
            this.result = result;
        }

        @Override
        public ICloseableIterator<IGenericHistoricalEntry<V>> iterator() {
            if (Throwables.isDebugStackTraceEnabled()) {
                return new ACloseableIterator<IGenericHistoricalEntry<V>>(new TextDescription("%s: %s.%s", getParent(),
                        CachedGenericHistoricalCacheQueryCore.class.getSimpleName(),
                        UnlockingResultIterable.class.getSimpleName())) {

                    private final UnlockingResultFinalizer<IGenericHistoricalEntry<V>> finalizer = new UnlockingResultFinalizer<IGenericHistoricalEntry<V>>(
                            result.iterator(), cachedQueryActive, cachedQueryActiveLock);

                    {
                        this.finalizer.register(this);
                    }

                    @Override
                    protected boolean innerHasNext() {
                        return finalizer.iterator.hasNext();
                    }

                    @Override
                    protected IGenericHistoricalEntry<V> innerNext() {
                        return finalizer.iterator.next();
                    }

                    @Override
                    protected void innerClose() {
                        finalizer.close();
                    }

                };
            } else {
                /*
                 * don't register finalizer on unlocking iterator to reduce performance overhead (clients will have to
                 * close the iterator or else there will be deadlocks, use debug stacktraces to get warnings from above
                 */
                return new ICloseableIterator<IGenericHistoricalEntry<V>>() {

                    private ICloseableIterator<IGenericHistoricalEntry<V>> iterator = result.iterator();

                    @Override
                    public boolean hasNext() {
                        return iterator.hasNext();
                    }

                    @Override
                    public IGenericHistoricalEntry<V> next() {
                        return iterator.next();
                    }

                    @Override
                    public void close() {
                        if (iterator != EmptyCloseableIterator.<IGenericHistoricalEntry<V>> getInstance()) {
                            iterator.close();
                            iterator = EmptyCloseableIterator.getInstance();
                            cachedQueryActive.setFalse();
                            cachedQueryActiveLock.unlock();
                        }
                    }

                };
            }
        }
    }

    private static final class UnlockingResultFinalizer<_V> extends AFinalizer {

        private ICloseableIterator<_V> iterator;
        private final MutableBoolean cachedQueryActive;
        private final ILock cachedQueryActiveLock;

        private UnlockingResultFinalizer(final ICloseableIterator<_V> iterator, final MutableBoolean cachedQueryActive,
                final ILock cachedQueryActiveLock) {
            this.iterator = iterator;
            this.cachedQueryActive = cachedQueryActive;
            this.cachedQueryActiveLock = cachedQueryActiveLock;
        }

        @Override
        protected void clean() {
            iterator.close();
            iterator = EmptyCloseableIterator.getInstance();
            cachedQueryActive.setFalse();
            cachedQueryActiveLock.unlock();
        }

        @Override
        protected boolean isCleaned() {
            return iterator instanceof EmptyCloseableIterator;
        }

        @Override
        public boolean isThreadLocal() {
            return true;
        }

    }

}
