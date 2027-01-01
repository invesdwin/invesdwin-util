package de.invesdwin.util.collections.loadingcache.historical.generic.key.internal;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.ImmutableGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.IGenericHistoricalCacheShiftKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQuery;
import de.invesdwin.util.time.date.FDate;

@Immutable
public final class DelegateGenericHistoricalCacheShiftKeyProvider<V> implements IGenericHistoricalCacheShiftKeyProvider<V> {

    private final de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.IGenericHistoricalCacheInternalMethods<V> parent;
    private final IGenericHistoricalCache<V> delegateCache;
    private final IGenericHistoricalCacheShiftKeyProvider<V> delegate;

    private DelegateGenericHistoricalCacheShiftKeyProvider(
            final de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.IGenericHistoricalCacheInternalMethods<V> parent,
            final IGenericHistoricalCache<V> delegateCache, final IGenericHistoricalCacheShiftKeyProvider<V> delegate) {
        this.parent = parent;
        this.delegateCache = delegateCache;
        this.delegate = delegate;
    }

    @Override
    public IGenericHistoricalCache<?> getParent() {
        return delegateCache;
    }

    @Override
    public FDate calculatePreviousKey(final FDate key) {
        final FDate prevKey = delegate.calculatePreviousKey(key);
        final FDate adjKey = delegateCache.getAdjustKeyProvider().newAlreadyAdjustedKey(prevKey);
        return adjKey;
    }

    @Override
    public FDate calculateNextKey(final FDate key) {
        final FDate nextKey = delegate.calculateNextKey(key);
        final FDate adjKey = delegateCache.getAdjustKeyProvider().newAlreadyAdjustedKey(nextKey);
        return adjKey;
    }

    @Override
    public void clear() {
        delegateCache.clear();
    }

    @Override
    public IGenericHistoricalCacheQuery<?> newKeysQueryInterceptor() {
        return delegateCache.query();
    }

    @Override
    public boolean hasKeysQueryInterceptor() {
        return true;
    }

    @Override
    public IGenericHistoricalEntry<V> put(final FDate previousKey, final FDate valueKey, final V value,
            final IGenericHistoricalEntry<V> shiftKeyValueEntry, final FDate nextKey) {
        return delegate.put(previousKey, valueKey, null, shiftKeyValueEntry, nextKey);
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    public static <T> DelegateGenericHistoricalCacheShiftKeyProvider<T> maybeWrap(
            final de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.IGenericHistoricalCacheInternalMethods<T> parent,
            final IGenericHistoricalCache delegate) {
        if (delegate.getShiftKeyProvider() instanceof DelegateGenericHistoricalCacheShiftKeyProvider) {
            final DelegateGenericHistoricalCacheShiftKeyProvider provider = (DelegateGenericHistoricalCacheShiftKeyProvider) delegate
                    .getShiftKeyProvider();
            //delegate directly without going the multiple layers, though remember which parent we were delegating so that traversion works properly
            return new DelegateGenericHistoricalCacheShiftKeyProvider(parent, delegate, provider.delegate);
        } else {
            return new DelegateGenericHistoricalCacheShiftKeyProvider(parent, delegate, delegate.getShiftKeyProvider());
        }
    }

    @Override
    public IGenericHistoricalEntry<V> maybeWrap(final FDate key, final V value) {
        //don't use index here
        return ImmutableGenericHistoricalEntry.maybeExtractKey(parent.getParent(), key, value);
    }

    @Override
    public IGenericHistoricalEntry<V> maybeWrap(final FDate key, final IGenericHistoricalEntry<V> value) {
        return value;
    }

    @Override
    public IGenericHistoricalEntry<V> put(final FDate key, final IGenericHistoricalEntry<V> value) {
        final IGenericHistoricalEntry<V> wrapped = maybeWrap(key, value);
        parent.putDirectly(key, wrapped);
        return wrapped;
    }

    @Override
    public IGenericHistoricalEntry<V> put(final FDate key, final V value) {
        final IGenericHistoricalEntry<V> wrapped = maybeWrap(key, value);
        parent.putDirectly(key, wrapped);
        return wrapped;
    }

}
