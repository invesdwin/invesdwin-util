package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.time.date.FDate;

public interface IDoubleHistoricalCacheRangeQueryInterceptor {

    ICloseableIterable<FDate> getKeys(FDate from, FDate to);

    ICloseableIterable<IDoubleHistoricalEntry> getEntries(FDate from, FDate to);

}
