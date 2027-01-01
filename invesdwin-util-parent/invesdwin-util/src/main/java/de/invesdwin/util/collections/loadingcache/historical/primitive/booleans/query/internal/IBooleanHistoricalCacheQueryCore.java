package de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.query.internal;

import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanHistoricalCacheInternalMethods;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.IBooleanEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.booleans.query.IBooleanHistoricalCacheQuery;
import de.invesdwin.util.time.date.FDate;

public interface IBooleanHistoricalCacheQueryCore {

    IBooleanEntry getPreviousEntry(IBooleanHistoricalCacheQuery query, FDate key, int shiftBackUnits);

    IGenericIterable<IBooleanEntry> getPreviousEntries(IBooleanHistoricalCacheQuery query, FDate key,
            int shiftBackUnits);

    IBooleanHistoricalCacheInternalMethods getParent();

    void clear();

    void increaseMaximumSize(int maximumSize);

    boolean getValue(IBooleanHistoricalCacheQuery query, FDate key, BooleanHistoricalCacheAssertValue assertValue);

    IBooleanEntry getEntry(IBooleanHistoricalCacheQuery query, FDate key,
            BooleanHistoricalCacheAssertValue assertValue);

    IGenericIterable<IBooleanEntry> getNextEntries(IBooleanHistoricalCacheQuery query, FDate key,
            int shiftForwardUnits);

    IBooleanEntry getNextEntry(IBooleanHistoricalCacheQuery query, FDate key, int shiftForwardUnits);

    IBooleanEntry computeEntry(IBooleanHistoricalCacheQuery query, FDate key,
            BooleanHistoricalCacheAssertValue assertValue);

    void putPrevious(FDate previousKey, boolean value, FDate valueKey);

    void putPreviousKey(FDate previousKey, FDate valueKey);

}
