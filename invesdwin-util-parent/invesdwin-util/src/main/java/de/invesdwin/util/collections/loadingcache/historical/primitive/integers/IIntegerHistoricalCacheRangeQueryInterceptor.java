package de.invesdwin.util.collections.loadingcache.historical.primitive.integers;

import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.time.date.FDate;

public interface IIntegerHistoricalCacheRangeQueryInterceptor {

    IGenericIterable<FDate> getKeys(FDate from, FDate to);

    IGenericIterable<IIntegerEntry> getEntries(FDate from, FDate to);

}
