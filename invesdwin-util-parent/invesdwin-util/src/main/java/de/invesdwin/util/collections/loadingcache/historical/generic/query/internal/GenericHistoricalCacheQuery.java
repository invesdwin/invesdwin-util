package de.invesdwin.util.collections.loadingcache.historical.generic.query.internal;

import java.util.Optional;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.Iterables;
import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.iterable.ICloseableIterator;
import de.invesdwin.util.collections.iterable.WrapperCloseableIterable;
import de.invesdwin.util.collections.iterable.skip.ASkippingIterable;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.IndexedGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.DisabledGenericHistoricalCacheQueryElementFilter;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQueryElementFilter;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQueryWithFuture;
import de.invesdwin.util.error.FastNoSuchElementException;
import de.invesdwin.util.lang.Objects;
import de.invesdwin.util.lang.string.description.TextDescription;
import de.invesdwin.util.log.ILog;
import de.invesdwin.util.log.adaptor.Log4j2DelegateLog;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDates;

@NotThreadSafe
public class GenericHistoricalCacheQuery<V> implements IGenericHistoricalCacheQuery<V> {

    private static final ILog LOG = new Log4j2DelegateLog(GenericHistoricalCacheQuery.class);

    private static final GenericHistoricalCacheAssertValue DEFAULT_ASSERT_VALUE = GenericHistoricalCacheAssertValue.ASSERT_VALUE_WITHOUT_FUTURE;

    protected final IGenericHistoricalCacheInternalMethods<V> internalMethods;
    private GenericHistoricalCacheAssertValue assertValue = DEFAULT_ASSERT_VALUE;
    private IGenericHistoricalCacheQueryElementFilter<V> elementFilter = DisabledGenericHistoricalCacheQueryElementFilter
            .getInstance();
    private Optional<IGenericHistoricalCacheQuery<?>> keysQueryInterceptor;
    private FDate nextEntryHighestAllowedKeySnapshot;
    private IGenericHistoricalEntry<V> nextEntryInitialEntry;
    private int nextEntryInitialIterations;

    public GenericHistoricalCacheQuery(final IGenericHistoricalCacheInternalMethods<V> internalMethods) {
        this.internalMethods = internalMethods;
    }

    @Override
    public void resetQuerySettings() {
        assertValue = DEFAULT_ASSERT_VALUE;
        elementFilter = null;
        keysQueryInterceptor = null;
    }

    @Override
    public GenericHistoricalCacheAssertValue getAssertValue() {
        return assertValue;
    }

    @Override
    public IGenericHistoricalCacheQueryElementFilter<V> getElementFilter() {
        return elementFilter;
    }

    @Override
    public FDate getNextEntryHighestAllowedKeySnapshot() {
        return nextEntryHighestAllowedKeySnapshot;
    }

    @Override
    public IGenericHistoricalEntry<V> getNextEntryInitialEntry() {
        return nextEntryInitialEntry;
    }

    @Override
    public int getNextEntryInitialIterations() {
        return nextEntryInitialIterations;
    }

    protected void setNextEntryWalkState(final FDate highestAllowedKeySnapshot, final int initialIterations,
            final IGenericHistoricalEntry<V> initialEntry) {
        this.nextEntryHighestAllowedKeySnapshot = highestAllowedKeySnapshot;
        this.nextEntryInitialIterations = initialIterations;
        this.nextEntryInitialEntry = initialEntry;
    }

    @Override
    public IGenericHistoricalCacheQuery<V> setElementFilter(final IGenericHistoricalCacheQueryElementFilter<V> elementFilter) {
        if (elementFilter == null) {
            this.elementFilter = DisabledGenericHistoricalCacheQueryElementFilter.getInstance();
        } else {
            this.elementFilter = elementFilter;
        }
        this.keysQueryInterceptor = null;
        return this;
    }

