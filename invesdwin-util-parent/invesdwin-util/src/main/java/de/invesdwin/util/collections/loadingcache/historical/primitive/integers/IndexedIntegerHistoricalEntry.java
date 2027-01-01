package de.invesdwin.util.collections.loadingcache.historical.primitive.integers;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.factory.ILockCollectionFactory;
import de.invesdwin.util.concurrent.lock.ILock;
import de.invesdwin.util.lang.Objects;
import de.invesdwin.util.math.Integers;
import de.invesdwin.util.time.date.FDate;

@ThreadSafe
public final class IndexedIntegerHistoricalEntry implements IIntegerHistoricalEntry {

    private static final byte UNLOADED = 0;
    private static final byte LOADED_NULL = 1;
    private static final byte LOADED_PRESENT = 2;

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
        this.valueState = LOADED_PRESENT;
        this.value = value;
    }

    public static IndexedIntegerHistoricalEntry loadedNull(final IIntegerHistoricalCacheInternalMethods internalMethods,
            final FDate key) {
        final IndexedIntegerHistoricalEntry entry = new IndexedIntegerHistoricalEntry(internalMethods, key);
        entry.valueState = LOADED_NULL;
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
    public boolean isValuePresent() {
        return valueState == LOADED_PRESENT;
    }

    @Override
    public int getIntegerValue() {
        final IIntegerHistoricalCacheInternalMethods loadValueInternalMethodsCopy = loadValueInternalMethods;
        if (loadValueInternalMethodsCopy != null) {
            loadValue(loadValueInternalMethodsCopy);
            loadValueInternalMethods = null;
        }
        if (valueState == LOADED_PRESENT) {
            return value;
        } else {
            return Integers.DEFAULT_MISSING_VALUE;
        }
    }

    @Override
    public int getIntegerValueIfPresent() {
        if (valueState == LOADED_PRESENT) {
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
            this.valueState = LOADED_PRESENT;
            this.value = value;
            this.loadValueInternalMethods = null;
        } finally {
            lock.unlock();
        }
    }

    public void setLoadedNull(final IIntegerHistoricalCacheInternalMethods internalMethods, final FDate key) {
        lock.lock();
        try {
            valueRevision++;
            final FDate adjustedKey = internalMethods.getAdjustKeyProvider().newAlreadyAdjustedKey(key);
            resetKeyIfChanged(internalMethods, adjustedKey);
            this.valueState = LOADED_NULL;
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
        final Integer loaded = internalMethods.newLoadValue().evaluateIntegerNullable(loadingKey);
        lock.lock();
        try {
            if (valueState != UNLOADED || observedRevision != valueRevision) {
                return;
            }
            if (loaded == null) {
                valueState = LOADED_NULL;
                value = Integers.DEFAULT_MISSING_VALUE;
            } else {
                valueState = LOADED_PRESENT;
                value = loaded.intValue();
            }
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
        return Objects.hashCode(IndexedIntegerHistoricalEntry.class, Boolean.valueOf(isValuePresent()),
                Integer.valueOf(getIntegerValue()));
    }

    @Override
    public boolean equals(final Object obj) {
        if (obj instanceof IIntegerHistoricalEntry) {
            final IIntegerHistoricalEntry cObj = (IIntegerHistoricalEntry) obj;
            return Objects.equals(getKey(), cObj.getKey()) && isValuePresent() == cObj.isValuePresent()
                    && (!isValuePresent() || getIntegerValue() == cObj.getIntegerValue());
        }
        return false;
    }

    public static IIntegerHistoricalEntry maybeExtractKey(final IIntegerHistoricalCacheInternalMethods internalMethods,
            final FDate key, final int value) {
        return new IndexedIntegerHistoricalEntry(internalMethods, key, value);
    }

    public static IIntegerHistoricalEntry maybeExtractKey(final IIntegerHistoricalCacheInternalMethods internalMethods,
            final FDate key, final IIntegerHistoricalEntry value) {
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
            return new IndexedIntegerHistoricalEntry(internalMethods, value.getKey(), value.getIntegerValue());
        } else {
            return loadedNull(internalMethods, value.getKey());
        }
    }

    @Override
    public String toString() {
        return key + " -> " + (valueState == LOADED_PRESENT ? Integer.toString(value) : "null");
    }

}
