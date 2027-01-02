package de.invesdwin.util.collections.loadingcache.historical.primitive.integers.query.core;

import de.invesdwin.util.collections.loadingcache.historical.primitive.IPrimitiveHistoricalCacheQueryCore;
import de.invesdwin.util.collections.loadingcache.historical.query.HistoricalCacheAssertValue;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerHistoricalCacheInternalMethods;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.query.IIntegerHistoricalCacheQuery;
import de.invesdwin.util.time.date.FDate;

public interface IIntegerHistoricalCacheQueryCore
        extends IPrimitiveHistoricalCacheQueryCore<IIntegerEntry, IIntegerHistoricalCacheQuery, IIntegerHistoricalCacheInternalMethods> {

    int getValue(IIntegerHistoricalCacheQuery query, FDate key, HistoricalCacheAssertValue assertValue);

    void putPrevious(FDate previousKey, int value, FDate valueKey);

}
