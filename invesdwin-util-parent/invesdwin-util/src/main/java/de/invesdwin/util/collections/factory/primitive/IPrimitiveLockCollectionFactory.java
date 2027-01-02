package de.invesdwin.util.collections.factory.primitive;

import de.invesdwin.util.collections.array.primitive.IBooleanPrimitiveArray;
import de.invesdwin.util.collections.array.primitive.IDoublePrimitiveArray;
import de.invesdwin.util.collections.array.primitive.IGenericPrimitiveArray;
import de.invesdwin.util.collections.array.primitive.IIntegerPrimitiveArray;
import de.invesdwin.util.collections.array.primitive.ILongPrimitiveArray;
import de.invesdwin.util.collections.array.primitive.bitset.IPrimitiveBitSet;
import de.invesdwin.util.collections.array.primitive.queue.IBooleanPrimitiveCircularQueue;
import de.invesdwin.util.collections.array.primitive.queue.IDoublePrimitiveCircularQueue;
import de.invesdwin.util.collections.array.primitive.queue.IGenericPrimitiveCircularQueue;
import de.invesdwin.util.collections.array.primitive.queue.IIntegerPrimitiveCircularQueue;
import de.invesdwin.util.collections.array.primitive.queue.ILongPrimitiveCircularQueue;
import de.invesdwin.util.collections.factory.ILockCollectionFactory;
import de.invesdwin.util.collections.factory.large.ILargeLockCollectionFactory;
import de.invesdwin.util.math.Integers;
import it.unimi.dsi.fastutil.ints.Int2FloatMap;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2LongMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2FloatMap;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2BooleanMap;
import it.unimi.dsi.fastutil.objects.Object2DoubleMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;

/**
 * Int-indexed view of {@link ILockCollectionFactory} for the primitive array and map world (bitsets, circular queues and
 * typed primitive maps). Always reached via {@code lockCollectionFactory.primitive()} - {@link ILockCollectionFactory}
 * stays the single starting point, so int-indexed allocations can never be mixed with the long-indexed
 * {@link ILargeLockCollectionFactory} ones whose cursors do not fit into an int.
 */
public interface IPrimitiveLockCollectionFactory {

    static IPrimitiveLockCollectionFactory getInstance(final boolean threadSafe, final boolean highConcurrency) {
        if (!threadSafe) {
            return DisabledPrimitiveLockCollectionFactory.INSTANCE;
        } else if (highConcurrency) {
            return HighConcurrencyPrimitiveLockCollectionFactory.INSTANCE;
        } else {
            return SynchronizedPrimitiveLockCollectionFactory.INSTANCE;
        }
    }

    static int getConcurrencyLevelForInitialCapacity(final int initialCapacity) {
        final int defaultConcurrencyLevel = ILockCollectionFactory.getDefaultConcurrencyLevel();
        final int bucketTarget = initialCapacity <= 0 ? 1
                : Integers.max(1, initialCapacity / ILockCollectionFactory.DEFAULT_INITIAL_SIZE);
        int concurrencyLevel = 1;
        while (concurrencyLevel < bucketTarget && concurrencyLevel < defaultConcurrencyLevel) {
            concurrencyLevel <<= 1;
        }
        return Integers.min(concurrencyLevel, defaultConcurrencyLevel);
    }

    /**
     * A java bitset below the roaring threshold (about twice as fast), a roaring bitmap above it to stay within memory
     * limits.
     */
    IPrimitiveBitSet newBitSet(int initialSize);

    /**
     * Int-indexed circular queues with rollover and clamped positional reads mirroring the large variants; the
     * thread-safe factory returns locked wrappers, the disabled one raw unlocked instances. The backing-store overloads
     * let the caller provide the storage (e.g. a wrapped primitive or off heap array) which becomes the queue's
     * capacity.
     */
    IDoublePrimitiveCircularQueue newCircularDoubleQueue(int capacity);

    IDoublePrimitiveCircularQueue newCircularDoubleQueue(IDoublePrimitiveArray backingStore);

    ILongPrimitiveCircularQueue newCircularLongQueue(int capacity);

    ILongPrimitiveCircularQueue newCircularLongQueue(ILongPrimitiveArray backingStore);

    IIntegerPrimitiveCircularQueue newCircularIntegerQueue(int capacity);

    IIntegerPrimitiveCircularQueue newCircularIntegerQueue(IIntegerPrimitiveArray backingStore);

    IBooleanPrimitiveCircularQueue newCircularBooleanQueue(int capacity);

    IBooleanPrimitiveCircularQueue newCircularBooleanQueue(IBooleanPrimitiveArray backingStore);

    <E> IGenericPrimitiveCircularQueue<E> newCircularGenericQueue(Class<E> type, int capacity);

    <E> IGenericPrimitiveCircularQueue<E> newCircularGenericQueue(IGenericPrimitiveArray<E> backingStore);

