package de.invesdwin.util.collections.loadingcache.historical.generic;

import java.util.Optional;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.factory.ILockCollectionFactory;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.IGenericHistoricalCacheInternalMethods;
import de.invesdwin.util.concurrent.lock.ILock;
import de.invesdwin.util.lang.Objects;
import de.invesdwin.util.time.date.FDate;

@ThreadSafe
public final class IndexedGenericHistoricalEntry<V> implements IGenericHistoricalEntry<V> {

    private final int parentIdentityHashCode;
    private final ILock lock;
    private volatile IGenericHistoricalCacheInternalMethods<V> loadValueInternalMethods;
    private volatile FDate key;
    private volatile Optional<V> value;
    private volatile FDate prevKey;
    private volatile FDate nextKey;
    private volatile boolean prevKeyComputed;
    private volatile boolean nextKeyComputed;
    private volatile long valueRevision;
    private volatile long prevRevision;
    private volatile long nextRevision;

    public IndexedGenericHistoricalEntry(final IGenericHistoricalCacheInternalMethods<V> internalMethods, final FDate key) {
        this.parentIdentityHashCode = internalMethods.getParentIdentityHashCode();
        this.lock = newLock(internalMethods);
        this.key = internalMethods.getAdjustKeyProvider().newAlreadyAdjustedKey(key);
        this.loadValueInternalMethods = internalMethods;
    }

    public IndexedGenericHistoricalEntry(final IGenericHistoricalCacheInternalMethods<V> internalMethods, final FDate key,
            final V value) {
        this.parentIdentityHashCode = internalMethods.getParentIdentityHashCode();
        this.lock = newLock(internalMethods);
        this.key = internalMethods.getAdjustKeyProvider().newAlreadyAdjustedKey(key);
        this.value = Optional.ofNullable(value);
    }

    @Override
    public FDate getKey() {
        return key;
    }

    @Override
    public V getValue() {
        final IGenericHistoricalCacheInternalMethods<V> loadValueInternalMethodsCopy = loadValueInternalMethods;
        if (loadValueInternalMethodsCopy != null) {
            //better stay lock-free here to avoid deadlocks (unconfirmed)
            loadValue(loadValueInternalMethodsCopy);
            //prevent memory leak due to reference leak
            loadValueInternalMethods = null;
        }
        return value.orElse(null);
    }

    @Override
    public boolean isValuePresent() {
        return value != null;
    }

    @Override
    public V getValueIfPresent() {
        if (value == null) {
            return null;
        } else {
            return value.orElse(null);
        }
    }

    private ILock newLock(final IGenericHistoricalCacheInternalMethods<V> internalMethods) {
        return ILockCollectionFactory.getInstance(internalMethods.isThreadSafe(), internalMethods.isHighConcurrency())
                .newLock(IndexedGenericHistoricalEntry.class.getSimpleName() + "_" + parentIdentityHashCode);
    }

    public void setValue(final IGenericHistoricalCacheInternalMethods<V> internalMethods, final FDate key, final V value) {
        lock.lock();
        try {
            valueRevision++;
            final FDate adjustedKey = internalMethods.getAdjustKeyProvider().newAlreadyAdjustedKey(key);
            if (!Objects.equals(this.key, adjustedKey)) {
                this.key = adjustedKey;
                this.prevKey = null;
                this.nextKey = null;
                this.prevKeyComputed = false;
                this.nextKeyComputed = false;
                prevRevision++;
                nextRevision++;
            } else {
                this.key = adjustedKey;
            }
            this.value = Optional.ofNullable(value);
        } finally {
            lock.unlock();
        }
    }

