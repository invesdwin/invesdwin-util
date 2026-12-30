package de.invesdwin.util.collections.primitive.factory;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.primitive.intkey.ConcurrentInt2FloatMap;
import de.invesdwin.util.collections.primitive.intkey.ConcurrentInt2IntMap;
import de.invesdwin.util.collections.primitive.intkey.ConcurrentInt2LongMap;
import de.invesdwin.util.collections.primitive.longkey.ConcurrentLong2FloatMap;
import de.invesdwin.util.collections.primitive.longkey.ConcurrentLong2IntMap;
import de.invesdwin.util.collections.primitive.longkey.ConcurrentLong2LongMap;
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
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;

@Immutable
public final class SynchronizedPrimitiveMapFactory implements IPrimitiveMapLockCollectionFactory {

    public static final SynchronizedPrimitiveMapFactory INSTANCE = new SynchronizedPrimitiveMapFactory();

    private SynchronizedPrimitiveMapFactory() {}

    @Override
    public boolean isThreadSafe() {
        return true;
    }

    @Override
    public boolean isHighConcurrency() {
        return false;
    }

    @Override
    public Int2FloatMap newInt2FloatMap(final int initialCapacity, final float loadFactor, final int concurrencyLevel) {
        final Int2FloatOpenHashMap map = new Int2FloatOpenHashMap(initialCapacity, loadFactor);
        map.defaultReturnValue(ConcurrentInt2FloatMap.DEFAULT_VALUE);
        return it.unimi.dsi.fastutil.ints.Int2FloatMaps.synchronize(map);
    }

    @Override
    public Int2IntMap newInt2IntMap(final int initialCapacity, final float loadFactor, final int concurrencyLevel) {
        final Int2IntOpenHashMap map = new Int2IntOpenHashMap(initialCapacity, loadFactor);
        map.defaultReturnValue(ConcurrentInt2IntMap.DEFAULT_VALUE);
        return it.unimi.dsi.fastutil.ints.Int2IntMaps.synchronize(map);
    }

    @Override
    public Int2LongMap newInt2LongMap(final int initialCapacity, final float loadFactor, final int concurrencyLevel) {
        final Int2LongOpenHashMap map = new Int2LongOpenHashMap(initialCapacity, loadFactor);
        map.defaultReturnValue(ConcurrentInt2LongMap.DEFAULT_VALUE);
        return it.unimi.dsi.fastutil.ints.Int2LongMaps.synchronize(map);
    }

    @Override
    public <V> Int2ObjectMap<V> newInt2ObjectMap(final int initialCapacity, final float loadFactor,
            final int concurrencyLevel) {
        final Int2ObjectOpenHashMap<V> map = new Int2ObjectOpenHashMap<V>(initialCapacity, loadFactor);
        map.defaultReturnValue(null);
        return it.unimi.dsi.fastutil.ints.Int2ObjectMaps.synchronize(map);
    }

    @Override
    public Long2FloatMap newLong2FloatMap(final int initialCapacity, final float loadFactor, final int concurrencyLevel) {
        final Long2FloatOpenHashMap map = new Long2FloatOpenHashMap(initialCapacity, loadFactor);
        map.defaultReturnValue(ConcurrentLong2FloatMap.DEFAULT_VALUE);
        return it.unimi.dsi.fastutil.longs.Long2FloatMaps.synchronize(map);
    }

    @Override
    public Long2IntMap newLong2IntMap(final int initialCapacity, final float loadFactor, final int concurrencyLevel) {
        final Long2IntOpenHashMap map = new Long2IntOpenHashMap(initialCapacity, loadFactor);
        map.defaultReturnValue(ConcurrentLong2IntMap.DEFAULT_VALUE);
        return it.unimi.dsi.fastutil.longs.Long2IntMaps.synchronize(map);
    }

    @Override
    public Long2LongMap newLong2LongMap(final int initialCapacity, final float loadFactor, final int concurrencyLevel) {
        final Long2LongOpenHashMap map = new Long2LongOpenHashMap(initialCapacity, loadFactor);
        map.defaultReturnValue(ConcurrentLong2LongMap.DEFAULT_VALUE);
        return it.unimi.dsi.fastutil.longs.Long2LongMaps.synchronize(map);
    }

    @Override
    public <V> Long2ObjectMap<V> newLong2ObjectMap(final int initialCapacity, final float loadFactor,
            final int concurrencyLevel) {
        final Long2ObjectOpenHashMap<V> map = new Long2ObjectOpenHashMap<V>(initialCapacity, loadFactor);
        map.defaultReturnValue(null);
        return it.unimi.dsi.fastutil.longs.Long2ObjectMaps.synchronize(map);
    }

    @Override
    public <K, V> Object2ObjectMap<K, V> newObject2ObjectMap(final int initialCapacity, final float loadFactor,
            final int concurrencyLevel) {
        final Object2ObjectOpenHashMap<K, V> map = new Object2ObjectOpenHashMap<>(initialCapacity, loadFactor);
        map.defaultReturnValue(null);
        return it.unimi.dsi.fastutil.objects.Object2ObjectMaps.synchronize(map);
    }

    @Override
    public <K> Object2LongMap<K> newObject2LongMap(final int initialCapacity, final float loadFactor,
            final int concurrencyLevel) {
        final Object2LongOpenHashMap<K> map = new Object2LongOpenHashMap<>(initialCapacity, loadFactor);
        map.defaultReturnValue(ConcurrentObject2LongMap.DEFAULT_VALUE);
        return it.unimi.dsi.fastutil.objects.Object2LongMaps.synchronize(map);
    }

}