    /**
     * Selects the low-memory typed primitive map implementation: non-threadsafe Fastutil maps when thread safety is
     * disabled, monitor-synchronized maps for thread-safe low-concurrency use, and striped concurrent maps for
     * thread-safe high-concurrency use. This disabled-first dispatch keeps high concurrency ignored when thread safety
     * is disabled; historical cache backing selects concurrent maps from its direct high decision instead.
     */
    boolean isThreadSafe();

    boolean isHighConcurrency();

    default Int2FloatMap newInt2FloatMap() {
        return newInt2FloatMap(ILockCollectionFactory.DEFAULT_INITIAL_SIZE);
    }

    default Int2FloatMap newInt2FloatMap(final int initialCapacity) {
        return newInt2FloatMap(initialCapacity, ILockCollectionFactory.DEFAULT_LOAD_FACTOR);
    }

    default Int2FloatMap newInt2FloatMap(final int initialCapacity, final float loadFactor) {
        return newInt2FloatMap(initialCapacity, loadFactor, ILockCollectionFactory.getDefaultConcurrencyLevel());
    }

    Int2FloatMap newInt2FloatMap(int initialCapacity, float loadFactor, int concurrencyLevel);

    default Int2IntMap newInt2IntMap() {
        return newInt2IntMap(ILockCollectionFactory.DEFAULT_INITIAL_SIZE);
    }

    default Int2IntMap newInt2IntMap(final int initialCapacity) {
        return newInt2IntMap(initialCapacity, ILockCollectionFactory.DEFAULT_LOAD_FACTOR);
    }

    default Int2IntMap newInt2IntMap(final int initialCapacity, final float loadFactor) {
        return newInt2IntMap(initialCapacity, loadFactor, ILockCollectionFactory.getDefaultConcurrencyLevel());
    }

    Int2IntMap newInt2IntMap(int initialCapacity, float loadFactor, int concurrencyLevel);

    default Int2LongMap newInt2LongMap() {
        return newInt2LongMap(ILockCollectionFactory.DEFAULT_INITIAL_SIZE);
    }

    default Int2LongMap newInt2LongMap(final int initialCapacity) {
        return newInt2LongMap(initialCapacity, ILockCollectionFactory.DEFAULT_LOAD_FACTOR);
    }

    default Int2LongMap newInt2LongMap(final int initialCapacity, final float loadFactor) {
        return newInt2LongMap(initialCapacity, loadFactor, ILockCollectionFactory.getDefaultConcurrencyLevel());
    }

    Int2LongMap newInt2LongMap(int initialCapacity, float loadFactor, int concurrencyLevel);

    default <V> Int2ObjectMap<V> newInt2ObjectMap() {
        return newInt2ObjectMap(ILockCollectionFactory.DEFAULT_INITIAL_SIZE);
    }

    default <V> Int2ObjectMap<V> newInt2ObjectMap(final int initialCapacity) {
        return newInt2ObjectMap(initialCapacity, ILockCollectionFactory.DEFAULT_LOAD_FACTOR);
    }

    default <V> Int2ObjectMap<V> newInt2ObjectMap(final int initialCapacity, final float loadFactor) {
        return newInt2ObjectMap(initialCapacity, loadFactor, ILockCollectionFactory.getDefaultConcurrencyLevel());
    }

    <V> Int2ObjectMap<V> newInt2ObjectMap(int initialCapacity, float loadFactor, int concurrencyLevel);

    default Long2FloatMap newLong2FloatMap() {
        return newLong2FloatMap(ILockCollectionFactory.DEFAULT_INITIAL_SIZE);
    }

    default Long2FloatMap newLong2FloatMap(final int initialCapacity) {
        return newLong2FloatMap(initialCapacity, ILockCollectionFactory.DEFAULT_LOAD_FACTOR);
    }

    default Long2FloatMap newLong2FloatMap(final int initialCapacity, final float loadFactor) {
        return newLong2FloatMap(initialCapacity, loadFactor, ILockCollectionFactory.getDefaultConcurrencyLevel());
    }

    Long2FloatMap newLong2FloatMap(int initialCapacity, float loadFactor, int concurrencyLevel);

    default Long2IntMap newLong2IntMap() {
        return newLong2IntMap(ILockCollectionFactory.DEFAULT_INITIAL_SIZE);
    }

    default Long2IntMap newLong2IntMap(final int initialCapacity) {
        return newLong2IntMap(initialCapacity, ILockCollectionFactory.DEFAULT_LOAD_FACTOR);
    }

    default Long2IntMap newLong2IntMap(final int initialCapacity, final float loadFactor) {
        return newLong2IntMap(initialCapacity, loadFactor, ILockCollectionFactory.getDefaultConcurrencyLevel());
    }

    Long2IntMap newLong2IntMap(int initialCapacity, float loadFactor, int concurrencyLevel);

    default Long2LongMap newLong2LongMap() {
        return newLong2LongMap(ILockCollectionFactory.DEFAULT_INITIAL_SIZE);
    }

    default Long2LongMap newLong2LongMap(final int initialCapacity) {
        return newLong2LongMap(initialCapacity, ILockCollectionFactory.DEFAULT_LOAD_FACTOR);
    }

