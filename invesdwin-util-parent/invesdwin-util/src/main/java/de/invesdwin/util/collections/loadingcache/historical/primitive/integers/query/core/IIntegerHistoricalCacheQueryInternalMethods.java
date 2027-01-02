package de.invesdwin.util.collections.loadingcache.historical.primitive.integers.query.core;

import de.invesdwin.util.collections.loadingcache.historical.primitive.IPrimitiveHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.IIntegerEntry;
import de.invesdwin.util.collections.loadingcache.historical.primitive.integers.query.IIntegerHistoricalCacheQueryElementFilter;

public interface IIntegerHistoricalCacheQueryInternalMethods
        extends IPrimitiveHistoricalCacheQuery<IIntegerEntry> {

    @Override
    IIntegerHistoricalCacheQueryElementFilter getElementFilter();

}
