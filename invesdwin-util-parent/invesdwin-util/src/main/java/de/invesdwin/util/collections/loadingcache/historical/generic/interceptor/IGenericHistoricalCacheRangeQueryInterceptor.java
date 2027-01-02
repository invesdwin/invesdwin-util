package de.invesdwin.util.collections.loadingcache.historical.generic.interceptor;

import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.time.date.FDate;

public interface IGenericHistoricalCacheRangeQueryInterceptor<V> {

    IGenericIterable<FDate> getKeys(FDate from, FDate to);

    IGenericIterable<? extends IGenericHistoricalEntry<V>> getEntries(FDate from, FDate to);

}
