package de.invesdwin.util.collections.loadingcache.historical.primitive.booleans;

import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.time.date.FDate;

public interface IBooleanHistoricalCacheRangeQueryInterceptor {

    IGenericIterable<FDate> getKeys(FDate from, FDate to);

    IGenericIterable<IBooleanEntry> getEntries(FDate from, FDate to);

}
