package de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.adjust;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.iterable.ICloseableIterator;
import de.invesdwin.util.collections.iterable.skip.ASkippingIterable;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQueryElementFilter;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQueryWithFuture;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.GenericHistoricalCacheQueryWithFuture;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.IGenericHistoricalCacheInternalMethods;
import de.invesdwin.util.error.FastNoSuchElementException;
import de.invesdwin.util.time.date.FDate;

@Immutable
public class AdjustingGenericHistoricalCacheQueryWithFuture<V> extends AdjustingGenericHistoricalCacheQuery<V>
        implements IGenericHistoricalCacheQueryWithFuture<V> {

    private final IGenericHistoricalCacheQueryWithFuture<V> delegate;

    public AdjustingGenericHistoricalCacheQueryWithFuture(final IGenericHistoricalCacheInternalMethods<V> internalMethods) {
        this(internalMethods, new GenericHistoricalCacheQueryWithFuture<V>(internalMethods));
    }

    protected AdjustingGenericHistoricalCacheQueryWithFuture(final IGenericHistoricalCacheInternalMethods<V> internalMethods,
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
        final FDate nextKey = delegate.getNextKey(adjustKey(key), shiftForwardUnits);
        if (isFutureKey(nextKey)) {
            return null;
        } else {
            return nextKey;
        }
    }

    @Override
    public ICloseableIterable<FDate> getNextKeys(final FDate key, final int shiftForwardUnits) {
        final ICloseableIterable<FDate> result = delegate.getNextKeys(adjustKey(key), shiftForwardUnits);
        return new ASkippingIterable<FDate>(result) {
            @Override
            protected boolean skip(final FDate element) {
                if (isFutureKey(element)) {
                    throw FastNoSuchElementException.getInstance("future data reached");
                }
                return false;
            }
        };
    }

    @Override
    public IGenericHistoricalEntry<V> getNextEntry(final FDate key, final int shiftForwardUnits) {
        final IGenericHistoricalEntry<V> nextEntry = delegate.getNextEntry(adjustKey(key), shiftForwardUnits);
        if (isFutureEntry(nextEntry)) {
            return null;
        } else {
            return nextEntry;
        }
    }

    @Override
    public ICloseableIterable<V> getNextValues(final FDate key, final int shiftForwardUnits) {
        return new ICloseableIterable<V>() {
            @Override
            public ICloseableIterator<V> iterator() {
                return new ICloseableIterator<V>() {
                    private final ICloseableIterator<IGenericHistoricalEntry<V>> nextEntries = getNextEntries(key,
                            shiftForwardUnits).iterator();

                    @Override
                    public boolean hasNext() {
                        return nextEntries.hasNext();
                    }

                    @Override
                    public V next() {
                        return nextEntries.next().getValue();
                    }

                    @Override
                    public void close() {
                        nextEntries.close();
                    }
                };
            }
        };
    }

    @Override
    public ICloseableIterable<IGenericHistoricalEntry<V>> getNextEntries(final FDate key, final int shiftForwardUnits) {
        final ICloseableIterable<IGenericHistoricalEntry<V>> result = delegate.getNextEntries(adjustKey(key),
                shiftForwardUnits);
        return new ASkippingIterable<IGenericHistoricalEntry<V>>(result) {
            @Override
            protected boolean skip(final IGenericHistoricalEntry<V> element) {
                if (isFutureEntry(element)) {
                    throw FastNoSuchElementException.getInstance("future data reached");
                }
                return false;
            }
        };
    }

    @Override
    public V getNextValue(final FDate key, final int shiftForwardUnits) {
        return IGenericHistoricalEntry.unwrapEntryValue(getNextEntry(key, shiftForwardUnits));
    }

    @Override
    public FDate getNextKeyCached(final FDate key, final int shiftForwardUnits) {
        final FDate nextKey = delegate.getNextKeyCached(adjustKey(key), shiftForwardUnits);
        if (isFutureKey(nextKey)) {
            return null;
        } else {
            return nextKey;
        }
    }

    @Override
    public ICloseableIterable<FDate> getNextKeysCached(final FDate key, final int shiftForwardUnits) {
        final ICloseableIterable<FDate> result = delegate.getNextKeysCached(adjustKey(key), shiftForwardUnits);
        return new ASkippingIterable<FDate>(result) {
            @Override
            protected boolean skip(final FDate element) {
                if (isFutureKey(element)) {
                    throw FastNoSuchElementException.getInstance("future data reached");
                }
                return false;
            }
        };
    }

    @Override
    public IGenericHistoricalEntry<V> getNextEntryCached(final FDate key, final int shiftForwardUnits) {
        final IGenericHistoricalEntry<V> nextEntry = delegate.getNextEntryCached(adjustKey(key), shiftForwardUnits);
        if (isFutureEntry(nextEntry)) {
            return null;
        } else {
            return nextEntry;
        }
    }

    @Override
    public ICloseableIterable<V> getNextValuesCached(final FDate key, final int shiftForwardUnits) {
        return new ICloseableIterable<V>() {
            @Override
            public ICloseableIterator<V> iterator() {
                return new ICloseableIterator<V>() {
                    private final ICloseableIterator<IGenericHistoricalEntry<V>> nextEntries = getNextEntriesCached(key,
                            shiftForwardUnits).iterator();

                    @Override
                    public boolean hasNext() {
                        return nextEntries.hasNext();
                    }

                    @Override
                    public V next() {
                        return nextEntries.next().getValue();
                    }

                    @Override
                    public void close() {
                        nextEntries.close();
                    }
                };
            }
        };
    }

    @Override
    public ICloseableIterable<IGenericHistoricalEntry<V>> getNextEntriesCached(final FDate key, final int shiftForwardUnits) {
        final ICloseableIterable<IGenericHistoricalEntry<V>> result = delegate.getNextEntriesCached(adjustKey(key),
                shiftForwardUnits);
        return new ASkippingIterable<IGenericHistoricalEntry<V>>(result) {
            @Override
            protected boolean skip(final IGenericHistoricalEntry<V> element) {
                if (isFutureEntry(element)) {
                    throw FastNoSuchElementException.getInstance("future data reached");
                }
                return false;
            }
        };
    }

    @Override
    public V getNextValueCached(final FDate key, final int shiftForwardUnits) {
        return IGenericHistoricalEntry.unwrapEntryValue(getNextEntryCached(key, shiftForwardUnits));
    }

    @Override
    protected AdjustingGenericHistoricalCacheQueryWithFuture<V> newFutureQuery() {
        return this;
    }

}
