package de.invesdwin.util.collections.loadingcache.historical.primitive.integers;

import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.time.date.FDate;

public interface IIntegerHistoricalCacheNextQueryInterceptor {

    IIntegerEntry getNextEntry(FDate key, int shiftForwardUnits);

    IGenericIterable<IIntegerEntry> getNextEntries(FDate key, int shiftForwardUnits);

}
