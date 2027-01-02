package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query.core;

import de.invesdwin.util.collections.loadingcache.historical.primitive.IPrimitiveHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.IDoubleEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.doubles.query.IDoubleHistoricalCacheQueryElementFilter;

public interface IDoubleHistoricalCacheQueryInternalMethods
        extends IPrimitiveHistoricalCacheQuery<IDoubleEntry> {

    @Override
    IDoubleHistoricalCacheQueryElementFilter getElementFilter();

}
