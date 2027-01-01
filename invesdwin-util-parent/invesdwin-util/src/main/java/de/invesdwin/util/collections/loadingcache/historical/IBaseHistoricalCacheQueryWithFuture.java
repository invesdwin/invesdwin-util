package de.invesdwin.util.collections.loadingcache.historical;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.time.date.FDate;

public interface IBaseHistoricalCacheQueryWithFuture extends IBaseHistoricalCacheQuery {

    FDate getNextKey(FDate key, int shiftForwardUnits);

    ICloseableIterable<FDate> getNextKeys(FDate key, int shiftForwardUnits);

    FDate getNextKeyCached(FDate key, int shiftForwardUnits);

    ICloseableIterable<FDate> getNextKeysCached(FDate key, int shiftForwardUnits);

}
