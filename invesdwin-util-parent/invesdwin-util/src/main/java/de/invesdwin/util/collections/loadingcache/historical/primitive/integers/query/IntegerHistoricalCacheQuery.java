package de.invesdwin.util.collections.loadingcache.historical.primitive.integers.query;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.iterable.ICloseableIterator;
import de.invesdwin.util.collections.iterable.WrapperCloseableIterable;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerCloseableIterable;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerCloseableIterator;
import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCacheQueryWithFuture;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerHistoricalCacheShiftKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerHistoricalCacheInternalMethods;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerHistoricalCacheNextQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerHistoricalCacheRangeQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerHistoricalCacheSizeQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IndexedIntegerHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.query.internal.IntegerHistoricalCacheAssertValue;
import de.invesdwin.util.error.FastNoSuchElementException;
import de.invesdwin.util.math.Integers;
import de.invesdwin.util.math.expression.lambda.IEvaluateIntegerFDate;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDates;

@NotThreadSafe
public class IntegerHistoricalCacheQuery
        implements IIntegerHistoricalCacheQuery, IIntegerHistoricalCacheQueryWithFuture {

    protected final IIntegerHistoricalCacheInternalMethods internalMethods;
    private IntegerHistoricalCacheAssertValue assertValue = IntegerHistoricalCacheAssertValue.WITHOUT_FUTURE;
    private IIntegerHistoricalCacheQueryElementFilter elementFilter = DisabledIntegerHistoricalCacheQueryElementFilter
            .getInstance();
    private FDate nextEntryHighestAllowedKeySnapshot;
    private IIntegerHistoricalEntry nextEntryInitialEntry;
    private int nextEntryInitialIterations;

    public IntegerHistoricalCacheQuery(final IIntegerHistoricalCacheInternalMethods internalMethods) {
        this.internalMethods = internalMethods;
    }

    @Override
    public void resetQuerySettings() {
        assertValue = IntegerHistoricalCacheAssertValue.WITHOUT_FUTURE;
        elementFilter = DisabledIntegerHistoricalCacheQueryElementFilter.getInstance();
        nextEntryHighestAllowedKeySnapshot = null;
        nextEntryInitialEntry = null;
        nextEntryInitialIterations = 0;
    }

    @Override
    public IntegerHistoricalCacheAssertValue getAssertValue() {
        return assertValue;
    }

    @Override
    public IIntegerHistoricalCacheQueryElementFilter getElementFilter() {
        return elementFilter;
    }

    @Override
    public FDate getNextEntryHighestAllowedKeySnapshot() {
        return nextEntryHighestAllowedKeySnapshot;
    }

    @Override
    public IIntegerHistoricalEntry getNextEntryInitialEntry() {
        return nextEntryInitialEntry;
    }

    @Override
    public int getNextEntryInitialIterations() {
        return nextEntryInitialIterations;
    }

    private void setNextEntryWalkState(final FDate highestAllowedKeySnapshot, final int initialIterations,
            final IIntegerHistoricalEntry initialEntry) {
        this.nextEntryHighestAllowedKeySnapshot = highestAllowedKeySnapshot;
        this.nextEntryInitialIterations = initialIterations;
        this.nextEntryInitialEntry = initialEntry;
    }

    @Override
    public IntegerHistoricalCacheQuery setElementFilter(
            final IIntegerHistoricalCacheQueryElementFilter elementFilter) {
        if (elementFilter == null) {
            this.elementFilter = DisabledIntegerHistoricalCacheQueryElementFilter.getInstance();
        } else {
            this.elementFilter = elementFilter;
        }
        return this;
    }

    @Override
    public IntegerHistoricalCacheQuery setFutureNullEnabled() {
        checkAssertValueUnchangedAndSet(IntegerHistoricalCacheAssertValue.WITH_FUTURE_NULL);
        return this;
    }

    @Override
    public IntegerHistoricalCacheQuery setFutureEnabled() {
        if (assertValue == IntegerHistoricalCacheAssertValue.WITH_FUTURE) {
            return this;
        }
        checkAssertValueUnchangedAndSet(IntegerHistoricalCacheAssertValue.WITH_FUTURE);
        return this;
    }

    private void checkAssertValueUnchangedAndSet(final IntegerHistoricalCacheAssertValue newAssertValue) {
        if (newAssertValue != assertValue) {
            if (assertValue != IntegerHistoricalCacheAssertValue.WITHOUT_FUTURE) {
                throw new IllegalStateException(
                        "Either withFuture() or withFutureNull() can be used, but not both!");
            }
            this.assertValue = newAssertValue;
        }
    }

    @Override
    public IEvaluateGenericFDate<IIntegerHistoricalEntry> newGetEntry() {
        return key -> getEntry(key.asFDate());
    }

    @Override
    public IEvaluateGenericFDate<FDate> newGetKey() {
        return key -> getKey(key.asFDate());
    }

    @Override
    public IEvaluateIntegerFDate newGetValue() {
        return key -> getValue(key.asFDate());
    }

    @Override
    public IIntegerHistoricalEntry getEntry(final FDate key) {
        return internalMethods.getQueryCore().getEntry(this, key, assertValue);
    }

    @Override
    public IIntegerHistoricalEntry getEntryIfPresent(final FDate key) {
        return internalMethods.getValuesMap().getIfPresent(key);
    }

    @Override
    public int getValue(final FDate key) {
        return internalMethods.getQueryCore().getValue(this, key, assertValue);
    }

    @Override
    public ICloseableIterable<IIntegerHistoricalEntry> getEntries(final Iterable<FDate> keys) {
        return new KeyEntriesIterable(keys, assertValue);
    }

    @Override
    public IIntegerCloseableIterable getValues(final Iterable<FDate> keys) {
        return new ScalarValuesIterable(getEntries(keys), false);
    }

    @Override
    public FDate getKey(final FDate key) {
        final IBaseHistoricalCacheQuery interceptor = getKeysQueryInterceptor();
        if (interceptor != null) {
            return interceptor.getKey(key);
        }
        if (key == null) {
            return null;
        }
        final IIntegerHistoricalEntry entry = internalMethods.getQueryCore().getEntry(this, key, assertValue);
        return entry == null ? null : entry.getKey();
    }

    @Override
    public FDate getPreviousKey(final FDate key, final int shiftBackUnits) {
        final IBaseHistoricalCacheQuery interceptor = getKeysQueryInterceptor();
        if (interceptor != null) {
            final FDate intercepted = interceptor.getPreviousKey(key, shiftBackUnits);
            if (intercepted == null || intercepted.isAfterNotNullSafe(key)) {
                return key;
            }
            return intercepted;
        }
        assertShiftUnitsPositive(shiftBackUnits);
        final IIntegerHistoricalEntry entry = getPreviousEntry(key, shiftBackUnits);
        final FDate result = entry == null ? null : entry.getKey();
        if (result == null || result.isAfterNotNullSafe(key)) {
            return key;
        }
        return result;
    }

    @Override
    public ICloseableIterable<FDate> getPreviousKeys(final FDate key, final int shiftBackUnits) {
        final IBaseHistoricalCacheQuery interceptor = getKeysQueryInterceptor();
        if (interceptor != null) {
            return filterRangeKeys(interceptor.getPreviousKeys(key, shiftBackUnits), null, key);
        }
        assertShiftUnitsPositiveNonZero(shiftBackUnits);
        final IIntegerHistoricalEntry result = getPreviousEntry(key, shiftBackUnits);
        if (result == null) {
            return null;
        }
        return keyIterable(getPreviousEntries(key, shiftBackUnits));
    }

    @Override
    public IIntegerHistoricalEntry getPreviousEntry(final FDate key, final int shiftBackUnits) {
        assertShiftUnitsPositive(shiftBackUnits);
        final IIntegerHistoricalEntry result = internalMethods.getQueryCore().getPreviousEntry(this, key,
                shiftBackUnits);
        if (result == null || result.getKey().isAfterNotNullSafe(key)) {
            return null;
        }
        return result;
    }

    @Override
    public int getPreviousValue(final FDate key, final int shiftBackUnits) {
        return scalarValue(getPreviousEntry(key, shiftBackUnits));
    }

    @Override
    public ICloseableIterable<IIntegerHistoricalEntry> getPreviousEntries(final FDate key, final int shiftBackUnits) {
        assertShiftUnitsPositiveNonZero(shiftBackUnits);
        return filterRangeEntries(
                internalMethods.getQueryCore().getPreviousEntries(this, key, shiftBackUnits), null, key);
    }

    @Override
    public IIntegerCloseableIterable getPreviousValues(final FDate key, final int shiftBackUnits) {
        assertShiftUnitsPositiveNonZero(shiftBackUnits);
        return new ScalarValuesIterable(getPreviousEntries(key, shiftBackUnits), true);
    }

    @Override
    public ICloseableIterable<FDate> getKeys(final FDate from, final FDate to) {
        final IBaseHistoricalCacheQuery interceptor = getKeysQueryInterceptor();
        if (interceptor != null) {
            return filterRangeKeys(interceptor.getKeys(from, to), from, to);
        }
        final IIntegerHistoricalCacheRangeQueryInterceptor rangeInterceptor = internalMethods.getRangeQueryInterceptor();
        if (rangeInterceptor != null) {
            final ICloseableIterable<FDate> intercepted = rangeInterceptor.getKeys(from, to);
            if (intercepted != null) {
                return filterRangeKeys(intercepted, from, to);
            }
        }
        return getKeysCached(from, to);
    }

    @Override
    public ICloseableIterable<IIntegerHistoricalEntry> getEntries(final FDate from, final FDate to) {
        final IIntegerHistoricalCacheRangeQueryInterceptor rangeInterceptor = internalMethods.getRangeQueryInterceptor();
        if (rangeInterceptor != null) {
            final ICloseableIterable<IIntegerHistoricalEntry> intercepted = rangeInterceptor.getEntries(from, to);
            if (intercepted != null) {
                return filterRangeEntries(validateElementFilterEntries(intercepted), from, to);
            }
        }
        return filterRangeEntries(getEntriesCachedRaw(from, to), from, to);
    }

    @Override
    public IIntegerCloseableIterable getValues(final FDate from, final FDate to) {
        return new ScalarValuesIterable(getEntries(from, to), true);
    }

    @Override
    public ICloseableIterable<FDate> getKeysCached(final FDate from, final FDate to) {
        final IBaseHistoricalCacheQuery interceptor = getKeysQueryInterceptor();
        if (interceptor != null) {
            return filterRangeKeys(interceptor.getKeysCached(from, to), from, to);
        }
        return keyIterable(getEntriesCached(from, to));
    }

    @Override
    public ICloseableIterable<IIntegerHistoricalEntry> getEntriesCached(final FDate from, final FDate to) {
        return filterRangeEntries(getEntriesCachedRaw(from, to), from, to);
    }

    @Override
    public IIntegerCloseableIterable getValuesCached(final FDate from, final FDate to) {
        return new ScalarValuesIterable(getEntriesCached(from, to), true);
    }

    private ICloseableIterable<IIntegerHistoricalEntry> getEntriesCachedRaw(final FDate from, final FDate to) {
        final FDate adjFrom = FDates.max(FDates.MIN_DATE, from);
        final FDate highestAllowedKey = internalMethods.getHighestAllowedKey(true);
        final FDate adjTo = FDates.min(FDates.MAX_DATE, to, highestAllowedKey);
        final FDate nextEntryHighestAllowedKeySnapshot = FDates.min(FDates.MAX_DATE, highestAllowedKey);
        final IntegerHistoricalCacheQuery future = newFutureEnabledQuery(nextEntryHighestAllowedKeySnapshot);
        return new CachedRangeEntriesIterable(future, adjFrom, adjTo);
    }

    private IntegerHistoricalCacheQuery newFutureEnabledQuery() {
        final IntegerHistoricalCacheQuery query = new IntegerHistoricalCacheQuery(internalMethods);
        query.copyQuerySettings(this);
        query.assertValue = IntegerHistoricalCacheAssertValue.WITH_FUTURE;
        return query;
    }

    private IntegerHistoricalCacheQuery newFutureEnabledQuery(final FDate highestAllowedKeySnapshot) {
        final IntegerHistoricalCacheQuery query = newFutureEnabledQuery();
        query.setNextEntryWalkState(highestAllowedKeySnapshot, 0, null);
        return query;
    }

    @Override
    public FDate getPreviousKeyWithSameValueBetween(final FDate from, final FDate to, final int value) {
        final IIntegerHistoricalEntry entry = getPreviousEntryWithSameValueBetween(from, to, value);
        return entry == null ? null : entry.getKey();
    }

    @Override
    public int getPreviousValueWithSameValueBetween(final FDate from, final FDate to, final int value) {
        return scalarValue(getPreviousEntryWithSameValueBetween(from, to, value));
    }

    @Override
    public IIntegerHistoricalEntry getPreviousEntryWithSameValueBetween(final FDate from, final FDate to,
            final int value) {
        final IIntegerHistoricalEntry result = findPreviousEntryWithValue(from, to, value, true);
        if (result == null || result.getKey().isBeforeNotNullSafe(from) || result.getKey().isAfterNotNullSafe(to)) {
            return null;
        }
        return result;
    }

    @Override
    public FDate getPreviousKeyWithDifferentValueBetween(final FDate from, final FDate to, final int value) {
        final IIntegerHistoricalEntry entry = getPreviousEntryWithDifferentValueBetween(from, to, value);
        return entry == null ? null : entry.getKey();
    }

    @Override
    public int getPreviousValueWithDifferentValueBetween(final FDate from, final FDate to, final int value) {
        return scalarValue(getPreviousEntryWithDifferentValueBetween(from, to, value));
    }

    @Override
    public IIntegerHistoricalEntry getPreviousEntryWithDifferentValueBetween(final FDate from, final FDate to,
            final int value) {
        final IIntegerHistoricalEntry result = findPreviousEntryWithValue(from, to, value, false);
        if (result == null || result.getKey().isBeforeNotNullSafe(from) || result.getKey().isAfterNotNullSafe(to)) {
            return null;
        }
        return result;
    }

    private IIntegerHistoricalEntry findPreviousEntryWithValue(final FDate from, final FDate to, final int value,
            final boolean same) {
        FDate curKey = to;
        IIntegerHistoricalEntry previousEntry = getPreviousEntry(curKey, 0);
        boolean firstTry = true;
        while (previousEntry != null) {
            final FDate previousKey = previousEntry.getKey();
            if (!firstTry && !previousKey.isBeforeNotNullSafe(curKey)) {
                return null;
            }
            curKey = previousKey;
            if (curKey.isBeforeNotNullSafe(from)) {
                return null;
            }
            if (matchesValue(previousEntry, value, same)) {
                return previousEntry;
            }
            firstTry = false;
            previousEntry = getPreviousEntryBefore(curKey, previousEntry);
        }
        return null;
    }

    private boolean matchesValue(final IIntegerHistoricalEntry entry, final int value, final boolean same) {
        if (!entry.isValuePresent()) {
            return !same;
        }
        final boolean equal = entry.getIntegerValue() == value;
        return same ? equal : !equal;
    }

    private IIntegerHistoricalEntry getPreviousEntryBefore(final FDate curKey,
            final IIntegerHistoricalEntry previousEntry) {
        final IndexedIntegerHistoricalEntry indexedPreviousEntry =
                previousEntry instanceof IndexedIntegerHistoricalEntry
                        && curKey.equalsNotNullSafe(previousEntry.getKey())
                                ? (IndexedIntegerHistoricalEntry) previousEntry
                                : null;
        final FDate previousKey;
        if (indexedPreviousEntry != null && indexedPreviousEntry.isPrevKeyComputed()) {
            previousKey = indexedPreviousEntry.getMemoizedPrevKey();
        } else {
            previousKey = internalMethods.calculatePreviousKey(curKey);
        }
        if (previousKey == null) {
            return null;
        }
        final IIntegerHistoricalEntry potentialPreviousEntry = internalMethods.getQueryCore().getEntry(this, previousKey,
                IntegerHistoricalCacheAssertValue.WITH_FUTURE);
        if (potentialPreviousEntry == null) {
            return null;
        }
        return assertValue.assertValue(internalMethods.getQueryCore().getParent(), curKey, potentialPreviousEntry);
    }

    @Override
    public FDate getPreviousKeyWithSameValue(final FDate key, final int maxShiftBackUnits, final int value) {
        final IIntegerHistoricalEntry entry = getPreviousEntryWithSameValue(key, maxShiftBackUnits, value);
        return entry == null ? null : entry.getKey();
    }

    @Override
    public int getPreviousValueWithSameValue(final FDate key, final int maxShiftBackUnits, final int value) {
        return scalarValue(getPreviousEntryWithSameValue(key, maxShiftBackUnits, value));
    }

    @Override
    public IIntegerHistoricalEntry getPreviousEntryWithSameValue(final FDate key, final int maxShiftBackUnits,
            final int value) {
        final IIntegerHistoricalEntry result = findPreviousEntryWithValue(key, maxShiftBackUnits, value, true);
        if (result == null || result.getKey().isAfterNotNullSafe(key)) {
            return null;
        }
        return result;
    }

    @Override
    public FDate getPreviousKeyWithDifferentValue(final FDate key, final int maxShiftBackUnits, final int value) {
        final IIntegerHistoricalEntry entry = getPreviousEntryWithDifferentValue(key, maxShiftBackUnits, value);
        return entry == null ? null : entry.getKey();
    }

    @Override
    public int getPreviousValueWithDifferentValue(final FDate key, final int maxShiftBackUnits, final int value) {
        return scalarValue(getPreviousEntryWithDifferentValue(key, maxShiftBackUnits, value));
    }

    @Override
    public IIntegerHistoricalEntry getPreviousEntryWithDifferentValue(final FDate key, final int maxShiftBackUnits,
            final int value) {
        final IIntegerHistoricalEntry result = findPreviousEntryWithValue(key, maxShiftBackUnits, value, false);
        if (result == null || result.getKey().isAfterNotNullSafe(key)) {
            return null;
        }
        return result;
    }

    private IIntegerHistoricalEntry findPreviousEntryWithValue(final FDate key, final int maxShiftBackUnits,
            final int value, final boolean same) {
        FDate curKey = key;
        int curTry = 0;
        IIntegerHistoricalEntry previousEntry = getPreviousEntry(curKey, 0);
        while (previousEntry != null) {
            final FDate previousKey = previousEntry.getKey();
            if (curTry > 0 && !previousKey.isBeforeNotNullSafe(curKey)) {
                return null;
            }
            curKey = previousKey;
            if (matchesValue(previousEntry, value, same)) {
                return previousEntry;
            }
            curTry++;
            if (curTry > maxShiftBackUnits) {
                return null;
            }
            previousEntry = getPreviousEntryBefore(curKey, previousEntry);
        }
        return null;
    }

    @Override
    public void copyQuerySettings(final IIntegerHistoricalCacheQuery copyFrom) {
        this.assertValue = copyFrom.getAssertValue();
        this.elementFilter = copyFrom.getElementFilter();
    }

    @Override
    public IIntegerHistoricalEntry computeEntry(final FDate key) {
        return internalMethods.getQueryCore().computeEntry(this, key, assertValue);
    }

    @Override
    public int computeValue(final FDate key) {
        return scalarValue(computeEntry(key));
    }

    @Override
    public FDate computeKey(final FDate key) {
        final IIntegerHistoricalEntry entry = computeEntry(key);
        return entry == null ? null : entry.getKey();
    }

    @Override
    public long size(final FDate from, final FDate to) {
        final IIntegerHistoricalCacheSizeQueryInterceptor sizeInterceptor = internalMethods.getSizeQueryInterceptor();
        if (sizeInterceptor != null) {
            final long size = sizeInterceptor.size(from, to);
            if (size != Long.MIN_VALUE) {
                return size;
            }
        }
        return sizeCached(from, to);
    }

    @Override
    public long sizeCached(final FDate from, final FDate to) {
        long size = 0;
        try (ICloseableIterator<IIntegerHistoricalEntry> iterator = getEntriesCached(from, to).iterator()) {
            while (iterator.hasNext()) {
                iterator.next();
                size++;
            }
        }
        return size;
    }

    @Override
    public FDate getNextKey(final FDate key, final int shiftForwardUnits) {
        final FDate curKey = getKey(key);
        if (curKey == null) {
            return null;
        }
        final int adjShiftForwardUnits;
        if (curKey.isBeforeNotNullSafe(key)) {
            adjShiftForwardUnits = shiftForwardUnits + 1;
        } else if (shiftForwardUnits == 0) {
            return curKey;
        } else {
            adjShiftForwardUnits = shiftForwardUnits;
        }
        final IBaseHistoricalCacheQueryWithFuture interceptor = getFutureKeysQueryInterceptor();
        if (interceptor != null) {
            final FDate intercepted = interceptor.getNextKey(curKey, adjShiftForwardUnits);
            if (intercepted == null || intercepted.isBeforeNotNullSafe(key)) {
                return null;
            }
            return intercepted;
        }
        final IIntegerHistoricalEntry result = nextEntryCoreOrInterceptor(curKey, adjShiftForwardUnits);
        if (result == null || result.getKey().isBeforeNotNullSafe(key)) {
            return null;
        }
        return result.getKey();
    }

    @Override
    public ICloseableIterable<FDate> getNextKeys(final FDate key, final int shiftForwardUnits) {
        final FDate curKey = getKey(key);
        if (curKey == null) {
            return null;
        }
        final int adjShiftForwardUnits;
        if (curKey.isBeforeNotNullSafe(key)) {
            adjShiftForwardUnits = shiftForwardUnits + 1;
        } else {
            adjShiftForwardUnits = shiftForwardUnits;
        }
        final ICloseableIterable<IIntegerHistoricalEntry> result = nextEntriesCoreOrInterceptor(curKey,
                adjShiftForwardUnits);
        return keyIterable(filterRangeEntries(result, key, null));
    }

    @Override
    public IIntegerHistoricalEntry getNextEntry(final FDate key, final int shiftForwardUnits) {
        final IIntegerHistoricalEntry curEntry = getEntry(key);
        if (curEntry == null) {
            return null;
        }
        final int adjShiftForwardUnits;
        if (curEntry.getKey().isBeforeNotNullSafe(key)) {
            adjShiftForwardUnits = shiftForwardUnits + 1;
        } else if (shiftForwardUnits == 0) {
            return curEntry;
        } else {
            adjShiftForwardUnits = shiftForwardUnits;
        }
        final IIntegerHistoricalEntry result = nextEntryCoreOrInterceptor(curEntry.getKey(), adjShiftForwardUnits);
        if (result == null || result.getKey().isBeforeNotNullSafe(key)) {
            return null;
        }
        return result;
    }

    @Override
    public int getNextValue(final FDate key, final int shiftForwardUnits) {
        return scalarValue(getNextEntry(key, shiftForwardUnits));
    }

    @Override
    public ICloseableIterable<IIntegerHistoricalEntry> getNextEntries(final FDate key, final int shiftForwardUnits) {
        final IIntegerHistoricalEntry curEntry = getEntry(key);
        if (curEntry == null) {
            return null;
        }
        final int adjShiftForwardUnits;
        if (curEntry.getKey().isBeforeNotNullSafe(key)) {
            adjShiftForwardUnits = shiftForwardUnits + 1;
        } else {
            adjShiftForwardUnits = shiftForwardUnits;
        }
        final ICloseableIterable<IIntegerHistoricalEntry> result = nextEntriesCoreOrInterceptor(curEntry.getKey(),
                adjShiftForwardUnits);
        return filterRangeEntries(result, key, null);
    }

    @Override
    public IIntegerCloseableIterable getNextValues(final FDate key, final int shiftForwardUnits) {
        return new ScalarValuesIterable(getNextEntries(key, shiftForwardUnits), true);
    }

    @Override
    public FDate getNextKeyCached(final FDate key, final int shiftForwardUnits) {
        final FDate curKey = getKey(key);
        if (curKey == null) {
            return null;
        }
        final int adjShiftForwardUnits;
        if (curKey.isBeforeNotNullSafe(key)) {
            adjShiftForwardUnits = shiftForwardUnits + 1;
        } else if (shiftForwardUnits == 0) {
            return curKey;
        } else {
            adjShiftForwardUnits = shiftForwardUnits;
        }
        final IBaseHistoricalCacheQueryWithFuture interceptor = getFutureKeysQueryInterceptor();
        if (interceptor != null) {
            final FDate intercepted = interceptor.getNextKeyCached(curKey, adjShiftForwardUnits);
            if (intercepted == null || intercepted.isBeforeNotNullSafe(key)) {
                return null;
            }
            return intercepted;
        }
        final IIntegerHistoricalEntry result = internalMethods.getQueryCore().getNextEntry(this, curKey,
                adjShiftForwardUnits);
        if (result == null || result.getKey().isBeforeNotNullSafe(key)) {
            return null;
        }
        return result.getKey();
    }

    @Override
    public ICloseableIterable<FDate> getNextKeysCached(final FDate key, final int shiftForwardUnits) {
        final FDate curKey = getKey(key);
        if (curKey == null) {
            return null;
        }
        final int adjShiftForwardUnits;
        if (curKey.isBeforeNotNullSafe(key)) {
            adjShiftForwardUnits = shiftForwardUnits + 1;
        } else {
            adjShiftForwardUnits = shiftForwardUnits;
        }
        final IBaseHistoricalCacheQueryWithFuture interceptor = getFutureKeysQueryInterceptor();
        if (interceptor != null) {
            final ICloseableIterable<FDate> intercepted = interceptor.getNextKeysCached(curKey,
                    adjShiftForwardUnits);
            return filterRangeKeys(intercepted, key, null);
        }
        final ICloseableIterable<IIntegerHistoricalEntry> result = internalMethods.getQueryCore().getNextEntries(this,
                curKey, adjShiftForwardUnits);
        return keyIterable(filterRangeEntries(result, key, null));
    }

    @Override
    public IIntegerHistoricalEntry getNextEntryCached(final FDate key, final int shiftForwardUnits) {
        final IIntegerHistoricalEntry curEntry = getEntry(key);
        if (curEntry == null) {
            return null;
        }
        final int adjShiftForwardUnits;
        if (curEntry.getKey().isBeforeNotNullSafe(key)) {
            adjShiftForwardUnits = shiftForwardUnits + 1;
        } else if (shiftForwardUnits == 0) {
            return curEntry;
        } else {
            adjShiftForwardUnits = shiftForwardUnits;
        }
        final IIntegerHistoricalEntry result = internalMethods.getQueryCore().getNextEntry(this, curEntry.getKey(),
                adjShiftForwardUnits);
        if (result == null || result.getKey().isBeforeNotNullSafe(key)) {
            return null;
        }
        return result;
    }

    @Override
    public IIntegerCloseableIterable getNextValuesCached(final FDate key, final int shiftForwardUnits) {
        return new ScalarValuesIterable(getNextEntriesCached(key, shiftForwardUnits), true);
    }

    @Override
    public ICloseableIterable<IIntegerHistoricalEntry> getNextEntriesCached(final FDate key,
            final int shiftForwardUnits) {
        final IIntegerHistoricalEntry curEntry = getEntry(key);
        if (curEntry == null) {
            return null;
        }
        final int adjShiftForwardUnits;
        if (curEntry.getKey().isBeforeNotNullSafe(key)) {
            adjShiftForwardUnits = shiftForwardUnits + 1;
        } else {
            adjShiftForwardUnits = shiftForwardUnits;
        }
        final ICloseableIterable<IIntegerHistoricalEntry> result = internalMethods.getQueryCore().getNextEntries(this,
                curEntry.getKey(), adjShiftForwardUnits);
        return filterRangeEntries(result, key, null);
    }

    @Override
    public int getNextValueCached(final FDate key, final int shiftForwardUnits) {
        return scalarValue(getNextEntryCached(key, shiftForwardUnits));
    }

    private IBaseHistoricalCacheQuery getKeysQueryInterceptor() {
        if (elementFilter != null && !(elementFilter instanceof DisabledIntegerHistoricalCacheQueryElementFilter)) {
            return null;
        }
        final IIntegerHistoricalCacheShiftKeyProvider shiftProvider = internalMethods.getShiftKeyProvider();
        if (shiftProvider == null) {
            return null;
        }
        return shiftProvider.newKeysQueryInterceptor();
    }

    private IBaseHistoricalCacheQueryWithFuture getFutureKeysQueryInterceptor() {
        final IBaseHistoricalCacheQuery interceptor = getKeysQueryInterceptor();
        if (interceptor instanceof IBaseHistoricalCacheQueryWithFuture) {
            return (IBaseHistoricalCacheQueryWithFuture) interceptor;
        }
        return null;
    }

    private IIntegerHistoricalEntry nextEntryCoreOrInterceptor(final FDate curKey, final int shiftForwardUnits) {
        final IIntegerHistoricalCacheNextQueryInterceptor nextInterceptor = internalMethods.getNextQueryInterceptor();
        if (nextInterceptor != null) {
            final IIntegerHistoricalEntry intercepted = nextInterceptor.getNextEntry(curKey, shiftForwardUnits);
            return filterNextEntry(intercepted);
        }
        return internalMethods.getQueryCore().getNextEntry(this, curKey, shiftForwardUnits);
    }

    private ICloseableIterable<IIntegerHistoricalEntry> nextEntriesCoreOrInterceptor(final FDate curKey,
            final int shiftForwardUnits) {
        final IIntegerHistoricalCacheNextQueryInterceptor nextInterceptor = internalMethods.getNextQueryInterceptor();
        if (nextInterceptor != null) {
            final ICloseableIterable<IIntegerHistoricalEntry> intercepted = nextInterceptor.getNextEntries(curKey,
                    shiftForwardUnits);
            if (intercepted == null) {
                return null;
            }
            return validateElementFilterEntries(intercepted);
        }
        return internalMethods.getQueryCore().getNextEntries(this, curKey, shiftForwardUnits);
    }

    private IIntegerHistoricalEntry filterNextEntry(final IIntegerHistoricalEntry entry) {
        if (entry == null || elementFilter == null
                || elementFilter instanceof DisabledIntegerHistoricalCacheQueryElementFilter) {
            return entry;
        }
        if (!elementFilter.isValid(entry.getKey(), entry)) {
            return null;
        }
        return entry;
    }

    private ICloseableIterable<IIntegerHistoricalEntry> validateElementFilterEntries(
            final ICloseableIterable<IIntegerHistoricalEntry> entries) {
        if (entries == null || elementFilter == null
                || elementFilter instanceof DisabledIntegerHistoricalCacheQueryElementFilter) {
            return entries;
        }
        return new ElementFilterValidatingEntriesIterable(entries);
    }

    private static ICloseableIterable<FDate> filterRangeKeys(final ICloseableIterable<FDate> keys, final FDate from,
            final FDate to) {
        if (keys == null) {
            return null;
        }
        return new RangeFilteredKeysIterable(keys, from, to);
    }

    private static int scalarValue(final IIntegerHistoricalEntry entry) {
        if (entry == null || !entry.isValuePresent()) {
            return Integers.DEFAULT_MISSING_VALUE;
        }
        return entry.getIntegerValue();
    }

    private void assertShiftUnitsPositiveNonZero(final int shiftUnits) {
        if (shiftUnits <= 0) {
            throw new IllegalArgumentException("shiftUnits needs to be a positive non zero value: " + shiftUnits);
        }
    }

    private void assertShiftUnitsPositive(final int shiftUnits) {
        if (shiftUnits < 0) {
            throw new IllegalArgumentException("shiftUnits needs to be a positive value: " + shiftUnits);
        }
    }

    private static ICloseableIterable<IIntegerHistoricalEntry> filterRangeEntries(
            final ICloseableIterable<IIntegerHistoricalEntry> entries, final FDate from, final FDate to) {
        if (entries == null) {
            return null;
        }
        return new RangeFilteredEntriesIterable(entries, from, to);
    }

    private ICloseableIterable<FDate> keyIterable(final ICloseableIterable<IIntegerHistoricalEntry> entries) {
        if (entries == null) {
            return null;
        }
        return new KeyMappingIterable(entries);
    }

    private final class KeyEntriesIterable implements ICloseableIterable<IIntegerHistoricalEntry> {

        private final Iterable<FDate> keys;
        private final IntegerHistoricalCacheAssertValue expectedAssertValue;

        KeyEntriesIterable(final Iterable<FDate> keys, final IntegerHistoricalCacheAssertValue assertValueArg) {
            this.keys = keys;
            this.expectedAssertValue = assertValueArg;
        }

        @Override
        public ICloseableIterator<IIntegerHistoricalEntry> iterator() {
            return new ICloseableIterator<IIntegerHistoricalEntry>() {
                private final ICloseableIterator<FDate> keysIterator = WrapperCloseableIterable.maybeWrap(keys)
                        .iterator();
                private IIntegerHistoricalEntry pendingEntry;

                @Override
                public boolean hasNext() {
                    if (pendingEntry != null) {
                        return true;
                    }
                    while (keysIterator.hasNext()) {
                        final FDate key = keysIterator.next();
                        final IIntegerHistoricalEntry entry = internalMethods.getQueryCore().getEntry(
                                IntegerHistoricalCacheQuery.this, key, expectedAssertValue);
                        if (entry != null) {
                            pendingEntry = entry;
                            return true;
                        }
                    }
                    return false;
                }

                @Override
                public IIntegerHistoricalEntry next() {
                    if (!hasNext()) {
                        throw FastNoSuchElementException.getInstance(
                                "IntegerHistoricalCacheQuery.getEntries iterator end reached");
                    }
                    final IIntegerHistoricalEntry result = pendingEntry;
                    pendingEntry = null;
                    return result;
                }

                @Override
                public void close() {
                    pendingEntry = null;
                    keysIterator.close();
                }
            };
        }

    }

    private static final class RangeFilteredEntriesIterable implements ICloseableIterable<IIntegerHistoricalEntry> {

        private final ICloseableIterable<IIntegerHistoricalEntry> delegate;
        private final FDate from;
        private final FDate to;

        RangeFilteredEntriesIterable(final ICloseableIterable<IIntegerHistoricalEntry> delegate, final FDate from,
                final FDate to) {
            this.delegate = delegate;
            this.from = from;
            this.to = to;
        }

        @Override
        public ICloseableIterator<IIntegerHistoricalEntry> iterator() {
            return new ICloseableIterator<IIntegerHistoricalEntry>() {
                private final ICloseableIterator<IIntegerHistoricalEntry> iterator = delegate.iterator();
                private IIntegerHistoricalEntry pending;
                private boolean endReached;

                @Override
                public boolean hasNext() {
                    if (pending != null) {
                        return true;
                    }
                    while (!endReached && iterator.hasNext()) {
                        final IIntegerHistoricalEntry entry = iterator.next();
                        final FDate key = entry.getKey();
                        if (from != null && key.isBeforeNotNullSafe(from)) {
                            continue;
                        }
                        if (to != null && key.isAfterNotNullSafe(to)) {
                            endReached = true;
                            break;
                        }
                        pending = entry;
                        return true;
                    }
                    return false;
                }

                @Override
                public IIntegerHistoricalEntry next() {
                    if (!hasNext()) {
                        throw FastNoSuchElementException.getInstance(
                                "IntegerHistoricalCacheQuery range entries iterator end reached");
                    }
                    final IIntegerHistoricalEntry result = pending;
                    pending = null;
                    return result;
                }

                @Override
                public void close() {
                    pending = null;
                    iterator.close();
                }
            };
        }

    }

    private static final class KeyMappingIterable implements ICloseableIterable<FDate> {

        private final ICloseableIterable<IIntegerHistoricalEntry> entries;

        KeyMappingIterable(final ICloseableIterable<IIntegerHistoricalEntry> entries) {
            this.entries = entries;
        }

        @Override
        public ICloseableIterator<FDate> iterator() {
            final ICloseableIterator<IIntegerHistoricalEntry> entryIterator = entries.iterator();
            return new ICloseableIterator<FDate>() {
                @Override
                public boolean hasNext() {
                    return entryIterator.hasNext();
                }

                @Override
                public FDate next() {
                    final IIntegerHistoricalEntry entry = entryIterator.next();
                    return entry == null ? null : entry.getKey();
                }

                @Override
                public void close() {
                    entryIterator.close();
                }
            };
        }

    }

    private static final class ScalarValuesIterable implements IIntegerCloseableIterable {

        private final ICloseableIterable<IIntegerHistoricalEntry> entries;
        private final boolean skipEmpty;

        ScalarValuesIterable(final ICloseableIterable<IIntegerHistoricalEntry> entries, final boolean skipEmpty) {
            this.entries = entries;
            this.skipEmpty = skipEmpty;
        }

        @Override
        public IIntegerCloseableIterator iterator() {
            final ICloseableIterator<IIntegerHistoricalEntry> entryIterator = entries == null ? null
                    : entries.iterator();
            return new IIntegerCloseableIterator() {
                private IIntegerHistoricalEntry pending;
                private boolean finished;

                @Override
                public boolean hasNext() {
                    if (pending != null) {
                        return true;
                    }
                    if (finished || entryIterator == null) {
                        return false;
                    }
                    while (entryIterator.hasNext()) {
                        final IIntegerHistoricalEntry entry = entryIterator.next();
                        if (skipEmpty && (entry == null || !entry.isValuePresent())) {
                            continue;
                        }
                        pending = entry;
                        return true;
                    }
                    finished = true;
                    return false;
                }

                @Override
                public int nextInteger() {
                    if (!hasNext()) {
                        throw FastNoSuchElementException.getInstance(
                                "IntegerHistoricalCacheQuery scalar values iterator end reached");
                    }
                    final int result = scalarValue(pending);
                    pending = null;
                    return result;
                }

                @Override
                public void close() {
                    pending = null;
                    finished = true;
                    if (entryIterator != null) {
                        entryIterator.close();
                    }
                }
            };
        }

    }

    private static final class RangeFilteredKeysIterable implements ICloseableIterable<FDate> {

        private final ICloseableIterable<FDate> delegate;
        private final FDate from;
        private final FDate to;

        RangeFilteredKeysIterable(final ICloseableIterable<FDate> delegate, final FDate from, final FDate to) {
            this.delegate = delegate;
            this.from = from;
            this.to = to;
        }

        @Override
        public ICloseableIterator<FDate> iterator() {
            final ICloseableIterator<FDate> iterator = delegate.iterator();
            return new ICloseableIterator<FDate>() {
                private FDate pending;
                private boolean endReached;

                @Override
                public boolean hasNext() {
                    if (pending != null) {
                        return true;
                    }
                    while (!endReached && iterator.hasNext()) {
                        final FDate key = iterator.next();
                        if (from != null && key.isBeforeNotNullSafe(from)) {
                            continue;
                        }
                        if (to != null && key.isAfterNotNullSafe(to)) {
                            endReached = true;
                            break;
                        }
                        pending = key;
                        return true;
                    }
                    return false;
                }

                @Override
                public FDate next() {
                    if (!hasNext()) {
                        throw FastNoSuchElementException
                                .getInstance("IntegerHistoricalCacheQuery filtered keys iterator end reached");
                    }
                    final FDate result = pending;
                    pending = null;
                    return result;
                }

                @Override
                public void close() {
                    pending = null;
                    endReached = true;
                    iterator.close();
                }
            };
        }

    }

    private final class ElementFilterValidatingEntriesIterable implements ICloseableIterable<IIntegerHistoricalEntry> {

        private final ICloseableIterable<IIntegerHistoricalEntry> delegate;

        ElementFilterValidatingEntriesIterable(final ICloseableIterable<IIntegerHistoricalEntry> delegate) {
            this.delegate = delegate;
        }

        @Override
        public ICloseableIterator<IIntegerHistoricalEntry> iterator() {
            final ICloseableIterator<IIntegerHistoricalEntry> iterator = delegate.iterator();
            return new ICloseableIterator<IIntegerHistoricalEntry>() {
                private IIntegerHistoricalEntry pending;

                @Override
                public boolean hasNext() {
                    if (pending != null) {
                        return true;
                    }
                    while (iterator.hasNext()) {
                        final IIntegerHistoricalEntry entry = iterator.next();
                        if (!elementFilter.isValid(entry.getKey(), entry)) {
                            throw FastNoSuchElementException.getInstance(
                                    "IntegerHistoricalCacheQuery: getEntries elementFilter found not valid element");
                        }
                        pending = entry;
                        return true;
                    }
                    return false;
                }

                @Override
                public IIntegerHistoricalEntry next() {
                    if (!hasNext()) {
                        throw FastNoSuchElementException
                                .getInstance("IntegerHistoricalCacheQuery validated entries end reached");
                    }
                    final IIntegerHistoricalEntry result = pending;
                    pending = null;
                    return result;
                }

                @Override
                public void close() {
                    pending = null;
                    iterator.close();
                }
            };
        }

    }

    private static final class CachedRangeEntriesIterable implements ICloseableIterable<IIntegerHistoricalEntry> {

        private final IntegerHistoricalCacheQuery future;
        private final FDate adjFrom;
        private final FDate adjTo;

        CachedRangeEntriesIterable(final IntegerHistoricalCacheQuery future, final FDate adjFrom, final FDate adjTo) {
            this.future = future;
            this.adjFrom = adjFrom;
            this.adjTo = adjTo;
        }

        @Override
        public ICloseableIterator<IIntegerHistoricalEntry> iterator() {
            return new ICloseableIterator<IIntegerHistoricalEntry>() {
                private final FDate snapshot = future.getNextEntryHighestAllowedKeySnapshot();
                private IIntegerHistoricalEntry nextEntry;
                private FDate nextEntryKey;

                {
                    nextEntry = future.getNextEntryCached(adjFrom, 0);
                    if (nextEntry != null) {
                        nextEntryKey = nextEntry.getKey();
                        if (nextEntryKey.isBeforeNotNullSafe(adjFrom)) {
                            future.setNextEntryWalkState(snapshot, 1, nextEntry);
                            nextEntry = future.getNextEntryCached(nextEntryKey, 1);
                            nextEntryKey = nextEntry == null ? null : nextEntry.getKey();
                        }
                    }
                }

                @Override
                public boolean hasNext() {
                    return nextEntryKey != null && !nextEntryKey.isAfterNotNullSafe(adjTo);
                }

                @Override
                public IIntegerHistoricalEntry next() {
                    if (!hasNext()) {
                        throw FastNoSuchElementException.getInstance(
                                "IntegerHistoricalCacheQuery cached range iterator end reached");
                    }
                    final IIntegerHistoricalEntry currentEntry = nextEntry;
                    final FDate currentEntryKey = nextEntryKey;
                    if (currentEntryKey.isAfterOrEqualToNotNullSafe(adjTo)) {
                        nextEntry = null;
                        nextEntryKey = null;
                    } else {
                        future.setNextEntryWalkState(snapshot, 1, currentEntry);
                        nextEntry = future.getNextEntryCached(currentEntryKey, 1);
                        nextEntryKey = nextEntry == null ? null : nextEntry.getKey();
                        if (nextEntry != null && !nextEntryKey.isAfterNotNullSafe(currentEntryKey)) {
                            nextEntry = null;
                            nextEntryKey = null;
                        }
                    }
                    return currentEntry;
                }

                @Override
                public void close() {
                    nextEntry = null;
                    nextEntryKey = null;
                }
            };
        }

    }

}