    @SuppressWarnings("unchecked")
    private void loadValue(final IGenericHistoricalCacheInternalMethods<V> internalMethods) {
        if (value != null) {
            return;
        }
        final FDate loadingKey = key;
        final long observedRevision = valueRevision;
        final V v = internalMethods.newLoadValue().evaluateGeneric(loadingKey);
        FDate adjustedKey = null;
        if (v != null) {
            final FDate unadj;
            if (v instanceof IGenericHistoricalEntry) {
                final IGenericHistoricalEntry<V> cValue = (IGenericHistoricalEntry<V>) v;
                unadj = cValue.getKey();
            } else if (v instanceof FDate) {
                unadj = (FDate) v;
            } else if (v instanceof IGenericHistoricalValue) {
                final IGenericHistoricalValue<V> cValue = (IGenericHistoricalValue<V>) v;
                final IGenericHistoricalEntry<V> ccValue = (IGenericHistoricalEntry<V>) cValue.asHistoricalEntry();
                unadj = ccValue.getKey();
            } else {
                unadj = internalMethods.extractKey(loadingKey, v);
            }
            adjustedKey = internalMethods.getAdjustKeyProvider().newAlreadyAdjustedKey(unadj);
        }
        lock.lock();
        try {
            if (value != null || observedRevision != valueRevision) {
                return;
            }
            value = Optional.ofNullable(v);
            if (v != null) {
                key = adjustedKey;
            }
        } finally {
            lock.unlock();
        }
    }

    public FDate getMemoizedPrevKey() {
        return prevKey;
    }

    public FDate getMemoizedNextKey() {
        return nextKey;
    }

    public boolean isPrevKeyComputed() {
        return prevKeyComputed;
    }

    public boolean isNextKeyComputed() {
        return nextKeyComputed;
    }

    public FDate getPrevKey(final IGenericHistoricalCacheInternalMethods<V> internalMethods) {
        if (prevKey != null || prevKeyComputed) {
            return prevKey;
        }
        final FDate loadingKey = key;
        final long observedRevision = prevRevision;
        internalMethods.invokeRefreshIfRequested();
        final FDate unadj = internalMethods.innerCalculatePreviousKey(loadingKey);
        FDate candidatePrevKey = null;
        if (unadj != null && !unadj.isAfterNotNullSafe(loadingKey)) {
            final FDate adj = internalMethods.getAdjustKeyProvider().newAlreadyAdjustedKey(unadj);
            if (adj != null && !adj.isAfterNotNullSafe(loadingKey)) {
                candidatePrevKey = adj;
            }
        }
        lock.lock();
        try {
            if (prevKey != null || prevKeyComputed || observedRevision != prevRevision) {
                return prevKey;
            }
            prevKey = candidatePrevKey;
            prevKeyComputed = candidatePrevKey != null;
            return prevKey;
        } finally {
            lock.unlock();
        }
    }

    public void setPrevKey(final IGenericHistoricalCacheInternalMethods<V> internalMethods, final FDate prev) {
        lock.lock();
        try {
            prevRevision++;
            if (prev == null) {
                this.prevKey = null;
                this.prevKeyComputed = false;
                return;
            }
            if (prev.isAfterNotNullSafe(key)) {
                this.prevKey = null;
                this.prevKeyComputed = false;
                return;
            }
            final FDate adj = internalMethods.getAdjustKeyProvider().newAlreadyAdjustedKey(prev);
            if (adj.isAfterNotNullSafe(key)) {
                this.prevKey = null;
                this.prevKeyComputed = false;
                return;
            }
            this.prevKey = adj;
            this.prevKeyComputed = true;
        } finally {
            lock.unlock();
        }
    }

    public FDate getNextKey(final IGenericHistoricalCacheInternalMethods<V> internalMethods) {
        if (nextKey != null || nextKeyComputed) {
            return nextKey;
        }
        final FDate loadingKey = key;
        final long observedRevision = nextRevision;
        internalMethods.invokeRefreshIfRequested();
        final FDate unadj = internalMethods.innerCalculateNextKey(loadingKey);
        FDate candidateNextKey = null;
        if (unadj != null && !unadj.isBeforeOrEqualToNotNullSafe(loadingKey)) {
            final FDate adj = internalMethods.getAdjustKeyProvider().newAlreadyAdjustedKey(unadj);
            if (adj != null && !adj.isBeforeOrEqualToNotNullSafe(loadingKey)) {
                candidateNextKey = adj;
            }
        }
        lock.lock();
        try {
            if (nextKey != null || nextKeyComputed || observedRevision != nextRevision) {
                return nextKey;
            }
            nextKey = candidateNextKey;
            nextKeyComputed = candidateNextKey != null;
            return nextKey;
        } finally {
            lock.unlock();
        }
    }

