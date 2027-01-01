package de.invesdwin.util.collections.loadingcache.historical.generic.interceptor;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.iterable.ICloseableIterator;
import de.invesdwin.util.collections.loadingcache.historical.generic.AGenericHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.time.date.FDate;

@ThreadSafe
public abstract class AGenericHistoricalCacheRangeQueryInterceptor<V> implements IGenericHistoricalCacheRangeQueryInterceptor<V> {

    private final AGenericHistoricalCache<V> parent;

    public AGenericHistoricalCacheRangeQueryInterceptor(final AGenericHistoricalCache<V> parent) {
        this.parent = parent;
    }

    @Override
    public ICloseableIterable<FDate> getKeys(final FDate from, final FDate to) {
        return new ICloseableIterable<FDate>() {
            @Override
            public ICloseableIterator<FDate> iterator() {
                return new ICloseableIterator<FDate>() {
                    private final ICloseableIterator<? extends IGenericHistoricalEntry<V>> entriesIterator = getEntries(from,
                            to).iterator();

                    @Override
                    public boolean hasNext() {
                        return entriesIterator.hasNext();
                    }

                    @Override
                    public FDate next() {
                        final IGenericHistoricalEntry<V> next = entriesIterator.next();
                        if (next == null) {
                            return null;
                        } else {
                            return next.getKey();
                        }
                    }

                    @Override
                    public void close() {
                        entriesIterator.close();
                    }
                };
            }
        };
    }

    @SuppressWarnings("unchecked")
    @Override
    public final ICloseableIterable<IGenericHistoricalEntry<V>> getEntries(final FDate from, final FDate to) {
        return (ICloseableIterable<IGenericHistoricalEntry<V>>) innerGetEntries(from, to);
    }

    protected abstract ICloseableIterable<? extends IGenericHistoricalEntry<V>> innerGetEntries(FDate from, FDate to);

}
