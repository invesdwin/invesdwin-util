package de.invesdwin.util.collections.factory;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.fast.IFastIterableMap;
import de.invesdwin.util.collections.fast.IFastIterableSet;
import de.invesdwin.util.collections.fast.concurrent.ConcurrentFastIterableDelegateMap;
import de.invesdwin.util.collections.fast.concurrent.ConcurrentFastIterableDelegateSet;
import de.invesdwin.util.collections.primitive.factory.ConcurrentPrimitiveMapFactory;
import de.invesdwin.util.collections.primitive.factory.IPrimitiveMapFactory;

/**
 * Thread-safe lock/collection factory variant optimized for high concurrency: maps, primitive-map factory and unordered
 * fast-iterable wrappers delegate directly to their concurrent implementations with no per-call high-state checks.
 */
@Immutable
public final class HighConcurrencyLockCollectionFactory extends SynchronizedLockCollectionFactory {

    public static final HighConcurrencyLockCollectionFactory INSTANCE = new HighConcurrencyLockCollectionFactory();
    private static final ConcurrentPrimitiveMapFactory CONCURRENT_PRIMITIVE_MAP =
            ConcurrentPrimitiveMapFactory.INSTANCE;

    private HighConcurrencyLockCollectionFactory() {
        super();
    }

    @Override
    public IPrimitiveMapFactory primitiveMap() {
        return CONCURRENT_PRIMITIVE_MAP;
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
