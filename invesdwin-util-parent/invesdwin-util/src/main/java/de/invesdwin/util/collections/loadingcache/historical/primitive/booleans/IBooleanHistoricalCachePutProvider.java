package de.invesdwin.util.collections.loadingcache.historical.primitive.booleans;

import java.util.Set;

import de.invesdwin.util.collections.loadingcache.historical.listener.IHistoricalCachePutListener;
import de.invesdwin.util.time.date.FDate;

public interface IBooleanHistoricalCachePutProvider {

    void put(FDate newKey, boolean newValue, FDate prevKey, boolean prevValue, boolean notifyPutListeners);

    void put(FDate key, IBooleanHistoricalEntry newEntry, IBooleanHistoricalEntry prevEntry, boolean notifyPutListeners);

    void put(boolean newValue, boolean notifyPutListeners);

    Set<IHistoricalCachePutListener> getPutListeners();

    boolean registerPutListener(IHistoricalCachePutListener l);

    boolean unregisterPutListener(IHistoricalCachePutListener l);

}
