package de.invesdwin.util.collections.loadingcache.historical.generic.key.internal;

import java.util.Map.Entry;
import java.util.Set;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.loadingcache.historical.generic.key.IGenericHistoricalCachePutProvider;
import de.invesdwin.util.collections.loadingcache.historical.listener.IHistoricalCachePutListener;
import de.invesdwin.util.time.date.FDate;

@Immutable
public final class DelegateGenericHistoricalCachePutProvider<V> implements IGenericHistoricalCachePutProvider<V> {

    private final IGenericHistoricalCachePutProvider<V> delegate;

    private DelegateGenericHistoricalCachePutProvider(final IGenericHistoricalCachePutProvider<V> delegate) {
        this.delegate = delegate;
    }

    @Override
    public void put(final FDate newKey, final V newValue, final FDate prevKey, final V prevValue,
            final boolean notifyPutListeners) {
        delegate.put(newKey, newValue, prevKey, prevValue, notifyPutListeners);
    }

    @Override
    public void put(final V newValue, final V prevValue, final boolean notifyPutListeners) {
        delegate.put(newValue, prevValue, notifyPutListeners);
    }

    @Override
    public void put(final Entry<FDate, V> newEntry, final Entry<FDate, V> prevEntry, final boolean notifyPutListeners) {
        delegate.put(newEntry, prevEntry, notifyPutListeners);
    }

    @Override
    public Set<IHistoricalCachePutListener> getPutListeners() {
        return delegate.getPutListeners();
    }

    @Override
    public boolean registerPutListener(final IHistoricalCachePutListener l) {
        return delegate.registerPutListener(l);
    }

    @Override
    public boolean unregisterPutListener(final IHistoricalCachePutListener l) {
        return delegate.unregisterPutListener(l);
    }

    @SuppressWarnings("unchecked")
    public static <T> DelegateGenericHistoricalCachePutProvider<T> maybeWrap(
            final IGenericHistoricalCachePutProvider<? extends T> delegate) {
        if (delegate instanceof DelegateGenericHistoricalCachePutProvider) {
            return (DelegateGenericHistoricalCachePutProvider<T>) delegate;
        } else {
            return new DelegateGenericHistoricalCachePutProvider<T>((IGenericHistoricalCachePutProvider<T>) delegate);
        }
    }

}
