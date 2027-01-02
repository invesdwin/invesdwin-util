package de.invesdwin.util.collections.loadingcache.historical;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.loadingcache.historical.generic.AGenericHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.core.DefaultGenericHistoricalCacheQueryCore;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.core.IGenericHistoricalCacheQueryCore;

@NotThreadSafe
public abstract class ADefaultQueryCoreHistoricalCacheTest<V> extends AGenericHistoricalCache<V> {

    @Override
    protected IGenericHistoricalCacheQueryCore<V> newQueryCore() {
        return new DefaultGenericHistoricalCacheQueryCore<V>(internalMethods);
    }

}
