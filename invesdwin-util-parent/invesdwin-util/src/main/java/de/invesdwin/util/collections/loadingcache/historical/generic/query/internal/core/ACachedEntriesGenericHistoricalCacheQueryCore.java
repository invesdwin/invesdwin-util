package de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.concurrent.GuardedBy;
import javax.annotation.concurrent.ThreadSafe;

import org.apache.commons.lang3.mutable.MutableInt;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.list.Lists;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.ImmutableGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.DisabledGenericHistoricalCacheQueryElementFilter;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQueryElementFilter;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.index.IndexedFDate;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.GenericHistoricalCacheAssertValue;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.GenericHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.IGenericHistoricalCacheInternalMethods;
import de.invesdwin.util.time.date.FDate;

@ThreadSafe
public abstract class ACachedEntriesGenericHistoricalCacheQueryCore<V> implements IGenericHistoricalCacheQueryCore<V> {

    @GuardedBy("cachedQueryActiveLock")
    protected int cachedPreviousEntries_modCount = 0;
    @GuardedBy("cachedQueryActiveLock")
    protected MutableInt cachedPreviousEntries_modIncrementIndex = new MutableInt(0);
    @GuardedBy("cachedQueryActiveLock")
    protected List<IGenericHistoricalEntry<V>> cachedPreviousEntries = new ArrayList<>();
    private final int hashCode = super.hashCode();

    @Override
    public boolean equals(final Object obj) {
        return obj == this;
    }

    @Override
    public int hashCode() {
        return hashCode;
    }

    @Override
    public IGenericHistoricalCacheInternalMethods<V> getParent() {
        return getDelegate().getParent();
    }

    protected abstract IGenericHistoricalCacheQueryCore<V> getDelegate();

    protected boolean isQueryCacheCompatible(final IGenericHistoricalCacheQueryInternalMethods<V> query) {
        final IGenericHistoricalCacheQueryElementFilter<V> elementFilter = query.getElementFilter();
        return elementFilter == null || elementFilter instanceof DisabledGenericHistoricalCacheQueryElementFilter;
    }

    protected IndexedFDate replaceCachedEntries(final FDate key, final List<IGenericHistoricalEntry<V>> trailing) {
        if (trailing.isEmpty() ||
        /*
         * (maybe we went before the first entry) or (maybe we went after the last entry to only fetch one element), so
         * we don't want to throw away a cache that might already be filled
         */
                (trailing.size() == 1 && cachedPreviousEntries.size() > 1)) {
            return null;
        }
        maybeIncreaseMaximumSize(trailing.size());
        cachedPreviousEntries_modCount++;
        cachedPreviousEntries_modIncrementIndex = new MutableInt(0);
        cachedPreviousEntries = new ArrayList<>(trailing.size());
        for (int i = 0; i < trailing.size(); i++) {
            final IGenericHistoricalEntry<V> entry = trailing.get(i);
            final FDate entryKey = entry.getKey();
            final IndexedFDate ownedKey = entryKey instanceof IndexedFDate ? (IndexedFDate) entryKey : null;
            final IndexedFDate indexedKey = ownedKey != null ? ownedKey : IndexedFDate.maybeWrap(entryKey, getParent().isThreadSafe());
            /*
             * Reuse the immutable wrapper only when it already owns this very mutable key object. Reusing a raw-FDate
             * entry would leave its key without the query-core index slot, and refreshing a key owned by other cores
             * only updates this core's slot while IndexedFDate keeps its two identity slots.
             */
            final boolean reuseEntry = entry instanceof ImmutableGenericHistoricalEntry && ownedKey != null
                    && ownedKey == entryKey;
            indexedKey.putQueryCoreIndex(this, cachedPreviousEntries_modCount,
                    i - cachedPreviousEntries_modIncrementIndex.intValue());
            final IGenericHistoricalEntry<V> indexedEntry = reuseEntry ? entry
                    : ImmutableGenericHistoricalEntry.of(indexedKey, entry.getValue());
            cachedPreviousEntries.add(indexedEntry);
            trailing.set(i, indexedEntry);
        }

        //attach indexed key to outer key at least
        final IndexedFDate indexedKey = IndexedFDate.maybeWrap(key, getParent().isThreadSafe());
        indexedKey.putQueryCoreIndex(this, cachedPreviousEntries_modCount,
                cachedPreviousEntries.size() - 1 - cachedPreviousEntries_modIncrementIndex.intValue());
        return indexedKey;
    }

