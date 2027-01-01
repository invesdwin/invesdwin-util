package de.invesdwin.util.collections.loadingcache.historical.generic.query.recursive.internal;


import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.iterable.ICloseableIterator;
import de.invesdwin.util.collections.iterable.buffer.BufferingIterator;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.index.IndexedFDate;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.recursive.IGenericRecursiveHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.recursive.pushing.AGenericPushingRecursiveHistoricalResult;
import de.invesdwin.util.time.date.FDate;

@ThreadSafe
final class FullRecursionKeysResult
        extends AGenericPushingRecursiveHistoricalResult<BufferingIterator<FDate>, FDate, FullRecursionKeysResult> {

    private final IGenericHistoricalCache<?> parent;
    private final int fullRecursionCount;
    private final IGenericHistoricalCacheQuery<?> parentQuery;

    FullRecursionKeysResult(final IGenericHistoricalCache<?> parent, final FDate key, final FDate previousKey,
            final IGenericRecursiveHistoricalCacheQuery<FullRecursionKeysResult> recursiveQuery, final int fullRecursionCount,
            final IGenericHistoricalCacheQuery<?> parentQuery) {
        super(adjustKey(parent, key), adjustKey(parent, previousKey), recursiveQuery);
        this.parent = parent;
        this.fullRecursionCount = fullRecursionCount;
        this.parentQuery = parentQuery;
    }

    protected static IndexedFDate adjustKey(final IGenericHistoricalCache<?> parent, final FDate key) {
        if (key == null) {
            return null;
        }
        return IndexedFDate.maybeWrap(key, parent.isThreadSafe())
                .putExtractedKey(parent.getExtractKeyProvider(), parent.getAdjustKeyProvider(), parent.isThreadSafe());
    }

    public ICloseableIterator<FDate> getFullRecursionKeys() {
        final BufferingIterator<FDate> data = maybeInit();
        return data.snapshot().iterator();
    }

    @Override
    protected BufferingIterator<FDate> initData() {
        final BufferingIterator<FDate> data = new BufferingIterator<>();
        try (ICloseableIterator<FDate> values = parentQuery.getPreviousKeys(key, fullRecursionCount).iterator()) {
            while (values.hasNext()) {
                final FDate next = values.next();
                final IndexedFDate indexedTime = adjustKey(parent, next);
                data.add(indexedTime);
            }
        }
        return data;
    }

    @Override
    protected BufferingIterator<FDate> copyData(final BufferingIterator<FDate> data) {
        return new BufferingIterator<FDate>(data.snapshot());
    }

    @Override
    protected void pushEntry(final BufferingIterator<FDate> data, final FDate nextEntry) {
        final IndexedFDate indexedTime = adjustKey(parent, nextEntry);
        data.add(indexedTime);
        //trim
        while (data.size() > fullRecursionCount) {
            data.next();
        }
    }

    @Override
    public IGenericHistoricalEntry<? extends FullRecursionKeysResult> asHistoricalEntry() {
        return new IGenericHistoricalEntry<FullRecursionKeysResult>() {

            @Override
            public FDate getKey() {
                return FullRecursionKeysResult.this.key;
            }

            @Override
            public FullRecursionKeysResult getValue() {
                return FullRecursionKeysResult.this;
            }

            @Override
            public String toString() {
                return getKey() + " -> " + getValue();
            }
        };
    }

    @Override
    protected FDate getEntry(final FDate key) {
        return parentQuery.getKey(key);
    }

    @Override
    protected FDate extractKey(final FDate entry) {
        return entry;
    }

    @Override
    protected FullRecursionKeysResult getGenericThis() {
        return this;
    }

    @Override
    protected FullRecursionKeysResult newResult(final FDate key, final FDate previousKey,
            final IGenericRecursiveHistoricalCacheQuery<FullRecursionKeysResult> recursiveQuery) {
        return new FullRecursionKeysResult(parent, key, previousKey, recursiveQuery, fullRecursionCount, parentQuery);
    }

    @Override
    protected boolean isEmpty(final BufferingIterator<FDate> data) {
        return data.isEmpty();
    }

}