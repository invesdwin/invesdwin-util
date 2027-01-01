package de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.adjust;

import java.util.Iterator;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.iterable.EmptyCloseableIterable;
import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.IGenericHistoricalCacheAdjustKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQueryElementFilter;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQueryWithFuture;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.GenericHistoricalCacheAssertValue;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.GenericHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.IGenericHistoricalCacheInternalMethods;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;

@Immutable
public class AdjustingGenericHistoricalCacheQuery<V> implements IGenericHistoricalCacheQuery<V> {

    private final IGenericHistoricalCacheInternalMethods<V> internalMethods;
    private final IGenericHistoricalCacheQuery<V> delegate;

    public AdjustingGenericHistoricalCacheQuery(final IGenericHistoricalCacheInternalMethods<V> internalMethods) {
        this(internalMethods, new GenericHistoricalCacheQuery<V>(internalMethods));
    }

    protected AdjustingGenericHistoricalCacheQuery(final IGenericHistoricalCacheInternalMethods<V> internalMethods,
            final IGenericHistoricalCacheQuery<V> delegate) {
        this.internalMethods = internalMethods;
        this.delegate = delegate;
    }

    protected FDate alignAndAdjustKey(final FDate key) {
        if (internalMethods.isAlignKeys()) {
            if (!internalMethods.isAdjustedKey(key)) {
                //align to reduce cache misses (which are very expensive in recursive queries)
                return getKey(key);
            } else {
                return key;
            }
        } else {
            return adjustKey(key);
        }
    }

    protected FDate adjustKey(final FDate key) {
        return internalMethods.adjustKey(key);
    }

    protected boolean isFutureEntry(final IGenericHistoricalEntry<V> entry) {
        if (entry == null) {
            return false;
        }
        return isFutureKey(entry.getKey());
    }

    protected boolean isFutureKey(final FDate key) {
        if (key == null) {
            return false;
        }
        //updating highest allowed key, since next value lookups might return null otherwise
        if (key.isAfter(internalMethods.getHighestAllowedKey(true))) {
            return true;
        }
        return false;
    }

    protected Iterable<FDate> adjustKey(final Iterable<FDate> keys) {
        return new Iterable<FDate>() {
            @Override
            public Iterator<FDate> iterator() {
                return new Iterator<FDate>() {
                    private final Iterator<FDate> iterator = keys.iterator();

                    @Override
                    public boolean hasNext() {
                        return iterator.hasNext();
                    }

                    @Override
                    public FDate next() {
                        final FDate next = iterator.next();
                        final FDate adj = adjustKey(next);
                        return adj;
                    }

                };
            }
        };
    }

    @Override
    public IEvaluateGenericFDate<IGenericHistoricalEntry<V>> newGetEntry() {
        final IEvaluateGenericFDate<IGenericHistoricalEntry<V>> getEntryF = delegate.newGetEntry();
        return (key) -> getEntryF.evaluateGeneric(() -> alignAndAdjustKey(key.asFDate()));
    }

    @Override
    public IEvaluateGenericFDate<FDate> newGetKey() {
        final IEvaluateGenericFDate<FDate> getKeyF = delegate.newGetKey();
        return pKey -> {
            final IGenericHistoricalCacheAdjustKeyProvider adjustKeyProvider = internalMethods.getAdjustKeyProvider();
            if (adjustKeyProvider.isAlreadyAdjustingKey()) {
                return getKeyF.evaluateGeneric(pKey);
            }
            final FDate highestAllowedKey = adjustKeyProvider.getHighestAllowedKey(true);
            if (highestAllowedKey == null) {
                return getKeyF.evaluateGeneric(() -> adjustKey(pKey.asFDate()));
            }
            final FDate key = pKey.asFDate();
            if (key.isAfterOrEqualToNotNullSafe(highestAllowedKey)) {
                //we trust that the highest allowed key is the correct key of the last available entry
                return highestAllowedKey;
            } else {
                final FDate prevHighestAllowedKey = adjustKeyProvider.getPreviousHighestAllowedKey();
                if (prevHighestAllowedKey != null && key.isAfterOrEqualToNotNullSafe(prevHighestAllowedKey)) {
                    //we trust that the highest allowed key is the correct key of the last available entry
                    return prevHighestAllowedKey;
                } else {
                    return getKeyF.evaluateGeneric(() -> adjustKey(pKey.asFDate()));
                }
            }
        };
    }

