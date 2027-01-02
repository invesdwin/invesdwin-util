package de.invesdwin.util.collections.loadingcache.historical.primitive;

import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.collections.loadingcache.historical.query.HistoricalCacheAssertValue;
import de.invesdwin.util.time.date.FDate;

public interface IPrimitiveHistoricalCacheQueryCore<
        E extends IPrimitiveHistoricalEntry,
        Q extends IPrimitiveHistoricalCacheQuery<E>,
        P extends IPrimitiveHistoricalCacheInternalMethods<E>> {

    P getParent();

    void clear();

    void increaseMaximumSize(int maximumSize);

    E getEntry(Q query, FDate key, HistoricalCacheAssertValue assertValue);

    E getPreviousEntry(Q query, FDate key, int shiftBackUnits);

    IGenericIterable<E> getPreviousEntries(Q query, FDate key, int shiftBackUnits);

    E getNextEntry(Q query, FDate key, int shiftForwardUnits);

    IGenericIterable<E> getNextEntries(Q query, FDate key, int shiftForwardUnits);

    E computeEntry(Q query, FDate key, HistoricalCacheAssertValue assertValue);

    void putPreviousKey(FDate previousKey, FDate valueKey);

}
