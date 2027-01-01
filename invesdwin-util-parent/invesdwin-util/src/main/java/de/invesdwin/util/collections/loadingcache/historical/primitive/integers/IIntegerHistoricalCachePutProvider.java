package de.invesdwin.util.collections.loadingcache.historical.primitive.integers;

import java.util.Set;

import de.invesdwin.util.collections.loadingcache.historical.listener.IHistoricalCachePutListener;
import de.invesdwin.util.time.date.FDate;

public interface IIntegerHistoricalCachePutProvider {

    void put(FDate newKey, int newValue, FDate prevKey, int prevValue, boolean notifyPutListeners);

    void put(FDate key, IIntegerHistoricalEntry newEntry, IIntegerHistoricalEntry prevEntry, boolean notifyPutListeners);

    void put(int newValue, boolean notifyPutListeners);

    Set<IHistoricalCachePutListener> getPutListeners();

    boolean registerPutListener(IHistoricalCachePutListener l);

    boolean unregisterPutListener(IHistoricalCachePutListener l);

}