    @Override
    public IEvaluateGenericFDate<V> newGetValue() {
        final IEvaluateGenericFDate<V> getValueF = delegate.newGetValue();
        return (key) -> getValueF.evaluateGeneric(() -> alignAndAdjustKey(key.asFDate()));
    }

    @Override
    public IGenericHistoricalCacheQuery<V> setElementFilter(final IGenericHistoricalCacheQueryElementFilter<V> elementFilter) {
        delegate.setElementFilter(elementFilter);
        return this;
    }

    @Override
    public IGenericHistoricalCacheQuery<V> setFutureNullEnabled() {
        Assertions.checkSame(delegate.setFutureNullEnabled(), delegate);
        return this;
    }

    @Override
    public IGenericHistoricalCacheQueryWithFuture<V> setFutureEnabled() {
        return newFutureQuery();
    }

    protected AdjustingGenericHistoricalCacheQueryWithFuture<V> newFutureQuery() {
        return new AdjustingGenericHistoricalCacheQueryWithFuture<V>(internalMethods, delegate.setFutureEnabled());
    }

    @Override
    public IGenericHistoricalEntry<V> getEntry(final FDate key) {
        return delegate.getEntry(alignAndAdjustKey(key));
    }

    @Override
    public IGenericHistoricalEntry<V> getEntryIfPresent(final FDate key) {
        return delegate.getEntryIfPresent(alignAndAdjustKey(key));
    }

    @Override
    public V getValue(final FDate key) {
        return delegate.getValue(alignAndAdjustKey(key));
    }

    @Override
    public ICloseableIterable<IGenericHistoricalEntry<V>> getEntries(final Iterable<FDate> keys) {
        return delegate.getEntries(adjustKey(keys));
    }

    @Override
    public ICloseableIterable<V> getValues(final Iterable<FDate> keys) {
        return delegate.getValues(adjustKey(keys));
    }

    @Override
    public FDate getKey(final FDate key) {
        if (key == null) {
            return null;
        }
        final IGenericHistoricalCacheAdjustKeyProvider adjustKeyProvider = internalMethods.getAdjustKeyProvider();
        if (adjustKeyProvider.isAlreadyAdjustingKey()) {
            return delegate.getKey(key);
        }
        final FDate highestAllowedKey = adjustKeyProvider.getHighestAllowedKey(true);
        if (highestAllowedKey == null) {
            return delegate.getKey(adjustKey(key));
        } else if (key.isAfterOrEqualToNotNullSafe(highestAllowedKey)) {
            //we trust that the highest allowed key is the correct key of the last available entry
            return highestAllowedKey;
        } else {
            final FDate prevHighestAllowedKey = adjustKeyProvider.getPreviousHighestAllowedKey();
            if (prevHighestAllowedKey != null && key.isAfterOrEqualToNotNullSafe(prevHighestAllowedKey)) {
                //we trust that the highest allowed key is the correct key of the last available entry
                return prevHighestAllowedKey;
            } else {
                return delegate.getKey(adjustKey(key));
            }
        }
    }

    @Override
    public FDate getPreviousKey(final FDate key, final int shiftBackUnits) {
        return delegate.getPreviousKey(adjustKey(key), shiftBackUnits);
    }

    @Override
    public ICloseableIterable<FDate> getPreviousKeys(final FDate key, final int shiftBackUnits) {
        return delegate.getPreviousKeys(adjustKey(key), shiftBackUnits);
    }

    @Override
    public IGenericHistoricalEntry<V> getPreviousEntry(final FDate key, final int shiftBackUnits) {
        return delegate.getPreviousEntry(adjustKey(key), shiftBackUnits);
    }

    @Override
    public V getPreviousValue(final FDate key, final int shiftBackUnits) {
        return delegate.getPreviousValue(adjustKey(key), shiftBackUnits);
    }

    @Override
    public ICloseableIterable<IGenericHistoricalEntry<V>> getPreviousEntries(final FDate key, final int shiftBackUnits) {
        return delegate.getPreviousEntries(adjustKey(key), shiftBackUnits);
    }

