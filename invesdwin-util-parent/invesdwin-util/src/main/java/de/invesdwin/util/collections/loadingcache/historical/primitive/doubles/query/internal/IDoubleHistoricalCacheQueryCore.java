package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query.internal;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleHistoricalCacheInternalMethods;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query.IDoubleHistoricalCacheQuery;
import de.invesdwin.util.time.date.FDate;

public interface IDoubleHistoricalCacheQueryCore {

    IDoubleHistoricalEntry getPreviousEntry(IDoubleHistoricalCacheQuery query, FDate key, int shiftBackUnits);

    ICloseableIterable<IDoubleHistoricalEntry> getPreviousEntries(IDoubleHistoricalCacheQuery query, FDate key,
            int shiftBackUnits);

    IDoubleHistoricalCacheInternalMethods getParent();

    void clear();

    void increaseMaximumSize(int maximumSize);

    double getValue(IDoubleHistoricalCacheQuery query, FDate key, DoubleHistoricalCacheAssertValue assertValue);

    IDoubleHistoricalEntry getEntry(IDoubleHistoricalCacheQuery query, FDate key,
            DoubleHistoricalCacheAssertValue assertValue);

    ICloseableIterable<IDoubleHistoricalEntry> getNextEntries(IDoubleHistoricalCacheQuery query, FDate key,
            int shiftForwardUnits);

    IDoubleHistoricalEntry getNextEntry(IDoubleHistoricalCacheQuery query, FDate key, int shiftForwardUnits);

    IDoubleHistoricalEntry computeEntry(IDoubleHistoricalCacheQuery query, FDate key,
            DoubleHistoricalCacheAssertValue assertValue);

    void putPrevious(FDate previousKey, double value, FDate valueKey);

    void putPreviousKey(FDate previousKey, FDate valueKey);

}
