package de.invesdwin.util.collections.factory.primitive;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.primitive.intkey.ConcurrentInt2FloatMap;
import de.invesdwin.util.collections.primitive.intkey.ConcurrentInt2IntMap;
import de.invesdwin.util.collections.primitive.intkey.ConcurrentInt2LongMap;
import de.invesdwin.util.collections.primitive.intkey.ConcurrentInt2ObjectMap;
import de.invesdwin.util.collections.primitive.longkey.ConcurrentLong2FloatMap;
import de.invesdwin.util.collections.primitive.longkey.ConcurrentLong2IntMap;
import de.invesdwin.util.collections.primitive.longkey.ConcurrentLong2LongMap;
import de.invesdwin.util.collections.primitive.longkey.ConcurrentLong2ObjectMap;
import de.invesdwin.util.collections.primitive.objkey.ConcurrentObject2BooleanMap;
import de.invesdwin.util.collections.primitive.objkey.ConcurrentObject2DoubleMap;
import de.invesdwin.util.collections.primitive.objkey.ConcurrentObject2IntMap;
import de.invesdwin.util.collections.primitive.objkey.ConcurrentObject2LongMap;
import de.invesdwin.util.collections.primitive.objkey.ConcurrentObject2ObjectMap;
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

@Immutable
public final class HighConcurrencyPrimitiveLockCollectionFactory extends SynchronizedPrimitiveLockCollectionFactory {

    public static final HighConcurrencyPrimitiveLockCollectionFactory INSTANCE =
            new HighConcurrencyPrimitiveLockCollectionFactory();

    private HighConcurrencyPrimitiveLockCollectionFactory() {
        super();
    }

    @Override
    public boolean isThreadSafe() {
        return true;
    }

    @Override
    public boolean isHighConcurrency() {
        return true;
    }

    @Override
    public Int2FloatMap newInt2FloatMap(final int initialCapacity, final float loadFactor, final int concurrencyLevel) {
        return new ConcurrentInt2FloatMap(concurrencyLevel, initialCapacity, loadFactor);
    }

    @Override
    public Int2IntMap newInt2IntMap(final int initialCapacity, final float loadFactor, final int concurrencyLevel) {
        return new ConcurrentInt2IntMap(concurrencyLevel, initialCapacity, loadFactor);
    }

    @Override
    public Int2LongMap newInt2LongMap(final int initialCapacity, final float loadFactor, final int concurrencyLevel) {
        return new ConcurrentInt2LongMap(concurrencyLevel, initialCapacity, loadFactor);
    }

    @Override
    public <V> Int2ObjectMap<V> newInt2ObjectMap(final int initialCapacity, final float loadFactor,
            final int concurrencyLevel) {
        return new ConcurrentInt2ObjectMap<V>(concurrencyLevel, initialCapacity, loadFactor);
    }

    @Override
    public Long2FloatMap newLong2FloatMap(final int initialCapacity, final float loadFactor, final int concurrencyLevel) {
        return new ConcurrentLong2FloatMap(concurrencyLevel, initialCapacity, loadFactor);
    }

    @Override
    public Long2IntMap newLong2IntMap(final int initialCapacity, final float loadFactor, final int concurrencyLevel) {
        return new ConcurrentLong2IntMap(concurrencyLevel, initialCapacity, loadFactor);
    }

    @Override
    public Long2LongMap newLong2LongMap(final int initialCapacity, final float loadFactor, final int concurrencyLevel) {
        return new ConcurrentLong2LongMap(concurrencyLevel, initialCapacity, loadFactor);
    }

    @Override
    public <V> Long2ObjectMap<V> newLong2ObjectMap(final int initialCapacity, final float loadFactor,
            final int concurrencyLevel) {
        return new ConcurrentLong2ObjectMap<V>(concurrencyLevel, initialCapacity, loadFactor);
    }

    @Override
    public <K, V> Object2ObjectMap<K, V> newObject2ObjectMap(final int initialCapacity, final float loadFactor,
            final int concurrencyLevel) {
        return new ConcurrentObject2ObjectMap<K, V>(concurrencyLevel, initialCapacity, loadFactor);
    }

    @Override
    public <K> Object2LongMap<K> newObject2LongMap(final int initialCapacity, final float loadFactor,
            final int concurrencyLevel) {
        return new ConcurrentObject2LongMap<K>(concurrencyLevel, initialCapacity, loadFactor);
    }

    @Override
    public <K> Object2IntMap<K> newObject2IntMap(final int initialCapacity, final float loadFactor,
            final int concurrencyLevel) {
        return new ConcurrentObject2IntMap<K>(concurrencyLevel, initialCapacity, loadFactor);
    }

    @Override
    public <K> Object2DoubleMap<K> newObject2DoubleMap(final int initialCapacity, final float loadFactor,
            final int concurrencyLevel) {
        return new ConcurrentObject2DoubleMap<K>(concurrencyLevel, initialCapacity, loadFactor);
    }

    @Override
    public <K> Object2BooleanMap<K> newObject2BooleanMap(final int initialCapacity, final float loadFactor,
            final int concurrencyLevel) {
        return new ConcurrentObject2BooleanMap<K>(concurrencyLevel, initialCapacity, loadFactor);
    }

}
