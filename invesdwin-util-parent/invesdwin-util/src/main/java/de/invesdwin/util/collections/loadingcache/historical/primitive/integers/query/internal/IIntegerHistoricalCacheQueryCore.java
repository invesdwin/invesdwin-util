package de.invesdwin.util.collections.loadingcache.historical.primitive.integers.query.internal;

import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerHistoricalCacheInternalMethods;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.query.IIntegerHistoricalCacheQuery;
import de.invesdwin.util.time.date.FDate;

public interface IIntegerHistoricalCacheQueryCore {

    IIntegerEntry getPreviousEntry(IIntegerHistoricalCacheQuery query, FDate key, int shiftBackUnits);

    IGenericIterable<IIntegerEntry> getPreviousEntries(IIntegerHistoricalCacheQuery query, FDate key,
            int shiftBackUnits);

    IIntegerHistoricalCacheInternalMethods getParent();

    void clear();

    void increaseMaximumSize(int maximumSize);

    int getValue(IIntegerHistoricalCacheQuery query, FDate key, IntegerHistoricalCacheAssertValue assertValue);

    IIntegerEntry getEntry(IIntegerHistoricalCacheQuery query, FDate key,
            IntegerHistoricalCacheAssertValue assertValue);

    IGenericIterable<IIntegerEntry> getNextEntries(IIntegerHistoricalCacheQuery query, FDate key,
            int shiftForwardUnits);

    IIntegerEntry getNextEntry(IIntegerHistoricalCacheQuery query, FDate key, int shiftForwardUnits);

    IIntegerEntry computeEntry(IIntegerHistoricalCacheQuery query, FDate key,
            IntegerHistoricalCacheAssertValue assertValue);

    void putPrevious(FDate previousKey, int value, FDate valueKey);

    void putPreviousKey(FDate previousKey, FDate valueKey);

}
