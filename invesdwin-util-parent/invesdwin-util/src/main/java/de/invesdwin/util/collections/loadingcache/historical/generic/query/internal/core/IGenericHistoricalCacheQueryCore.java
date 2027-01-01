package de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core;

import java.util.List;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.FilterDuplicateKeysList;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.GenericHistoricalCacheAssertValue;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.GenericHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.IGenericHistoricalCacheInternalMethods;
import de.invesdwin.util.time.date.FDate;

public interface IGenericHistoricalCacheQueryCore<V> {

    IGenericHistoricalEntry<V> getPreviousEntry(IGenericHistoricalCacheQueryInternalMethods<V> query, FDate key, int shiftBackUnits);

    ICloseableIterable<IGenericHistoricalEntry<V>> getPreviousEntries(IGenericHistoricalCacheQueryInternalMethods<V> query, FDate key,
            int shiftBackUnits);

    IGenericHistoricalCacheInternalMethods<V> getParent();

    void clear();

    void increaseMaximumSize(int maximumSize);

    V getValue(IGenericHistoricalCacheQueryInternalMethods<V> query, FDate key, GenericHistoricalCacheAssertValue assertValue);

    IGenericHistoricalEntry<V> getEntry(IGenericHistoricalCacheQueryInternalMethods<V> query, FDate key,
            GenericHistoricalCacheAssertValue assertValue);

    ICloseableIterable<IGenericHistoricalEntry<V>> getNextEntries(IGenericHistoricalCacheQueryInternalMethods<V> query, FDate key,
            int shiftForwardUnits);

    IGenericHistoricalEntry<V> getNextEntry(IGenericHistoricalCacheQueryInternalMethods<V> query, FDate key, int shiftForwardUnits);

    IGenericHistoricalEntry<V> computeEntry(GenericHistoricalCacheQuery<V> historicalCacheQuery, FDate key,
            GenericHistoricalCacheAssertValue assertValue);

    void putPrevious(FDate previousKey, V value, FDate valueKey);

    void putPreviousKey(FDate previousKey, FDate valueKey);

    default List<IGenericHistoricalEntry<V>> newEntriesList(final int shiftBackUnits) {
        return new FilterDuplicateKeysList<>(shiftBackUnits);
    }

}
