package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.collections.iterable.IGenericIterator;
import de.invesdwin.util.collections.iterable.WrapperCloseableIterable;
import de.invesdwin.util.collections.iterable.IDoubleIterable;
import de.invesdwin.util.collections.iterable.IDoubleIterator;
import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCacheQueryWithFuture;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleHistoricalCacheShiftKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleHistoricalCacheInternalMethods;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleHistoricalCacheNextQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleHistoricalCacheRangeQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleHistoricalCacheSizeQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IndexedDoubleHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query.internal.DoubleHistoricalCacheAssertValue;
import de.invesdwin.util.error.FastNoSuchElementException;
import de.invesdwin.util.lang.Objects;
import de.invesdwin.util.math.expression.lambda.IEvaluateDoubleFDate;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDates;

@NotThreadSafe
public class DoubleHistoricalCacheQuery
        implements IDoubleHistoricalCacheQuery, IDoubleHistoricalCacheQueryWithFuture {

    protected final IDoubleHistoricalCacheInternalMethods internalMethods;
    private DoubleHistoricalCacheAssertValue assertValue = DoubleHistoricalCacheAssertValue.WITHOUT_FUTURE;
    private IDoubleHistoricalCacheQueryElementFilter elementFilter = DisabledDoubleHistoricalCacheQueryElementFilter
            .getInstance();
    private FDate nextEntryHighestAllowedKeySnapshot;
    private IDoubleEntry nextEntryInitialEntry;
    private int nextEntryInitialIterations;

    public DoubleHistoricalCacheQuery(final IDoubleHistoricalCacheInternalMethods internalMethods) {
        this.internalMethods = internalMethods;
    }

    @Override
    public void resetQuerySettings() {
        assertValue = DoubleHistoricalCacheAssertValue.WITHOUT_FUTURE;
        elementFilter = DisabledDoubleHistoricalCacheQueryElementFilter.getInstance();
        nextEntryHighestAllowedKeySnapshot = null;
        nextEntryInitialEntry = null;
        nextEntryInitialIterations = 0;
    }

    @Override
    public DoubleHistoricalCacheAssertValue getAssertValue() {
        return assertValue;
    }

    @Override
    public IDoubleHistoricalCacheQueryElementFilter getElementFilter() {
        return elementFilter;
    }

    @Override
    public FDate getNextEntryHighestAllowedKeySnapshot() {
        return nextEntryHighestAllowedKeySnapshot;
    }

    @Override
    public IDoubleEntry getNextEntryInitialEntry() {
        return nextEntryInitialEntry;
    }

    @Override
    public int getNextEntryInitialIterations() {
        return nextEntryInitialIterations;
    }

    private void setNextEntryWalkState(final FDate highestAllowedKeySnapshot, final int initialIterations,
            final IDoubleEntry initialEntry) {
        this.nextEntryHighestAllowedKeySnapshot = highestAllowedKeySnapshot;
        this.nextEntryInitialIterations = initialIterations;
        this.nextEntryInitialEntry = initialEntry;
    }

    @Override
    public DoubleHistoricalCacheQuery setElementFilter(
            final IDoubleHistoricalCacheQueryElementFilter elementFilter) {
        if (elementFilter == null) {
            this.elementFilter = DisabledDoubleHistoricalCacheQueryElementFilter.getInstance();
        } else {
            this.elementFilter = elementFilter;
        }
        return this;
    }

    @Override
    public DoubleHistoricalCacheQuery setFutureNullEnabled() {
        checkAssertValueUnchangedAndSet(DoubleHistoricalCacheAssertValue.WITH_FUTURE_NULL);
        return this;
    }

    @Override
    public DoubleHistoricalCacheQuery setFutureEnabled() {
        if (assertValue == DoubleHistoricalCacheAssertValue.WITH_FUTURE) {
            return this;
        }
        checkAssertValueUnchangedAndSet(DoubleHistoricalCacheAssertValue.WITH_FUTURE);
        return this;
    }

    private void checkAssertValueUnchangedAndSet(final DoubleHistoricalCacheAssertValue newAssertValue) {
        if (newAssertValue != assertValue) {
            if (assertValue != DoubleHistoricalCacheAssertValue.WITHOUT_FUTURE) {
                throw new IllegalStateException(
                        "Either withFuture() or withFutureNull() can be used, but not both!");
            }
            this.assertValue = newAssertValue;
        }
    }

    @Override
    public IEvaluateGenericFDate<IDoubleEntry> newGetEntry() {
        return key -> getEntry(key.asFDate());
    }

    @Override
    public IEvaluateGenericFDate<FDate> newGetKey() {
        return key -> getKey(key.asFDate());
    }

    @Override
    public IEvaluateDoubleFDate newGetValue() {
        return key -> getValue(key.asFDate());
    }

    @Override
    public IDoubleEntry getEntry(final FDate key) {
        return internalMethods.getQueryCore().getEntry(this, key, assertValue);
    }

    @Override
    public IDoubleEntry getEntryIfPresent(final FDate key) {
        return internalMethods.getValuesMap().getIfPresent(key);
    }

    @Override
    public double getValue(final FDate key) {
        return internalMethods.getQueryCore().getValue(this, key, assertValue);
    }

    @Override
    public IGenericIterable<IDoubleEntry> getEntries(final Iterable<FDate> keys) {
        return new KeyEntriesIterable(keys, assertValue);
    }

    @Override
    public IDoubleIterable getValues(final Iterable<FDate> keys) {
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
        final IDoubleEntry entry = internalMethods.getQueryCore().getEntry(this, key, assertValue);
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
        final IDoubleEntry entry = getPreviousEntry(key, shiftBackUnits);
        final FDate result = entry == null ? null : entry.getKey();
        if (result == null || result.isAfterNotNullSafe(key)) {
            return key;
        }
        return result;
    }

    @Override
    public IGenericIterable<FDate> getPreviousKeys(final FDate key, final int shiftBackUnits) {
        final IBaseHistoricalCacheQuery interceptor = getKeysQueryInterceptor();
        if (interceptor != null) {
            return filterRangeKeys(interceptor.getPreviousKeys(key, shiftBackUnits), null, key);
        }
        assertShiftUnitsPositiveNonZero(shiftBackUnits);
        final IDoubleEntry result = getPreviousEntry(key, shiftBackUnits);
        if (result == null) {
            return null;
        }
        return keyIterable(getPreviousEntries(key, shiftBackUnits));
    }

    @Override
    public IDoubleEntry getPreviousEntry(final FDate key, final int shiftBackUnits) {
        assertShiftUnitsPositive(shiftBackUnits);
        final IDoubleEntry result = internalMethods.getQueryCore().getPreviousEntry(this, key,
                shiftBackUnits);
        if (result == null || result.getKey().isAfterNotNullSafe(key)) {
            return null;
        }
        return result;
    }

    @Override
    public double getPreviousValue(final FDate key, final int shiftBackUnits) {
        return scalarValue(getPreviousEntry(key, shiftBackUnits));
    }

    @Override
    public IGenericIterable<IDoubleEntry> getPreviousEntries(final FDate key, final int shiftBackUnits) {
        assertShiftUnitsPositiveNonZero(shiftBackUnits);
        return filterRangeEntries(
                internalMethods.getQueryCore().getPreviousEntries(this, key, shiftBackUnits), null, key);
    }

    @Override
    public IDoubleIterable getPreviousValues(final FDate key, final int shiftBackUnits) {
        assertShiftUnitsPositiveNonZero(shiftBackUnits);
        return new ScalarValuesIterable(getPreviousEntries(key, shiftBackUnits), true);
    }

    @Override
    public IGenericIterable<FDate> getKeys(final FDate from, final FDate to) {
        final IBaseHistoricalCacheQuery interceptor = getKeysQueryInterceptor();
        if (interceptor != null) {
            return filterRangeKeys(interceptor.getKeys(from, to), from, to);
        }
        final IDoubleHistoricalCacheRangeQueryInterceptor rangeInterceptor = internalMethods.getRangeQueryInterceptor();
        if (rangeInterceptor != null) {
            final IGenericIterable<FDate> intercepted = rangeInterceptor.getKeys(from, to);
            if (intercepted != null) {
                return filterRangeKeys(intercepted, from, to);
            }
        }
        return getKeysCached(from, to);
    }

    @Override
    public IGenericIterable<IDoubleEntry> getEntries(final FDate from, final FDate to) {
        final IDoubleHistoricalCacheRangeQueryInterceptor rangeInterceptor = internalMethods.getRangeQueryInterceptor();
        if (rangeInterceptor != null) {
            final IGenericIterable<IDoubleEntry> intercepted = rangeInterceptor.getEntries(from, to);
            if (intercepted != null) {
                return filterRangeEntries(validateElementFilterEntries(intercepted), from, to);
            }
        }
        return filterRangeEntries(getEntriesCachedRaw(from, to), from, to);
    }

    @Override
    public IDoubleIterable getValues(final FDate from, final FDate to) {
        return new ScalarValuesIterable(getEntries(from, to), true);
    }

    @Override
    public IGenericIterable<FDate> getKeysCached(final FDate from, final FDate to) {
        final IBaseHistoricalCacheQuery interceptor = getKeysQueryInterceptor();
        if (interceptor != null) {
            return filterRangeKeys(interceptor.getKeysCached(from, to), from, to);
        }
        return keyIterable(getEntriesCached(from, to));
    }

    @Override
    public IGenericIterable<IDoubleEntry> getEntriesCached(final FDate from, final FDate to) {
        return filterRangeEntries(getEntriesCachedRaw(from, to), from, to);
    }

    @Override
    public IDoubleIterable getValuesCached(final FDate from, final FDate to) {
        return new ScalarValuesIterable(getEntriesCached(from, to), true);
    }

    private IGenericIterable<IDoubleEntry> getEntriesCachedRaw(final FDate from, final FDate to) {
        final FDate adjFrom = FDates.max(FDates.MIN_DATE, from);
        final FDate highestAllowedKey = internalMethods.getHighestAllowedKey(true);
        final FDate adjTo = FDates.min(FDates.MAX_DATE, to, highestAllowedKey);
        final FDate nextEntryHighestAllowedKeySnapshot = FDates.min(FDates.MAX_DATE, highestAllowedKey);
        final DoubleHistoricalCacheQuery future = newFutureEnabledQuery(nextEntryHighestAllowedKeySnapshot);
        return new CachedRangeEntriesIterable(future, adjFrom, adjTo);
    }

    private DoubleHistoricalCacheQuery newFutureEnabledQuery() {
        final DoubleHistoricalCacheQuery query = new DoubleHistoricalCacheQuery(internalMethods);
        query.copyQuerySettings(this);
        query.assertValue = DoubleHistoricalCacheAssertValue.WITH_FUTURE;
        return query;
    }

    private DoubleHistoricalCacheQuery newFutureEnabledQuery(final FDate highestAllowedKeySnapshot) {
        final DoubleHistoricalCacheQuery query = newFutureEnabledQuery();
        query.setNextEntryWalkState(highestAllowedKeySnapshot, 0, null);
        return query;
    }

    @Override
    public FDate getPreviousKeyWithSameValueBetween(final FDate from, final FDate to, final double value) {
        final IDoubleEntry entry = getPreviousEntryWithSameValueBetween(from, to, value);
        return entry == null ? null : entry.getKey();
    }

    @Override
    public double getPreviousValueWithSameValueBetween(final FDate from, final FDate to, final double value) {
        return scalarValue(getPreviousEntryWithSameValueBetween(from, to, value));
    }

    @Override
    public IDoubleEntry getPreviousEntryWithSameValueBetween(final FDate from, final FDate to,
            final double value) {
        final IDoubleEntry result = findPreviousEntryWithValue(from, to, value, true);
        if (result == null || result.getKey().isBeforeNotNullSafe(from) || result.getKey().isAfterNotNullSafe(to)) {
            return null;
        }
        return result;
    }

    @Override
    public FDate getPreviousKeyWithDifferentValueBetween(final FDate from, final FDate to, final double value) {
        final IDoubleEntry entry = getPreviousEntryWithDifferentValueBetween(from, to, value);
        return entry == null ? null : entry.getKey();
    }

    @Override
    public double getPreviousValueWithDifferentValueBetween(final FDate from, final FDate to, final double value) {
        return scalarValue(getPreviousEntryWithDifferentValueBetween(from, to, value));
    }

    @Override
    public IDoubleEntry getPreviousEntryWithDifferentValueBetween(final FDate from, final FDate to,
            final double value) {
        final IDoubleEntry result = findPreviousEntryWithValue(from, to, value, false);
        if (result == null || result.getKey().isBeforeNotNullSafe(from) || result.getKey().isAfterNotNullSafe(to)) {
            return null;
        }
        return result;
    }

    private IDoubleEntry findPreviousEntryWithValue(final FDate from, final FDate to, final double value,
            final boolean same) {
        FDate curKey = to;
        IDoubleEntry previousEntry = getPreviousEntry(curKey, 0);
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

    private boolean matchesValue(final IDoubleEntry entry, final double value, final boolean same) {
        if (!entry.isValuePresent()) {
            return !same;
        }
        final boolean equal = Objects.equals(entry.getValue(), value);
        return same ? equal : !equal;
    }

    private IDoubleEntry getPreviousEntryBefore(final FDate curKey,
            final IDoubleEntry previousEntry) {
        final IndexedDoubleHistoricalEntry indexedPreviousEntry =
                previousEntry instanceof IndexedDoubleHistoricalEntry
                        && curKey.equalsNotNullSafe(previousEntry.getKey())
                                ? (IndexedDoubleHistoricalEntry) previousEntry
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
        final IDoubleEntry potentialPreviousEntry = internalMethods.getQueryCore().getEntry(this, previousKey,
                DoubleHistoricalCacheAssertValue.WITH_FUTURE);
        if (potentialPreviousEntry == null) {
            return null;
        }
        return assertValue.assertValue(internalMethods.getQueryCore().getParent(), curKey, potentialPreviousEntry);
    }

    @Override
    public FDate getPreviousKeyWithSameValue(final FDate key, final int maxShiftBackUnits, final double value) {
        final IDoubleEntry entry = getPreviousEntryWithSameValue(key, maxShiftBackUnits, value);
        return entry == null ? null : entry.getKey();
    }

    @Override
    public double getPreviousValueWithSameValue(final FDate key, final int maxShiftBackUnits, final double value) {
        return scalarValue(getPreviousEntryWithSameValue(key, maxShiftBackUnits, value));
    }

    @Override
    public IDoubleEntry getPreviousEntryWithSameValue(final FDate key, final int maxShiftBackUnits,
            final double value) {
        final IDoubleEntry result = findPreviousEntryWithValue(key, maxShiftBackUnits, value, true);
        if (result == null || result.getKey().isAfterNotNullSafe(key)) {
            return null;
        }
        return result;
    }

    @Override
    public FDate getPreviousKeyWithDifferentValue(final FDate key, final int maxShiftBackUnits, final double value) {
        final IDoubleEntry entry = getPreviousEntryWithDifferentValue(key, maxShiftBackUnits, value);
        return entry == null ? null : entry.getKey();
    }

    @Override
    public double getPreviousValueWithDifferentValue(final FDate key, final int maxShiftBackUnits, final double value) {
        return scalarValue(getPreviousEntryWithDifferentValue(key, maxShiftBackUnits, value));
    }

    @Override
    public IDoubleEntry getPreviousEntryWithDifferentValue(final FDate key, final int maxShiftBackUnits,
            final double value) {
        final IDoubleEntry result = findPreviousEntryWithValue(key, maxShiftBackUnits, value, false);
        if (result == null || result.getKey().isAfterNotNullSafe(key)) {
            return null;
        }
        return result;
    }

    private IDoubleEntry findPreviousEntryWithValue(final FDate key, final int maxShiftBackUnits,
            final double value, final boolean same) {
        FDate curKey = key;
        int curTry = 0;
        IDoubleEntry previousEntry = getPreviousEntry(curKey, 0);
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
    public void copyQuerySettings(final IDoubleHistoricalCacheQuery copyFrom) {
        this.assertValue = copyFrom.getAssertValue();
        this.elementFilter = copyFrom.getElementFilter();
    }

    @Override
    public IDoubleEntry computeEntry(final FDate key) {
        return internalMethods.getQueryCore().computeEntry(this, key, assertValue);
    }

    @Override
    public double computeValue(final FDate key) {
        return scalarValue(computeEntry(key));
    }

    @Override
    public FDate computeKey(final FDate key) {
        final IDoubleEntry entry = computeEntry(key);
        return entry == null ? null : entry.getKey();
    }

    @Override
    public long size(final FDate from, final FDate to) {
        final IDoubleHistoricalCacheSizeQueryInterceptor sizeInterceptor = internalMethods.getSizeQueryInterceptor();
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
        try (IGenericIterator<IDoubleEntry> iterator = getEntriesCached(from, to).iterator()) {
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
        final IDoubleEntry result = nextEntryCoreOrInterceptor(curKey, adjShiftForwardUnits);
        if (result == null || result.getKey().isBeforeNotNullSafe(key)) {
            return null;
        }
        return result.getKey();
    }

    @Override
    public IGenericIterable<FDate> getNextKeys(final FDate key, final int shiftForwardUnits) {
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
        final IGenericIterable<IDoubleEntry> result = nextEntriesCoreOrInterceptor(curKey,
                adjShiftForwardUnits);
        return keyIterable(filterRangeEntries(result, key, null));
    }

    @Override
    public IDoubleEntry getNextEntry(final FDate key, final int shiftForwardUnits) {
        final IDoubleEntry curEntry = getEntry(key);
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
        final IDoubleEntry result = nextEntryCoreOrInterceptor(curEntry.getKey(), adjShiftForwardUnits);
        if (result == null || result.getKey().isBeforeNotNullSafe(key)) {
            return null;
        }
        return result;
    }

    @Override
    public double getNextValue(final FDate key, final int shiftForwardUnits) {
        return scalarValue(getNextEntry(key, shiftForwardUnits));
    }

    @Override
    public IGenericIterable<IDoubleEntry> getNextEntries(final FDate key, final int shiftForwardUnits) {
        final IDoubleEntry curEntry = getEntry(key);
        if (curEntry == null) {
            return null;
        }
        final int adjShiftForwardUnits;
        if (curEntry.getKey().isBeforeNotNullSafe(key)) {
            adjShiftForwardUnits = shiftForwardUnits + 1;
        } else {
            adjShiftForwardUnits = shiftForwardUnits;
        }
        final IGenericIterable<IDoubleEntry> result = nextEntriesCoreOrInterceptor(curEntry.getKey(),
                adjShiftForwardUnits);
        return filterRangeEntries(result, key, null);
    }

    @Override
    public IDoubleIterable getNextValues(final FDate key, final int shiftForwardUnits) {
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
        final IDoubleEntry result = internalMethods.getQueryCore().getNextEntry(this, curKey,
                adjShiftForwardUnits);
        if (result == null || result.getKey().isBeforeNotNullSafe(key)) {
            return null;
        }
        return result.getKey();
    }

    @Override
    public IGenericIterable<FDate> getNextKeysCached(final FDate key, final int shiftForwardUnits) {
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
            final IGenericIterable<FDate> intercepted = interceptor.getNextKeysCached(curKey,
                    adjShiftForwardUnits);
            return filterRangeKeys(intercepted, key, null);
        }
        final IGenericIterable<IDoubleEntry> result = internalMethods.getQueryCore().getNextEntries(this,
                curKey, adjShiftForwardUnits);
        return keyIterable(filterRangeEntries(result, key, null));
    }

    @Override
    public IDoubleEntry getNextEntryCached(final FDate key, final int shiftForwardUnits) {
        final IDoubleEntry curEntry = getEntry(key);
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
        final IDoubleEntry result = internalMethods.getQueryCore().getNextEntry(this, curEntry.getKey(),
                adjShiftForwardUnits);
        if (result == null || result.getKey().isBeforeNotNullSafe(key)) {
            return null;
        }
        return result;
    }

    @Override
    public IDoubleIterable getNextValuesCached(final FDate key, final int shiftForwardUnits) {
        return new ScalarValuesIterable(getNextEntriesCached(key, shiftForwardUnits), true);
    }

    @Override
    public IGenericIterable<IDoubleEntry> getNextEntriesCached(final FDate key,
            final int shiftForwardUnits) {
        final IDoubleEntry curEntry = getEntry(key);
        if (curEntry == null) {
            return null;
        }
        final int adjShiftForwardUnits;
        if (curEntry.getKey().isBeforeNotNullSafe(key)) {
            adjShiftForwardUnits = shiftForwardUnits + 1;
        } else {
            adjShiftForwardUnits = shiftForwardUnits;
        }
        final IGenericIterable<IDoubleEntry> result = internalMethods.getQueryCore().getNextEntries(this,
                curEntry.getKey(), adjShiftForwardUnits);
        return filterRangeEntries(result, key, null);
    }

    @Override
    public double getNextValueCached(final FDate key, final int shiftForwardUnits) {
        return scalarValue(getNextEntryCached(key, shiftForwardUnits));
    }

    private IBaseHistoricalCacheQuery getKeysQueryInterceptor() {
        if (elementFilter != null && !(elementFilter instanceof DisabledDoubleHistoricalCacheQueryElementFilter)) {
            return null;
        }
        final IDoubleHistoricalCacheShiftKeyProvider shiftProvider = internalMethods.getShiftKeyProvider();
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

    private IDoubleEntry nextEntryCoreOrInterceptor(final FDate curKey, final int shiftForwardUnits) {
        final IDoubleHistoricalCacheNextQueryInterceptor nextInterceptor = internalMethods.getNextQueryInterceptor();
        if (nextInterceptor != null) {
            final IDoubleEntry intercepted = nextInterceptor.getNextEntry(curKey, shiftForwardUnits);
            return filterNextEntry(intercepted);
        }
        return internalMethods.getQueryCore().getNextEntry(this, curKey, shiftForwardUnits);
    }

    private IGenericIterable<IDoubleEntry> nextEntriesCoreOrInterceptor(final FDate curKey,
            final int shiftForwardUnits) {
        final IDoubleHistoricalCacheNextQueryInterceptor nextInterceptor = internalMethods.getNextQueryInterceptor();
        if (nextInterceptor != null) {
            final IGenericIterable<IDoubleEntry> intercepted = nextInterceptor.getNextEntries(curKey,
                    shiftForwardUnits);
            if (intercepted == null) {
                return null;
            }
            return validateElementFilterEntries(intercepted);
        }
        return internalMethods.getQueryCore().getNextEntries(this, curKey, shiftForwardUnits);
    }

    private IDoubleEntry filterNextEntry(final IDoubleEntry entry) {
        if (entry == null || elementFilter == null
                || elementFilter instanceof DisabledDoubleHistoricalCacheQueryElementFilter) {
            return entry;
        }
        if (!elementFilter.isValid(entry.getKey(), entry)) {
            return null;
        }
        return entry;
    }

    private IGenericIterable<IDoubleEntry> validateElementFilterEntries(
            final IGenericIterable<IDoubleEntry> entries) {
        if (entries == null || elementFilter == null
                || elementFilter instanceof DisabledDoubleHistoricalCacheQueryElementFilter) {
            return entries;
        }
        return new ElementFilterValidatingEntriesIterable(entries);
    }

    private static IGenericIterable<FDate> filterRangeKeys(final IGenericIterable<FDate> keys, final FDate from,
            final FDate to) {
        if (keys == null) {
            return null;
        }
        return new RangeFilteredKeysIterable(keys, from, to);
    }

    private static double scalarValue(final IDoubleEntry entry) {
        if (entry == null || !entry.isValuePresent()) {
            return Double.NaN;
        }
        return entry.getValue();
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

    private static IGenericIterable<IDoubleEntry> filterRangeEntries(
            final IGenericIterable<IDoubleEntry> entries, final FDate from, final FDate to) {
        if (entries == null) {
            return null;
        }
        return new RangeFilteredEntriesIterable(entries, from, to);
    }

    private IGenericIterable<FDate> keyIterable(final IGenericIterable<IDoubleEntry> entries) {
        if (entries == null) {
            return null;
        }
        return new KeyMappingIterable(entries);
    }

    private final class KeyEntriesIterable implements IGenericIterable<IDoubleEntry> {

        private final Iterable<FDate> keys;
        private final DoubleHistoricalCacheAssertValue expectedAssertValue;

        KeyEntriesIterable(final Iterable<FDate> keys, final DoubleHistoricalCacheAssertValue assertValueArg) {
            this.keys = keys;
            this.expectedAssertValue = assertValueArg;
        }

        @Override
        public IGenericIterator<IDoubleEntry> iterator() {
            return new IGenericIterator<IDoubleEntry>() {
                private final IGenericIterator<FDate> keysIterator = WrapperCloseableIterable.maybeWrap(keys)
                        .iterator();
                private IDoubleEntry pendingEntry;

                @Override
                public boolean hasNext() {
                    if (pendingEntry != null) {
                        return true;
                    }
                    while (keysIterator.hasNext()) {
                        final FDate key = keysIterator.next();
                        final IDoubleEntry entry = internalMethods.getQueryCore().getEntry(
                                DoubleHistoricalCacheQuery.this, key, expectedAssertValue);
                        if (entry != null) {
                            pendingEntry = entry;
                            return true;
                        }
                    }
                    return false;
                }

                @Override
                public IDoubleEntry next() {
                    if (!hasNext()) {
                        throw FastNoSuchElementException.getInstance(
                                "DoubleHistoricalCacheQuery.getEntries iterator end reached");
                    }
                    final IDoubleEntry result = pendingEntry;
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

    private static final class RangeFilteredEntriesIterable implements IGenericIterable<IDoubleEntry> {

        private final IGenericIterable<IDoubleEntry> delegate;
        private final FDate from;
        private final FDate to;

        RangeFilteredEntriesIterable(final IGenericIterable<IDoubleEntry> delegate, final FDate from,
                final FDate to) {
            this.delegate = delegate;
            this.from = from;
            this.to = to;
        }

        @Override
        public IGenericIterator<IDoubleEntry> iterator() {
            return new IGenericIterator<IDoubleEntry>() {
                private final IGenericIterator<IDoubleEntry> iterator = delegate.iterator();
                private IDoubleEntry pending;
                private boolean endReached;

                @Override
                public boolean hasNext() {
                    if (pending != null) {
                        return true;
                    }
                    while (!endReached && iterator.hasNext()) {
                        final IDoubleEntry entry = iterator.next();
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
                public IDoubleEntry next() {
                    if (!hasNext()) {
                        throw FastNoSuchElementException.getInstance(
                                "DoubleHistoricalCacheQuery range entries iterator end reached");
                    }
                    final IDoubleEntry result = pending;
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

    private static final class KeyMappingIterable implements IGenericIterable<FDate> {

        private final IGenericIterable<IDoubleEntry> entries;

        KeyMappingIterable(final IGenericIterable<IDoubleEntry> entries) {
            this.entries = entries;
        }

        @Override
        public IGenericIterator<FDate> iterator() {
            final IGenericIterator<IDoubleEntry> entryIterator = entries.iterator();
            return new IGenericIterator<FDate>() {
                @Override
                public boolean hasNext() {
                    return entryIterator.hasNext();
                }

                @Override
                public FDate next() {
                    final IDoubleEntry entry = entryIterator.next();
                    return entry == null ? null : entry.getKey();
                }

                @Override
                public void close() {
                    entryIterator.close();
                }
            };
        }

    }

    private static final class ScalarValuesIterable implements IDoubleIterable {

        private final IGenericIterable<IDoubleEntry> entries;
        private final boolean skipEmpty;

        ScalarValuesIterable(final IGenericIterable<IDoubleEntry> entries, final boolean skipEmpty) {
            this.entries = entries;
            this.skipEmpty = skipEmpty;
        }

        @Override
        public IDoubleIterator iterator() {
            final IGenericIterator<IDoubleEntry> entryIterator = entries == null ? null
                    : entries.iterator();
            return new IDoubleIterator() {
                private IDoubleEntry pending;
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
                        final IDoubleEntry entry = entryIterator.next();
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
                public double next() {
                    if (!hasNext()) {
                        throw FastNoSuchElementException.getInstance(
                                "DoubleHistoricalCacheQuery scalar values iterator end reached");
                    }
                    final double result = scalarValue(pending);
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

    private static final class RangeFilteredKeysIterable implements IGenericIterable<FDate> {

        private final IGenericIterable<FDate> delegate;
        private final FDate from;
        private final FDate to;

        RangeFilteredKeysIterable(final IGenericIterable<FDate> delegate, final FDate from, final FDate to) {
            this.delegate = delegate;
            this.from = from;
            this.to = to;
        }

        @Override
        public IGenericIterator<FDate> iterator() {
            final IGenericIterator<FDate> iterator = delegate.iterator();
            return new IGenericIterator<FDate>() {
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
                                .getInstance("DoubleHistoricalCacheQuery filtered keys iterator end reached");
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

    private final class ElementFilterValidatingEntriesIterable implements IGenericIterable<IDoubleEntry> {

        private final IGenericIterable<IDoubleEntry> delegate;

        ElementFilterValidatingEntriesIterable(final IGenericIterable<IDoubleEntry> delegate) {
            this.delegate = delegate;
        }

        @Override
        public IGenericIterator<IDoubleEntry> iterator() {
            final IGenericIterator<IDoubleEntry> iterator = delegate.iterator();
            return new IGenericIterator<IDoubleEntry>() {
                private IDoubleEntry pending;

                @Override
                public boolean hasNext() {
                    if (pending != null) {
                        return true;
                    }
                    while (iterator.hasNext()) {
                        final IDoubleEntry entry = iterator.next();
                        if (!elementFilter.isValid(entry.getKey(), entry)) {
                            throw FastNoSuchElementException.getInstance(
                                    "DoubleHistoricalCacheQuery: getEntries elementFilter found not valid element");
                        }
                        pending = entry;
                        return true;
                    }
                    return false;
                }

                @Override
                public IDoubleEntry next() {
                    if (!hasNext()) {
                        throw FastNoSuchElementException
                                .getInstance("DoubleHistoricalCacheQuery validated entries end reached");
                    }
                    final IDoubleEntry result = pending;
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

    private static final class CachedRangeEntriesIterable implements IGenericIterable<IDoubleEntry> {

        private final DoubleHistoricalCacheQuery future;
        private final FDate adjFrom;
        private final FDate adjTo;

        CachedRangeEntriesIterable(final DoubleHistoricalCacheQuery future, final FDate adjFrom, final FDate adjTo) {
            this.future = future;
            this.adjFrom = adjFrom;
            this.adjTo = adjTo;
        }

        @Override
        public IGenericIterator<IDoubleEntry> iterator() {
            return new IGenericIterator<IDoubleEntry>() {
                private final FDate snapshot = future.getNextEntryHighestAllowedKeySnapshot();
                private IDoubleEntry nextEntry;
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
                public IDoubleEntry next() {
                    if (!hasNext()) {
                        throw FastNoSuchElementException.getInstance(
                                "DoubleHistoricalCacheQuery cached range iterator end reached");
                    }
                    final IDoubleEntry currentEntry = nextEntry;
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
