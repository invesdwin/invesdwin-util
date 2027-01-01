package de.invesdwin.util.collections.loadingcache.historical.primitive.integers;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.time.date.FDate;

public interface IIntegerHistoricalCacheRangeQueryInterceptor {

    ICloseableIterable<FDate> getKeys(FDate from, FDate to);

    ICloseableIterable<IIntegerHistoricalEntry> getEntries(FDate from, FDate to);

}
