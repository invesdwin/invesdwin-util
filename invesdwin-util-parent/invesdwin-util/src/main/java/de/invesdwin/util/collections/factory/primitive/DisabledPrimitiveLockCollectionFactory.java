package de.invesdwin.util.collections.factory.primitive;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.array.primitive.IBooleanPrimitiveArray;
import de.invesdwin.util.collections.array.primitive.IDoublePrimitiveArray;
import de.invesdwin.util.collections.array.primitive.IGenericPrimitiveArray;
import de.invesdwin.util.collections.array.primitive.IIntegerPrimitiveArray;
import de.invesdwin.util.collections.array.primitive.ILongPrimitiveArray;
import de.invesdwin.util.collections.array.primitive.bitset.IPrimitiveBitSet;
import de.invesdwin.util.collections.array.primitive.bitset.JavaPrimitiveBitSet;
import de.invesdwin.util.collections.array.primitive.bitset.RoaringPrimitiveBitSet;
import de.invesdwin.util.collections.array.primitive.queue.IBooleanPrimitiveCircularQueue;
import de.invesdwin.util.collections.array.primitive.queue.IDoublePrimitiveCircularQueue;
import de.invesdwin.util.collections.array.primitive.queue.IGenericPrimitiveCircularQueue;
import de.invesdwin.util.collections.array.primitive.queue.IIntegerPrimitiveCircularQueue;
import de.invesdwin.util.collections.array.primitive.queue.ILongPrimitiveCircularQueue;
import de.invesdwin.util.collections.array.primitive.queue.circular.CircularBooleanPrimitiveArrayQueue;
import de.invesdwin.util.collections.array.primitive.queue.circular.CircularDoublePrimitiveArrayQueue;
import de.invesdwin.util.collections.array.primitive.queue.circular.CircularGenericPrimitiveArrayQueue;
import de.invesdwin.util.collections.array.primitive.queue.circular.CircularIntegerPrimitiveArrayQueue;
import de.invesdwin.util.collections.array.primitive.queue.circular.CircularLongPrimitiveArrayQueue;
import de.invesdwin.util.collections.factory.DisabledLockCollectionFactory;
import de.invesdwin.util.collections.factory.ILockCollectionFactory;
import de.invesdwin.util.collections.primitive.intkey.ConcurrentInt2FloatMap;
import de.invesdwin.util.collections.primitive.intkey.ConcurrentInt2IntMap;
import de.invesdwin.util.collections.primitive.intkey.ConcurrentInt2LongMap;
import de.invesdwin.util.collections.primitive.longkey.ConcurrentLong2FloatMap;
import de.invesdwin.util.collections.primitive.longkey.ConcurrentLong2IntMap;
import de.invesdwin.util.collections.primitive.longkey.ConcurrentLong2LongMap;
import de.invesdwin.util.collections.primitive.objkey.ConcurrentObject2BooleanMap;
import de.invesdwin.util.collections.primitive.objkey.ConcurrentObject2DoubleMap;
import de.invesdwin.util.collections.primitive.objkey.ConcurrentObject2IntMap;
import de.invesdwin.util.collections.primitive.objkey.ConcurrentObject2LongMap;
import it.unimi.dsi.fastutil.ints.Int2FloatMap;
import it.unimi.dsi.fastutil.ints.Int2FloatOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2LongMap;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2FloatMap;
import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2BooleanMap;
import it.unimi.dsi.fastutil.objects.Object2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2DoubleMap;
import it.unimi.dsi.fastutil.objects.Object2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;

/**
 * Raw unlocked instances for {@link ILockCollectionFactory#primitive()}; headless backtests pay no locking at all.
 */
@Immutable
public final class DisabledPrimitiveLockCollectionFactory implements IPrimitiveLockCollectionFactory {

    public static final DisabledPrimitiveLockCollectionFactory INSTANCE = new DisabledPrimitiveLockCollectionFactory();

    private DisabledPrimitiveLockCollectionFactory() {}

    @Override
    public boolean isThreadSafe() {
        return false;
    }

    @Override
    public boolean isHighConcurrency() {
        return false;
    }

    @Override
    public IPrimitiveBitSet newBitSet(final int initialSize) {
        /*
         * java bitsets are about twice as fast as roaring bitsets, though roaring might be interesting to use with
         * larger sizes to stay in memory limits
         */
        if (initialSize > DisabledLockCollectionFactory.ROARING_BITMAP_THRESHOLD) {
            return new RoaringPrimitiveBitSet(initialSize);
        } else {
            return new JavaPrimitiveBitSet(initialSize);
        }
    }

    @Override
    public IDoublePrimitiveCircularQueue newCircularDoubleQueue(final int capacity) {
        return new CircularDoublePrimitiveArrayQueue(capacity);
    }

    @Override
    public IDoublePrimitiveCircularQueue newCircularDoubleQueue(final IDoublePrimitiveArray backingStore) {
        return new CircularDoublePrimitiveArrayQueue(backingStore);
    }

    @Override
    public ILongPrimitiveCircularQueue newCircularLongQueue(final int capacity) {
        return new CircularLongPrimitiveArrayQueue(capacity);
    }

    @Override
    public ILongPrimitiveCircularQueue newCircularLongQueue(final ILongPrimitiveArray backingStore) {
        return new CircularLongPrimitiveArrayQueue(backingStore);
    }

    @Override
    public IIntegerPrimitiveCircularQueue newCircularIntegerQueue(final int capacity) {
        return new CircularIntegerPrimitiveArrayQueue(capacity);
    }

    @Override
    public IIntegerPrimitiveCircularQueue newCircularIntegerQueue(final IIntegerPrimitiveArray backingStore) {
        return new CircularIntegerPrimitiveArrayQueue(backingStore);
    }

