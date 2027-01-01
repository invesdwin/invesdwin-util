package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.time.date.FDate;

public interface IDoubleHistoricalCacheNextQueryInterceptor {

    IDoubleHistoricalEntry getNextEntry(FDate key, int shiftForwardUnits);

    ICloseableIterable<IDoubleHistoricalEntry> getNextEntries(FDate key, int shiftForwardUnits);

}
