package de.invesdwin.util.collections.loadingcache.historical.generic;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.factory.ILockCollectionFactory;
import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.iterable.ICloseableIterator;
import de.invesdwin.util.collections.iterable.WrapperCloseableIterable;
import de.invesdwin.util.collections.iterable.skip.ASkippingIterable;
import de.invesdwin.util.concurrent.lock.ILock;
import de.invesdwin.util.time.date.FDate;

@ThreadSafe
public abstract class AIterableGenericGapHistoricalCache<V> extends AGenericGapHistoricalCache<V> {

    private static final int MAX_DELEGATE_SNAPSHOT_SIZE = 4096;

    private ICloseableIterable<V> delegate;
    private volatile DelegateSnapshot<V> delegateSnapshot;
    private volatile boolean delegateSnapshotUnavailable;
    private final AtomicReference<ILock> delegateSnapshotLockRef = new AtomicReference<>();

    protected synchronized ICloseableIterable<V> getDelegate() {
        if (delegate == null) {
            this.delegate = WrapperCloseableIterable.maybeWrap(createDelegate());
        }
        return delegate;
    }

    protected abstract Iterable<V> createDelegate();

    /**
     * Maximum elements lazily materialized into the lookup snapshot. Return 0 to disable materialization and always
     * scan the delegate, e.g. for incrementally extended or non-replayable delegates.
     */
    protected int getDelegateSnapshotMaximumSize() {
        return MAX_DELEGATE_SNAPSHOT_SIZE;
    }

    @Override
    protected Iterable<V> readAllValuesAscendingFrom(final FDate key) {
        return new ASkippingIterable<V>(getDelegate()) {
            @Override
            protected boolean skip(final V element) {
                return extractKey(null, element).isBeforeNotNullSafe(key);
            }
        };
    }

    @Override
    protected abstract FDate innerExtractKey(V value);

    @Override
    protected V readLatestValueFor(final FDate key) {
        final DelegateSnapshot<V> snapshot = getDelegateSnapshot();
        if (snapshot != null && key != null) {
            return readLatestValueFromSnapshot(snapshot, key);
        }
        return readLatestValueForScan(key);
    }

    private V readLatestValueFromSnapshot(final DelegateSnapshot<V> snapshot, final FDate key) {
        final List<FDate> keys = snapshot.getKeys();
        if (keys.isEmpty()) {
            return null;
        }
        final int strictlyBeforeCount = binarySearchFirstNotBefore(keys, key);
        final int index = strictlyBeforeCount <= 1 ? 0 : strictlyBeforeCount - 1;
        return snapshot.getValues().get(index);
    }