    public void setNextKey(final IGenericHistoricalCacheInternalMethods<V> internalMethods, final FDate next) {
        lock.lock();
        try {
            nextRevision++;
            if (next == null) {
                this.nextKey = null;
                this.nextKeyComputed = false;
                return;
            }
            if (next.isBeforeOrEqualToNotNullSafe(key)) {
                this.nextKey = null;
                this.nextKeyComputed = false;
                return;
            }
            final FDate adj = internalMethods.getAdjustKeyProvider().newAlreadyAdjustedKey(next);
            if (adj.isBeforeOrEqualToNotNullSafe(key)) {
                this.nextKey = null;
                this.nextKeyComputed = false;
                return;
            }
            this.nextKey = adj;
            this.nextKeyComputed = true;
        } finally {
            lock.unlock();
        }
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(IGenericHistoricalEntry.class, getValue());
    }

    @Override
    public boolean equals(final Object obj) {
        if (obj instanceof IGenericHistoricalEntry) {
            final IGenericHistoricalEntry<?> cObj = (IGenericHistoricalEntry<?>) obj;
            return Objects.equals(getValue(), cObj.getValue());
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    public static <T> IGenericHistoricalEntry<T> maybeExtractKey(final IGenericHistoricalCacheInternalMethods<T> internalMethods,
            final FDate key, final T value) {
        if (value == null) {
            return null;
        }
        if (value instanceof IndexedGenericHistoricalEntry) {
            final IndexedGenericHistoricalEntry<T> cValue = (IndexedGenericHistoricalEntry<T>) value;
            if (cValue.parentIdentityHashCode == internalMethods.getParentIdentityHashCode()) {
                return cValue;
            }
        }
        if (value instanceof IGenericHistoricalEntry) {
            final IGenericHistoricalEntry<T> cValue = (IGenericHistoricalEntry<T>) value;
            return new IndexedGenericHistoricalEntry<T>(internalMethods, cValue.getKey(), cValue.getValue());
        } else if (value instanceof FDate) {
            return new IndexedGenericHistoricalEntry<T>(internalMethods, (FDate) value, value);
        } else if (value instanceof IGenericHistoricalValue) {
            final IGenericHistoricalValue<T> cValue = (IGenericHistoricalValue<T>) value;
            final IGenericHistoricalEntry<T> ccValue = (IGenericHistoricalEntry<T>) cValue.asHistoricalEntry();
            return new IndexedGenericHistoricalEntry<T>(internalMethods, ccValue.getKey(), ccValue.getValue());
        } else {
            final FDate valueKey = internalMethods.extractKey(key, value);
            return new IndexedGenericHistoricalEntry<T>(internalMethods, valueKey, value);
        }
    }

    public static <T> IGenericHistoricalEntry<T> maybeExtractKey(final IGenericHistoricalCacheInternalMethods<T> internalMethods,
            final FDate key, final IGenericHistoricalEntry<T> value) {
        if (value == null) {
            return null;
        }
        if (value instanceof IndexedGenericHistoricalEntry) {
            final IndexedGenericHistoricalEntry<T> cValue = (IndexedGenericHistoricalEntry<T>) value;
            if (cValue.parentIdentityHashCode == internalMethods.getParentIdentityHashCode()) {
                return cValue;
            }
        }
        return new IndexedGenericHistoricalEntry<T>(internalMethods, value.getKey(), value.getValue());
    }

    @Override
    public String toString() {
        return getKey() + " -> " + getValueIfPresent();
    }

}