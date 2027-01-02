package de.invesdwin.util.collections.loadingcache.historical.generic.query.core;

import de.invesdwin.util.collections.loadingcache.historical.query.HistoricalCacheAssertValue;
import java.util.List;

import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.FilterDuplicateKeysList;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.GenericHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheInternalMethods;
import de.invesdwin.util.time.date.FDate;

public interface IGenericHistoricalCacheQueryCore<V> {

    IGenericHistoricalEntry<V> getPreviousEntry(IGenericHistoricalCacheQueryInternalMethods<V> query, FDate key, int shiftBackUnits);

    IGenericIterable<IGenericHistoricalEntry<V>> getPreviousEntries(IGenericHistoricalCacheQueryInternalMethods<V> query, FDate key,
            int shiftBackUnits);

    IGenericHistoricalCacheInternalMethods<V> getParent();

    void clear();

    void increaseMaximumSize(int maximumSize);

    V getValue(IGenericHistoricalCacheQueryInternalMethods<V> query, FDate key, HistoricalCacheAssertValue assertValue);

    IGenericHistoricalEntry<V> getEntry(IGenericHistoricalCacheQueryInternalMethods<V> query, FDate key,
            HistoricalCacheAssertValue assertValue);

    IGenericIterable<IGenericHistoricalEntry<V>> getNextEntries(IGenericHistoricalCacheQueryInternalMethods<V> query, FDate key,
            int shiftForwardUnits);

    IGenericHistoricalEntry<V> getNextEntry(IGenericHistoricalCacheQueryInternalMethods<V> query, FDate key, int shiftForwardUnits);

    IGenericHistoricalEntry<V> computeEntry(GenericHistoricalCacheQuery<V> historicalCacheQuery, FDate key,
            HistoricalCacheAssertValue assertValue);

    void putPrevious(FDate previousKey, V value, FDate valueKey);

    void putPreviousKey(FDate previousKey, FDate valueKey);

    default List<IGenericHistoricalEntry<V>> newEntriesList(final int shiftBackUnits) {
        return new FilterDuplicateKeysList<>(shiftBackUnits);
    }

}
