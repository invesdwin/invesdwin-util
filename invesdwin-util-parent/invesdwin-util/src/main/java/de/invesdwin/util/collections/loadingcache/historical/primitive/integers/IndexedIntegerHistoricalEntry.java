package de.invesdwin.util.collections.loadingcache.historical.primitive.integers;

import de.invesdwin.util.collections.loadingcache.historical.primitive.IIndexedPrimitiveHistoricalEntry;
import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.factory.ILockCollectionFactory;
import de.invesdwin.util.concurrent.lock.ILock;
import de.invesdwin.util.lang.Objects;
import de.invesdwin.util.math.Integers;
import de.invesdwin.util.time.date.FDate;

@ThreadSafe
public final class IndexedIntegerHistoricalEntry
        implements IIntegerEntry, IIndexedPrimitiveHistoricalEntry {

    private static final byte UNLOADED = 0;
    private static final byte LOADED = 1;

    private final int parentIdentityHashCode;
    private final ILock lock;
    private volatile IIntegerHistoricalCacheInternalMethods loadValueInternalMethods;
    private volatile FDate key;
    private volatile byte valueState;
    private volatile int value;
    private volatile FDate prevKey;
    private volatile FDate nextKey;
    private volatile boolean prevKeyComputed;
    private volatile boolean nextKeyComputed;
    private volatile long valueRevision;
    private volatile long prevRevision;
    private volatile long nextRevision;

    public IndexedIntegerHistoricalEntry(final IIntegerHistoricalCacheInternalMethods internalMethods, final FDate key) {
        this.parentIdentityHashCode = internalMethods.getParentIdentityHashCode();
        this.lock = newLock(internalMethods);
        this.key = internalMethods.getAdjustKeyProvider().newAlreadyAdjustedKey(key);
        this.loadValueInternalMethods = internalMethods;
    }

    public IndexedIntegerHistoricalEntry(final IIntegerHistoricalCacheInternalMethods internalMethods, final FDate key,
            final int value) {
        this.parentIdentityHashCode = internalMethods.getParentIdentityHashCode();
        this.lock = newLock(internalMethods);
        this.key = internalMethods.getAdjustKeyProvider().newAlreadyAdjustedKey(key);
        this.valueState = LOADED;
        this.value = value;
    }

    public static IndexedIntegerHistoricalEntry loadedMissing(final IIntegerHistoricalCacheInternalMethods internalMethods,
            final FDate key) {
        final IndexedIntegerHistoricalEntry entry = new IndexedIntegerHistoricalEntry(internalMethods, key);
        entry.valueState = LOADED;
        entry.value = Integers.DEFAULT_MISSING_VALUE;
        entry.loadValueInternalMethods = null;
        return entry;
    }

    @Override
    public FDate getKey() {
        return key;
    }

    @Override
    public boolean isLoaded() {
        return valueState != UNLOADED;
    }

    @Override
    public int getValue() {
        final IIntegerHistoricalCacheInternalMethods loadValueInternalMethodsCopy = loadValueInternalMethods;
        if (loadValueInternalMethodsCopy != null) {
            loadValue(loadValueInternalMethodsCopy);
            loadValueInternalMethods = null;
        }
        return value;
    }

    @Override
    public int getValueIfPresent() {
        if (valueState == LOADED) {
            return value;
        } else {
            return Integers.DEFAULT_MISSING_VALUE;
        }
    }

    private ILock newLock(final IIntegerHistoricalCacheInternalMethods internalMethods) {
        return ILockCollectionFactory.getInstance(internalMethods.isThreadSafe(), internalMethods.isHighConcurrency())
                .newLock(IndexedIntegerHistoricalEntry.class.getSimpleName() + "_" + parentIdentityHashCode);
    }

    public void setValue(final IIntegerHistoricalCacheInternalMethods internalMethods, final FDate key,
            final int value) {
        lock.lock();
        try {
            valueRevision++;
            final FDate adjustedKey = internalMethods.getAdjustKeyProvider().newAlreadyAdjustedKey(key);
            resetKeyIfChanged(internalMethods, adjustedKey);
            this.valueState = LOADED;
            this.value = value;
            this.loadValueInternalMethods = null;
        } finally {
            lock.unlock();
        }
    }

    public void setLoadedMissing(final IIntegerHistoricalCacheInternalMethods internalMethods, final FDate key) {
        lock.lock();
        try {
            valueRevision++;
            final FDate adjustedKey = internalMethods.getAdjustKeyProvider().newAlreadyAdjustedKey(key);
            resetKeyIfChanged(internalMethods, adjustedKey);
            this.valueState = LOADED;
            this.value = Integers.DEFAULT_MISSING_VALUE;
            this.loadValueInternalMethods = null;
        } finally {
            lock.unlock();
        }
    }

    private void resetKeyIfChanged(final IIntegerHistoricalCacheInternalMethods internalMethods,
            final FDate adjustedKey) {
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
    }

    private void loadValue(final IIntegerHistoricalCacheInternalMethods internalMethods) {
        if (valueState != UNLOADED) {
            return;
        }
        final FDate loadingKey = key;
        final long observedRevision = valueRevision;
        final int loaded = internalMethods.newLoadValue().evaluateInteger(loadingKey);
        lock.lock();
        try {
            if (valueState != UNLOADED || observedRevision != valueRevision) {
                return;
            }
            valueState = LOADED;
            value = loaded;
            loadValueInternalMethods = null;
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

    public FDate getPrevKey(final IIntegerHistoricalCacheInternalMethods internalMethods) {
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

    public void setPrevKey(final IIntegerHistoricalCacheInternalMethods internalMethods, final FDate prev) {
        lock.lock();
        try {
            prevRevision++;
            if (prev == null) {
                prevKey = null;
                prevKeyComputed = false;
                return;
            }
            if (prev.isAfterNotNullSafe(key)) {
                prevKey = null;
                prevKeyComputed = false;
                return;
            }
            final FDate adj = internalMethods.getAdjustKeyProvider().newAlreadyAdjustedKey(prev);
            if (adj.isAfterNotNullSafe(key)) {
                prevKey = null;
                prevKeyComputed = false;
                return;
            }
            prevKey = adj;
            prevKeyComputed = true;
        } finally {
            lock.unlock();
        }
    }

    public FDate getNextKey(final IIntegerHistoricalCacheInternalMethods internalMethods) {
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

    public void setNextKey(final IIntegerHistoricalCacheInternalMethods internalMethods, final FDate next) {
        lock.lock();
        try {
            nextRevision++;
            if (next == null) {
                nextKey = null;
                nextKeyComputed = false;
                return;
            }
            if (next.isBeforeOrEqualToNotNullSafe(key)) {
                nextKey = null;
                nextKeyComputed = false;
                return;
            }
            final FDate adj = internalMethods.getAdjustKeyProvider().newAlreadyAdjustedKey(next);
            if (adj.isBeforeOrEqualToNotNullSafe(key)) {
                nextKey = null;
                nextKeyComputed = false;
                return;
            }
            nextKey = adj;
            nextKeyComputed = true;
        } finally {
            lock.unlock();
        }
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(IndexedIntegerHistoricalEntry.class, Integer.valueOf(getValue()));
    }

    @Override
    public boolean equals(final Object obj) {
        if (obj instanceof IIntegerEntry) {
            final IIntegerEntry cObj = (IIntegerEntry) obj;
            return Objects.equals(getKey(), cObj.getKey()) && getValue() == cObj.getValue();
        }
        return false;
    }

    public static IIntegerEntry maybeExtractKey(final IIntegerHistoricalCacheInternalMethods internalMethods,
            final FDate key, final int value) {
        return new IndexedIntegerHistoricalEntry(internalMethods, key, value);
    }

    public static IIntegerEntry maybeExtractKey(final IIntegerHistoricalCacheInternalMethods internalMethods,
            final FDate key, final IIntegerEntry value) {
        if (value == null) {
            return null;
        }
        if (value instanceof IndexedIntegerHistoricalEntry) {
            final IndexedIntegerHistoricalEntry cValue = (IndexedIntegerHistoricalEntry) value;
            if (cValue.parentIdentityHashCode == internalMethods.getParentIdentityHashCode()) {
                return cValue;
            }
        }
        if (value.isValuePresent()) {
            return new IndexedIntegerHistoricalEntry(internalMethods, value.getKey(), value.getValue());
        } else {
            return loadedMissing(internalMethods, value.getKey());
        }
    }

    @Override
    public String toString() {
        return key + " -> " + Integer.toString(getValue());
    }

}