    @Override
    public ICloseableIterable<V> getPreviousValues(final FDate key, final int shiftBackUnits) {
        return delegate.getPreviousValues(adjustKey(key), shiftBackUnits);
    }

    @Override
    public ICloseableIterable<FDate> getKeys(final FDate from, final FDate to) {
        final FDate adjFrom = adjustKey(from);
        if (adjFrom != null && adjFrom.isBefore(from)) {
            return EmptyCloseableIterable.getInstance();
        }
        final FDate adjTo = adjustKey(to);
        return delegate.getKeys(adjFrom, adjTo);
    }

    @Override
    public ICloseableIterable<IGenericHistoricalEntry<V>> getEntries(final FDate from, final FDate to) {
        final FDate adjFrom = adjustKey(from);
        if (adjFrom != null && adjFrom.isBefore(from)) {
            return EmptyCloseableIterable.getInstance();
        }
        final FDate adjTo = adjustKey(to);
        return delegate.getEntries(adjFrom, adjTo);
    }

    @Override
    public ICloseableIterable<V> getValues(final FDate from, final FDate to) {
        final FDate adjFrom = adjustKey(from);
        if (adjFrom != null && adjFrom.isBefore(from)) {
            return EmptyCloseableIterable.getInstance();
        }
        final FDate adjTo = adjustKey(to);
        return delegate.getValues(adjFrom, adjTo);
    }

    @Override
    public long size(final FDate from, final FDate to) {
        final FDate adjFrom = adjustKey(from);
        if (adjFrom != null && adjFrom.isBefore(from)) {
            return 0L;
        }
        final FDate adjTo = adjustKey(to);
        return delegate.size(adjFrom, adjTo);
    }

    @Override
    public long sizeCached(final FDate from, final FDate to) {
        final FDate adjFrom = adjustKey(from);
        if (adjFrom != null && adjFrom.isBefore(from)) {
            return 0L;
        }
        final FDate adjTo = adjustKey(to);
        return delegate.sizeCached(adjFrom, adjTo);
    }

    @Override
    public ICloseableIterable<FDate> getKeysCached(final FDate from, final FDate to) {
        final FDate adjFrom = adjustKey(from);
        if (adjFrom != null && adjFrom.isBefore(from)) {
            return EmptyCloseableIterable.getInstance();
        }
        final FDate adjTo = adjustKey(to);
        return delegate.getKeysCached(adjFrom, adjTo);
    }

    @Override
    public ICloseableIterable<IGenericHistoricalEntry<V>> getEntriesCached(final FDate from, final FDate to) {
        final FDate adjFrom = adjustKey(from);
        if (adjFrom != null && adjFrom.isBefore(from)) {
            return EmptyCloseableIterable.getInstance();
        }
        final FDate adjTo = adjustKey(to);
        return delegate.getEntriesCached(adjFrom, adjTo);
    }

    @Override
    public ICloseableIterable<V> getValuesCached(final FDate from, final FDate to) {
        final FDate adjFrom = adjustKey(from);
        if (adjFrom != null && adjFrom.isBefore(from)) {
            return EmptyCloseableIterable.getInstance();
        }
        final FDate adjTo = adjustKey(to);
        return delegate.getValuesCached(adjFrom, adjTo);
    }

    @Override
    public FDate getPreviousKeyWithSameValueBetween(final FDate from, final FDate to, final V value) {
        final FDate adjFrom = adjustKey(from);
        if (adjFrom != null && adjFrom.isBefore(from)) {
            return null;
        }
        final FDate adjTo = adjustKey(to);
        return delegate.getPreviousKeyWithSameValueBetween(adjFrom, adjTo, value);
    }

    @Override
    public V getPreviousValueWithSameValueBetween(final FDate from, final FDate to, final V value) {
        final FDate adjFrom = adjustKey(from);
        if (adjFrom != null && adjFrom.isBefore(from)) {
            return null;
        }
        final FDate adjTo = adjustKey(to);
        return delegate.getPreviousValueWithSameValueBetween(adjFrom, adjTo, value);
    }

