package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query.internal;

import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleHistoricalCacheInternalMethods;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query.IDoubleHistoricalCacheQuery;
import de.invesdwin.util.time.date.FDate;

public interface IDoubleHistoricalCacheQueryCore {

    IDoubleEntry getPreviousEntry(IDoubleHistoricalCacheQuery query, FDate key, int shiftBackUnits);

    IGenericIterable<IDoubleEntry> getPreviousEntries(IDoubleHistoricalCacheQuery query, FDate key,
            int shiftBackUnits);

    IDoubleHistoricalCacheInternalMethods getParent();

    void clear();

    void increaseMaximumSize(int maximumSize);

    double getValue(IDoubleHistoricalCacheQuery query, FDate key, DoubleHistoricalCacheAssertValue assertValue);

    IDoubleEntry getEntry(IDoubleHistoricalCacheQuery query, FDate key,
            DoubleHistoricalCacheAssertValue assertValue);

    IGenericIterable<IDoubleEntry> getNextEntries(IDoubleHistoricalCacheQuery query, FDate key,
            int shiftForwardUnits);

    IDoubleEntry getNextEntry(IDoubleHistoricalCacheQuery query, FDate key, int shiftForwardUnits);

    IDoubleEntry computeEntry(IDoubleHistoricalCacheQuery query, FDate key,
            DoubleHistoricalCacheAssertValue assertValue);

    void putPrevious(FDate previousKey, double value, FDate valueKey);

    void putPreviousKey(FDate previousKey, FDate valueKey);

}
