package de.invesdwin.util.collections.loadingcache.historical.primitive.doubles;

import java.util.Set;

import de.invesdwin.util.collections.loadingcache.historical.listener.IHistoricalCachePutListener;
import de.invesdwin.util.time.date.FDate;

public interface IDoubleHistoricalCachePutProvider {

    void put(FDate newKey, double newValue, FDate prevKey, double prevValue, boolean notifyPutListeners);

    void put(FDate key, IDoubleHistoricalEntry newEntry, IDoubleHistoricalEntry prevEntry, boolean notifyPutListeners);

    void put(double newValue, boolean notifyPutListeners);

    Set<IHistoricalCachePutListener> getPutListeners();

    boolean registerPutListener(IHistoricalCachePutListener l);

    boolean unregisterPutListener(IHistoricalCachePutListener l);

}
