package de.invesdwin.util.collections.loadingcache.historical.primitive.integers.query.internal;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerHistoricalCacheInternalMethods;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.query.IIntegerHistoricalCacheQuery;
import de.invesdwin.util.time.date.FDate;

public interface IIntegerHistoricalCacheQueryCore {

    IIntegerHistoricalEntry getPreviousEntry(IIntegerHistoricalCacheQuery query, FDate key, int shiftBackUnits);

    ICloseableIterable<IIntegerHistoricalEntry> getPreviousEntries(IIntegerHistoricalCacheQuery query, FDate key,
            int shiftBackUnits);

    IIntegerHistoricalCacheInternalMethods getParent();

    void clear();

    void increaseMaximumSize(int maximumSize);

    int getValue(IIntegerHistoricalCacheQuery query, FDate key, IntegerHistoricalCacheAssertValue assertValue);

    IIntegerHistoricalEntry getEntry(IIntegerHistoricalCacheQuery query, FDate key,
            IntegerHistoricalCacheAssertValue assertValue);

    ICloseableIterable<IIntegerHistoricalEntry> getNextEntries(IIntegerHistoricalCacheQuery query, FDate key,
            int shiftForwardUnits);

    IIntegerHistoricalEntry getNextEntry(IIntegerHistoricalCacheQuery query, FDate key, int shiftForwardUnits);

    IIntegerHistoricalEntry computeEntry(IIntegerHistoricalCacheQuery query, FDate key,
            IntegerHistoricalCacheAssertValue assertValue);

    void putPrevious(FDate previousKey, int value, FDate valueKey);

    void putPreviousKey(FDate previousKey, FDate valueKey);

}