    /**
     * Prevents exeption on future value and instead returns null.
     */
    @Override
    public IGenericHistoricalCacheQuery<V> setFutureNullEnabled() {
        checkAssertValueUnchangedAndSet(GenericHistoricalCacheAssertValue.ASSERT_VALUE_WITH_FUTURE_NULL);
        return this;
    }

    /**
     * Allows values from future.
     */
    @Override
    public final IGenericHistoricalCacheQueryWithFuture<V> setFutureEnabled() {
        checkAssertValueUnchangedAndSet(GenericHistoricalCacheAssertValue.ASSERT_VALUE_WITH_FUTURE);
        return newFutureQuery();
    }

    @Override
    public IEvaluateGenericFDate<IGenericHistoricalEntry<V>> newGetEntry() {
        return key -> getEntry(key.asFDate());
    }

    @Override
    public IEvaluateGenericFDate<FDate> newGetKey() {
        return key -> getKey(key.asFDate());
    }

    @Override
    public IEvaluateGenericFDate<V> newGetValue() {
        return key -> getValue(key.asFDate());
    }

    @Override
    public final IGenericHistoricalEntry<V> getEntry(final FDate key) {
        return internalMethods.getQueryCore().getEntry(this, key, assertValue);
    }

    @Override
    public IGenericHistoricalEntry<V> getEntryIfPresent(final FDate key) {
        return internalMethods.getQueryCore().getParent().getValuesMap().getIfPresent(key);
    }

    @Override
    public V getValue(final FDate key) {
        return internalMethods.getQueryCore().getValue(this, key, assertValue);
    }

    @Override
    public final ICloseableIterable<IGenericHistoricalEntry<V>> getEntries(final Iterable<FDate> keys) {
        return getEntries(keys, assertValue);
    }

    @Override
    public final ICloseableIterable<V> getValues(final Iterable<FDate> keys) {
        return getValues(keys, assertValue);
    }

