package de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.concurrent.GuardedBy;
import javax.annotation.concurrent.ThreadSafe;

import org.apache.commons.lang3.mutable.MutableBoolean;
import org.apache.commons.lang3.mutable.MutableInt;

import de.invesdwin.util.collections.Arrays;
import de.invesdwin.util.collections.factory.ILockCollectionFactory;
import de.invesdwin.util.collections.iterable.ACloseableIterator;
import de.invesdwin.util.collections.iterable.EmptyCloseableIterator;
import de.invesdwin.util.collections.iterable.FlatteningIterable;
import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.iterable.ICloseableIterator;
import de.invesdwin.util.collections.iterable.SingleValueIterable;
import de.invesdwin.util.collections.iterable.WrapperCloseableIterable;
import de.invesdwin.util.collections.iterable.skip.ASkippingIterable;
import de.invesdwin.util.collections.list.Lists;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.ImmutableGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.index.IndexedFDate;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.IGenericHistoricalCacheInternalMethods;
import de.invesdwin.util.concurrent.lock.ILock;
import de.invesdwin.util.error.Throwables;
import de.invesdwin.util.lang.finalizer.AFinalizer;
import de.invesdwin.util.lang.string.description.TextDescription;
import de.invesdwin.util.math.Integers;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDates;

@ThreadSafe
public class TrailingGenericHistoricalCacheQueryCore<V> extends ACachedEntriesGenericHistoricalCacheQueryCore<V> {

    private final CachedGenericHistoricalCacheQueryCore<V> delegate;
    @GuardedBy("cachedQueryActiveLock")
    private int countResets = 0;
    private final ILock cachedQueryActiveLock;
    @GuardedBy("cachedQueryActiveLock")
    private final MutableBoolean cachedQueryActive = new MutableBoolean(false);

    public TrailingGenericHistoricalCacheQueryCore(final IGenericHistoricalCacheInternalMethods<V> parent) {
        this.cachedQueryActiveLock = ILockCollectionFactory.getInstance(parent.isThreadSafe(), parent.isHighConcurrency())
                .newLock(TrailingGenericHistoricalCacheQueryCore.class.getSimpleName() + "_cachedQueryActiveLock");
        //reuse lock so that set methods on sublist are synchronized
        this.delegate = new CachedGenericHistoricalCacheQueryCore<V>(parent, cachedQueryActiveLock, cachedQueryActive);
    }