    @Override
    public IGenericHistoricalEntry<V> getPreviousEntryWithSameValueBetween(final FDate from, final FDate to, final V value) {
        final FDate adjFrom = adjustKey(from);
        if (adjFrom != null && adjFrom.isBefore(from)) {
            return null;
        }
        final FDate adjTo = adjustKey(to);
        return delegate.getPreviousEntryWithSameValueBetween(adjFrom, adjTo, value);
    }

    @Override
    public FDate getPreviousKeyWithDifferentValueBetween(final FDate from, final FDate to, final V value) {
        final FDate adjFrom = adjustKey(from);
        if (adjFrom != null && adjFrom.isBefore(from)) {
            return null;
        }
        final FDate adjTo = adjustKey(to);
        return delegate.getPreviousKeyWithDifferentValueBetween(adjFrom, adjTo, value);
    }

    @Override
    public V getPreviousValueWithDifferentValueBetween(final FDate from, final FDate to, final V value) {
        final FDate adjFrom = adjustKey(from);
        if (adjFrom != null && adjFrom.isBefore(from)) {
            return null;
        }
        final FDate adjTo = adjustKey(to);
        return delegate.getPreviousValueWithDifferentValueBetween(adjFrom, adjTo, value);
    }

    @Override
    public IGenericHistoricalEntry<V> getPreviousEntryWithDifferentValueBetween(final FDate from, final FDate to,
            final V value) {
        final FDate adjFrom = adjustKey(from);
        if (adjFrom != null && adjFrom.isBefore(from)) {
            return null;
        }
        final FDate adjTo = adjustKey(to);
        return delegate.getPreviousEntryWithDifferentValueBetween(adjFrom, adjTo, value);
    }

    @Override
    public FDate getPreviousKeyWithSameValue(final FDate key, final int maxShiftBackUnits, final V value) {
        return delegate.getPreviousKeyWithSameValue(adjustKey(key), maxShiftBackUnits, value);
    }

    @Override
    public V getPreviousValueWithSameValue(final FDate key, final int maxShiftBackUnits, final V value) {
        return delegate.getPreviousValueWithSameValue(adjustKey(key), maxShiftBackUnits, value);
    }

    @Override
    public IGenericHistoricalEntry<V> getPreviousEntryWithSameValue(final FDate key, final int maxShiftBackUnits,
            final V value) {
        return delegate.getPreviousEntryWithSameValue(adjustKey(key), maxShiftBackUnits, value);
    }

    @Override
    public FDate getPreviousKeyWithDifferentValue(final FDate key, final int maxShiftBackUnits, final V value) {
        return delegate.getPreviousKeyWithDifferentValue(adjustKey(key), maxShiftBackUnits, value);
    }

    @Override
    public V getPreviousValueWithDifferentValue(final FDate key, final int maxShiftBackUnits, final V value) {
        return delegate.getPreviousValueWithDifferentValue(adjustKey(key), maxShiftBackUnits, value);
    }

    @Override
    public IGenericHistoricalEntry<V> getPreviousEntryWithDifferentValue(final FDate key, final int maxShiftBackUnits,
            final V value) {
        return delegate.getPreviousEntryWithDifferentValue(adjustKey(key), maxShiftBackUnits, value);
    }

    @SuppressWarnings("rawtypes")
    @Override
    public void copyQuerySettings(final IGenericHistoricalCacheQuery copyFrom) {
        delegate.copyQuerySettings(copyFrom);
    }

    @Override
    public GenericHistoricalCacheAssertValue getAssertValue() {
        return delegate.getAssertValue();
    }

    @Override
    public IGenericHistoricalCacheQueryElementFilter<V> getElementFilter() {
        return delegate.getElementFilter();
    }

    @Override
    public void resetQuerySettings() {
        delegate.resetQuerySettings();
    }

    @Override
    public IGenericHistoricalEntry<V> computeEntry(final FDate key) {
        return delegate.computeEntry(alignAndAdjustKey(key));
    }

    @Override
    public FDate computeKey(final FDate key) {
        return delegate.computeKey(alignAndAdjustKey(key));
    }

    @Override
    public V computeValue(final FDate key) {
        return delegate.computeValue(alignAndAdjustKey(key));
    }

}
