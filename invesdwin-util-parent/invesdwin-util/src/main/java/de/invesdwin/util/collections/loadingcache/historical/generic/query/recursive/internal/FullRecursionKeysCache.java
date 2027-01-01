package de.invesdwin.util.collections.loadingcache.historical.generic.query.recursive.internal;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.recursive.IGenericRecursiveHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.recursive.pushing.AGenericPushingRecursiveHistoricalCache;
import de.invesdwin.util.time.date.FDate;

@ThreadSafe
final class FullRecursionKeysCache extends AGenericPushingRecursiveHistoricalCache<FullRecursionKeysResult> {

    FullRecursionKeysCache(final IGenericHistoricalCache<?> parent, final int fullRecursionCount) {
        super(parent, fullRecursionCount);
    }

    @Override
    protected FullRecursionKeysResult newResult(final FDate key, final FDate previousKey,
            final IGenericRecursiveHistoricalCacheQuery<FullRecursionKeysResult> recursiveQuery) {
        return new FullRecursionKeysResult(parent, key, previousKey, recursiveQuery, fullRecursionCount, parentQuery);
    }

}
