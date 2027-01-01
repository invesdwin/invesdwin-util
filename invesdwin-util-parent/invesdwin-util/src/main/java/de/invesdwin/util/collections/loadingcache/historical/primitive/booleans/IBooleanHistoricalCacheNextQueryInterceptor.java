package de.invesdwin.util.collections.loadingcache.historical.primitive.booleans;

import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.time.date.FDate;

public interface IBooleanHistoricalCacheNextQueryInterceptor {

    IBooleanEntry getNextEntry(FDate key, int shiftForwardUnits);

    IGenericIterable<IBooleanEntry> getNextEntries(FDate key, int shiftForwardUnits);

}
