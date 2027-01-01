package de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.query.internal;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanHistoricalCacheInternalMethods;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.query.IBooleanHistoricalCacheQuery;
import de.invesdwin.util.time.date.FDate;

public interface IBooleanHistoricalCacheQueryCore {

    IBooleanHistoricalEntry getPreviousEntry(IBooleanHistoricalCacheQuery query, FDate key, int shiftBackUnits);

    ICloseableIterable<IBooleanHistoricalEntry> getPreviousEntries(IBooleanHistoricalCacheQuery query, FDate key,
            int shiftBackUnits);

    IBooleanHistoricalCacheInternalMethods getParent();

    void clear();

    void increaseMaximumSize(int maximumSize);

    boolean getValue(IBooleanHistoricalCacheQuery query, FDate key, BooleanHistoricalCacheAssertValue assertValue);

    IBooleanHistoricalEntry getEntry(IBooleanHistoricalCacheQuery query, FDate key,
            BooleanHistoricalCacheAssertValue assertValue);

    ICloseableIterable<IBooleanHistoricalEntry> getNextEntries(IBooleanHistoricalCacheQuery query, FDate key,
            int shiftForwardUnits);

    IBooleanHistoricalEntry getNextEntry(IBooleanHistoricalCacheQuery query, FDate key, int shiftForwardUnits);

    IBooleanHistoricalEntry computeEntry(IBooleanHistoricalCacheQuery query, FDate key,
            BooleanHistoricalCacheAssertValue assertValue);

    void putPrevious(FDate previousKey, boolean value, FDate valueKey);

    void putPreviousKey(FDate previousKey, FDate valueKey);

}
