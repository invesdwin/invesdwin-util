package de.invesdwin.util.collections.loadingcache.historical.primitive;

import de.invesdwin.util.time.date.FDate;

public interface IPrimitiveHistoricalEntry {

    FDate getKey();

    boolean isLoaded();

    boolean isValuePresent();

    /**
     * Loaded entries carrying the missing sentinel are absent for lookups; unloaded lazy entries stay unresolved.
     */
    default boolean isLoadedMissing() {
        return isLoaded() && !isValuePresent();
    }

}