    @Override
    protected IGenericHistoricalCacheQueryCore<V> getDelegate() {
        return delegate;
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
            try {
                return delegate.getPreviousEntries(query, key, shiftBackUnits);
            } finally {
                if (cachedQueryActiveLocked) {
                    cachedQueryActiveLock.unlock();
                }
            }
        } else {
            cachedQueryActive.setTrue();
            boolean unlockDeferred = false;
            try {
                final ICloseableIterable<IGenericHistoricalEntry<V>> result = tryCachedGetPreviousEntriesIfAvailable(query,
                        key, shiftBackUnits);
                final ICloseableIterable<IGenericHistoricalEntry<V>> unlockingResultIterable = new UnlockingResultIterable(
                        result);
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

    @Override
    protected Integer maybeIncreaseMaximumSize(final int requiredSize) {
        return delegate.maybeIncreaseMaximumSize(requiredSize);
    }

    private ICloseableIterable<IGenericHistoricalEntry<V>> tryCachedGetPreviousEntriesIfAvailable(
            final IGenericHistoricalCacheQueryInternalMethods<V> query, final FDate key, final int shiftBackUnits) {
        if (!isQueryCacheCompatible(query)) {
            final List<IGenericHistoricalEntry<V>> result = delegate.getPreviousEntriesListUncached(query, key,
                    shiftBackUnits);
            return WrapperCloseableIterable.maybeWrap(result);
        }
        final ICloseableIterable<IGenericHistoricalEntry<V>> result;
        if (!cachedPreviousEntries.isEmpty()) {
            result = cachedGetPreviousEntries(query, key, shiftBackUnits);
        } else {
            result = defaultGetPreviousEntries(query, key, shiftBackUnits);
        }
        return result;
    }

    private ICloseableIterable<IGenericHistoricalEntry<V>> defaultGetPreviousEntries(
            final IGenericHistoricalCacheQueryInternalMethods<V> query, final FDate key, final int shiftBackUnits) {
        final List<IGenericHistoricalEntry<V>> result = delegate.getPreviousEntriesListUncached(query, key, shiftBackUnits);
        //explicitly not calling updateCachedPreviousResult for it to be reset, it will get updated later
        replaceCachedEntries(key, result);
        return WrapperCloseableIterable.maybeWrap(result);
    }

    private ICloseableIterable<IGenericHistoricalEntry<V>> cachedGetPreviousEntries(
            final IGenericHistoricalCacheQueryInternalMethods<V> query, final FDate key, final int shiftBackUnits) {
        final IGenericHistoricalEntry<V> firstCachedEntry = getFirstCachedEntry();
        final IGenericHistoricalEntry<V> lastCachedEntry = getLastCachedEntry();
        if (key.equalsNotNullSafe(lastCachedEntry.getKey())) {
            final ICloseableIterable<IGenericHistoricalEntry<V>> result = cachedGetPreviousEntries_somewhereInTheMiddle(query,
                    key, shiftBackUnits, firstCachedEntry, lastCachedEntry);
            return result;
        } else if (key.isBeforeNotNullSafe(firstCachedEntry.getKey())) {
            //a request that is way too old
            final ICloseableIterable<IGenericHistoricalEntry<V>> result = getPreviousEntries_tooOldData(query, key,
                    shiftBackUnits);
            return result;
        } else if (key.isAfterNotNullSafe(lastCachedEntry.getKey())) {
            //a request that might lead to newer data that can be appended
            final List<IGenericHistoricalEntry<V>> result = getPreviousEntries_newerData(query, key, shiftBackUnits,
                    firstCachedEntry, lastCachedEntry);
            return WrapperCloseableIterable.maybeWrap(result);
        } else {
            //somewhere in the middle
            //check units back and either fulfill directly
            //or fill as far as possible, do another request for remaining and then prepend more data as much as size allows
            final ICloseableIterable<IGenericHistoricalEntry<V>> result = cachedGetPreviousEntries_somewhereInTheMiddle(query,
                    key, shiftBackUnits, firstCachedEntry, lastCachedEntry);
            //like decremented key, not updating cached previous result
            return result;
        }
    }

    private ICloseableIterable<IGenericHistoricalEntry<V>> cachedGetPreviousEntries_somewhereInTheMiddle(
            final IGenericHistoricalCacheQueryInternalMethods<V> query, final FDate key, final int shiftBackUnits,
            final IGenericHistoricalEntry<V> firstCachedEntry, final IGenericHistoricalEntry<V> lastCachedEntry) {
        final CachedEntriesSubListIterable<V> cachedIterable = fillFromCacheAsFarAsPossible(shiftBackUnits, key);
        final int newUnitsBack = cachedIterable.getNewUnitsBack();
        if (newUnitsBack <= 0) {
            return filterDuplicateKeys(cachedIterable);
        } else {
            final IGenericHistoricalEntry<V> fristValueFromCache = cachedIterable.getFirstValueFromCache();
            final List<IGenericHistoricalEntry<V>> remainingResult = delegate.getPreviousEntriesListUncached(query,
                    fristValueFromCache.getKey(), newUnitsBack + 1);
            if (remainingResult.isEmpty()) {
                return filterDuplicateKeys(cachedIterable);
            }
            final List<IGenericHistoricalEntry<V>> remainingResultNoDuplicate;
            if (remainingResult.size() == 1) {
                remainingResultNoDuplicate = remainingResult;
            } else {
                remainingResultNoDuplicate = remainingResult.subList(0, remainingResult.size() - 1);
            }

            final IGenericHistoricalEntry<V> firstResultEntry = remainingResultNoDuplicate.get(0);
            final Integer maximumSize = getParent().getMaximumSize();
            if ((maximumSize == null || cachedPreviousEntries.size() < maximumSize)
                    && firstResultEntry.getKey().isBeforeNotNullSafe(firstCachedEntry.getKey())) {
                //we have some data that can be merged at the start of the result
                final int fromIndex = 0;
                final int toIndex = remainingResultNoDuplicate.size();
                prependCachedEntriesKeepMaximumSize(key, remainingResultNoDuplicate, maximumSize, fromIndex, toIndex);
            }

            final FlatteningIterable<IGenericHistoricalEntry<V>> concat = new FlatteningIterable<IGenericHistoricalEntry<V>>(
                    WrapperCloseableIterable.maybeWrap(remainingResultNoDuplicate), cachedIterable);
            return filterDuplicateKeys(concat);
        }
    }

    private ICloseableIterable<IGenericHistoricalEntry<V>> filterDuplicateKeys(
            final ICloseableIterable<IGenericHistoricalEntry<V>> result) {
        return new ASkippingIterable<IGenericHistoricalEntry<V>>(result) {

            private FDate prevKey = FDates.MIN_DATE;

            @Override
            protected boolean skip(final IGenericHistoricalEntry<V> element) {
                final FDate elementKey = element.getKey();
                final boolean skip = prevKey.equalsNotNullSafe(elementKey);
                prevKey = elementKey;
                return skip;
            }
        };
    }

    private CachedEntriesSubListIterable<V> fillFromCacheAsFarAsPossible(final int unitsBack,
            final FDate skippingKeysAbove) {
        //prefill what is possible and add suffixes by query as needed
        final int cachedToIndex;
        if (skippingKeysAbove != null) {
            cachedToIndex = bisect(skippingKeysAbove, cachedPreviousEntries, unitsBack, this);
        } else {
            cachedToIndex = cachedPreviousEntries.size() - 1;
        }

        final int toIndex = cachedToIndex + 1;
        final int fromIndex = Integers.max(0, toIndex - unitsBack);
        final int size = toIndex - fromIndex;
        final int newUnitsBack = unitsBack - size;

        return new CachedEntriesSubListIterable<V>(cachedPreviousEntries, cachedPreviousEntries_modIncrementIndex,
                fromIndex, toIndex, newUnitsBack);
    }

    @Override
    protected int bisect(final FDate skippingKeysAbove, final List<IGenericHistoricalEntry<V>> list, final Integer unitsBack,
            final ACachedEntriesGenericHistoricalCacheQueryCore<V> useIndex) {
        return delegate.bisect(skippingKeysAbove, list, unitsBack, useIndex);
    }

    private void prependCachedEntries(final FDate key, final List<IGenericHistoricalEntry<V>> trailing,
            final int trailingCountFoundInCache) {
        final int prependLastIndex = trailing.size() - trailingCountFoundInCache - 1;
        final int prependCount = prependLastIndex + 1;
        final int newIncrementIndex = cachedPreviousEntries_modIncrementIndex.intValue() + prependCount;
        if (prependCount > 0) {
            final List<IGenericHistoricalEntry<V>> prepared = new ArrayList<>(prependCount);
            for (int i = 0; i < prependCount; i++) {
                final IGenericHistoricalEntry<V> prependEntry = trailing.get(i);
                if (i > 0 && !prependEntry.getKey().isAfterNotNullSafe(trailing.get(i - 1).getKey())) {
                    throw new IllegalStateException("prependEntry [" + trailing.get(i - 1).getKey()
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
                    throw new IllegalStateException("prependEntry [" + lastPrependEntry.getKey()
                            + "] should be before firstCachedEntry [" + firstCachedEntry.getKey() + "]");
                }
            }
            cachedPreviousEntries.addAll(0, prepared);
            cachedPreviousEntries_modIncrementIndex.setValue(newIncrementIndex);
        }
        final Integer maximumSize = getParent().getMaximumSize();
        if (maximumSize != null && cachedPreviousEntries.size() > maximumSize) {
            throw new IllegalStateException("maximumSize [" + maximumSize
                    + "] was exceeded during prependCachedEntries: " + cachedPreviousEntries.size());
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
        Integer maximumSize = getParent().getMaximumSize();
        if (maximumSize != null) {
            maximumSize = maybeIncreaseMaximumSize(trailing.size());
            //ensure we stay in size limit
            final int removed = Lists.maybeTrimSizeStart(cachedPreviousEntries, maximumSize);
            cachedPreviousEntries_modIncrementIndex.subtract(removed);
        }
    }

    private List<IGenericHistoricalEntry<V>> getPreviousEntries_newerData(final IGenericHistoricalCacheQueryInternalMethods<V> query,
            final FDate key, final int shiftBackUnits, final IGenericHistoricalEntry<V> firstCachedEntry,
            final IGenericHistoricalEntry<V> lastCachedEntry) {
        final List<IGenericHistoricalEntry<V>> result = delegate.getPreviousEntriesListUncached(query, key, shiftBackUnits);
        mergeResult(key, firstCachedEntry, lastCachedEntry, result);
        return result;
    }

    private void mergeResult(final FDate key, final IGenericHistoricalEntry<V> firstCachedEntry,
            final IGenericHistoricalEntry<V> lastCachedEntry, final List<IGenericHistoricalEntry<V>> result) {
        final IGenericHistoricalEntry<V> firstResultEntry = result.get(0);
        final IGenericHistoricalEntry<V> lastResultEntry = result.get(result.size() - 1);
        if (firstResultEntry.getKey().isAfterNotNullSafe(lastCachedEntry.getKey())) {
            //first result is after last cached entry, replace the cached entries
            //explicitly not calling updateCachedPreviousResult for it to be reset, it will get updated later
            replaceCachedEntries(key, result);
            //finished
            return;
        } else if (lastResultEntry.getKey().isBeforeNotNullSafe(firstCachedEntry.getKey())) {
            //last result is before first cached entry, nothing to merge
            return;
        }

        if (lastResultEntry.getKey().isAfterNotNullSafe(lastCachedEntry.getKey())) {
            //we have some data that can be merged at the end of the result
            final int fromIndex = delegate.bisect(lastCachedEntry.getKey(), result, null, null) + 1;
            final int toIndex = result.size();
            final int sizeToAppend = toIndex - fromIndex;
            appendCachedEntries(key, result, sizeToAppend);
        }

        final Integer maximumSize = getParent().getMaximumSize();
        if ((maximumSize == null || cachedPreviousEntries.size() < maximumSize)
                && firstResultEntry.getKey().isBeforeNotNullSafe(firstCachedEntry.getKey())) {
            //we have some data that can be merged at the start of the result
            final int fromIndex = 0;
            final int toIndex = delegate.bisect(firstCachedEntry.getKey(), result, null, null);
            prependCachedEntriesKeepMaximumSize(key, result, maximumSize, fromIndex, toIndex);
        }
    }

    private void prependCachedEntriesKeepMaximumSize(final FDate key, final List<IGenericHistoricalEntry<V>> result,
            final Integer maximumSize, final int fromIndex, final int toIndex) {
        int usedFromIndex = fromIndex;
        if (maximumSize != null) {
            int maximumSizeExceededBy = cachedPreviousEntries.size() + toIndex - maximumSize - 1;
            final int increasedMaximumSize = maybeIncreaseMaximumSize(
                    cachedPreviousEntries.size() + maximumSizeExceededBy);
            maximumSizeExceededBy = cachedPreviousEntries.size() + toIndex - increasedMaximumSize;
            if (maximumSizeExceededBy > 0) {
                usedFromIndex = maximumSizeExceededBy;
            }
        }
        final int sizeToPrepend = toIndex - usedFromIndex;
        final int trailingFoundInCache = result.size() - sizeToPrepend;
        prependCachedEntries(key, result, trailingFoundInCache);
    }

    private ICloseableIterable<IGenericHistoricalEntry<V>> getPreviousEntries_tooOldData(
            final IGenericHistoricalCacheQueryInternalMethods<V> query, final FDate key, final int shiftBackUnits) {
        final List<IGenericHistoricalEntry<V>> result = delegate.getPreviousEntriesListUncached(query, key, shiftBackUnits);
        return WrapperCloseableIterable.maybeWrap(result);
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
            ClearDeclineReport.declined("TrailingGenericHistoricalCacheQueryCore");
        }
    }

    @Override
    public void increaseMaximumSize(final int maximumSize) {
        delegate.increaseMaximumSize(maximumSize);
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
            delegate.putPrevious(previousKey, value, valueKey);
            if (!cachedPreviousEntries.isEmpty()) {
                final IGenericHistoricalEntry<V> lastEntry = getLastCachedEntry();
                if (lastEntry.getKey().isBeforeNotNullSafe(previousKey)) {
                    //explicitly not calling updateCachedPreviousResult for it to be reset, it will get updated later
                    replaceCachedEntries(valueKey, Arrays.asList(ImmutableGenericHistoricalEntry.of(valueKey, value)));
                    return;
                } else if (lastEntry.getKey().isAfterNotNullSafe(previousKey)) {
                    return;
                }
            }
            appendCachedEntry(valueKey, null, ImmutableGenericHistoricalEntry.of(valueKey, value));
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
            final IEvaluateGenericFDate<IGenericHistoricalEntry<V>> computeEntryF = getParent().newComputeEntry();
            if (cachedPreviousEntries.isEmpty()) {
                final IGenericHistoricalEntry<V> newEntry = computeEntryF.evaluateGeneric(valueKey);
                putPrevious(previousKey, newEntry.getValue(), newEntry.getKey());
                return;
            }
            final IGenericHistoricalEntry<V> lastEntry = getLastCachedEntry();
            if (!lastEntry.getKey().equalsNotNullSafe(previousKey)) {
                if (lastEntry.getKey().isBeforeNotNullSafe(previousKey)) {
                    final IGenericHistoricalEntry<V> newEntry = computeEntryF.evaluateGeneric(valueKey);
                    putPrevious(previousKey, newEntry.getValue(), newEntry.getKey());
                }
                return;
            }
            final IGenericHistoricalEntry<V> newEntry = computeEntryF.evaluateGeneric(valueKey);
            getParent().getPutProvider().put(newEntry, lastEntry, true);
        } finally {
            cachedQueryActiveLock.unlock();
        }
    }

    private static class CachedEntriesSubListIterable<_V> implements ICloseableIterable<IGenericHistoricalEntry<_V>> {

        private final int fromIndex;
        private final int toIndex;
        private final int newUnitsBack;
        private final List<IGenericHistoricalEntry<_V>> list;
        private final MutableInt modIncrementIndex;

        CachedEntriesSubListIterable(final List<IGenericHistoricalEntry<_V>> list, final MutableInt modIncrementIndex,
                final int fromIndex, final int toIndex, final int newUnitsBack) {
            this.list = list;
            this.modIncrementIndex = modIncrementIndex;
            final int modIncrementIndexSnapshot = modIncrementIndex.intValue();
            this.fromIndex = fromIndex - modIncrementIndexSnapshot;
            this.toIndex = toIndex - modIncrementIndexSnapshot;
            this.newUnitsBack = newUnitsBack;
        }

        public IGenericHistoricalEntry<_V> getFirstValueFromCache() {
            return list.get(fromIndex + modIncrementIndex.intValue());
        }

        public int getNewUnitsBack() {
            return newUnitsBack;
        }

        @Override
        public ICloseableIterator<IGenericHistoricalEntry<_V>> iterator() {
            final int modIncrementIndexSnapshot = modIncrementIndex.intValue();
            final List<IGenericHistoricalEntry<_V>> subList = list.subList(fromIndex + modIncrementIndexSnapshot,
                    toIndex + modIncrementIndexSnapshot);
            return WrapperCloseableIterable.maybeWrap(subList).iterator();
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
                        TrailingGenericHistoricalCacheQueryCore.class.getSimpleName(),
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
