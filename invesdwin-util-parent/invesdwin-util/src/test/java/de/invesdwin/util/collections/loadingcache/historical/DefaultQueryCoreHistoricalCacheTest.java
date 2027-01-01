package de.invesdwin.util.collections.loadingcache.historical;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.loadingcache.historical.query.internal.core.DefaultHistoricalCacheQueryCore;
import de.invesdwin.util.collections.loadingcache.historical.query.internal.core.IHistoricalCacheQueryCore;

@NotThreadSafe
public abstract class DefaultQueryCoreHistoricalCacheTest<V> extends AHistoricalCache<V> {

    @Override
    protected IHistoricalCacheQueryCore<V> newQueryCore() {
        return new DefaultHistoricalCacheQueryCore<V>(internalMethods);
    }

}
