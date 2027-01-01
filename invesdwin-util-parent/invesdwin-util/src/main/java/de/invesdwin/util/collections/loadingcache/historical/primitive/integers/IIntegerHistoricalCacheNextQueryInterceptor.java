package de.invesdwin.util.collections.loadingcache.historical.primitive.integers;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.time.date.FDate;

public interface IIntegerHistoricalCacheNextQueryInterceptor {

    IIntegerHistoricalEntry getNextEntry(FDate key, int shiftForwardUnits);

    ICloseableIterable<IIntegerHistoricalEntry> getNextEntries(FDate key, int shiftForwardUnits);

}