    default Long2LongMap newLong2LongMap(final int initialCapacity, final float loadFactor) {
        return newLong2LongMap(initialCapacity, loadFactor, ILockCollectionFactory.getDefaultConcurrencyLevel());
    }

    Long2LongMap newLong2LongMap(int initialCapacity, float loadFactor, int concurrencyLevel);

    default <V> Long2ObjectMap<V> newLong2ObjectMap() {
        return newLong2ObjectMap(ILockCollectionFactory.DEFAULT_INITIAL_SIZE);
    }

    default <V> Long2ObjectMap<V> newLong2ObjectMap(final int initialCapacity) {
        return newLong2ObjectMap(initialCapacity, ILockCollectionFactory.DEFAULT_LOAD_FACTOR);
    }

    default <V> Long2ObjectMap<V> newLong2ObjectMap(final int initialCapacity, final float loadFactor) {
        return newLong2ObjectMap(initialCapacity, loadFactor, ILockCollectionFactory.getDefaultConcurrencyLevel());
    }

    <V> Long2ObjectMap<V> newLong2ObjectMap(int initialCapacity, float loadFactor, int concurrencyLevel);

    default <K, V> Object2ObjectMap<K, V> newObject2ObjectMap() {
        return newObject2ObjectMap(ILockCollectionFactory.DEFAULT_INITIAL_SIZE);
    }

    default <K, V> Object2ObjectMap<K, V> newObject2ObjectMap(final int initialCapacity) {
        return newObject2ObjectMap(initialCapacity, ILockCollectionFactory.DEFAULT_LOAD_FACTOR);
    }

    default <K, V> Object2ObjectMap<K, V> newObject2ObjectMap(final int initialCapacity, final float loadFactor) {
        return newObject2ObjectMap(initialCapacity, loadFactor, ILockCollectionFactory.getDefaultConcurrencyLevel());
    }

    <K, V> Object2ObjectMap<K, V> newObject2ObjectMap(int initialCapacity, float loadFactor, int concurrencyLevel);

    default <K> Object2LongMap<K> newObject2LongMap() {
        return newObject2LongMap(ILockCollectionFactory.DEFAULT_INITIAL_SIZE);
    }

    default <K> Object2LongMap<K> newObject2LongMap(final int initialCapacity) {
        return newObject2LongMap(initialCapacity, ILockCollectionFactory.DEFAULT_LOAD_FACTOR);
    }

    default <K> Object2LongMap<K> newObject2LongMap(final int initialCapacity, final float loadFactor) {
        return newObject2LongMap(initialCapacity, loadFactor, ILockCollectionFactory.getDefaultConcurrencyLevel());
    }

    <K> Object2LongMap<K> newObject2LongMap(int initialCapacity, float loadFactor, int concurrencyLevel);

    default <K> Object2IntMap<K> newObject2IntMap() {
        return newObject2IntMap(ILockCollectionFactory.DEFAULT_INITIAL_SIZE);
    }

    default <K> Object2IntMap<K> newObject2IntMap(final int initialCapacity) {
        return newObject2IntMap(initialCapacity, ILockCollectionFactory.DEFAULT_LOAD_FACTOR);
    }

    default <K> Object2IntMap<K> newObject2IntMap(final int initialCapacity, final float loadFactor) {
        return newObject2IntMap(initialCapacity, loadFactor, ILockCollectionFactory.getDefaultConcurrencyLevel());
    }

    <K> Object2IntMap<K> newObject2IntMap(int initialCapacity, float loadFactor, int concurrencyLevel);

    default <K> Object2DoubleMap<K> newObject2DoubleMap() {
        return newObject2DoubleMap(ILockCollectionFactory.DEFAULT_INITIAL_SIZE);
    }

    default <K> Object2DoubleMap<K> newObject2DoubleMap(final int initialCapacity) {
        return newObject2DoubleMap(initialCapacity, ILockCollectionFactory.DEFAULT_LOAD_FACTOR);
    }

    default <K> Object2DoubleMap<K> newObject2DoubleMap(final int initialCapacity, final float loadFactor) {
        return newObject2DoubleMap(initialCapacity, loadFactor, ILockCollectionFactory.getDefaultConcurrencyLevel());
    }

    <K> Object2DoubleMap<K> newObject2DoubleMap(int initialCapacity, float loadFactor, int concurrencyLevel);

    default <K> Object2BooleanMap<K> newObject2BooleanMap() {
        return newObject2BooleanMap(ILockCollectionFactory.DEFAULT_INITIAL_SIZE);
    }

    default <K> Object2BooleanMap<K> newObject2BooleanMap(final int initialCapacity) {
        return newObject2BooleanMap(initialCapacity, ILockCollectionFactory.DEFAULT_LOAD_FACTOR);
    }

    default <K> Object2BooleanMap<K> newObject2BooleanMap(final int initialCapacity, final float loadFactor) {
        return newObject2BooleanMap(initialCapacity, loadFactor, ILockCollectionFactory.getDefaultConcurrencyLevel());
    }

    <K> Object2BooleanMap<K> newObject2BooleanMap(int initialCapacity, float loadFactor, int concurrencyLevel);

}
