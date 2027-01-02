package de.invesdwin.util.collections.loadingcache.historical.primitive;

import de.invesdwin.util.time.date.FDate;

public interface IIndexedPrimitiveHistoricalEntry extends IPrimitiveHistoricalEntry {

    boolean isPrevKeyComputed();

    FDate getMemoizedPrevKey();

    boolean isNextKeyComputed();

    FDate getMemoizedNextKey();

}
