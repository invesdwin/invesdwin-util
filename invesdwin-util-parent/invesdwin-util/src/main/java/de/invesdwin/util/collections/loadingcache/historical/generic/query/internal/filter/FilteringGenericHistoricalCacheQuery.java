package de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.filter;

import de.invesdwin.util.collections.iterable.skip.AFilterSkippingIterable;
import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.collections.iterable.IGenericIterator;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQueryElementFilter;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQueryWithFuture;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.GenericHistoricalCacheAssertValue;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.IGenericHistoricalCacheInternalMethods;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;

@Immutable
public class FilteringGenericHistoricalCacheQuery<V> implements IGenericHistoricalCacheQuery<V> {

    private final IGenericHistoricalCacheInternalMethods<V> internalMethods;
    private final IGenericHistoricalCacheQuery<V> delegate;

    public FilteringGenericHistoricalCacheQuery(final IGenericHistoricalCacheInternalMethods<V> internalMethods,
            final IGenericHistoricalCacheQuery<V> delegate) {
        this.internalMethods = internalMethods;
        this.delegate = delegate;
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

    protected FilteringGenericHistoricalCacheQueryWithFuture<V> newFutureQuery() {
        return new FilteringGenericHistoricalCacheQueryWithFuture<V>(internalMethods, delegate.setFutureEnabled());
    }

    @Override
    public IEvaluateGenericFDate<IGenericHistoricalEntry<V>> newGetEntry() {
        return delegate.newGetEntry();
    }

    @Override
    public IEvaluateGenericFDate<FDate> newGetKey() {
        return delegate.newGetKey();
    }

    @Override
    public IEvaluateGenericFDate<V> newGetValue() {
        return delegate.newGetValue();
    }

    @Override
    public IGenericHistoricalEntry<V> getEntry(final FDate key) {
        return delegate.getEntry(key);
    }

    @Override
    public IGenericHistoricalEntry<V> getEntryIfPresent(final FDate key) {
        return delegate.getEntryIfPresent(key);
    }

    @Override
    public V getValue(final FDate key) {
        return delegate.getValue(key);
    }

    @Override
    public IGenericIterable<IGenericHistoricalEntry<V>> getEntries(final Iterable<FDate> keys) {
        return delegate.getEntries(keys);
    }

    @Override
    public IGenericIterable<V> getValues(final Iterable<FDate> keys) {
        return delegate.getValues(keys);
    }

    @Override
    public FDate getKey(final FDate key) {
        return delegate.getKey(key);
    }

    @Override
    public FDate getPreviousKey(final FDate key, final int shiftBackUnits) {
        final FDate result = delegate.getPreviousKey(key, shiftBackUnits);
        if (result == null || result.isAfterNotNullSafe(key)) {
            //prevent nullpointers
            return key;
        } else {
            return result;
        }
    }

    @Override
    public IGenericIterable<FDate> getPreviousKeys(final FDate key, final int shiftBackUnits) {
        /*
         * need to go directly against getKey so that recursive queries work properly with shift keys delegates
         */
        final IGenericIterable<FDate> result = delegate.getPreviousKeys(key, shiftBackUnits);
        return new AFilterSkippingIterable<FDate>(result, null, key) {
            @Override
            protected FDate extractEndTime(final FDate element) {
                return element;
            }

            @Override
            protected String getName() {
                return "FilteringGenericHistoricalCacheQuery.getPreviousKeys";
            }
        };
    }

    @Override
    public IGenericHistoricalEntry<V> getPreviousEntry(final FDate key, final int shiftBackUnits) {
        final IGenericHistoricalEntry<V> result = delegate.getPreviousEntry(key, shiftBackUnits);
        if (result == null || result.getKey().isAfterNotNullSafe(key)) {
            return null;
        } else {
            return result;
        }
    }

    @Override
    public V getPreviousValue(final FDate key, final int shiftBackUnits) {
        final IGenericHistoricalEntry<V> result = getPreviousEntry(key, shiftBackUnits);
        return IGenericHistoricalEntry.unwrapEntryValue(result);
    }

    @Override
    public IGenericIterable<IGenericHistoricalEntry<V>> getPreviousEntries(final FDate key, final int shiftBackUnits) {
        final IGenericIterable<IGenericHistoricalEntry<V>> result = delegate.getPreviousEntries(key, shiftBackUnits);
        return new AFilterSkippingIterable<IGenericHistoricalEntry<V>>(result, null, key) {
            @Override
            protected FDate extractEndTime(final IGenericHistoricalEntry<V> element) {
                return element.getKey();
            }

            @Override
            protected String getName() {
                return "FilteringGenericHistoricalCacheQuery.getPreviousEntries";
            }
        };
    }

    @Override
    public IGenericIterable<V> getPreviousValues(final FDate key, final int shiftBackUnits) {
        return new IGenericIterable<V>() {
            @Override
            public IGenericIterator<V> iterator() {
                return new IGenericIterator<V>() {

                    private final IGenericIterator<IGenericHistoricalEntry<V>> entriesIterator;

                    {
                        final IGenericIterable<IGenericHistoricalEntry<V>> entries = IGenericHistoricalEntry
                                .skipEmpty(getPreviousEntries(key, shiftBackUnits));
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
    public IGenericIterable<FDate> getKeys(final FDate from, final FDate to) {
        return new AFilterSkippingIterable<FDate>(delegate.getKeys(from, to), from, to) {
            @Override
            protected FDate extractEndTime(final FDate element) {
                return element;
            }

            @Override
            protected String getName() {
                return "FilteringGenericHistoricalCacheQuery.getKeys";
            }
        };
    }

    @Override
    public IGenericIterable<IGenericHistoricalEntry<V>> getEntries(final FDate from, final FDate to) {
        return new AFilterSkippingIterable<IGenericHistoricalEntry<V>>(delegate.getEntries(from, to), from, to) {
            @Override
            protected FDate extractEndTime(final IGenericHistoricalEntry<V> element) {
                return element.getKey();
            }

            @Override
            protected String getName() {
                return "FilteringGenericHistoricalCacheQuery.getEntries";
            }
        };
    }

    @Override
    public IGenericIterable<V> getValues(final FDate from, final FDate to) {
        return new IGenericIterable<V>() {
            @Override
            public IGenericIterator<V> iterator() {
                return new IGenericIterator<V>() {

                    private final IGenericIterator<IGenericHistoricalEntry<V>> entriesIterator;

                    {
                        final IGenericIterable<IGenericHistoricalEntry<V>> entries = IGenericHistoricalEntry
                                .skipEmpty(getEntries(from, to));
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
        return delegate.size(from, to);
    }

    @Override
    public long sizeCached(final FDate from, final FDate to) {
        return delegate.sizeCached(from, to);
    }

    @Override
    public IGenericIterable<FDate> getKeysCached(final FDate from, final FDate to) {
        return new AFilterSkippingIterable<FDate>(delegate.getKeysCached(from, to), from, to) {
            @Override
            protected FDate extractEndTime(final FDate element) {
                return element;
            }

            @Override
            protected String getName() {
                return "FilteringGenericHistoricalCacheQuery.getKeysCached";
            }
        };
    }

    @Override
    public IGenericIterable<IGenericHistoricalEntry<V>> getEntriesCached(final FDate from, final FDate to) {
        return new AFilterSkippingIterable<IGenericHistoricalEntry<V>>(delegate.getEntriesCached(from, to), from, to) {
            @Override
            protected FDate extractEndTime(final IGenericHistoricalEntry<V> element) {
                return element.getKey();
            }

            @Override
            protected String getName() {
                return "FilteringGenericHistoricalCacheQuery.getEntriesCached";
            }
        };
    }

    @Override
    public IGenericIterable<V> getValuesCached(final FDate from, final FDate to) {
        return new IGenericIterable<V>() {
            @Override
            public IGenericIterator<V> iterator() {
                return new IGenericIterator<V>() {

                    private final IGenericIterator<IGenericHistoricalEntry<V>> entriesIterator;

                    {
                        final IGenericIterable<IGenericHistoricalEntry<V>> entries = IGenericHistoricalEntry
                                .skipEmpty(getEntriesCached(from, to));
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
    public FDate getPreviousKeyWithSameValueBetween(final FDate from, final FDate to, final V value) {
        final FDate result = delegate.getPreviousKeyWithSameValueBetween(from, to, value);
        if (result == null || (result.isBeforeNotNullSafe(from) || result.isAfterNotNullSafe(to))) {
            return null;
        } else {
            return result;
        }
    }

    @Override
    public V getPreviousValueWithSameValueBetween(final FDate from, final FDate to, final V value) {
        final IGenericHistoricalEntry<V> result = getPreviousEntryWithSameValueBetween(from, to, value);
        return IGenericHistoricalEntry.unwrapEntryValue(result);
    }

    @Override
    public IGenericHistoricalEntry<V> getPreviousEntryWithSameValueBetween(final FDate from, final FDate to, final V value) {
        final IGenericHistoricalEntry<V> result = delegate.getPreviousEntryWithSameValueBetween(from, to, value);
        if (result == null || (result.getKey().isBeforeNotNullSafe(from) || result.getKey().isAfterNotNullSafe(to))) {
            return null;
        } else {
            return result;
        }
    }

    @Override
    public FDate getPreviousKeyWithDifferentValueBetween(final FDate from, final FDate to, final V value) {
        final FDate result = delegate.getPreviousKeyWithDifferentValueBetween(from, to, value);
        if (result == null || (result.isBeforeNotNullSafe(from) || result.isAfterNotNullSafe(to))) {
            return null;
        } else {
            return result;
        }
    }

    @Override
    public V getPreviousValueWithDifferentValueBetween(final FDate from, final FDate to, final V value) {
        final IGenericHistoricalEntry<V> result = getPreviousEntryWithDifferentValueBetween(from, to, value);
        return IGenericHistoricalEntry.unwrapEntryValue(result);
    }

    @Override
    public IGenericHistoricalEntry<V> getPreviousEntryWithDifferentValueBetween(final FDate from, final FDate to,
            final V value) {
        final IGenericHistoricalEntry<V> result = delegate.getPreviousEntryWithDifferentValueBetween(from, to, value);
        if (result == null || (result.getKey().isBeforeNotNullSafe(from) || result.getKey().isAfterNotNullSafe(to))) {
            return null;
        } else {
            return result;
        }
    }

    @Override
    public FDate getPreviousKeyWithSameValue(final FDate key, final int maxShiftBackUnits, final V value) {
        final FDate result = delegate.getPreviousKeyWithSameValue(key, maxShiftBackUnits, value);
        if (result == null || result.isAfterNotNullSafe(key)) {
            return null;
        } else {
            return result;
        }
    }

    @Override
    public V getPreviousValueWithSameValue(final FDate key, final int maxShiftBackUnits, final V value) {
        final IGenericHistoricalEntry<V> result = getPreviousEntryWithSameValue(key, maxShiftBackUnits, value);
        return IGenericHistoricalEntry.unwrapEntryValue(result);
    }

    @Override
    public IGenericHistoricalEntry<V> getPreviousEntryWithSameValue(final FDate key, final int maxShiftBackUnits,
            final V value) {
        final IGenericHistoricalEntry<V> result = delegate.getPreviousEntryWithSameValue(key, maxShiftBackUnits, value);
        if (result == null || result.getKey().isAfterNotNullSafe(key)) {
            return null;
        } else {
            return result;
        }
    }

    @Override
    public FDate getPreviousKeyWithDifferentValue(final FDate key, final int maxShiftBackUnits, final V value) {
        final FDate result = delegate.getPreviousKeyWithDifferentValue(key, maxShiftBackUnits, value);
        if (result == null || result.isAfterNotNullSafe(key)) {
            return null;
        } else {
            return result;
        }
    }

    @Override
    public V getPreviousValueWithDifferentValue(final FDate key, final int maxShiftBackUnits, final V value) {
        final IGenericHistoricalEntry<V> result = getPreviousEntryWithDifferentValue(key, maxShiftBackUnits, value);
        return IGenericHistoricalEntry.unwrapEntryValue(result);
    }

    @Override
    public IGenericHistoricalEntry<V> getPreviousEntryWithDifferentValue(final FDate key, final int maxShiftBackUnits,
            final V value) {
        final IGenericHistoricalEntry<V> result = delegate.getPreviousEntryWithDifferentValue(key, maxShiftBackUnits, value);
        if (result == null || result.getKey().isAfterNotNullSafe(key)) {
            return null;
        } else {
            return result;
        }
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
        return delegate.computeEntry(key);
    }

    @Override
    public FDate computeKey(final FDate key) {
        return delegate.computeKey(key);
    }

    @Override
    public V computeValue(final FDate key) {
        return delegate.computeValue(key);
    }

}