    protected abstract Integer maybeIncreaseMaximumSize(int requiredSize);

    protected abstract int bisect(FDate skippingKeysAbove, List<IGenericHistoricalEntry<V>> list, Integer unitsBack,
            ACachedEntriesGenericHistoricalCacheQueryCore<V> useIndex);

    protected IGenericHistoricalEntry<V> getLastCachedEntry() {
        if (cachedPreviousEntries.isEmpty()) {
            throw new IllegalStateException("lastCachedEntry cannot be retrieved since cachedPreviousEntries is empty");
        }
        return cachedPreviousEntries.get(cachedPreviousEntries.size() - 1);
    }

    protected IGenericHistoricalEntry<V> getFirstCachedEntry() {
        if (cachedPreviousEntries.isEmpty()) {
            throw new IllegalStateException("lastCachedEntry cannot be retrieved since cachedPreviousEntries is empty");
        }
        return cachedPreviousEntries.get(0);
    }

    protected void resetForRetry() {
        getDelegate().clear();
        cachedPreviousEntries = new ArrayList<>(cachedPreviousEntries.size());
        cachedPreviousEntries_modCount++;
        cachedPreviousEntries_modIncrementIndex = new MutableInt(0);
    }

    @Override
    public final V getValue(final IGenericHistoricalCacheQueryInternalMethods<V> query, final FDate key,
            final GenericHistoricalCacheAssertValue assertValue) {
        return getDelegate().getValue(query, key, assertValue);
    }

    @Override
    public final IGenericHistoricalEntry<V> getEntry(final IGenericHistoricalCacheQueryInternalMethods<V> query, final FDate key,
            final GenericHistoricalCacheAssertValue assertValue) {
        return getDelegate().getEntry(query, key, assertValue);
    }

    @Override
    public final IGenericHistoricalEntry<V> computeEntry(final GenericHistoricalCacheQuery<V> historicalCacheQuery, final FDate key,
            final GenericHistoricalCacheAssertValue assertValue) {
        return getDelegate().computeEntry(historicalCacheQuery, key, assertValue);
    }

    @Override
    public final ICloseableIterable<IGenericHistoricalEntry<V>> getNextEntries(
            final IGenericHistoricalCacheQueryInternalMethods<V> query, final FDate key, final int shiftForwardUnits) {
        return getDelegate().getNextEntries(query, key, shiftForwardUnits);
    }

    @Override
    public final IGenericHistoricalEntry<V> getNextEntry(final IGenericHistoricalCacheQueryInternalMethods<V> query, final FDate key,
            final int shiftForwardUnits) {
        return getDelegate().getNextEntry(query, key, shiftForwardUnits);
    }

    protected void appendCachedEntry(final FDate key, final Integer shiftBackUnits,
            final IGenericHistoricalEntry<V> latestEntry) {
        if (latestEntry != null) {
            final IndexedFDate indexedKey = IndexedFDate.maybeWrap(latestEntry.getKey(), getParent().isThreadSafe());
            indexedKey.putQueryCoreIndex(this, cachedPreviousEntries_modCount,
                    cachedPreviousEntries.size() - cachedPreviousEntries_modIncrementIndex.intValue());
            final IGenericHistoricalEntry<V> indexedEntry = ImmutableGenericHistoricalEntry.of(indexedKey, latestEntry.getValue());
            cachedPreviousEntries.add(indexedEntry);

            final Integer maximumSize = getParent().getMaximumSize();
            if (maximumSize != null) {
                //ensure we stay in size limit
                final int removed = Lists.maybeTrimSizeStart(cachedPreviousEntries, maximumSize);
                cachedPreviousEntries_modIncrementIndex.subtract(removed);
            }
        }
        //attach indexed key to outer key at least
        final IndexedFDate indexedKey = IndexedFDate.maybeWrap(key, getParent().isThreadSafe());
        indexedKey.putQueryCoreIndex(this, cachedPreviousEntries_modCount,
                cachedPreviousEntries.size() - 1 - cachedPreviousEntries_modIncrementIndex.intValue());
    }

}
