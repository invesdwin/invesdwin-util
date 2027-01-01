package de.invesdwin.util.collections.loadingcache.historical.generic.interceptor;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.time.date.FDate;

public interface IGenericHistoricalCacheRangeQueryInterceptor<V> {

    ICloseableIterable<FDate> getKeys(FDate from, FDate to);

    ICloseableIterable<? extends IGenericHistoricalEntry<V>> getEntries(FDate from, FDate to);

}
