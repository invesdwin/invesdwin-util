package de.invesdwin.util.collections.factory.primitive;

import java.util.function.BiFunction;
import java.util.function.DoubleBinaryOperator;
import java.util.function.Function;
import java.util.function.IntBinaryOperator;
import java.util.function.LongBinaryOperator;
import java.util.function.ToLongFunction;

import javax.annotation.concurrent.ThreadSafe;

import it.unimi.dsi.fastutil.ints.Int2FloatOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongFunction;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectFunction;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;

/**
 * Subclasses of the fastutil synchronized wrappers that implement the operator and alias overloads their generated
 * wrappers omit, so the fastutil defaults cannot run their get/callback/put sequence under separate monitor entries.
 */
@ThreadSafe
public final class SynchronizedTypedMaps {

    private SynchronizedTypedMaps() {}

    public static final class SynchronizedInt2IntMap extends it.unimi.dsi.fastutil.ints.Int2IntMaps.SynchronizedMap {
        public SynchronizedInt2IntMap(final Int2IntOpenHashMap map) {
            super(map);
        }

        @Override
        public int mergeInt(final int key, final int value, final IntBinaryOperator remappingFunction) {
            synchronized (sync) {
                return map.mergeInt(key, value, remappingFunction);
            }
        }
    }

    public static final class SynchronizedInt2FloatMap extends it.unimi.dsi.fastutil.ints.Int2FloatMaps.SynchronizedMap {
        public SynchronizedInt2FloatMap(final Int2FloatOpenHashMap map) {
            super(map);
        }

        @Override
        public float mergeFloat(final int key, final float value, final DoubleBinaryOperator remappingFunction) {
            synchronized (sync) {
                return map.mergeFloat(key, value, remappingFunction);
            }
        }

        @Override
        public float mergeFloat(final int key, final float value,
                final it.unimi.dsi.fastutil.floats.FloatBinaryOperator remappingFunction) {
            synchronized (sync) {
                return map.mergeFloat(key, value, remappingFunction);
            }
        }
    }

    public static final class SynchronizedInt2LongMap extends it.unimi.dsi.fastutil.ints.Int2LongMaps.SynchronizedMap {
        public SynchronizedInt2LongMap(final Int2LongOpenHashMap map) {
            super(map);
        }

        @Override
        public long mergeLong(final int key, final long value, final LongBinaryOperator remappingFunction) {
            synchronized (sync) {
                return map.mergeLong(key, value, remappingFunction);
            }
        }
    }

    public static final class SynchronizedLong2FloatMap extends it.unimi.dsi.fastutil.longs.Long2FloatMaps.SynchronizedMap {
        public SynchronizedLong2FloatMap(final Long2FloatOpenHashMap map) {
            super(map);
        }

        @Override
        public float mergeFloat(final long key, final float value, final DoubleBinaryOperator remappingFunction) {
            synchronized (sync) {
                return map.mergeFloat(key, value, remappingFunction);
            }
        }

        @Override
        public float mergeFloat(final long key, final float value,
                final it.unimi.dsi.fastutil.floats.FloatBinaryOperator remappingFunction) {
            synchronized (sync) {
                return map.mergeFloat(key, value, remappingFunction);
            }
        }
    }

    public static final class SynchronizedLong2IntMap extends it.unimi.dsi.fastutil.longs.Long2IntMaps.SynchronizedMap {
        public SynchronizedLong2IntMap(final Long2IntOpenHashMap map) {
            super(map);
        }

        @Override
        public int mergeInt(final long key, final int value, final IntBinaryOperator remappingFunction) {
            synchronized (sync) {
                return map.mergeInt(key, value, remappingFunction);
            }
        }
    }

    public static final class SynchronizedLong2LongMap extends it.unimi.dsi.fastutil.longs.Long2LongMaps.SynchronizedMap {
        public SynchronizedLong2LongMap(final Long2LongOpenHashMap map) {
            super(map);
        }

        @Override
        public long mergeLong(final long key, final long value, final LongBinaryOperator remappingFunction) {
            synchronized (sync) {
                return map.mergeLong(key, value, remappingFunction);
            }
        }
    }

    public static final class SynchronizedObject2ObjectMap<K, V> extends it.unimi.dsi.fastutil.objects.Object2ObjectMaps.SynchronizedMap<K, V> {
        public SynchronizedObject2ObjectMap(final Object2ObjectMap<K, V> map) {
            super(map);
        }

        @Override
        public V computeIfAbsent(final K key,
                final Object2ObjectFunction<? super K, ? extends V> mappingFunction) {
            java.util.Objects.requireNonNull(mappingFunction);
            synchronized (sync) {
                if (map.containsKey(key)) {
                    return map.get(key);
                }
            }
            if (!mappingFunction.containsKey(key)) {
                return map.defaultReturnValue();
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final V newValue = mappingFunction.get(key);
            synchronized (sync) {
                if (map.containsKey(key)) {
                    return map.get(key);
                }
                map.put(key, newValue);
                return newValue;
            }
        }

        @Override
        public V computeIfAbsent(final K key, final Function<? super K, ? extends V> mappingFunction) {
            java.util.Objects.requireNonNull(mappingFunction);
            V v;
            synchronized (sync) {
                v = map.get(key);
            }
            if (v == null) {
                //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
                v = mappingFunction.apply(key);
                if (v != null) {
                    synchronized (sync) {
                        final V oldV = map.get(key);
                        if (oldV != null) {
                            v = oldV;
                        } else {
                            map.put(key, v);
                        }
                    }
                }
            }
            return v;
        }
    }

    public static final class SynchronizedObject2LongMap<K> extends it.unimi.dsi.fastutil.objects.Object2LongMaps.SynchronizedMap<K> {
        public SynchronizedObject2LongMap(final Object2LongMap<K> map) {
            super(map);
        }

        @Override
        public long computeLongIfAbsent(final K key, final ToLongFunction<? super K> mappingFunction) {
            synchronized (sync) {
                return map.computeLongIfAbsent(key, mappingFunction);
            }
        }

        @Override
        public long computeLongIfAbsentPartial(final K key, final Object2LongFunction<? super K> mappingFunction) {
            synchronized (sync) {
                return map.computeLongIfAbsentPartial(key, mappingFunction);
            }
        }

        @Override
        public long mergeLong(final K key, final long value, final LongBinaryOperator remappingFunction) {
            synchronized (sync) {
                return map.mergeLong(key, value, remappingFunction);
            }
        }

        @Override
        public long mergeLong(final K key, final long value,
                final it.unimi.dsi.fastutil.longs.LongBinaryOperator remappingFunction) {
            synchronized (sync) {
                return map.mergeLong(key, value, (LongBinaryOperator) remappingFunction);
            }
        }

        @Override
        public long mergeLong(final K key, final long value, final BiFunction<? super Long, ? super Long, ? extends Long> remappingFunction) {
            synchronized (sync) {
                return map.mergeLong(key, value, remappingFunction);
            }
        }
    }
}
