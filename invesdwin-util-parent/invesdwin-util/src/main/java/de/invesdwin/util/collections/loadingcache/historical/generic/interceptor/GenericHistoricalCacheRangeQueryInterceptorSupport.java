package de.invesdwin.util.collections.loadingcache.historical.generic.interceptor;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.time.date.FDate;

@NotThreadSafe
public class GenericHistoricalCacheRangeQueryInterceptorSupport<V> implements IGenericHistoricalCacheRangeQueryInterceptor<V> {

    @Override
    public ICloseableIterable<FDate> getKeys(final FDate from, final FDate to) {
        return null;
    }

    @Override
    public ICloseableIterable<IGenericHistoricalEntry<V>> getEntries(final FDate from, final FDate to) {
        return null;
    }

}
