package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles;

import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.time.date.FDate;

public interface IDoubleHistoricalCacheNextQueryInterceptor {

    IDoubleEntry getNextEntry(FDate key, int shiftForwardUnits);

    IGenericIterable<IDoubleEntry> getNextEntries(FDate key, int shiftForwardUnits);

}
