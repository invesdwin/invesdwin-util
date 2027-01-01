package de.invesdwin.util.collections.factory;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.fast.IFastIterableMap;
import de.invesdwin.util.collections.fast.IFastIterableSet;
import de.invesdwin.util.collections.factory.primitive.HighConcurrencyPrimitiveLockCollectionFactory;
import de.invesdwin.util.collections.factory.primitive.IPrimitiveLockCollectionFactory;
import de.invesdwin.util.collections.fast.concurrent.ConcurrentFastIterableDelegateMap;
import de.invesdwin.util.collections.fast.concurrent.ConcurrentFastIterableDelegateSet;

/**
 * Thread-safe lock/collection factory variant optimized for high concurrency: maps, the primitive factory and unordered
 * fast-iterable wrappers delegate directly to their concurrent implementations with no per-call high-state checks.
 */
@Immutable
public final class HighConcurrencyLockCollectionFactory extends SynchronizedLockCollectionFactory {

    public static final HighConcurrencyLockCollectionFactory INSTANCE = new HighConcurrencyLockCollectionFactory();

    private HighConcurrencyLockCollectionFactory() {
        super();
    }

    @Override
    public IPrimitiveLockCollectionFactory primitive() {
        return HighConcurrencyPrimitiveLockCollectionFactory.INSTANCE;
    }

    @Override
    public <T> IFastIterableSet<T> newFastIterableSet(final int initialSize, final float loadFactor) {
        return new ConcurrentFastIterableDelegateSet<T>(
                newConcurrentSet(initialSize, loadFactor, DEFAULT_CONCURRENCY_LEVEL));
    }

    @Override
    public <K, V> IFastIterableMap<K, V> newFastIterableMap(final int initialSize, final float loadFactor) {
        return new ConcurrentFastIterableDelegateMap<K, V>(
                newConcurrentMap(initialSize, loadFactor, DEFAULT_CONCURRENCY_LEVEL));
    }

    @Override
    public boolean isHighConcurrency() {
        return true;
    }

}