    @Override
    public IBooleanPrimitiveCircularQueue newCircularBooleanQueue(final int capacity) {
        return new CircularBooleanPrimitiveArrayQueue(capacity);
    }

    @Override
    public IBooleanPrimitiveCircularQueue newCircularBooleanQueue(final IBooleanPrimitiveArray backingStore) {
        return new CircularBooleanPrimitiveArrayQueue(backingStore);
    }

    @Override
    public <E> IGenericPrimitiveCircularQueue<E> newCircularGenericQueue(final Class<E> type, final int capacity) {
        return new CircularGenericPrimitiveArrayQueue<E>(type, capacity);
    }

    @Override
    public <E> IGenericPrimitiveCircularQueue<E> newCircularGenericQueue(final IGenericPrimitiveArray<E> backingStore) {
        return new CircularGenericPrimitiveArrayQueue<E>(backingStore);
    }

    @Override
    public Int2FloatMap newInt2FloatMap(final int initialCapacity, final float loadFactor, final int concurrencyLevel) {
        final Int2FloatOpenHashMap map = new Int2FloatOpenHashMap(initialCapacity, loadFactor);
        map.defaultReturnValue(ConcurrentInt2FloatMap.DEFAULT_VALUE);
        return map;
    }

    @Override
    public Int2IntMap newInt2IntMap(final int initialCapacity, final float loadFactor, final int concurrencyLevel) {
        final Int2IntOpenHashMap map = new Int2IntOpenHashMap(initialCapacity, loadFactor);
        map.defaultReturnValue(ConcurrentInt2IntMap.DEFAULT_VALUE);
        return map;
    }

    @Override
    public Int2LongMap newInt2LongMap(final int initialCapacity, final float loadFactor, final int concurrencyLevel) {
        final Int2LongOpenHashMap map = new Int2LongOpenHashMap(initialCapacity, loadFactor);
        map.defaultReturnValue(ConcurrentInt2LongMap.DEFAULT_VALUE);
        return map;
    }

    @Override
    public <V> Int2ObjectMap<V> newInt2ObjectMap(final int initialCapacity, final float loadFactor,
            final int concurrencyLevel) {
        final Int2ObjectOpenHashMap<V> map = new Int2ObjectOpenHashMap<V>(initialCapacity, loadFactor);
        map.defaultReturnValue(null);
        return map;
    }

    @Override
    public Long2FloatMap newLong2FloatMap(final int initialCapacity, final float loadFactor, final int concurrencyLevel) {
        final Long2FloatOpenHashMap map = new Long2FloatOpenHashMap(initialCapacity, loadFactor);
        map.defaultReturnValue(ConcurrentLong2FloatMap.DEFAULT_VALUE);
        return map;
    }

    @Override
    public Long2IntMap newLong2IntMap(final int initialCapacity, final float loadFactor, final int concurrencyLevel) {
        final Long2IntOpenHashMap map = new Long2IntOpenHashMap(initialCapacity, loadFactor);
        map.defaultReturnValue(ConcurrentLong2IntMap.DEFAULT_VALUE);
        return map;
    }

    @Override
    public Long2LongMap newLong2LongMap(final int initialCapacity, final float loadFactor, final int concurrencyLevel) {
        final Long2LongOpenHashMap map = new Long2LongOpenHashMap(initialCapacity, loadFactor);
        map.defaultReturnValue(ConcurrentLong2LongMap.DEFAULT_VALUE);
        return map;
    }

    @Override
    public <V> Long2ObjectMap<V> newLong2ObjectMap(final int initialCapacity, final float loadFactor,
            final int concurrencyLevel) {
        final Long2ObjectOpenHashMap<V> map = new Long2ObjectOpenHashMap<V>(initialCapacity, loadFactor);
        map.defaultReturnValue(null);
        return map;
    }

    @Override
    public <K, V> Object2ObjectMap<K, V> newObject2ObjectMap(final int initialCapacity, final float loadFactor,
            final int concurrencyLevel) {
        final Object2ObjectOpenHashMap<K, V> map = new Object2ObjectOpenHashMap<>(initialCapacity, loadFactor);
        map.defaultReturnValue(null);
        return map;
    }

    @Override
    public <K> Object2LongMap<K> newObject2LongMap(final int initialCapacity, final float loadFactor,
            final int concurrencyLevel) {
        final Object2LongOpenHashMap<K> map = new Object2LongOpenHashMap<>(initialCapacity, loadFactor);
        map.defaultReturnValue(ConcurrentObject2LongMap.DEFAULT_VALUE);
        return map;
    }

    @Override
    public <K> Object2IntMap<K> newObject2IntMap(final int initialCapacity, final float loadFactor,
            final int concurrencyLevel) {
        final Object2IntOpenHashMap<K> map = new Object2IntOpenHashMap<>(initialCapacity, loadFactor);
        map.defaultReturnValue(ConcurrentObject2IntMap.DEFAULT_VALUE);
        return map;
    }

    @Override
    public <K> Object2DoubleMap<K> newObject2DoubleMap(final int initialCapacity, final float loadFactor,
            final int concurrencyLevel) {
        final Object2DoubleOpenHashMap<K> map = new Object2DoubleOpenHashMap<>(initialCapacity, loadFactor);
        map.defaultReturnValue(ConcurrentObject2DoubleMap.DEFAULT_VALUE);
        return map;
    }

    @Override
    public <K> Object2BooleanMap<K> newObject2BooleanMap(final int initialCapacity, final float loadFactor,
            final int concurrencyLevel) {
        final Object2BooleanOpenHashMap<K> map = new Object2BooleanOpenHashMap<>(initialCapacity, loadFactor);
        map.defaultReturnValue(ConcurrentObject2BooleanMap.DEFAULT_VALUE);
        return map;
    }

}
