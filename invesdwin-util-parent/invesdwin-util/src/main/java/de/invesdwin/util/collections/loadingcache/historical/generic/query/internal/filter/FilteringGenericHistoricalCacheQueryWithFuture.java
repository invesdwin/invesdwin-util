package de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.filter;

import de.invesdwin.util.collections.iterable.skip.AFilterSkippingIterable;
import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.collections.iterable.IGenericIterator;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQueryElementFilter;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQueryWithFuture;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.IGenericHistoricalCacheInternalMethods;
import de.invesdwin.util.time.date.FDate;

@Immutable
public class FilteringGenericHistoricalCacheQueryWithFuture<V> extends FilteringGenericHistoricalCacheQuery<V>
        implements IGenericHistoricalCacheQueryWithFuture<V> {

    private final IGenericHistoricalCacheQueryWithFuture<V> delegate;

    protected FilteringGenericHistoricalCacheQueryWithFuture(final IGenericHistoricalCacheInternalMethods<V> internalMethods,
            final IGenericHistoricalCacheQueryWithFuture<V> delegate) {
        super(internalMethods, delegate);
        this.delegate = delegate;
    }

    @Override
    public IGenericHistoricalCacheQueryWithFuture<V> setElementFilter(
            final IGenericHistoricalCacheQueryElementFilter<V> elementFilter) {
        delegate.setElementFilter(elementFilter);
        return this;
    }

    @Deprecated
    @Override
    public IGenericHistoricalCacheQueryWithFuture<V> setFutureNullEnabled() {
        delegate.setFutureNullEnabled();
        return this;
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
        } else {
            if (shiftForwardUnits == 0) {
                return curKey;
            }
            adjShiftForwardUnits = shiftForwardUnits;
        }
        final FDate result = delegate.getNextKey(curKey, adjShiftForwardUnits);
        if (result == null || result.isBeforeNotNullSafe(key)) {
            return null;
        } else {
            return result;
        }
    }

    @Override
    public V getNextValue(final FDate key, final int shiftForwardUnits) {
        final IGenericHistoricalEntry<V> result = getNextEntry(key, shiftForwardUnits);
        return IGenericHistoricalEntry.unwrapEntryValue(result);
    }

    @Override
    public IGenericHistoricalEntry<V> getNextEntry(final FDate key, final int shiftForwardUnits) {
        final IGenericHistoricalEntry<V> curEntry = getEntry(key);
        if (curEntry == null) {
            return null;
        }
        final int adjShiftForwardUnits;
        if (curEntry.getKey().isBeforeNotNullSafe(key)) {
            adjShiftForwardUnits = shiftForwardUnits + 1;
        } else {
            if (shiftForwardUnits == 0) {
                return curEntry;
            }
            adjShiftForwardUnits = shiftForwardUnits;
        }
        final IGenericHistoricalEntry<V> result = delegate.getNextEntry(curEntry.getKey(), adjShiftForwardUnits);
        if (result == null || result.getKey().isBeforeNotNullSafe(key)) {
            return null;
        } else {
            return result;
        }
    }

    @Override
    public IGenericIterable<V> getNextValues(final FDate key, final int shiftForwardUnits) {
        return new IGenericIterable<V>() {
            @Override
            public IGenericIterator<V> iterator() {
                return new IGenericIterator<V>() {

                    private final IGenericIterator<IGenericHistoricalEntry<V>> entriesIterator;

                    {
                        final IGenericIterable<IGenericHistoricalEntry<V>> entries = IGenericHistoricalEntry
                                .skipEmpty(getNextEntries(key, shiftForwardUnits));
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
    public IGenericIterable<FDate> getNextKeys(final FDate key, final int shiftForwardUnits) {
        /*
         * need to go directly against getKey so that recursive queries work properly with shift keys delegates
         */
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
        final IGenericIterable<FDate> result = delegate.getNextKeys(curKey, adjShiftForwardUnits);
        return new AFilterSkippingIterable<FDate>(result, key, null) {
            @Override
            protected FDate extractEndTime(final FDate element) {
                return element;
            }

            @Override
            protected String getName() {
                return "FilteringGenericHistoricalCacheQueryWithFuture.getNextKeys";
            }
        };
    }

    @Override
    public IGenericIterable<IGenericHistoricalEntry<V>> getNextEntries(final FDate key, final int shiftForwardUnits) {
        final IGenericHistoricalEntry<V> curEntry = getEntry(key);
        if (curEntry == null) {
            return null;
        }
        final int adjShiftForwardUnits;
        if (curEntry.getKey().isBeforeNotNullSafe(key)) {
            adjShiftForwardUnits = shiftForwardUnits + 1;
        } else {
            adjShiftForwardUnits = shiftForwardUnits;
        }
        final IGenericIterable<IGenericHistoricalEntry<V>> result = delegate.getNextEntries(curEntry.getKey(),
                adjShiftForwardUnits);
        return new AFilterSkippingIterable<IGenericHistoricalEntry<V>>(result, key, null) {
            @Override
            protected FDate extractEndTime(final IGenericHistoricalEntry<V> element) {
                return element.getKey();
            }

            @Override
            protected String getName() {
                return "FilteringGenericHistoricalCacheQueryWithFuture.getNextEntries";
            }
        };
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
        } else {
            if (shiftForwardUnits == 0) {
                return curKey;
            }
            adjShiftForwardUnits = shiftForwardUnits;
        }
        final FDate result = delegate.getNextKeyCached(curKey, adjShiftForwardUnits);
        if (result == null || result.isBeforeNotNullSafe(key)) {
            return null;
        } else {
            return result;
        }
    }

    @Override
    public V getNextValueCached(final FDate key, final int shiftForwardUnits) {
        final IGenericHistoricalEntry<V> result = getNextEntryCached(key, shiftForwardUnits);
        return IGenericHistoricalEntry.unwrapEntryValue(result);
    }

    @Override
    public IGenericHistoricalEntry<V> getNextEntryCached(final FDate key, final int shiftForwardUnits) {
        final IGenericHistoricalEntry<V> curEntry = getEntry(key);
        if (curEntry == null) {
            return null;
        }
        final int adjShiftForwardUnits;
        if (curEntry.getKey().isBeforeNotNullSafe(key)) {
            adjShiftForwardUnits = shiftForwardUnits + 1;
        } else {
            if (shiftForwardUnits == 0) {
                return curEntry;
            }
            adjShiftForwardUnits = shiftForwardUnits;
        }
        final IGenericHistoricalEntry<V> result = delegate.getNextEntryCached(curEntry.getKey(), adjShiftForwardUnits);
        if (result == null || result.getKey().isBeforeNotNullSafe(key)) {
            return null;
        } else {
            return result;
        }
    }

    @Override
    public IGenericIterable<V> getNextValuesCached(final FDate key, final int shiftForwardUnits) {
        return new IGenericIterable<V>() {
            @Override
            public IGenericIterator<V> iterator() {
                return new IGenericIterator<V>() {

                    private final IGenericIterator<IGenericHistoricalEntry<V>> entriesIterator;

                    {
                        final IGenericIterable<IGenericHistoricalEntry<V>> entries = IGenericHistoricalEntry
                                .skipEmpty(getNextEntriesCached(key, shiftForwardUnits));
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
    public IGenericIterable<FDate> getNextKeysCached(final FDate key, final int shiftForwardUnits) {
        /*
         * need to go directly against getKey so that recursive queries work properly with shift keys delegates
         */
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
        final IGenericIterable<FDate> result = delegate.getNextKeysCached(curKey, adjShiftForwardUnits);
        return new AFilterSkippingIterable<FDate>(result, key, null) {
            @Override
            protected FDate extractEndTime(final FDate element) {
                return element;
            }

            @Override
            protected String getName() {
                return "FilteringGenericHistoricalCacheQueryWithFuture.getNextKeysCached";
            }
        };
    }

    @Override
    public IGenericIterable<IGenericHistoricalEntry<V>> getNextEntriesCached(final FDate key, final int shiftForwardUnits) {
        final IGenericHistoricalEntry<V> curEntry = getEntry(key);
        if (curEntry == null) {
            return null;
        }
        final int adjShiftForwardUnits;
        if (curEntry.getKey().isBeforeNotNullSafe(key)) {
            adjShiftForwardUnits = shiftForwardUnits + 1;
        } else {
            adjShiftForwardUnits = shiftForwardUnits;
        }
        final IGenericIterable<IGenericHistoricalEntry<V>> result = delegate.getNextEntriesCached(curEntry.getKey(),
                adjShiftForwardUnits);
        return new AFilterSkippingIterable<IGenericHistoricalEntry<V>>(result, key, null) {
            @Override
            protected FDate extractEndTime(final IGenericHistoricalEntry<V> element) {
                return element.getKey();
            }

            @Override
            protected String getName() {
                return "FilteringGenericHistoricalCacheQueryWithFuture.getNextEntriesCached";
            }
        };
    }

    @Override
    protected FilteringGenericHistoricalCacheQueryWithFuture<V> newFutureQuery() {
        return this;
    }

}
