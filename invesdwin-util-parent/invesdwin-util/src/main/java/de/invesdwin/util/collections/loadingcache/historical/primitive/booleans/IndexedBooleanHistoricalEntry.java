package de.invesdwin.util.collections.loadingcache.historical.primitive.booleans;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.factory.ILockCollectionFactory;
import de.invesdwin.util.concurrent.lock.ILock;
import de.invesdwin.util.lang.Objects;
import de.invesdwin.util.math.Booleans;
import de.invesdwin.util.time.date.FDate;

@ThreadSafe
public final class IndexedBooleanHistoricalEntry implements IBooleanHistoricalEntry {

    private static final byte UNLOADED = 0;
    private static final byte LOADED_NULL = 1;
    private static final byte LOADED_PRESENT = 2;

    private final int parentIdentityHashCode;
    private final ILock lock;
    private volatile IBooleanHistoricalCacheInternalMethods loadValueInternalMethods;
    private volatile FDate key;
    private volatile byte valueState;
    private volatile boolean value;
    private volatile FDate prevKey;
    private volatile FDate nextKey;
    private volatile boolean prevKeyComputed;
    private volatile boolean nextKeyComputed;
    private volatile long valueRevision;
    private volatile long prevRevision;
    private volatile long nextRevision;

    public IndexedBooleanHistoricalEntry(final IBooleanHistoricalCacheInternalMethods internalMethods, final FDate key) {
        this.parentIdentityHashCode = internalMethods.getParentIdentityHashCode();
        this.lock = newLock(internalMethods);
        this.key = internalMethods.getAdjustKeyProvider().newAlreadyAdjustedKey(key);
        this.loadValueInternalMethods = internalMethods;
    }

    public IndexedBooleanHistoricalEntry(final IBooleanHistoricalCacheInternalMethods internalMethods, final FDate key,
            final boolean value) {
        this.parentIdentityHashCode = internalMethods.getParentIdentityHashCode();
        this.lock = newLock(internalMethods);
        this.key = internalMethods.getAdjustKeyProvider().newAlreadyAdjustedKey(key);
        this.valueState = LOADED_PRESENT;
        this.value = value;
    }

    public static IndexedBooleanHistoricalEntry loadedNull(final IBooleanHistoricalCacheInternalMethods internalMethods,
            final FDate key) {
        final IndexedBooleanHistoricalEntry entry = new IndexedBooleanHistoricalEntry(internalMethods, key);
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
    public boolean getBooleanValue() {
        final IBooleanHistoricalCacheInternalMethods loadValueInternalMethodsCopy = loadValueInternalMethods;
        if (loadValueInternalMethodsCopy != null) {
            loadValue(loadValueInternalMethodsCopy);
            loadValueInternalMethods = null;
        }
        if (valueState == LOADED_PRESENT) {
            return value;
        } else {
            return Booleans.DEFAULT_MISSING_VALUE;
        }
    }

    @Override
    public boolean getBooleanValueIfPresent() {
        if (valueState == LOADED_PRESENT) {
            return value;
        } else {
            return Booleans.DEFAULT_MISSING_VALUE;
        }
    }

    private ILock newLock(final IBooleanHistoricalCacheInternalMethods internalMethods) {
        return ILockCollectionFactory.getInstance(internalMethods.isThreadSafe(), internalMethods.isHighConcurrency())
                .newLock(IndexedBooleanHistoricalEntry.class.getSimpleName() + "_" + parentIdentityHashCode);
    }

    public void setValue(final IBooleanHistoricalCacheInternalMethods internalMethods, final FDate key,
            final boolean value) {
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

    public void setLoadedNull(final IBooleanHistoricalCacheInternalMethods internalMethods, final FDate key) {
        lock.lock();
        try {
            valueRevision++;
            final FDate adjustedKey = internalMethods.getAdjustKeyProvider().newAlreadyAdjustedKey(key);
            resetKeyIfChanged(internalMethods, adjustedKey);
            this.valueState = LOADED_NULL;
            this.value = Booleans.DEFAULT_MISSING_VALUE;
            this.loadValueInternalMethods = null;
        } finally {
            lock.unlock();
        }
    }

    private void resetKeyIfChanged(final IBooleanHistoricalCacheInternalMethods internalMethods,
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

    private void loadValue(final IBooleanHistoricalCacheInternalMethods internalMethods) {
        if (valueState != UNLOADED) {
            return;
        }
        final FDate loadingKey = key;
        final long observedRevision = valueRevision;
        final Boolean loaded = internalMethods.newLoadValue().evaluateBooleanNullable(loadingKey);
        lock.lock();
        try {
            if (valueState != UNLOADED || observedRevision != valueRevision) {
                return;
            }
            if (loaded == null) {
                valueState = LOADED_NULL;
                value = Booleans.DEFAULT_MISSING_VALUE;
            } else {
                valueState = LOADED_PRESENT;
                value = loaded.booleanValue();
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

    public FDate getPrevKey(final IBooleanHistoricalCacheInternalMethods internalMethods) {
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

    public void setPrevKey(final IBooleanHistoricalCacheInternalMethods internalMethods, final FDate prev) {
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

    public FDate getNextKey(final IBooleanHistoricalCacheInternalMethods internalMethods) {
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

    public void setNextKey(final IBooleanHistoricalCacheInternalMethods internalMethods, final FDate next) {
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
        return Objects.hashCode(IndexedBooleanHistoricalEntry.class, Boolean.valueOf(isValuePresent()),
                Boolean.valueOf(getBooleanValue()));
    }

    @Override
    public boolean equals(final Object obj) {
        if (obj instanceof IBooleanHistoricalEntry) {
            final IBooleanHistoricalEntry cObj = (IBooleanHistoricalEntry) obj;
            return Objects.equals(getKey(), cObj.getKey()) && isValuePresent() == cObj.isValuePresent()
                    && (!isValuePresent() || getBooleanValue() == cObj.getBooleanValue());
        }
        return false;
    }

    public static IBooleanHistoricalEntry maybeExtractKey(final IBooleanHistoricalCacheInternalMethods internalMethods,
            final FDate key, final boolean value) {
        return new IndexedBooleanHistoricalEntry(internalMethods, key, value);
    }

    public static IBooleanHistoricalEntry maybeExtractKey(final IBooleanHistoricalCacheInternalMethods internalMethods,
            final FDate key, final IBooleanHistoricalEntry value) {
        if (value == null) {
            return null;
        }
        if (value instanceof IndexedBooleanHistoricalEntry) {
            final IndexedBooleanHistoricalEntry cValue = (IndexedBooleanHistoricalEntry) value;
            if (cValue.parentIdentityHashCode == internalMethods.getParentIdentityHashCode()) {
                return cValue;
            }
        }
        if (value.isValuePresent()) {
            return new IndexedBooleanHistoricalEntry(internalMethods, value.getKey(), value.getBooleanValue());
        } else {
            return loadedNull(internalMethods, value.getKey());
        }
    }

    @Override
    public String toString() {
        return key + " -> " + (valueState == LOADED_PRESENT ? Boolean.toString(value) : "null");
    }

}