    private static int binarySearchFirstNotBefore(final List<FDate> keys, final FDate key) {
        int lo = 0;
        int hi = keys.size();
        while (lo < hi) {
            final int mid = (lo + hi) / 2;
            if (key.isAfterNotNullSafe(keys.get(mid))) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    private V readLatestValueForScan(final FDate key) {
        V previousE = null;
        try (ICloseableIterator<V> delegate = getDelegate().iterator()) {
            while (delegate.hasNext()) {
                final V e = delegate.next();
                if (previousE == null) {
                    previousE = e;
                } else {
                    final FDate eKey = extractKey(null, e);
                    if (key.isAfterNotNullSafe(eKey)) {
                        previousE = e;
                    } else {
                        break;
                    }
                }
            }
            return previousE;
        }
    }

    @Override
    protected FDate innerCalculateNextKey(final FDate key) {
        final DelegateSnapshot<V> snapshot = getDelegateSnapshot();
        if (snapshot != null && key != null) {
            final List<FDate> keys = snapshot.getKeys();
            final int lo = binarySearchFirstAfter(keys, key);
            return lo < keys.size() ? keys.get(lo) : key;
        }
        return innerCalculateNextKeyScan(key);
    }

    private static int binarySearchFirstAfter(final List<FDate> keys, final FDate key) {
        int lo = 0;
        int hi = keys.size();
        while (lo < hi) {
            final int mid = (lo + hi) / 2;
            if (keys.get(mid).isAfterNotNullSafe(key)) {
                hi = mid;
            } else {
                lo = mid + 1;
            }
        }
        return lo;
    }

    private FDate innerCalculateNextKeyScan(final FDate key) {
        try (ICloseableIterator<V> delegate = getDelegate().iterator()) {
            while (delegate.hasNext()) {
                final V value = delegate.next();
                final FDate valueKey = extractKey(null, value);

                if (valueKey.isAfterNotNullSafe(key)) {
                    return valueKey;
                }
            }
        }
        return key;
    }

    /**
     * Lazily materializes the delegate up to the configured bound, only when it is strictly ascending, duplicate-free
     * and finite within the bound. Any violation marks the snapshot unavailable so lookups keep using the original
     * delegate scan semantics without retaining a copied snapshot.
     */
    private DelegateSnapshot<V> getDelegateSnapshot() {
        final DelegateSnapshot<V> snapshotCopy = delegateSnapshot;
        if (snapshotCopy != null) {
            return snapshotCopy;
        }
        if (delegateSnapshotUnavailable) {
            return null;
        }
        final ILock lock = getDelegateSnapshotLock();
        lock.lock();
        try {
            return getDelegateSnapshotUnlocked();
        } finally {
            lock.unlock();
        }
    }

    private ILock getDelegateSnapshotLock() {
        final ILock lock = delegateSnapshotLockRef.get();
        if (lock != null) {
            return lock;
        }
        final ILock created = ILockCollectionFactory.getInstance(isThreadSafe(), isHighConcurrency())
                .newLock(AIterableGenericGapHistoricalCache.class.getSimpleName() + "_delegateSnapshot");
        if (delegateSnapshotLockRef.compareAndSet(null, created)) {
            return created;
        }
        return delegateSnapshotLockRef.get();
    }

    private DelegateSnapshot<V> getDelegateSnapshotUnlocked() {
        if (delegateSnapshot != null) {
            return delegateSnapshot;
        }
        if (delegateSnapshotUnavailable) {
            return null;
        }
        final int maximumSize = getDelegateSnapshotMaximumSize();
        if (maximumSize <= 0) {
            delegateSnapshotUnavailable = true;
            return null;
        }
        final DelegateSnapshot<V> built = buildDelegateSnapshot(maximumSize);
        if (built == null) {
            delegateSnapshotUnavailable = true;
        } else {
            delegateSnapshot = built;
        }
        return built;
    }

    private DelegateSnapshot<V> buildDelegateSnapshot(final int maximumSize) {
        final List<V> values = new ArrayList<>();
        final List<FDate> keys = new ArrayList<>();
        FDate previousKey = null;
        try (ICloseableIterator<V> delegate = getDelegate().iterator()) {
            while (delegate.hasNext()) {
                if (keys.size() >= maximumSize) {
                    return null;
                }
                final V value = delegate.next();
                if (value == null) {
                    return null;
                }
                final FDate valueKey = extractKey(null, value);
                if (valueKey == null || previousKey != null && !valueKey.isAfterNotNullSafe(previousKey)) {
                    return null;
                }
                values.add(value);
                keys.add(valueKey);
                previousKey = valueKey;
            }
        }
        return new DelegateSnapshot<V>(values, keys);
    }

    @Override
    protected FDate innerCalculatePreviousKey(final FDate key) {
        return key.addPicoseconds(-1);
    }

    private static final class DelegateSnapshot<_V> {
        private final List<_V> values;
        private final List<FDate> keys;

        private DelegateSnapshot(final List<_V> values, final List<FDate> keys) {
            this.values = values;
            this.keys = keys;
        }

        private List<_V> getValues() {
            return values;
        }

        private List<FDate> getKeys() {
            return keys;
        }

    }

}
