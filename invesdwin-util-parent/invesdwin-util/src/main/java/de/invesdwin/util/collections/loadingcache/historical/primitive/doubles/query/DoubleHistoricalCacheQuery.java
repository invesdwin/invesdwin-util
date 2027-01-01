package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.iterable.ICloseableIterator;
import de.invesdwin.util.collections.iterable.WrapperCloseableIterable;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleCloseableIterable;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleCloseableIterator;
import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.IBaseHistoricalCacheQueryWithFuture;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleHistoricalCacheShiftKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleHistoricalCacheInternalMethods;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleHistoricalCacheNextQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleHistoricalCacheRangeQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleHistoricalCacheSizeQueryInterceptor;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleHistoricalEntry;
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
    private IDoubleHistoricalEntry nextEntryInitialEntry;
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
    public IDoubleHistoricalEntry getNextEntryInitialEntry() {
        return nextEntryInitialEntry;
    }

    @Override
    public int getNextEntryInitialIterations() {
        return nextEntryInitialIterations;
    }

    private void setNextEntryWalkState(final FDate highestAllowedKeySnapshot, final int initialIterations,
            final IDoubleHistoricalEntry initialEntry) {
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
    public IEvaluateGenericFDate<IDoubleHistoricalEntry> newGetEntry() {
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
    public IDoubleHistoricalEntry getEntry(final FDate key) {
        return internalMethods.getQueryCore().getEntry(this, key, assertValue);
    }

    @Override
    public IDoubleHistoricalEntry getEntryIfPresent(final FDate key) {
        return internalMethods.getValuesMap().getIfPresent(key);
    }

    @Override
    public double getValue(final FDate key) {
        return internalMethods.getQueryCore().getValue(this, key, assertValue);
    }

    @Override
    public ICloseableIterable<IDoubleHistoricalEntry> getEntries(final Iterable<FDate> keys) {
        return new KeyEntriesIterable(keys, assertValue);
    }

    @Override
    public IDoubleCloseableIterable getValues(final Iterable<FDate> keys) {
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
        final IDoubleHistoricalEntry entry = internalMethods.getQueryCore().getEntry(this, key, assertValue);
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
        final IDoubleHistoricalEntry entry = getPreviousEntry(key, shiftBackUnits);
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
        final IDoubleHistoricalEntry result = getPreviousEntry(key, shiftBackUnits);
        if (result == null) {
            return null;
        }
        return keyIterable(getPreviousEntries(key, shiftBackUnits));
    }

    @Override
    public IDoubleHistoricalEntry getPreviousEntry(final FDate key, final int shiftBackUnits) {
        assertShiftUnitsPositive(shiftBackUnits);
        final IDoubleHistoricalEntry result = internalMethods.getQueryCore().getPreviousEntry(this, key,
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
    public ICloseableIterable<IDoubleHistoricalEntry> getPreviousEntries(final FDate key, final int shiftBackUnits) {
        assertShiftUnitsPositiveNonZero(shiftBackUnits);
        return filterRangeEntries(
                internalMethods.getQueryCore().getPreviousEntries(this, key, shiftBackUnits), null, key);
    }

    @Override
    public IDoubleCloseableIterable getPreviousValues(final FDate key, final int shiftBackUnits) {
        assertShiftUnitsPositiveNonZero(shiftBackUnits);
        return new ScalarValuesIterable(getPreviousEntries(key, shiftBackUnits), true);
    }

    @Override
    public ICloseableIterable<FDate> getKeys(final FDate from, final FDate to) {
        final IBaseHistoricalCacheQuery interceptor = getKeysQueryInterceptor();
        if (interceptor != null) {
            return filterRangeKeys(interceptor.getKeys(from, to), from, to);
        }
        final IDoubleHistoricalCacheRangeQueryInterceptor rangeInterceptor = internalMethods.getRangeQueryInterceptor();
        if (rangeInterceptor != null) {
            final ICloseableIterable<FDate> intercepted = rangeInterceptor.getKeys(from, to);
            if (intercepted != null) {
                return filterRangeKeys(intercepted, from, to);
            }
        }
        return getKeysCached(from, to);
    }

    @Override
    public ICloseableIterable<IDoubleHistoricalEntry> getEntries(final FDate from, final FDate to) {
        final IDoubleHistoricalCacheRangeQueryInterceptor rangeInterceptor = internalMethods.getRangeQueryInterceptor();
        if (rangeInterceptor != null) {
            final ICloseableIterable<IDoubleHistoricalEntry> intercepted = rangeInterceptor.getEntries(from, to);
            if (intercepted != null) {
                return filterRangeEntries(validateElementFilterEntries(intercepted), from, to);
            }
        }
        return filterRangeEntries(getEntriesCachedRaw(from, to), from, to);
    }

    @Override
    public IDoubleCloseableIterable getValues(final FDate from, final FDate to) {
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
    public ICloseableIterable<IDoubleHistoricalEntry> getEntriesCached(final FDate from, final FDate to) {
        return filterRangeEntries(getEntriesCachedRaw(from, to), from, to);
    }

    @Override
    public IDoubleCloseableIterable getValuesCached(final FDate from, final FDate to) {
        return new ScalarValuesIterable(getEntriesCached(from, to), true);
    }

    private ICloseableIterable<IDoubleHistoricalEntry> getEntriesCachedRaw(final FDate from, final FDate to) {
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
        final IDoubleHistoricalEntry entry = getPreviousEntryWithSameValueBetween(from, to, value);
        return entry == null ? null : entry.getKey();
    }

    @Override
    public double getPreviousValueWithSameValueBetween(final FDate from, final FDate to, final double value) {
        return scalarValue(getPreviousEntryWithSameValueBetween(from, to, value));
    }

    @Override
    public IDoubleHistoricalEntry getPreviousEntryWithSameValueBetween(final FDate from, final FDate to,
            final double value) {
        final IDoubleHistoricalEntry result = findPreviousEntryWithValue(from, to, value, true);
        if (result == null || result.getKey().isBeforeNotNullSafe(from) || result.getKey().isAfterNotNullSafe(to)) {
            return null;
        }
        return result;
    }

    @Override
    public FDate getPreviousKeyWithDifferentValueBetween(final FDate from, final FDate to, final double value) {
        final IDoubleHistoricalEntry entry = getPreviousEntryWithDifferentValueBetween(from, to, value);
        return entry == null ? null : entry.getKey();
    }

    @Override
    public double getPreviousValueWithDifferentValueBetween(final FDate from, final FDate to, final double value) {
        return scalarValue(getPreviousEntryWithDifferentValueBetween(from, to, value));
    }

    @Override
    public IDoubleHistoricalEntry getPreviousEntryWithDifferentValueBetween(final FDate from, final FDate to,
            final double value) {
        final IDoubleHistoricalEntry result = findPreviousEntryWithValue(from, to, value, false);
        if (result == null || result.getKey().isBeforeNotNullSafe(from) || result.getKey().isAfterNotNullSafe(to)) {
            return null;
        }
        return result;
    }

    private IDoubleHistoricalEntry findPreviousEntryWithValue(final FDate from, final FDate to, final double value,
            final boolean same) {
        FDate curKey = to;
        IDoubleHistoricalEntry previousEntry = getPreviousEntry(curKey, 0);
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

    private boolean matchesValue(final IDoubleHistoricalEntry entry, final double value, final boolean same) {
        if (!entry.isValuePresent()) {
            return !same;
        }
        final boolean equal = Objects.equals(entry.getDoubleValue(), value);
        return same ? equal : !equal;
    }

    private IDoubleHistoricalEntry getPreviousEntryBefore(final FDate curKey,
            final IDoubleHistoricalEntry previousEntry) {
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
        final IDoubleHistoricalEntry potentialPreviousEntry = internalMethods.getQueryCore().getEntry(this, previousKey,
                DoubleHistoricalCacheAssertValue.WITH_FUTURE);
        if (potentialPreviousEntry == null) {
            return null;
        }
        return assertValue.assertValue(internalMethods.getQueryCore().getParent(), curKey, potentialPreviousEntry);
    }

    @Override
    public FDate getPreviousKeyWithSameValue(final FDate key, final int maxShiftBackUnits, final double value) {
        final IDoubleHistoricalEntry entry = getPreviousEntryWithSameValue(key, maxShiftBackUnits, value);
        return entry == null ? null : entry.getKey();
    }

    @Override
    public double getPreviousValueWithSameValue(final FDate key, final int maxShiftBackUnits, final double value) {
        return scalarValue(getPreviousEntryWithSameValue(key, maxShiftBackUnits, value));
    }

    @Override
    public IDoubleHistoricalEntry getPreviousEntryWithSameValue(final FDate key, final int maxShiftBackUnits,
            final double value) {
        final IDoubleHistoricalEntry result = findPreviousEntryWithValue(key, maxShiftBackUnits, value, true);
        if (result == null || result.getKey().isAfterNotNullSafe(key)) {
            return null;
        }
        return result;
    }

    @Override
    public FDate getPreviousKeyWithDifferentValue(final FDate key, final int maxShiftBackUnits, final double value) {
        final IDoubleHistoricalEntry entry = getPreviousEntryWithDifferentValue(key, maxShiftBackUnits, value);
        return entry == null ? null : entry.getKey();
    }

    @Override
    public double getPreviousValueWithDifferentValue(final FDate key, final int maxShiftBackUnits, final double value) {
        return scalarValue(getPreviousEntryWithDifferentValue(key, maxShiftBackUnits, value));
    }

    @Override
    public IDoubleHistoricalEntry getPreviousEntryWithDifferentValue(final FDate key, final int maxShiftBackUnits,
            final double value) {
        final IDoubleHistoricalEntry result = findPreviousEntryWithValue(key, maxShiftBackUnits, value, false);
        if (result == null || result.getKey().isAfterNotNullSafe(key)) {
            return null;
        }
        return result;
    }

    private IDoubleHistoricalEntry findPreviousEntryWithValue(final FDate key, final int maxShiftBackUnits,
            final double value, final boolean same) {
        FDate curKey = key;
        int curTry = 0;
        IDoubleHistoricalEntry previousEntry = getPreviousEntry(curKey, 0);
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
    public IDoubleHistoricalEntry computeEntry(final FDate key) {
        return internalMethods.getQueryCore().computeEntry(this, key, assertValue);
    }

    @Override
    public double computeValue(final FDate key) {
        return scalarValue(computeEntry(key));
    }

    @Override
    public FDate computeKey(final FDate key) {
        final IDoubleHistoricalEntry entry = computeEntry(key);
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
        try (ICloseableIterator<IDoubleHistoricalEntry> iterator = getEntriesCached(from, to).iterator()) {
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
        final IDoubleHistoricalEntry result = nextEntryCoreOrInterceptor(curKey, adjShiftForwardUnits);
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
        final ICloseableIterable<IDoubleHistoricalEntry> result = nextEntriesCoreOrInterceptor(curKey,
                adjShiftForwardUnits);
        return keyIterable(filterRangeEntries(result, key, null));
    }

    @Override
    public IDoubleHistoricalEntry getNextEntry(final FDate key, final int shiftForwardUnits) {
        final IDoubleHistoricalEntry curEntry = getEntry(key);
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
        final IDoubleHistoricalEntry result = nextEntryCoreOrInterceptor(curEntry.getKey(), adjShiftForwardUnits);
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
    public ICloseableIterable<IDoubleHistoricalEntry> getNextEntries(final FDate key, final int shiftForwardUnits) {
        final IDoubleHistoricalEntry curEntry = getEntry(key);
        if (curEntry == null) {
            return null;
        }
        final int adjShiftForwardUnits;
        if (curEntry.getKey().isBeforeNotNullSafe(key)) {
            adjShiftForwardUnits = shiftForwardUnits + 1;
        } else {
            adjShiftForwardUnits = shiftForwardUnits;
        }
        final ICloseableIterable<IDoubleHistoricalEntry> result = nextEntriesCoreOrInterceptor(curEntry.getKey(),
                adjShiftForwardUnits);
        return filterRangeEntries(result, key, null);
    }

    @Override
    public IDoubleCloseableIterable getNextValues(final FDate key, final int shiftForwardUnits) {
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
        final IDoubleHistoricalEntry result = internalMethods.getQueryCore().getNextEntry(this, curKey,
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
        final ICloseableIterable<IDoubleHistoricalEntry> result = internalMethods.getQueryCore().getNextEntries(this,
                curKey, adjShiftForwardUnits);
        return keyIterable(filterRangeEntries(result, key, null));
    }

    @Override
    public IDoubleHistoricalEntry getNextEntryCached(final FDate key, final int shiftForwardUnits) {
        final IDoubleHistoricalEntry curEntry = getEntry(key);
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
        final IDoubleHistoricalEntry result = internalMethods.getQueryCore().getNextEntry(this, curEntry.getKey(),
                adjShiftForwardUnits);
        if (result == null || result.getKey().isBeforeNotNullSafe(key)) {
            return null;
        }
        return result;
    }

    @Override
    public IDoubleCloseableIterable getNextValuesCached(final FDate key, final int shiftForwardUnits) {
        return new ScalarValuesIterable(getNextEntriesCached(key, shiftForwardUnits), true);
    }

    @Override
    public ICloseableIterable<IDoubleHistoricalEntry> getNextEntriesCached(final FDate key,
            final int shiftForwardUnits) {
        final IDoubleHistoricalEntry curEntry = getEntry(key);
        if (curEntry == null) {
            return null;
        }
        final int adjShiftForwardUnits;
        if (curEntry.getKey().isBeforeNotNullSafe(key)) {
            adjShiftForwardUnits = shiftForwardUnits + 1;
        } else {
            adjShiftForwardUnits = shiftForwardUnits;
        }
        final ICloseableIterable<IDoubleHistoricalEntry> result = internalMethods.getQueryCore().getNextEntries(this,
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

    private IDoubleHistoricalEntry nextEntryCoreOrInterceptor(final FDate curKey, final int shiftForwardUnits) {
        final IDoubleHistoricalCacheNextQueryInterceptor nextInterceptor = internalMethods.getNextQueryInterceptor();
        if (nextInterceptor != null) {
            final IDoubleHistoricalEntry intercepted = nextInterceptor.getNextEntry(curKey, shiftForwardUnits);
            return filterNextEntry(intercepted);
        }
        return internalMethods.getQueryCore().getNextEntry(this, curKey, shiftForwardUnits);
    }

    private ICloseableIterable<IDoubleHistoricalEntry> nextEntriesCoreOrInterceptor(final FDate curKey,
            final int shiftForwardUnits) {
        final IDoubleHistoricalCacheNextQueryInterceptor nextInterceptor = internalMethods.getNextQueryInterceptor();
        if (nextInterceptor != null) {
            final ICloseableIterable<IDoubleHistoricalEntry> intercepted = nextInterceptor.getNextEntries(curKey,
                    shiftForwardUnits);
            if (intercepted == null) {
                return null;
            }
            return validateElementFilterEntries(intercepted);
        }
        return internalMethods.getQueryCore().getNextEntries(this, curKey, shiftForwardUnits);
    }

    private IDoubleHistoricalEntry filterNextEntry(final IDoubleHistoricalEntry entry) {
        if (entry == null || elementFilter == null
                || elementFilter instanceof DisabledDoubleHistoricalCacheQueryElementFilter) {
            return entry;
        }
        if (!elementFilter.isValid(entry.getKey(), entry)) {
            return null;
        }
        return entry;
    }

    private ICloseableIterable<IDoubleHistoricalEntry> validateElementFilterEntries(
            final ICloseableIterable<IDoubleHistoricalEntry> entries) {
        if (entries == null || elementFilter == null
                || elementFilter instanceof DisabledDoubleHistoricalCacheQueryElementFilter) {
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

    private static double scalarValue(final IDoubleHistoricalEntry entry) {
        if (entry == null || !entry.isValuePresent()) {
            return Double.NaN;
        }
        return entry.getDoubleValue();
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

    private static ICloseableIterable<IDoubleHistoricalEntry> filterRangeEntries(
            final ICloseableIterable<IDoubleHistoricalEntry> entries, final FDate from, final FDate to) {
        if (entries == null) {
            return null;
        }
        return new RangeFilteredEntriesIterable(entries, from, to);
    }

    private ICloseableIterable<FDate> keyIterable(final ICloseableIterable<IDoubleHistoricalEntry> entries) {
        if (entries == null) {
            return null;
        }
        return new KeyMappingIterable(entries);
    }

    private final class KeyEntriesIterable implements ICloseableIterable<IDoubleHistoricalEntry> {

        private final Iterable<FDate> keys;
        private final DoubleHistoricalCacheAssertValue expectedAssertValue;

        KeyEntriesIterable(final Iterable<FDate> keys, final DoubleHistoricalCacheAssertValue assertValueArg) {
            this.keys = keys;
            this.expectedAssertValue = assertValueArg;
        }

        @Override
        public ICloseableIterator<IDoubleHistoricalEntry> iterator() {
            return new ICloseableIterator<IDoubleHistoricalEntry>() {
                private final ICloseableIterator<FDate> keysIterator = WrapperCloseableIterable.maybeWrap(keys)
                        .iterator();
                private IDoubleHistoricalEntry pendingEntry;

                @Override
                public boolean hasNext() {
                    if (pendingEntry != null) {
                        return true;
                    }
                    while (keysIterator.hasNext()) {
                        final FDate key = keysIterator.next();
                        final IDoubleHistoricalEntry entry = internalMethods.getQueryCore().getEntry(
                                DoubleHistoricalCacheQuery.this, key, expectedAssertValue);
                        if (entry != null) {
                            pendingEntry = entry;
                            return true;
                        }
                    }
                    return false;
                }

                @Override
                public IDoubleHistoricalEntry next() {
                    if (!hasNext()) {
                        throw FastNoSuchElementException.getInstance(
                                "DoubleHistoricalCacheQuery.getEntries iterator end reached");
                    }
                    final IDoubleHistoricalEntry result = pendingEntry;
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

    private static final class RangeFilteredEntriesIterable implements ICloseableIterable<IDoubleHistoricalEntry> {

        private final ICloseableIterable<IDoubleHistoricalEntry> delegate;
        private final FDate from;
        private final FDate to;

        RangeFilteredEntriesIterable(final ICloseableIterable<IDoubleHistoricalEntry> delegate, final FDate from,
                final FDate to) {
            this.delegate = delegate;
            this.from = from;
            this.to = to;
        }

        @Override
        public ICloseableIterator<IDoubleHistoricalEntry> iterator() {
            return new ICloseableIterator<IDoubleHistoricalEntry>() {
                private final ICloseableIterator<IDoubleHistoricalEntry> iterator = delegate.iterator();
                private IDoubleHistoricalEntry pending;
                private boolean endReached;

                @Override
                public boolean hasNext() {
                    if (pending != null) {
                        return true;
                    }
                    while (!endReached && iterator.hasNext()) {
                        final IDoubleHistoricalEntry entry = iterator.next();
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
                public IDoubleHistoricalEntry next() {
                    if (!hasNext()) {
                        throw FastNoSuchElementException.getInstance(
                                "DoubleHistoricalCacheQuery range entries iterator end reached");
                    }
                    final IDoubleHistoricalEntry result = pending;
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

        private final ICloseableIterable<IDoubleHistoricalEntry> entries;

        KeyMappingIterable(final ICloseableIterable<IDoubleHistoricalEntry> entries) {
            this.entries = entries;
        }

        @Override
        public ICloseableIterator<FDate> iterator() {
            final ICloseableIterator<IDoubleHistoricalEntry> entryIterator = entries.iterator();
            return new ICloseableIterator<FDate>() {
                @Override
                public boolean hasNext() {
                    return entryIterator.hasNext();
                }

                @Override
                public FDate next() {
                    final IDoubleHistoricalEntry entry = entryIterator.next();
                    return entry == null ? null : entry.getKey();
                }

                @Override
                public void close() {
                    entryIterator.close();
                }
            };
        }

    }

    private static final class ScalarValuesIterable implements IDoubleCloseableIterable {

        private final ICloseableIterable<IDoubleHistoricalEntry> entries;
        private final boolean skipEmpty;

        ScalarValuesIterable(final ICloseableIterable<IDoubleHistoricalEntry> entries, final boolean skipEmpty) {
            this.entries = entries;
            this.skipEmpty = skipEmpty;
        }

        @Override
        public IDoubleCloseableIterator iterator() {
            final ICloseableIterator<IDoubleHistoricalEntry> entryIterator = entries == null ? null
                    : entries.iterator();
            return new IDoubleCloseableIterator() {
                private IDoubleHistoricalEntry pending;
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
                        final IDoubleHistoricalEntry entry = entryIterator.next();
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
                public double nextDouble() {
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

    private final class ElementFilterValidatingEntriesIterable implements ICloseableIterable<IDoubleHistoricalEntry> {

        private final ICloseableIterable<IDoubleHistoricalEntry> delegate;

        ElementFilterValidatingEntriesIterable(final ICloseableIterable<IDoubleHistoricalEntry> delegate) {
            this.delegate = delegate;
        }

        @Override
        public ICloseableIterator<IDoubleHistoricalEntry> iterator() {
            final ICloseableIterator<IDoubleHistoricalEntry> iterator = delegate.iterator();
            return new ICloseableIterator<IDoubleHistoricalEntry>() {
                private IDoubleHistoricalEntry pending;

                @Override
                public boolean hasNext() {
                    if (pending != null) {
                        return true;
                    }
                    while (iterator.hasNext()) {
                        final IDoubleHistoricalEntry entry = iterator.next();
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
                public IDoubleHistoricalEntry next() {
                    if (!hasNext()) {
                        throw FastNoSuchElementException
                                .getInstance("DoubleHistoricalCacheQuery validated entries end reached");
                    }
                    final IDoubleHistoricalEntry result = pending;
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

    private static final class CachedRangeEntriesIterable implements ICloseableIterable<IDoubleHistoricalEntry> {

        private final DoubleHistoricalCacheQuery future;
        private final FDate adjFrom;
        private final FDate adjTo;

        CachedRangeEntriesIterable(final DoubleHistoricalCacheQuery future, final FDate adjFrom, final FDate adjTo) {
            this.future = future;
            this.adjFrom = adjFrom;
            this.adjTo = adjTo;
        }

        @Override
        public ICloseableIterator<IDoubleHistoricalEntry> iterator() {
            return new ICloseableIterator<IDoubleHistoricalEntry>() {
                private final FDate snapshot = future.getNextEntryHighestAllowedKeySnapshot();
                private IDoubleHistoricalEntry nextEntry;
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
                public IDoubleHistoricalEntry next() {
                    if (!hasNext()) {
                        throw FastNoSuchElementException.getInstance(
                                "DoubleHistoricalCacheQuery cached range iterator end reached");
                    }
                    final IDoubleHistoricalEntry currentEntry = nextEntry;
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