    /**
     * If a key returns null, it will get skipped.
     */
    protected final ICloseableIterable<IGenericHistoricalEntry<V>> getEntries(final Iterable<FDate> keys,
            final GenericHistoricalCacheAssertValue assertValue) {
        return new ICloseableIterable<IGenericHistoricalEntry<V>>() {
            @Override
            public ICloseableIterator<IGenericHistoricalEntry<V>> iterator() {
                return new ICloseableIterator<IGenericHistoricalEntry<V>>() {
                    private final ICloseableIterator<FDate> keysIterator = WrapperCloseableIterable.maybeWrap(keys)
                            .iterator();
                    private IGenericHistoricalEntry<V> pendingEntry;

                    @Override
                    public boolean hasNext() {
                        if (pendingEntry != null) {
                            return true;
                        }
                        while (keysIterator.hasNext()) {
                            final FDate key = keysIterator.next();
                            final IGenericHistoricalEntry<V> entry = internalMethods.getQueryCore()
                                    .getEntry(GenericHistoricalCacheQuery.this, key, assertValue);
                            if (entry != null) {
                                pendingEntry = entry;
                                return true;
                            }
                        }
                        return false;
                    }

                    @Override
                    public IGenericHistoricalEntry<V> next() {
                        if (!hasNext()) {
                            throw FastNoSuchElementException
                                    .getInstance("GenericHistoricalCacheQuery.getEntries iterator end reached");
                        }
                        final IGenericHistoricalEntry<V> result = pendingEntry;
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
        };
    }

    protected final ICloseableIterable<V> getValues(final Iterable<FDate> keys,
            final GenericHistoricalCacheAssertValue assertValue) {
        return new ICloseableIterable<V>() {
            @Override
            public ICloseableIterator<V> iterator() {
                return new ICloseableIterator<V>() {
                    private final ICloseableIterator<IGenericHistoricalEntry<V>> entriesIterator = getEntries(keys,
                            assertValue).iterator();

                    @Override
                    public boolean hasNext() {
                        return entriesIterator.hasNext();
                    }

                    @Override
                    public V next() {
                        return entriesIterator.next().getValue();
                    }

                    @Override
                    public void close() {
                        entriesIterator.close();
                    }
                };
            }
        };
    }

    @Override
    public FDate getKey(final FDate key) {
        final IGenericHistoricalCacheQuery<?> interceptor = getKeysQueryInterceptor();
        if (interceptor != null) {
            return interceptor.getKey(key);
        }
        if (key == null) {
            return null;
        }
        return IGenericHistoricalEntry.unwrapEntryKey(internalMethods.getQueryCore().getEntry(this, key, assertValue));
    }

    @Override
    public final FDate getPreviousKey(final FDate key, final int shiftBackUnits) {
        final IGenericHistoricalCacheQuery<?> interceptor = getKeysQueryInterceptor();
        if (interceptor != null) {
            return interceptor.getPreviousKey(key, shiftBackUnits);
        }
        assertShiftUnitsPositive(shiftBackUnits);
        final Optional<FDate> optionalInterceptor = internalMethods.getQueryCore()
                .getParent()
                .getPreviousKeysQueryInterceptor()
                .getPreviousKey(key, shiftBackUnits);
        if (optionalInterceptor != null) {
            return optionalInterceptor.orElse(null);
        }
        return IGenericHistoricalEntry.unwrapEntryKey(getPreviousEntry(key, shiftBackUnits));
    }

    /**
     * Skips null values for keys.
     * 
     * Fills the list with keys from the past.
     */
    @Override
    public final ICloseableIterable<FDate> getPreviousKeys(final FDate key, final int shiftBackUnits) {
        final IGenericHistoricalCacheQuery<?> interceptor = getKeysQueryInterceptor();
        if (interceptor != null) {
            return interceptor.getPreviousKeys(key, shiftBackUnits);
        }
        assertShiftUnitsPositiveNonZero(shiftBackUnits);
        final ICloseableIterable<FDate> iterableInterceptor = internalMethods.getQueryCore()
                .getParent()
                .getPreviousKeysQueryInterceptor()
                .getPreviousKeys(key, shiftBackUnits);
        if (iterableInterceptor != null) {
            return iterableInterceptor;
        }
        return new ICloseableIterable<FDate>() {
            @Override
            public ICloseableIterator<FDate> iterator() {
                return new ICloseableIterator<FDate>() {
                    private final ICloseableIterator<IGenericHistoricalEntry<V>> previousEntries = getPreviousEntries(key,
                            shiftBackUnits).iterator();

                    @Override
                    public boolean hasNext() {
                        return previousEntries.hasNext();
                    }

                    @Override
                    public FDate next() {
                        return previousEntries.next().getKey();
                    }

                    @Override
                    public void close() {
                        previousEntries.close();
                    }
                };
            }

        };
    }

    @Override
    public final V getPreviousValue(final FDate key, final int shiftBackUnits) {
        assertShiftUnitsPositive(shiftBackUnits);
        return IGenericHistoricalEntry.unwrapEntryValue(getPreviousEntry(key, shiftBackUnits));
    }

    @Override
    public final ICloseableIterable<V> getPreviousValues(final FDate key, final int shiftBackUnits) {
        assertShiftUnitsPositiveNonZero(shiftBackUnits);
        return new ICloseableIterable<V>() {
            @Override
            public ICloseableIterator<V> iterator() {
                return new ICloseableIterator<V>() {
                    private final ICloseableIterator<IGenericHistoricalEntry<V>> previousEntries = getPreviousEntries(key,
                            shiftBackUnits).iterator();

                    @Override
                    public boolean hasNext() {
                        return previousEntries.hasNext();
                    }

                    @Override
                    public V next() {
                        return previousEntries.next().getValue();
                    }

                    @Override
                    public void close() {
                        previousEntries.close();
                    }
                };
            }

        };
    }

    protected void assertShiftUnitsPositiveNonZero(final int shiftUnits) {
        if (shiftUnits <= 0) {
            throw new IllegalArgumentException("shiftUnits needs to be a positive non zero value: " + shiftUnits);
        }
    }

    protected void assertShiftUnitsPositive(final int shiftUnits) {
        if (shiftUnits < 0) {
            throw new IllegalArgumentException("shiftUnits needs to be a positive value: " + shiftUnits);
        }
    }

    /**
     * Returns all keys in the given time range.
     */
    @Override
    public ICloseableIterable<FDate> getKeys(final FDate from, final FDate to) {
        final IGenericHistoricalCacheQuery<?> interceptor = getKeysQueryInterceptor();
        if (interceptor != null) {
            return interceptor.getKeys(from, to);
        }
        final ICloseableIterable<FDate> iterableInterceptor = internalMethods.getQueryCore()
                .getParent()
                .getRangeQueryInterceptor()
                .getKeys(from, to);
        if (iterableInterceptor != null) {
            return iterableInterceptor;
        } else {
            return getKeysCached(from, to);
        }
    }

    @Override
    public ICloseableIterable<FDate> getKeysCached(final FDate from, final FDate to) {
        return new ICloseableIterable<FDate>() {
            @Override
            public ICloseableIterator<FDate> iterator() {
                return new ICloseableIterator<FDate>() {

                    private final ICloseableIterator<IGenericHistoricalEntry<V>> entriesIterator = getEntries(from, to)
                            .iterator();

                    @Override
                    public boolean hasNext() {
                        return entriesIterator.hasNext();
                    }

                    @Override
                    public FDate next() {
                        return entriesIterator.next().getKey();
                    }

                    @Override
                    public void close() {
                        entriesIterator.close();
                    }

                };
            }
        };
    }

    /**
     * Returns all values in the given time range.
     */
    @SuppressWarnings({ "unchecked", "rawtypes" })
    @Override
    public ICloseableIterable<IGenericHistoricalEntry<V>> getEntries(final FDate from, final FDate to) {
        final ICloseableIterable<? extends IGenericHistoricalEntry<V>> iterableInterceptor = internalMethods.getQueryCore()
                .getParent()
                .getRangeQueryInterceptor()
                .getEntries(from, to);
        if (iterableInterceptor != null) {
            if (elementFilter == null || elementFilter instanceof DisabledGenericHistoricalCacheQueryElementFilter) {
                return (ICloseableIterable) iterableInterceptor;
            } else {
                return new ASkippingIterable<IGenericHistoricalEntry<V>>(iterableInterceptor) {
                    @Override
                    protected boolean skip(final IGenericHistoricalEntry<V> element) {
                        if (!elementFilter.isValid(element.getKey(), element.getValue())) {
                            throw FastNoSuchElementException.getInstance(
                                    "GenericHistoricalCacheQuery: getEntries elementFilter found not valid element");
                        }
                        return false;
                    }
                };
            }
        } else {
            return getEntriesCached(from, to);
        }
    }

    @Override
    public ICloseableIterable<IGenericHistoricalEntry<V>> getEntriesCached(final FDate from, final FDate to) {
        final FDate adjFrom = FDates.max(FDates.MIN_DATE, from);
        final FDate highestAllowedKey = internalMethods.getHighestAllowedKey(true);
        final FDate adjTo = FDates.min(FDates.MAX_DATE, to, highestAllowedKey);
        final FDate nextEntryHighestAllowedKeySnapshot = FDates.min(FDates.MAX_DATE, highestAllowedKey);
        return new ICloseableIterable<IGenericHistoricalEntry<V>>() {
            @Override
            public ICloseableIterator<IGenericHistoricalEntry<V>> iterator() {
                return new ICloseableIterator<IGenericHistoricalEntry<V>>() {
                    private final GenericHistoricalCacheQueryWithFuture<V> future = newFutureEnabledQuery(
                            nextEntryHighestAllowedKeySnapshot);
                    private IGenericHistoricalEntry<V> nextEntry;
                    private FDate nextEntryKey;

                    {
                        nextEntry = future.getNextEntryCached(adjFrom, 0);
                        if (nextEntry != null) {
                            nextEntryKey = extractKey(nextEntry);
                            if (nextEntryKey.isBeforeNotNullSafe(adjFrom)) {
                                //skip initial value if it is not inside requested range
                                future.setNextEntryWalkState(nextEntryHighestAllowedKeySnapshot, 1, nextEntry);
                                nextEntry = future.getNextEntryCached(nextEntryKey, 1);
                                nextEntryKey = extractKey(nextEntry);
                            }
                        }
                    }

                    @Override
                    public boolean hasNext() {
                        return nextEntryKey != null && !nextEntryKey.isAfterNotNullSafe(adjTo);
                    }

                    private FDate extractKey(final IGenericHistoricalEntry<V> e) {
                        return IGenericHistoricalEntry.unwrapEntryKey(e);
                    }

                    @Override
                    public IGenericHistoricalEntry<V> next() {
                        if (hasNext()) {
                            //always returning current and reading ahead once
                            final IGenericHistoricalEntry<V> currentEntry = nextEntry;
                            final FDate currentEntryKey = nextEntryKey;
                            if (currentEntryKey.isAfterOrEqualToNotNullSafe(adjTo)) {
                                /*
                                 * limit reached, though this will produce wrong results when duplicate keys are
                                 * available which should be prevented in the data provider by adjusting keys by the
                                 * lowest increment (1 ms)
                                 */
                                nextEntry = null;
                                nextEntryKey = null;
                            } else {
                                future.setNextEntryWalkState(nextEntryHighestAllowedKeySnapshot, 1, currentEntry);
                                nextEntry = future.getNextEntryCached(currentEntryKey, 1);
                                nextEntryKey = extractKey(nextEntry);
                                if (nextEntry != null && !nextEntryKey.isAfterNotNullSafe(currentEntryKey)) {
                                    nextEntry = null;
                                    nextEntryKey = null;
                                }
                            }
                            return currentEntry;
                        } else {
                            throw FastNoSuchElementException
                                    .getInstance("GenericHistoricalCacheQuery: getEntries hasNext is false");
                        }
                    }

                    @Override
                    public void close() {
                        nextEntry = null;
                        nextEntryKey = null;
                    }

                };
            }
        };
    }

    @Override
    public ICloseableIterable<V> getValues(final FDate from, final FDate to) {
        return new ICloseableIterable<V>() {
            @Override
            public ICloseableIterator<V> iterator() {
                return new ICloseableIterator<V>() {

                    private final ICloseableIterator<IGenericHistoricalEntry<V>> entriesIterator;

                    {
                        final ICloseableIterable<IGenericHistoricalEntry<V>> entries = getEntries(from, to);
                        entriesIterator = entries.iterator();
                    }

                    @Override
                    public boolean hasNext() {
                        return entriesIterator.hasNext();
                    }

                    @Override
                    public V next() {
                        return entriesIterator.next().getValue();
                    }

                    @Override
                    public void close() {
                        entriesIterator.close();
                    }

                };
            }
        };
    }

    @Override
    public ICloseableIterable<V> getValuesCached(final FDate from, final FDate to) {
        return new ICloseableIterable<V>() {
            @Override
            public ICloseableIterator<V> iterator() {
                return new ICloseableIterator<V>() {

                    private final ICloseableIterator<IGenericHistoricalEntry<V>> entriesIterator;

                    {
                        final ICloseableIterable<IGenericHistoricalEntry<V>> entries = getEntriesCached(from, to);
                        entriesIterator = entries.iterator();
                    }

                    @Override
                    public boolean hasNext() {
                        return entriesIterator.hasNext();
                    }

                    @Override
                    public V next() {
                        return entriesIterator.next().getValue();
                    }

                    @Override
                    public void close() {
                        entriesIterator.close();
                    }

                };
            }
        };
    }

    @Override
    public long size(final FDate from, final FDate to) {
        final long sizeInterceptor = internalMethods.getQueryCore()
                .getParent()
                .getSizeQueryInterceptor()
                .size(from, to);
        if (sizeInterceptor != Long.MIN_VALUE) {
            return sizeInterceptor;
        } else {
            return sizeCached(from, to);
        }
    }

    @Override
    public long sizeCached(final FDate from, final FDate to) {
        return Iterables
                .sizeLong(
                        LOG, new TextDescription("%s.sizeCached(%s, %s, %s)",
                                GenericHistoricalCacheQuery.class.getSimpleName(), internalMethods.getParent(), from, to),
                        getEntriesCached(from, to));
    }

    @Override
    public FDate getPreviousKeyWithSameValueBetween(final FDate from, final FDate to, final V value) {
        final IGenericHistoricalEntry<V> entry = getPreviousEntryWithSameValueBetween(from, to, value);
        return IGenericHistoricalEntry.unwrapEntryKey(entry);
    }

    @Override
    public V getPreviousValueWithSameValueBetween(final FDate from, final FDate to, final V value) {
        final IGenericHistoricalEntry<V> entry = getPreviousEntryWithSameValueBetween(from, to, value);
        return IGenericHistoricalEntry.unwrapEntryValue(entry);
    }

    @Override
    public IGenericHistoricalEntry<V> getPreviousEntryWithSameValueBetween(final FDate from, final FDate to, final V value) {
        FDate curKey = to;
        IGenericHistoricalEntry<V> previousEntry = getPreviousEntry(curKey, 0);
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
            if (Objects.equals(value, previousEntry.getValue())) {
                return previousEntry;
            }
            firstTry = false;
            previousEntry = getPreviousEntryBefore(curKey, previousEntry);
        }
        return null;
    }

    /**
     * Steps from the already-held predecessor instead of re-resolving the candidate key through shift-1 lookup, which
     * would resolve the current candidate once more per step. Uses the memoized link when the entry carries one,
     * otherwise calculates the predecessor once and resolves that key directly with the same future assertion contract.
     */
    private IGenericHistoricalEntry<V> getPreviousEntryBefore(final FDate curKey, final IGenericHistoricalEntry<V> previousEntry) {
        final IndexedGenericHistoricalEntry<V> indexedPreviousEntry = previousEntry instanceof IndexedGenericHistoricalEntry
                && curKey.equalsNotNullSafe(previousEntry.getKey())
                        ? (IndexedGenericHistoricalEntry<V>) previousEntry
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
        final IGenericHistoricalEntry<V> potentialPreviousEntry = internalMethods.getQueryCore().getEntry(this, previousKey,
                GenericHistoricalCacheAssertValue.ASSERT_VALUE_WITH_FUTURE);
        if (potentialPreviousEntry == null) {
            return null;
        }
        return assertValue.assertValue(internalMethods.getQueryCore().getParent(), curKey, potentialPreviousEntry);
    }

    @Override
    public FDate getPreviousKeyWithDifferentValueBetween(final FDate from, final FDate to, final V value) {
        final IGenericHistoricalEntry<V> entry = getPreviousEntryWithDifferentValueBetween(from, to, value);
        return IGenericHistoricalEntry.unwrapEntryKey(entry);
    }

    @Override
    public V getPreviousValueWithDifferentValueBetween(final FDate from, final FDate to, final V value) {
        final IGenericHistoricalEntry<V> entry = getPreviousEntryWithDifferentValueBetween(from, to, value);
        return IGenericHistoricalEntry.unwrapEntryValue(entry);
    }

    @Override
    public IGenericHistoricalEntry<V> getPreviousEntryWithDifferentValueBetween(final FDate from, final FDate to,
            final V value) {
        FDate curKey = to;
        IGenericHistoricalEntry<V> previousEntry = getPreviousEntry(curKey, 0);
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
            if (!Objects.equals(value, previousEntry.getValue())) {
                return previousEntry;
            }
            firstTry = false;
            previousEntry = getPreviousEntryBefore(curKey, previousEntry);
        }
        return null;
    }

    @Override
    public FDate getPreviousKeyWithSameValue(final FDate key, final int maxShiftBackUnits, final V value) {
        final IGenericHistoricalEntry<V> entry = getPreviousEntryWithSameValue(key, maxShiftBackUnits, value);
        return IGenericHistoricalEntry.unwrapEntryKey(entry);
    }

    @Override
    public V getPreviousValueWithSameValue(final FDate key, final int maxShiftBackUnits, final V value) {
        final IGenericHistoricalEntry<V> entry = getPreviousEntryWithSameValue(key, maxShiftBackUnits, value);
        return IGenericHistoricalEntry.unwrapEntryValue(entry);
    }

    @Override
    public IGenericHistoricalEntry<V> getPreviousEntryWithSameValue(final FDate key, final int maxShiftBackUnits,
            final V value) {
        FDate curKey = key;
        int curTry = 0;
        IGenericHistoricalEntry<V> previousEntry = getPreviousEntry(curKey, 0);
        while (previousEntry != null) {
            final FDate previousKey = previousEntry.getKey();
            if (curTry > 0 && !previousKey.isBeforeNotNullSafe(curKey)) {
                return null;
            }
            curKey = previousKey;
            if (Objects.equals(value, previousEntry.getValue())) {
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
    public FDate getPreviousKeyWithDifferentValue(final FDate key, final int maxShiftBackUnits, final V value) {
        final IGenericHistoricalEntry<V> entry = getPreviousEntryWithDifferentValue(key, maxShiftBackUnits, value);
        return IGenericHistoricalEntry.unwrapEntryKey(entry);
    }

    @Override
    public V getPreviousValueWithDifferentValue(final FDate key, final int maxShiftBackUnits, final V value) {
        final IGenericHistoricalEntry<V> entry = getPreviousEntryWithDifferentValue(key, maxShiftBackUnits, value);
        return IGenericHistoricalEntry.unwrapEntryValue(entry);
    }

    @Override
    public IGenericHistoricalEntry<V> getPreviousEntryWithDifferentValue(final FDate key, final int maxShiftBackUnits,
            final V value) {
        FDate curKey = key;
        int curTry = 0;
        IGenericHistoricalEntry<V> previousEntry = getPreviousEntry(curKey, 0);
        while (previousEntry != null) {
            final FDate previousKey = previousEntry.getKey();
            if (curTry > 0 && !previousKey.isBeforeNotNullSafe(curKey)) {
                return null;
            }
            curKey = previousKey;
            if (!Objects.equals(value, previousEntry.getValue())) {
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
    @SuppressWarnings({ "rawtypes", "unchecked" })
    public void copyQuerySettings(final IGenericHistoricalCacheQuery copyFrom) {
        this.assertValue = copyFrom.getAssertValue();
        this.elementFilter = copyFrom.getElementFilter();
        this.keysQueryInterceptor = null;
    }

    /**
     * A view of this query that is future-enabled without changing this query's mode. The cached range walk must be
     * able to look past the window end, hence the WITH_FUTURE mode; going through setFutureEnabled() wrote that mode
     * onto the caller's own object instead, so any query that had been put into the null-future mode threw on its
     * first range read, and a query used for range reads could never be switched to the null mode afterwards.
     * <p>
     * A {@code GenericHistoricalCacheQueryWithFuture} receiver overrides this to return itself: such an instance cannot carry
     * any other mode ({@code setFutureNullEnabled()} throws there), so there is nothing to arm and no copy needed.
     */
    protected GenericHistoricalCacheQueryWithFuture<V> newFutureEnabledQuery() {
        final GenericHistoricalCacheQueryWithFuture<V> query = newFutureQuery();
        query.maybeArmFutureMode();
        return query;
    }

    protected GenericHistoricalCacheQueryWithFuture<V> newFutureEnabledQuery(final FDate highestAllowedKeySnapshot) {
        final GenericHistoricalCacheQueryWithFuture<V> query = newFutureEnabledQuery();
        query.setNextEntryWalkState(highestAllowedKeySnapshot, 0, null);
        return query;
    }

    /**
     * Sets the future mode on the object the range walk will actually use. Reached only from
     * {@link #newFutureEnabledQuery()}, where for a base query that object is the copy just built; the with-future
     * subclass never calls this. The public {@link #setFutureEnabled()} keeps its mutual-exclusion guard for genuine
     * caller misuse.
     */
    protected void maybeArmFutureMode() {
        this.assertValue = GenericHistoricalCacheAssertValue.ASSERT_VALUE_WITH_FUTURE;
    }

    protected GenericHistoricalCacheQueryWithFuture<V> newFutureQuery() {
        final GenericHistoricalCacheQueryWithFuture<V> query = new GenericHistoricalCacheQueryWithFuture<V>(internalMethods);
        query.copyQuerySettings(this);
        return query;
    }

    protected IGenericHistoricalCacheQuery<?> getKeysQueryInterceptor() {
        if (keysQueryInterceptor == null) {
            keysQueryInterceptor = Optional.ofNullable(newKeysQueryInterceptor());
        }
        return keysQueryInterceptor.orElse(null);
    }

    private IGenericHistoricalCacheQuery<?> newKeysQueryInterceptor() {
        if (elementFilter == null || elementFilter instanceof DisabledGenericHistoricalCacheQueryElementFilter) {
            final IGenericHistoricalCacheQuery<?> interceptor = internalMethods.getQueryCore()
                    .getParent()
                    .newKeysQueryInterceptor();
            if (interceptor != null) {
                interceptor.copyQuerySettings(this);
                return interceptor;
            }
        }
        return null;
    }

    private void checkAssertValueUnchangedAndSet(final GenericHistoricalCacheAssertValue newAssertValue) {
        if (newAssertValue != assertValue) {
            if (assertValue != DEFAULT_ASSERT_VALUE) {
                throw new IllegalStateException("Either withFuture() or withFutureNull() can be used, but not both!");
            }
            this.assertValue = newAssertValue;
            this.keysQueryInterceptor = null;
        }
    }

    @Override
    public final IGenericHistoricalEntry<V> getPreviousEntry(final FDate key, final int shiftBackUnits) {
        assertShiftUnitsPositive(shiftBackUnits);
        return internalMethods.getQueryCore().getPreviousEntry(this, key, shiftBackUnits);
    }

    /**
     * Skips null values for keys.
     * 
     * Fills the list with values from the past.
     */
    @Override
    public final ICloseableIterable<IGenericHistoricalEntry<V>> getPreviousEntries(final FDate key, final int shiftBackUnits) {
        assertShiftUnitsPositiveNonZero(shiftBackUnits);
        return internalMethods.getQueryCore().getPreviousEntries(this, key, shiftBackUnits);
    }

    @Override
    public IGenericHistoricalEntry<V> computeEntry(final FDate key) {
        return internalMethods.getQueryCore().computeEntry(this, key, assertValue);
    }

    @Override
    public V computeValue(final FDate key) {
        return IGenericHistoricalEntry.unwrapEntryValue(internalMethods.getQueryCore().computeEntry(this, key, assertValue));
    }

    @Override
    public FDate computeKey(final FDate key) {
        return IGenericHistoricalEntry.unwrapEntryKey(internalMethods.getQueryCore().computeEntry(this, key, assertValue));
    }

}
