package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles;

import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.time.date.FDate;

public interface IDoubleHistoricalCacheRangeQueryInterceptor {

    IGenericIterable<FDate> getKeys(FDate from, FDate to);

    IGenericIterable<IDoubleEntry> getEntries(FDate from, FDate to);

}
