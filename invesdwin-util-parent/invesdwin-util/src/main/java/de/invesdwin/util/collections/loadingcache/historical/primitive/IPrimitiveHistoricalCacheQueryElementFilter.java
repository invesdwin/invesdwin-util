package de.invesdwin.util.collections.loadingcache.historical.primitive;

import de.invesdwin.util.time.date.FDate;

public interface IPrimitiveHistoricalCacheQueryElementFilter<E extends IPrimitiveHistoricalEntry> {

    boolean isValid(FDate valueKey, E entry);

    /**
     * Filters that accept every entry and exist only to disable filtering can opt out of the filter walk explicitly.
     */
    default boolean isDisabled() {
        return false;
    }

}
