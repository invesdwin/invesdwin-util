package de.invesdwin.util.collections.loadingcache.historical.key.internal;

import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.factory.ILockCollectionFactory;
import de.invesdwin.util.collections.loadingcache.historical.IHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.IHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.ImmutableHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.key.IHistoricalCacheShiftKeyProvider;
import de.invesdwin.util.collections.loadingcache.historical.listener.IHistoricalCacheOnClearListener;
import de.invesdwin.util.collections.loadingcache.historical.query.IHistoricalCacheQuery;
import de.invesdwin.util.concurrent.lock.ILock;
import de.invesdwin.util.time.date.FDate;

@ThreadSafe
public final class DelegateHistoricalCacheShiftKeyProvider<V> implements IHistoricalCacheShiftKeyProvider<V> {

    private final de.invesdwin.util.collections.loadingcache.historical.query.internal.IHistoricalCacheInternalMethods<V> parent;
    private final IHistoricalCache<V> delegateCache;
    private final IHistoricalCacheShiftKeyProvider<V> delegate;
    private final Map<FDate, Optional<FDate>> prevKeyMemo = new WeakHashMap<>();
    private final Map<FDate, Optional<FDate>> nextKeyMemo = new WeakHashMap<>();
    private final ILock prevKeyMemoLock;
    private final ILock nextKeyMemoLock;
    private final IHistoricalCacheOnClearListener clearListener = new IHistoricalCacheOnClearListener() {
        @Override
        public void onClear() {
            clearMemoizedLinks();
        }
    };

    private DelegateHistoricalCacheShiftKeyProvider(
            final de.invesdwin.util.collections.loadingcache.historical.query.internal.IHistoricalCacheInternalMethods<V> parent,
            final IHistoricalCache<V> delegateCache, final IHistoricalCacheShiftKeyProvider<V> delegate) {
        this.parent = parent;
        this.delegateCache = delegateCache;
        this.delegate = delegate;
        final ILockCollectionFactory lockFactory = ILockCollectionFactory.getInstance(parent.isThreadSafe());
        this.prevKeyMemoLock = lockFactory.newLock("DelegateHistoricalCacheShiftKeyProvider_prevKeyMemo");
        this.nextKeyMemoLock = lockFactory.newLock("DelegateHistoricalCacheShiftKeyProvider_nextKeyMemo");
        delegate.getParent().registerOnClearListener(clearListener);
        parent.getParent().registerOnClearListener(clearListener);
    }

    @Override
    public IHistoricalCache<?> getParent() {
        return delegateCache;
    }

    @Override
    public FDate calculatePreviousKey(final FDate key) {
        final Optional<FDate> memoized = getMemoized(prevKeyMemo, prevKeyMemoLock, key);
        if (memoized != null) {
            return memoized.orElse(null);
        }
        final FDate prevKey = delegate.calculatePreviousKey(key);
        final FDate adjKey = delegateCache.getAdjustKeyProvider().newAlreadyAdjustedKey(prevKey);
        if (adjKey != key) {
            putMemoized(prevKeyMemo, prevKeyMemoLock, key, adjKey);
        }
        return adjKey;
    }

    @Override
    public FDate calculateNextKey(final FDate key) {
        final Optional<FDate> memoized = getMemoized(nextKeyMemo, nextKeyMemoLock, key);
        if (memoized != null) {
            return memoized.orElse(null);
        }
        final FDate nextKey = delegate.calculateNextKey(key);
        final FDate adjKey = delegateCache.getAdjustKeyProvider().newAlreadyAdjustedKey(nextKey);
        if (adjKey != key) {
            putMemoized(nextKeyMemo, nextKeyMemoLock, key, adjKey);
        }
        return adjKey;
    }

    private static Optional<FDate> getMemoized(final Map<FDate, Optional<FDate>> memo, final ILock lock,
            final FDate key) {
        lock.lock();
        try {
            return memo.get(key);
        } finally {
            lock.unlock();
        }
    }

    private static void putMemoized(final Map<FDate, Optional<FDate>> memo, final ILock lock, final FDate key,
            final FDate value) {
        lock.lock();
        try {
            memo.put(key, Optional.ofNullable(value));
        } finally {
            lock.unlock();
        }
    }

    private void clearMemoizedLinks() {
        prevKeyMemoLock.lock();
        try {
            prevKeyMemo.clear();
        } finally {
            prevKeyMemoLock.unlock();
        }
        nextKeyMemoLock.lock();
        try {
            nextKeyMemo.clear();
        } finally {
            nextKeyMemoLock.unlock();
        }
    }

    @Override
    public void clear() {
        clearMemoizedLinks();
        delegateCache.clear();
    }

    @Override
    public IHistoricalCacheQuery<?> newKeysQueryInterceptor() {
        return delegateCache.query();
    }

    @Override
    public boolean hasKeysQueryInterceptor() {
        return true;
    }

    @Override
    public IHistoricalEntry<V> put(final FDate previousKey, final FDate valueKey, final V value,
            final IHistoricalEntry<V> shiftKeyValueEntry, final FDate nextKey) {
        return delegate.put(previousKey, valueKey, null, shiftKeyValueEntry, nextKey);
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    public static <T> DelegateHistoricalCacheShiftKeyProvider<T> maybeWrap(
            final de.invesdwin.util.collections.loadingcache.historical.query.internal.IHistoricalCacheInternalMethods<T> parent,
            final IHistoricalCache delegate) {
        if (delegate.getShiftKeyProvider() instanceof DelegateHistoricalCacheShiftKeyProvider) {
            final DelegateHistoricalCacheShiftKeyProvider provider = (DelegateHistoricalCacheShiftKeyProvider) delegate
                    .getShiftKeyProvider();
            //delegate directly without going the multiple layers, though remember which parent we were delegating so that traversion works properly
            return new DelegateHistoricalCacheShiftKeyProvider(parent, delegate, provider.delegate);
        } else {
            return new DelegateHistoricalCacheShiftKeyProvider(parent, delegate, delegate.getShiftKeyProvider());
        }
    }

    @Override
    public IHistoricalEntry<V> maybeWrap(final FDate key, final V value) {
        //don't use index here
        return ImmutableHistoricalEntry.maybeExtractKey(parent.getParent(), key, value);
    }

    @Override
    public IHistoricalEntry<V> maybeWrap(final FDate key, final IHistoricalEntry<V> value) {
        return value;
    }

    @Override
    public IHistoricalEntry<V> put(final FDate key, final IHistoricalEntry<V> value) {
        final IHistoricalEntry<V> wrapped = maybeWrap(key, value);
        parent.putDirectly(key, wrapped);
        return wrapped;
    }

    @Override
    public IHistoricalEntry<V> put(final FDate key, final V value) {
        final IHistoricalEntry<V> wrapped = maybeWrap(key, value);
        parent.putDirectly(key, wrapped);
        return wrapped;
    }

}
