package de.invesdwin.util.collections.loadingcache.historical.primitive.booleans;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.time.date.FDate;

public interface IBooleanHistoricalCacheNextQueryInterceptor {

    IBooleanHistoricalEntry getNextEntry(FDate key, int shiftForwardUnits);

    ICloseableIterable<IBooleanHistoricalEntry> getNextEntries(FDate key, int shiftForwardUnits);

}
