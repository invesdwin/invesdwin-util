package de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.query;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.iterable.ICloseableIterator;
import de.invesdwin.util.collections.iterable.WrapperCloseableIterable;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanCloseableIterable;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanCloseableIterator;
import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCacheQueryWithFuture;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanHistoricalCacheShiftKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanHistoricalCacheInternalMethods;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanHistoricalCacheNextQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanHistoricalCacheRangeQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanHistoricalCacheSizeQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IndexedBooleanHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.query.internal.BooleanHistoricalCacheAssertValue;
import de.invesdwin.util.error.FastNoSuchElementException;
import de.invesdwin.util.math.Booleans;
import de.invesdwin.util.math.expression.lambda.IEvaluateBooleanFDate;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDates;

@NotThreadSafe
public class BooleanHistoricalCacheQuery
        implements IBooleanHistoricalCacheQuery, IBooleanHistoricalCacheQueryWithFuture {

    protected final IBooleanHistoricalCacheInternalMethods internalMethods;
    private BooleanHistoricalCacheAssertValue assertValue = BooleanHistoricalCacheAssertValue.WITHOUT_FUTURE;
    private IBooleanHistoricalCacheQueryElementFilter elementFilter = DisabledBooleanHistoricalCacheQueryElementFilter
            .getInstance();
    private FDate nextEntryHighestAllowedKeySnapshot;
    private IBooleanHistoricalEntry nextEntryInitialEntry;
    private int nextEntryInitialIterations;

    public BooleanHistoricalCacheQuery(final IBooleanHistoricalCacheInternalMethods internalMethods) {
        this.internalMethods = internalMethods;
    }

    @Override
    public void resetQuerySettings() {
        assertValue = BooleanHistoricalCacheAssertValue.WITHOUT_FUTURE;
        elementFilter = DisabledBooleanHistoricalCacheQueryElementFilter.getInstance();
        nextEntryHighestAllowedKeySnapshot = null;
        nextEntryInitialEntry = null;
        nextEntryInitialIterations = 0;
    }

    @Override
    public BooleanHistoricalCacheAssertValue getAssertValue() {
        return assertValue;
    }

    @Override
    public IBooleanHistoricalCacheQueryElementFilter getElementFilter() {
        return elementFilter;
    }

    @Override
    public FDate getNextEntryHighestAllowedKeySnapshot() {
        return nextEntryHighestAllowedKeySnapshot;
    }

    @Override
    public IBooleanHistoricalEntry getNextEntryInitialEntry() {
        return nextEntryInitialEntry;
    }

    @Override
    public int getNextEntryInitialIterations() {
        return nextEntryInitialIterations;
    }

    private void setNextEntryWalkState(final FDate highestAllowedKeySnapshot, final int initialIterations,
            final IBooleanHistoricalEntry initialEntry) {
        this.nextEntryHighestAllowedKeySnapshot = highestAllowedKeySnapshot;
        this.nextEntryInitialIterations = initialIterations;
        this.nextEntryInitialEntry = initialEntry;
    }

    @Override
    public BooleanHistoricalCacheQuery setElementFilter(
            final IBooleanHistoricalCacheQueryElementFilter elementFilter) {
        if (elementFilter == null) {
            this.elementFilter = DisabledBooleanHistoricalCacheQueryElementFilter.getInstance();
        } else {
            this.elementFilter = elementFilter;
        }
        return this;
    }

    @Override
    public BooleanHistoricalCacheQuery setFutureNullEnabled() {
        checkAssertValueUnchangedAndSet(BooleanHistoricalCacheAssertValue.WITH_FUTURE_NULL);
        return this;
    }

    @Override
    public BooleanHistoricalCacheQuery setFutureEnabled() {
        if (assertValue == BooleanHistoricalCacheAssertValue.WITH_FUTURE) {
            return this;
        }
        checkAssertValueUnchangedAndSet(BooleanHistoricalCacheAssertValue.WITH_FUTURE);
        return this;
    }

    private void checkAssertValueUnchangedAndSet(final BooleanHistoricalCacheAssertValue newAssertValue) {
        if (newAssertValue != assertValue) {
            if (assertValue != BooleanHistoricalCacheAssertValue.WITHOUT_FUTURE) {
                throw new IllegalStateException(
                        "Either withFuture() or withFutureNull() can be used, but not both!");
            }
            this.assertValue = newAssertValue;
        }
    }

    @Override
    public IEvaluateGenericFDate<IBooleanHistoricalEntry> newGetEntry() {
        return key -> getEntry(key.asFDate());
    }

    @Override
    public IEvaluateGenericFDate<FDate> newGetKey() {
        return key -> getKey(key.asFDate());
    }

    @Override
    public IEvaluateBooleanFDate newGetValue() {
        return key -> getValue(key.asFDate());
    }

    @Override
    public IBooleanHistoricalEntry getEntry(final FDate key) {
        return internalMethods.getQueryCore().getEntry(this, key, assertValue);
    }

    @Override
    public IBooleanHistoricalEntry getEntryIfPresent(final FDate key) {
        return internalMethods.getValuesMap().getIfPresent(key);
    }

    @Override
    public boolean getValue(final FDate key) {
        return internalMethods.getQueryCore().getValue(this, key, assertValue);
    }

    @Override
    public ICloseableIterable<IBooleanHistoricalEntry> getEntries(final Iterable<FDate> keys) {
        return new KeyEntriesIterable(keys, assertValue);
    }

    @Override
    public IBooleanCloseableIterable getValues(final Iterable<FDate> keys) {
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
        final IBooleanHistoricalEntry entry = internalMethods.getQueryCore().getEntry(this, key, assertValue);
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
        final IBooleanHistoricalEntry entry = getPreviousEntry(key, shiftBackUnits);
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
        final IBooleanHistoricalEntry result = getPreviousEntry(key, shiftBackUnits);
        if (result == null) {
            return null;
        }
        return keyIterable(getPreviousEntries(key, shiftBackUnits));
    }

    @Override
    public IBooleanHistoricalEntry getPreviousEntry(final FDate key, final int shiftBackUnits) {
        assertShiftUnitsPositive(shiftBackUnits);
        final IBooleanHistoricalEntry result = internalMethods.getQueryCore().getPreviousEntry(this, key,
                shiftBackUnits);
        if (result == null || result.getKey().isAfterNotNullSafe(key)) {
            return null;
        }
        return result;
    }

    @Override
    public boolean getPreviousValue(final FDate key, final int shiftBackUnits) {
        return scalarValue(getPreviousEntry(key, shiftBackUnits));
    }

    @Override
    public ICloseableIterable<IBooleanHistoricalEntry> getPreviousEntries(final FDate key, final int shiftBackUnits) {
        assertShiftUnitsPositiveNonZero(shiftBackUnits);
        return filterRangeEntries(
                internalMethods.getQueryCore().getPreviousEntries(this, key, shiftBackUnits), null, key);
    }

    @Override
    public IBooleanCloseableIterable getPreviousValues(final FDate key, final int shiftBackUnits) {
        assertShiftUnitsPositiveNonZero(shiftBackUnits);
        return new ScalarValuesIterable(getPreviousEntries(key, shiftBackUnits), true);
    }

    @Override
    public ICloseableIterable<FDate> getKeys(final FDate from, final FDate to) {
        final IBaseHistoricalCacheQuery interceptor = getKeysQueryInterceptor();
        if (interceptor != null) {
            return filterRangeKeys(interceptor.getKeys(from, to), from, to);
        }
        final IBooleanHistoricalCacheRangeQueryInterceptor rangeInterceptor = internalMethods.getRangeQueryInterceptor();
        if (rangeInterceptor != null) {
            final ICloseableIterable<FDate> intercepted = rangeInterceptor.getKeys(from, to);
            if (intercepted != null) {
                return filterRangeKeys(intercepted, from, to);
            }
        }
        return getKeysCached(from, to);
    }

    @Override
    public ICloseableIterable<IBooleanHistoricalEntry> getEntries(final FDate from, final FDate to) {
        final IBooleanHistoricalCacheRangeQueryInterceptor rangeInterceptor = internalMethods.getRangeQueryInterceptor();
        if (rangeInterceptor != null) {
            final ICloseableIterable<IBooleanHistoricalEntry> intercepted = rangeInterceptor.getEntries(from, to);
            if (intercepted != null) {
                return filterRangeEntries(validateElementFilterEntries(intercepted), from, to);
            }
        }
        return filterRangeEntries(getEntriesCachedRaw(from, to), from, to);
    }

    @Override
    public IBooleanCloseableIterable getValues(final FDate from, final FDate to) {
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
    public ICloseableIterable<IBooleanHistoricalEntry> getEntriesCached(final FDate from, final FDate to) {
        return filterRangeEntries(getEntriesCachedRaw(from, to), from, to);
    }

    @Override
    public IBooleanCloseableIterable getValuesCached(final FDate from, final FDate to) {
        return new ScalarValuesIterable(getEntriesCached(from, to), true);
    }

    private ICloseableIterable<IBooleanHistoricalEntry> getEntriesCachedRaw(final FDate from, final FDate to) {
        final FDate adjFrom = FDates.max(FDates.MIN_DATE, from);
        final FDate highestAllowedKey = internalMethods.getHighestAllowedKey(true);
        final FDate adjTo = FDates.min(FDates.MAX_DATE, to, highestAllowedKey);
        final FDate nextEntryHighestAllowedKeySnapshot = FDates.min(FDates.MAX_DATE, highestAllowedKey);
        final BooleanHistoricalCacheQuery future = newFutureEnabledQuery(nextEntryHighestAllowedKeySnapshot);
        return new CachedRangeEntriesIterable(future, adjFrom, adjTo);
    }

    private BooleanHistoricalCacheQuery newFutureEnabledQuery() {
        final BooleanHistoricalCacheQuery query = new BooleanHistoricalCacheQuery(internalMethods);
        query.copyQuerySettings(this);
        query.assertValue = BooleanHistoricalCacheAssertValue.WITH_FUTURE;
        return query;
    }

    private BooleanHistoricalCacheQuery newFutureEnabledQuery(final FDate highestAllowedKeySnapshot) {
        final BooleanHistoricalCacheQuery query = newFutureEnabledQuery();
        query.setNextEntryWalkState(highestAllowedKeySnapshot, 0, null);
        return query;
    }

    @Override
    public FDate getPreviousKeyWithSameValueBetween(final FDate from, final FDate to, final boolean value) {
        final IBooleanHistoricalEntry entry = getPreviousEntryWithSameValueBetween(from, to, value);
        return entry == null ? null : entry.getKey();
    }

    @Override
    public boolean getPreviousValueWithSameValueBetween(final FDate from, final FDate to, final boolean value) {
        return scalarValue(getPreviousEntryWithSameValueBetween(from, to, value));
    }

    @Override
    public IBooleanHistoricalEntry getPreviousEntryWithSameValueBetween(final FDate from, final FDate to,
            final boolean value) {
        final IBooleanHistoricalEntry result = findPreviousEntryWithValue(from, to, value, true);
        if (result == null || result.getKey().isBeforeNotNullSafe(from) || result.getKey().isAfterNotNullSafe(to)) {
            return null;
        }
        return result;
    }

    @Override
    public FDate getPreviousKeyWithDifferentValueBetween(final FDate from, final FDate to, final boolean value) {
        final IBooleanHistoricalEntry entry = getPreviousEntryWithDifferentValueBetween(from, to, value);
        return entry == null ? null : entry.getKey();
    }

    @Override
    public boolean getPreviousValueWithDifferentValueBetween(final FDate from, final FDate to, final boolean value) {
        return scalarValue(getPreviousEntryWithDifferentValueBetween(from, to, value));
    }

    @Override
    public IBooleanHistoricalEntry getPreviousEntryWithDifferentValueBetween(final FDate from, final FDate to,
            final boolean value) {
        final IBooleanHistoricalEntry result = findPreviousEntryWithValue(from, to, value, false);
        if (result == null || result.getKey().isBeforeNotNullSafe(from) || result.getKey().isAfterNotNullSafe(to)) {
            return null;
        }
        return result;
    }

    private IBooleanHistoricalEntry findPreviousEntryWithValue(final FDate from, final FDate to, final boolean value,
            final boolean same) {
        FDate curKey = to;
        IBooleanHistoricalEntry previousEntry = getPreviousEntry(curKey, 0);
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

    private boolean matchesValue(final IBooleanHistoricalEntry entry, final boolean value, final boolean same) {
        if (!entry.isValuePresent()) {
            return !same;
        }
        final boolean equal = entry.getBooleanValue() == value;
        return same ? equal : !equal;
    }

    private IBooleanHistoricalEntry getPreviousEntryBefore(final FDate curKey,
            final IBooleanHistoricalEntry previousEntry) {
        final IndexedBooleanHistoricalEntry indexedPreviousEntry =
                previousEntry instanceof IndexedBooleanHistoricalEntry
                        && curKey.equalsNotNullSafe(previousEntry.getKey())
                                ? (IndexedBooleanHistoricalEntry) previousEntry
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
        final IBooleanHistoricalEntry potentialPreviousEntry = internalMethods.getQueryCore().getEntry(this, previousKey,
                BooleanHistoricalCacheAssertValue.WITH_FUTURE);
        if (potentialPreviousEntry == null) {
            return null;
        }
        return assertValue.assertValue(internalMethods.getQueryCore().getParent(), curKey, potentialPreviousEntry);
    }

    @Override
    public FDate getPreviousKeyWithSameValue(final FDate key, final int maxShiftBackUnits, final boolean value) {
        final IBooleanHistoricalEntry entry = getPreviousEntryWithSameValue(key, maxShiftBackUnits, value);
        return entry == null ? null : entry.getKey();
    }

    @Override
    public boolean getPreviousValueWithSameValue(final FDate key, final int maxShiftBackUnits, final boolean value) {
        return scalarValue(getPreviousEntryWithSameValue(key, maxShiftBackUnits, value));
    }

    @Override
    public IBooleanHistoricalEntry getPreviousEntryWithSameValue(final FDate key, final int maxShiftBackUnits,
            final boolean value) {
        final IBooleanHistoricalEntry result = findPreviousEntryWithValue(key, maxShiftBackUnits, value, true);
        if (result == null || result.getKey().isAfterNotNullSafe(key)) {
            return null;
        }
        return result;
    }

    @Override
    public FDate getPreviousKeyWithDifferentValue(final FDate key, final int maxShiftBackUnits, final boolean value) {
        final IBooleanHistoricalEntry entry = getPreviousEntryWithDifferentValue(key, maxShiftBackUnits, value);
        return entry == null ? null : entry.getKey();
    }

    @Override
    public boolean getPreviousValueWithDifferentValue(final FDate key, final int maxShiftBackUnits, final boolean value) {
        return scalarValue(getPreviousEntryWithDifferentValue(key, maxShiftBackUnits, value));
    }

    @Override
    public IBooleanHistoricalEntry getPreviousEntryWithDifferentValue(final FDate key, final int maxShiftBackUnits,
            final boolean value) {
        final IBooleanHistoricalEntry result = findPreviousEntryWithValue(key, maxShiftBackUnits, value, false);
        if (result == null || result.getKey().isAfterNotNullSafe(key)) {
            return null;
        }
        return result;
    }

    private IBooleanHistoricalEntry findPreviousEntryWithValue(final FDate key, final int maxShiftBackUnits,
            final boolean value, final boolean same) {
        FDate curKey = key;
        int curTry = 0;
        IBooleanHistoricalEntry previousEntry = getPreviousEntry(curKey, 0);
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
    public void copyQuerySettings(final IBooleanHistoricalCacheQuery copyFrom) {
        this.assertValue = copyFrom.getAssertValue();
        this.elementFilter = copyFrom.getElementFilter();
    }

    @Override
    public IBooleanHistoricalEntry computeEntry(final FDate key) {
        return internalMethods.getQueryCore().computeEntry(this, key, assertValue);
    }

    @Override
    public boolean computeValue(final FDate key) {
        return scalarValue(computeEntry(key));
    }

    @Override
    public FDate computeKey(final FDate key) {
        final IBooleanHistoricalEntry entry = computeEntry(key);
        return entry == null ? null : entry.getKey();
    }

    @Override
    public long size(final FDate from, final FDate to) {
        final IBooleanHistoricalCacheSizeQueryInterceptor sizeInterceptor = internalMethods.getSizeQueryInterceptor();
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
        try (ICloseableIterator<IBooleanHistoricalEntry> iterator = getEntriesCached(from, to).iterator()) {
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
        final IBooleanHistoricalEntry result = nextEntryCoreOrInterceptor(curKey, adjShiftForwardUnits);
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
        final ICloseableIterable<IBooleanHistoricalEntry> result = nextEntriesCoreOrInterceptor(curKey,
                adjShiftForwardUnits);
        return keyIterable(filterRangeEntries(result, key, null));
    }

    @Override
    public IBooleanHistoricalEntry getNextEntry(final FDate key, final int shiftForwardUnits) {
        final IBooleanHistoricalEntry curEntry = getEntry(key);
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
        final IBooleanHistoricalEntry result = nextEntryCoreOrInterceptor(curEntry.getKey(), adjShiftForwardUnits);
        if (result == null || result.getKey().isBeforeNotNullSafe(key)) {
            return null;
        }
        return result;
    }

    @Override
    public boolean getNextValue(final FDate key, final int shiftForwardUnits) {
        return scalarValue(getNextEntry(key, shiftForwardUnits));
    }

    @Override
    public ICloseableIterable<IBooleanHistoricalEntry> getNextEntries(final FDate key, final int shiftForwardUnits) {
        final IBooleanHistoricalEntry curEntry = getEntry(key);
        if (curEntry == null) {
            return null;
        }
        final int adjShiftForwardUnits;
        if (curEntry.getKey().isBeforeNotNullSafe(key)) {
            adjShiftForwardUnits = shiftForwardUnits + 1;
        } else {
            adjShiftForwardUnits = shiftForwardUnits;
        }
        final ICloseableIterable<IBooleanHistoricalEntry> result = nextEntriesCoreOrInterceptor(curEntry.getKey(),
                adjShiftForwardUnits);
        return filterRangeEntries(result, key, null);
    }

    @Override
    public IBooleanCloseableIterable getNextValues(final FDate key, final int shiftForwardUnits) {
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
        final IBooleanHistoricalEntry result = internalMethods.getQueryCore().getNextEntry(this, curKey,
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
        final ICloseableIterable<IBooleanHistoricalEntry> result = internalMethods.getQueryCore().getNextEntries(this,
                curKey, adjShiftForwardUnits);
        return keyIterable(filterRangeEntries(result, key, null));
    }

    @Override
    public IBooleanHistoricalEntry getNextEntryCached(final FDate key, final int shiftForwardUnits) {
        final IBooleanHistoricalEntry curEntry = getEntry(key);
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
        final IBooleanHistoricalEntry result = internalMethods.getQueryCore().getNextEntry(this, curEntry.getKey(),
                adjShiftForwardUnits);
        if (result == null || result.getKey().isBeforeNotNullSafe(key)) {
            return null;
        }
        return result;
    }

    @Override
    public IBooleanCloseableIterable getNextValuesCached(final FDate key, final int shiftForwardUnits) {
        return new ScalarValuesIterable(getNextEntriesCached(key, shiftForwardUnits), true);
    }

    @Override
    public ICloseableIterable<IBooleanHistoricalEntry> getNextEntriesCached(final FDate key,
            final int shiftForwardUnits) {
        final IBooleanHistoricalEntry curEntry = getEntry(key);
        if (curEntry == null) {
            return null;
        }
        final int adjShiftForwardUnits;
        if (curEntry.getKey().isBeforeNotNullSafe(key)) {
            adjShiftForwardUnits = shiftForwardUnits + 1;
        } else {
            adjShiftForwardUnits = shiftForwardUnits;
        }
        final ICloseableIterable<IBooleanHistoricalEntry> result = internalMethods.getQueryCore().getNextEntries(this,
                curEntry.getKey(), adjShiftForwardUnits);
        return filterRangeEntries(result, key, null);
    }

    @Override
    public boolean getNextValueCached(final FDate key, final int shiftForwardUnits) {
        return scalarValue(getNextEntryCached(key, shiftForwardUnits));
    }

    private IBaseHistoricalCacheQuery getKeysQueryInterceptor() {
        if (elementFilter != null && !(elementFilter instanceof DisabledBooleanHistoricalCacheQueryElementFilter)) {
            return null;
        }
        final IBooleanHistoricalCacheShiftKeyProvider shiftProvider = internalMethods.getShiftKeyProvider();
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

    private IBooleanHistoricalEntry nextEntryCoreOrInterceptor(final FDate curKey, final int shiftForwardUnits) {
        final IBooleanHistoricalCacheNextQueryInterceptor nextInterceptor = internalMethods.getNextQueryInterceptor();
        if (nextInterceptor != null) {
            final IBooleanHistoricalEntry intercepted = nextInterceptor.getNextEntry(curKey, shiftForwardUnits);
            return filterNextEntry(intercepted);
        }
        return internalMethods.getQueryCore().getNextEntry(this, curKey, shiftForwardUnits);
    }

    private ICloseableIterable<IBooleanHistoricalEntry> nextEntriesCoreOrInterceptor(final FDate curKey,
            final int shiftForwardUnits) {
        final IBooleanHistoricalCacheNextQueryInterceptor nextInterceptor = internalMethods.getNextQueryInterceptor();
        if (nextInterceptor != null) {
            final ICloseableIterable<IBooleanHistoricalEntry> intercepted = nextInterceptor.getNextEntries(curKey,
                    shiftForwardUnits);
            if (intercepted == null) {
                return null;
            }
            return validateElementFilterEntries(intercepted);
        }
        return internalMethods.getQueryCore().getNextEntries(this, curKey, shiftForwardUnits);
    }

    private IBooleanHistoricalEntry filterNextEntry(final IBooleanHistoricalEntry entry) {
        if (entry == null || elementFilter == null
                || elementFilter instanceof DisabledBooleanHistoricalCacheQueryElementFilter) {
            return entry;
        }
        if (!elementFilter.isValid(entry.getKey(), entry)) {
            return null;
        }
        return entry;
    }

    private ICloseableIterable<IBooleanHistoricalEntry> validateElementFilterEntries(
            final ICloseableIterable<IBooleanHistoricalEntry> entries) {
        if (entries == null || elementFilter == null
                || elementFilter instanceof DisabledBooleanHistoricalCacheQueryElementFilter) {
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

    private static boolean scalarValue(final IBooleanHistoricalEntry entry) {
        if (entry == null || !entry.isValuePresent()) {
            return Booleans.DEFAULT_MISSING_VALUE;
        }
        return entry.getBooleanValue();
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

    private static ICloseableIterable<IBooleanHistoricalEntry> filterRangeEntries(
            final ICloseableIterable<IBooleanHistoricalEntry> entries, final FDate from, final FDate to) {
        if (entries == null) {
            return null;
        }
        return new RangeFilteredEntriesIterable(entries, from, to);
    }

    private ICloseableIterable<FDate> keyIterable(final ICloseableIterable<IBooleanHistoricalEntry> entries) {
        if (entries == null) {
            return null;
        }
        return new KeyMappingIterable(entries);
    }

    private final class KeyEntriesIterable implements ICloseableIterable<IBooleanHistoricalEntry> {

        private final Iterable<FDate> keys;
        private final BooleanHistoricalCacheAssertValue expectedAssertValue;

        KeyEntriesIterable(final Iterable<FDate> keys, final BooleanHistoricalCacheAssertValue assertValueArg) {
            this.keys = keys;
            this.expectedAssertValue = assertValueArg;
        }

        @Override
        public ICloseableIterator<IBooleanHistoricalEntry> iterator() {
            return new ICloseableIterator<IBooleanHistoricalEntry>() {
                private final ICloseableIterator<FDate> keysIterator = WrapperCloseableIterable.maybeWrap(keys)
                        .iterator();
                private IBooleanHistoricalEntry pendingEntry;

                @Override
                public boolean hasNext() {
                    if (pendingEntry != null) {
                        return true;
                    }
                    while (keysIterator.hasNext()) {
                        final FDate key = keysIterator.next();
                        final IBooleanHistoricalEntry entry = internalMethods.getQueryCore().getEntry(
                                BooleanHistoricalCacheQuery.this, key, expectedAssertValue);
                        if (entry != null) {
                            pendingEntry = entry;
                            return true;
                        }
                    }
                    return false;
                }

                @Override
                public IBooleanHistoricalEntry next() {
                    if (!hasNext()) {
                        throw FastNoSuchElementException.getInstance(
                                "BooleanHistoricalCacheQuery.getEntries iterator end reached");
                    }
                    final IBooleanHistoricalEntry result = pendingEntry;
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

    private static final class RangeFilteredEntriesIterable implements ICloseableIterable<IBooleanHistoricalEntry> {

        private final ICloseableIterable<IBooleanHistoricalEntry> delegate;
        private final FDate from;
        private final FDate to;

        RangeFilteredEntriesIterable(final ICloseableIterable<IBooleanHistoricalEntry> delegate, final FDate from,
                final FDate to) {
            this.delegate = delegate;
            this.from = from;
            this.to = to;
        }

        @Override
        public ICloseableIterator<IBooleanHistoricalEntry> iterator() {
            return new ICloseableIterator<IBooleanHistoricalEntry>() {
                private final ICloseableIterator<IBooleanHistoricalEntry> iterator = delegate.iterator();
                private IBooleanHistoricalEntry pending;
                private boolean endReached;

                @Override
                public boolean hasNext() {
                    if (pending != null) {
                        return true;
                    }
                    while (!endReached && iterator.hasNext()) {
                        final IBooleanHistoricalEntry entry = iterator.next();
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
                public IBooleanHistoricalEntry next() {
                    if (!hasNext()) {
                        throw FastNoSuchElementException.getInstance(
                                "BooleanHistoricalCacheQuery range entries iterator end reached");
                    }
                    final IBooleanHistoricalEntry result = pending;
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

        private final ICloseableIterable<IBooleanHistoricalEntry> entries;

        KeyMappingIterable(final ICloseableIterable<IBooleanHistoricalEntry> entries) {
            this.entries = entries;
        }

        @Override
        public ICloseableIterator<FDate> iterator() {
            final ICloseableIterator<IBooleanHistoricalEntry> entryIterator = entries.iterator();
            return new ICloseableIterator<FDate>() {
                @Override
                public boolean hasNext() {
                    return entryIterator.hasNext();
                }

                @Override
                public FDate next() {
                    final IBooleanHistoricalEntry entry = entryIterator.next();
                    return entry == null ? null : entry.getKey();
                }

                @Override
                public void close() {
                    entryIterator.close();
                }
            };
        }

    }

    private static final class ScalarValuesIterable implements IBooleanCloseableIterable {

        private final ICloseableIterable<IBooleanHistoricalEntry> entries;
        private final boolean skipEmpty;

        ScalarValuesIterable(final ICloseableIterable<IBooleanHistoricalEntry> entries, final boolean skipEmpty) {
            this.entries = entries;
            this.skipEmpty = skipEmpty;
        }

        @Override
        public IBooleanCloseableIterator iterator() {
            final ICloseableIterator<IBooleanHistoricalEntry> entryIterator = entries == null ? null
                    : entries.iterator();
            return new IBooleanCloseableIterator() {
                private IBooleanHistoricalEntry pending;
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
                        final IBooleanHistoricalEntry entry = entryIterator.next();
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
                public boolean nextBoolean() {
                    if (!hasNext()) {
                        throw FastNoSuchElementException.getInstance(
                                "BooleanHistoricalCacheQuery scalar values iterator end reached");
                    }
                    final boolean result = scalarValue(pending);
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
                                .getInstance("BooleanHistoricalCacheQuery filtered keys iterator end reached");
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

    private final class ElementFilterValidatingEntriesIterable implements ICloseableIterable<IBooleanHistoricalEntry> {

        private final ICloseableIterable<IBooleanHistoricalEntry> delegate;

        ElementFilterValidatingEntriesIterable(final ICloseableIterable<IBooleanHistoricalEntry> delegate) {
            this.delegate = delegate;
        }

        @Override
        public ICloseableIterator<IBooleanHistoricalEntry> iterator() {
            final ICloseableIterator<IBooleanHistoricalEntry> iterator = delegate.iterator();
            return new ICloseableIterator<IBooleanHistoricalEntry>() {
                private IBooleanHistoricalEntry pending;

                @Override
                public boolean hasNext() {
                    if (pending != null) {
                        return true;
                    }
                    while (iterator.hasNext()) {
                        final IBooleanHistoricalEntry entry = iterator.next();
                        if (!elementFilter.isValid(entry.getKey(), entry)) {
                            throw FastNoSuchElementException.getInstance(
                                    "BooleanHistoricalCacheQuery: getEntries elementFilter found not valid element");
                        }
                        pending = entry;
                        return true;
                    }
                    return false;
                }

                @Override
                public IBooleanHistoricalEntry next() {
                    if (!hasNext()) {
                        throw FastNoSuchElementException
                                .getInstance("BooleanHistoricalCacheQuery validated entries end reached");
                    }
                    final IBooleanHistoricalEntry result = pending;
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

    private static final class CachedRangeEntriesIterable implements ICloseableIterable<IBooleanHistoricalEntry> {

        private final BooleanHistoricalCacheQuery future;
        private final FDate adjFrom;
        private final FDate adjTo;

        CachedRangeEntriesIterable(final BooleanHistoricalCacheQuery future, final FDate adjFrom, final FDate adjTo) {
            this.future = future;
            this.adjFrom = adjFrom;
            this.adjTo = adjTo;
        }

        @Override
        public ICloseableIterator<IBooleanHistoricalEntry> iterator() {
            return new ICloseableIterator<IBooleanHistoricalEntry>() {
                private final FDate snapshot = future.getNextEntryHighestAllowedKeySnapshot();
                private IBooleanHistoricalEntry nextEntry;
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
                public IBooleanHistoricalEntry next() {
                    if (!hasNext()) {
                        throw FastNoSuchElementException.getInstance(
                                "BooleanHistoricalCacheQuery cached range iterator end reached");
                    }
                    final IBooleanHistoricalEntry currentEntry = nextEntry;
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
