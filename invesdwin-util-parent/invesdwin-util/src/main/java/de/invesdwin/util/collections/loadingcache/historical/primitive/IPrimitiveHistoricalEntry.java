package de.invesdwin.util.collections.loadingcache.historical.primitive;

import de.invesdwin.util.time.date.FDate;

public interface IPrimitiveHistoricalEntry {

    FDate getKey();

    boolean isLoaded();

    boolean isValuePresent();

}
