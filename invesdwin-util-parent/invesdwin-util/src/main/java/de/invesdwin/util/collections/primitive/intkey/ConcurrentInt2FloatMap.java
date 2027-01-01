package de.invesdwin.util.collections.primitive.intkey;

import java.util.AbstractCollection;
import java.util.AbstractSet;
import java.util.Collection;
import java.util.Iterator;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.DoubleBinaryOperator;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.IntToDoubleFunction;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.iterable.buffer.NodeBufferingIterator;
import de.invesdwin.util.collections.primitive.APrimitiveConcurrentMap;
import de.invesdwin.util.collections.primitive.PrimitiveConcurrentMapConfig;
import de.invesdwin.util.collections.primitive.intkey.entry.NodeImmutableInt2FloatEntry;
import de.invesdwin.util.collections.primitive.objkey.striped.IObjectIterator;
import de.invesdwin.util.concurrent.lock.ICloseableLock;
import de.invesdwin.util.concurrent.lock.strategy.DefaultLockingStrategy;
import de.invesdwin.util.concurrent.lock.strategy.ILockingStrategy;
import de.invesdwin.util.error.FastNoSuchElementException;
import de.invesdwin.util.lang.Objects;
import de.invesdwin.util.math.Floats;
import de.invesdwin.util.math.Integers;
import it.unimi.dsi.fastutil.floats.FloatBinaryOperator;
import it.unimi.dsi.fastutil.floats.FloatCollection;
import it.unimi.dsi.fastutil.floats.FloatIterator;
import it.unimi.dsi.fastutil.ints.Int2FloatFunction;
import it.unimi.dsi.fastutil.ints.Int2FloatMap;
import it.unimi.dsi.fastutil.ints.Int2FloatOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntCollection;
import it.unimi.dsi.fastutil.ints.IntIterator;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.ObjectSet;

@ThreadSafe
public class ConcurrentInt2FloatMap extends APrimitiveConcurrentMap<Integer, Float> implements Int2FloatMap {
    public static final float DEFAULT_VALUE = Floats.DEFAULT_MISSING_VALUE;

    protected final Int2FloatOpenHashMap[] maps;
    protected final float defaultValue;
    private final ObjectSet<Int2FloatMap.Entry> int2FloatEntrySet;
    private final IntSet keySet;
    private final FloatCollection values;

    public ConcurrentInt2FloatMap() {
        this(PrimitiveConcurrentMapConfig.DEFAULT);
    }

    public ConcurrentInt2FloatMap(final PrimitiveConcurrentMapConfig config) {
        this(config, DEFAULT_VALUE);
    }

    public ConcurrentInt2FloatMap(final int concurrencyLevel, final int initialCapacity, final float loadFactor) {
        this(concurrencyLevel, initialCapacity, loadFactor, DEFAULT_VALUE);
    }

    public ConcurrentInt2FloatMap(final int concurrencyLevel, final int initialCapacity, final float loadFactor,
            final float defaultValue) {
        this(concurrencyLevel, initialCapacity, loadFactor, defaultValue,
                DefaultLockingStrategy.INSTANCE);
    }

    private ConcurrentInt2FloatMap(final int concurrencyLevel, final int initialCapacity, final float loadFactor,
            final float defaultValue,
            final ILockingStrategy lockingStrategy) {
        super(concurrencyLevel, lockingStrategy);
        this.maps = new Int2FloatOpenHashMap[concurrencyLevel];
        this.defaultValue = defaultValue;
        final int bucketCapacity = newBucketCapacity(initialCapacity, concurrencyLevel);
        for (int i = 0; i < concurrencyLevel; i++) {
            final Int2FloatOpenHashMap map = new Int2FloatOpenHashMap(bucketCapacity, loadFactor);
            map.defaultReturnValue(defaultValue);
            maps[i] = map;
        }
        this.int2FloatEntrySet = new Int2FloatEntrySet();
        this.keySet = new KeySet();
        this.values = new ValuesCollection();
    }

    public ConcurrentInt2FloatMap(final PrimitiveConcurrentMapConfig config, final float defaultValue) {
        this(config.getConcurrencyLevel(), config.getInitialCapacity(), config.getLoadFactor(), defaultValue,
                config.getLockingStrategy());
    }

    @Override
    protected Int2FloatOpenHashMap mapAt(final int index) {
        return maps[index];
    }

    @Deprecated
    @Override
    public boolean containsKey(final Object key) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = readAt(bucket)) {
            return maps[bucket].containsKey(key);
        }
    }

    @Override
    public boolean containsKey(final int key) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = readAt(bucket)) {
            return maps[bucket].containsKey(key);
        }
    }

    @Deprecated
    @Override
    public boolean containsValue(final Object value) {
        for (int i = 0; i < locks.length; i++) {
            try (ICloseableLock lock = readAt(i)) {
                if (mapAt(i).containsValue(value)) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean containsValue(final float value) {
        for (int i = 0; i < locks.length; i++) {
            try (ICloseableLock lock = readAt(i)) {
                if (mapAt(i).containsValue(value)) {
                    return true;
                }
            }
        }
        return false;
    }

    @Deprecated
    @Override
    public Float get(final Object key) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = readAt(bucket)) {
            return maps[bucket].get(key);
        }
    }

    @Override
    public float get(final int key) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = readAt(bucket)) {
            return maps[bucket].get(key);
        }
    }

    @Deprecated
    @Override
    public Float getOrDefault(final Object key, final Float defaultValue) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = readAt(bucket)) {
            return maps[bucket].getOrDefault(key, defaultValue);
        }
    }

    @Override
    public float getOrDefault(final int key, final float defaultValue) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = readAt(bucket)) {
            return maps[bucket].getOrDefault(key, defaultValue);
        }
    }

    @Deprecated
    @Override
    public Float put(final Integer key, final Float value) {
        final int unboxedKey = key.intValue();
        final int bucket = getBucket(unboxedKey);
        try (ICloseableLock lock = writeAt(bucket)) {
            final boolean existed = maps[bucket].containsKey(key);
            final Float existing = maps[bucket].put(key, value);
            if (!existed) {
                size.incrementAndGet();
            }
            return existing;
        }
    }

    @Override
    public float put(final int key, final float value) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            final boolean existed = maps[bucket].containsKey(key);
            final float existing = maps[bucket].put(key, value);
            if (!existed) {
                size.incrementAndGet();
            }
            return existing;
        }
    }

    @Deprecated
    @Override
    public Float remove(final Object key) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            final boolean existed = maps[bucket].containsKey(key);
            final Float removed = maps[bucket].remove(key);
            if (existed) {
                size.decrementAndGet();
            }
            return removed;
        }
    }

    @Override
    public float remove(final int key) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            final boolean existed = maps[bucket].containsKey(key);
            final float removed = maps[bucket].remove(key);
            if (existed) {
                size.decrementAndGet();
            }
            return removed;
        }
    }

    @Deprecated
    @Override
    public boolean remove(final Object key, final Object value) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            final boolean removed = maps[bucket].remove(key, value);
            if (removed) {
                size.decrementAndGet();
            }
            return removed;
        }
    }

    @Override
    public boolean remove(final int key, final float value) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            final boolean removed = maps[bucket].remove(key, value);
            if (removed) {
                size.decrementAndGet();
            }
            return removed;
        }
    }

    @Deprecated
    @Override
    public void defaultReturnValue(final float rv) {
        throw new UnsupportedOperationException();
    }

    @Override
    public float defaultReturnValue() {
        return defaultValue;
    }

    @Deprecated
    @Override
    public Float computeIfAbsent(final Integer key, final Function<? super Integer, ? extends Float> mappingFunction) {
        java.util.Objects.requireNonNull(mappingFunction);
        final int unboxedKey = key.intValue();
        final int bucket = getBucket(unboxedKey);
        final Int2FloatOpenHashMap m = maps[bucket];
        Float v;
        try (ICloseableLock lock = readAt(bucket)) {
            v = m.get(key);
        }
        if (v == null) {
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            v = mappingFunction.apply(key);
            if (v != null) {
                try (ICloseableLock lock = writeAt(bucket)) {
                    final Float oldV = m.get(key);
                    if (oldV != null) {
                        v = oldV;
                    } else {
                        final boolean existed = m.containsKey(key);
                        m.put(unboxedKey, v.floatValue());
                        if (!existed) {
                            size.incrementAndGet();
                        }
                    }
                }
            }
        }
        return v;
    }

    @Override
    public float computeIfAbsent(final int key, final Int2FloatFunction mappingFunction) {
        java.util.Objects.requireNonNull(mappingFunction);
        final int bucket = getBucket(key);
        final Int2FloatOpenHashMap m = maps[bucket];
        final float oldValue;
        final boolean present;
        try (ICloseableLock lock = readAt(bucket)) {
            present = m.containsKey(key);
            oldValue = m.get(key);
        }
        if (present) {
            return oldValue;
        }
        if (!mappingFunction.containsKey(key)) {
            return defaultValue;
        }
        //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
        final float newValue = mappingFunction.get(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            if (m.containsKey(key)) {
                return m.get(key);
            }
            m.put(key, newValue);
            size.incrementAndGet();
            return newValue;
        }
    }

    @Override
    public float computeIfAbsent(final int key, final IntToDoubleFunction mappingFunction) {
        java.util.Objects.requireNonNull(mappingFunction);
        final int bucket = getBucket(key);
        final Int2FloatOpenHashMap m = maps[bucket];
        final float oldValue;
        final boolean present;
        try (ICloseableLock lock = readAt(bucket)) {
            present = m.containsKey(key);
            oldValue = m.get(key);
        }
        if (present) {
            return oldValue;
        }
        //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
        final float newValue = Floats.checkedCast(mappingFunction.applyAsDouble(key));
        try (ICloseableLock lock = writeAt(bucket)) {
            if (m.containsKey(key)) {
                return m.get(key);
            }
            m.put(key, newValue);
            size.incrementAndGet();
            return newValue;
        }
    }

    @Override
    public float computeIfAbsentNullable(final int key, final IntFunction<? extends Float> mappingFunction) {
        java.util.Objects.requireNonNull(mappingFunction);
        final int bucket = getBucket(key);
        final Int2FloatOpenHashMap m = maps[bucket];
        final float oldValue;
        final boolean present;
        try (ICloseableLock lock = readAt(bucket)) {
            present = m.containsKey(key);
            oldValue = m.get(key);
        }
        if (present) {
            return oldValue;
        }
        //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
        final Float mappedValue = mappingFunction.apply(Integer.valueOf(key));
        if (mappedValue == null) {
            return defaultValue;
        }
        final float newValue = mappedValue.floatValue();
        try (ICloseableLock lock = writeAt(bucket)) {
            if (m.containsKey(key)) {
                return m.get(key);
            }
            m.put(key, newValue);
            size.incrementAndGet();
            return newValue;
        }
    }

    @Override
    public float putIfAbsent(final int key, final float value) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            if (maps[bucket].containsKey(key)) {
                return maps[bucket].get(key);
            }
            maps[bucket].put(key, value);
            size.incrementAndGet();
            return defaultValue;
        }
    }

    @Deprecated
    @Override
    public Float putIfAbsent(final Integer key, final Float value) {
        final int unboxedKey = key.intValue();
        final int bucket = getBucket(unboxedKey);
        try (ICloseableLock lock = writeAt(bucket)) {
            final boolean existed = maps[bucket].containsKey(key);
            final Float existing = maps[bucket].putIfAbsent(key, value);
            if (!existed) {
                size.incrementAndGet();
            }
            return existing;
        }
    }

    @Override
    public boolean replace(final int key, final float oldValue, final float newValue) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            return maps[bucket].replace(key, oldValue, newValue);
        }
    }

    @Override
    public float replace(final int key, final float value) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            return maps[bucket].replace(key, value);
        }
    }

    @Deprecated
    @Override
    public boolean replace(final Integer key, final Float oldValue, final Float newValue) {
        final int unboxedKey = key.intValue();
        final int bucket = getBucket(unboxedKey);
        try (ICloseableLock lock = writeAt(bucket)) {
            return maps[bucket].replace(key, oldValue, newValue);
        }
    }

    @Deprecated
    @Override
    public Float replace(final Integer key, final Float value) {
        final int unboxedKey = key.intValue();
        final int bucket = getBucket(unboxedKey);
        try (ICloseableLock lock = writeAt(bucket)) {
            return maps[bucket].replace(key, value);
        }
    }

    @Override
    public float computeIfPresent(final int key, final BiFunction<? super Integer, ? super Float, ? extends Float> remappingFunction) {
        final Float newValue = computeIfPresentAtomic(key, remappingFunction);
        return newValue == null ? defaultValue : newValue.floatValue();
    }

    @Deprecated
    @Override
    public Float computeIfPresent(final Integer key, final BiFunction<? super Integer, ? super Float, ? extends Float> remappingFunction) {
        return computeIfPresentAtomic(key.intValue(), remappingFunction);
    }

    @Override
    public float compute(final int key, final BiFunction<? super Integer, ? super Float, ? extends Float> remappingFunction) {
        final Float newValue = computeAtomic(key, remappingFunction);
        return newValue == null ? defaultValue : newValue.floatValue();
    }

    @Deprecated
    @Override
    public Float compute(final Integer key, final BiFunction<? super Integer, ? super Float, ? extends Float> remappingFunction) {
        return computeAtomic(key.intValue(), remappingFunction);
    }

    @Override
    public float merge(final int key, final float value, final BiFunction<? super Float, ? super Float, ? extends Float> remappingFunction) {
        final Float newValue = mergeAtomic(key, Float.valueOf(value), remappingFunction);
        return newValue == null ? defaultValue : newValue.floatValue();
    }

    @Deprecated
    @Override
    public Float merge(final Integer key, final Float value, final BiFunction<? super Float, ? super Float, ? extends Float> remappingFunction) {
        return mergeAtomic(key.intValue(), value, remappingFunction);
    }

    @Override
    public float mergeFloat(final int key, final float value, final DoubleBinaryOperator remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        if (remappingFunction instanceof FloatBinaryOperator) {
            return mergeFloatAtomic(key, value, (FloatBinaryOperator) remappingFunction);
        }
        return mergeFloatAtomic(key, value, (oldValueArg, valueArg) -> Floats.checkedCast(
                remappingFunction.applyAsDouble(oldValueArg, valueArg)));
    }

    @Override
    public float mergeFloat(final int key, final float value, final FloatBinaryOperator remappingFunction) {
        return mergeFloatAtomic(key, value, remappingFunction);
    }

    @Override
    public void replaceAll(final BiFunction<? super Integer, ? super Float, ? extends Float> function) {
        java.util.Objects.requireNonNull(function);
        final Iterator<Int2FloatMap.Entry> it = int2FloatEntrySet.iterator();
        while (it.hasNext()) {
            final Int2FloatMap.Entry snapshot = it.next();
            final int key = snapshot.getIntKey();
            final int bucket = getBucket(key);
            final Int2FloatOpenHashMap m = maps[bucket];
            while (true) {
                final float current;
                final boolean present;
                try (ICloseableLock lock = readAt(bucket)) {
                    present = m.containsKey(key);
                    current = m.get(key);
                }
                if (!present) {
                    break;
                }
                //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
                final Float newValue = function.apply(Integer.valueOf(key), Float.valueOf(current));
                try (ICloseableLock lock = writeAt(bucket)) {
                    if (!m.containsKey(key) || !Objects.equals(m.get(key), current)) {
                        continue;
                    }
                    if (newValue == null) {
                        m.remove(key);
                        size.decrementAndGet();
                    } else {
                        m.put(key, newValue.floatValue());
                    }
                    break;
                }
            }
        }
    }

    public Float computeIfPresentAtomic(final int key, final BiFunction<? super Integer, ? super Float, ? extends Float> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int bucket = getBucket(key);
        final Int2FloatOpenHashMap m = maps[bucket];
        while (true) {
            final float oldValue;
            final boolean present;
            try (ICloseableLock lock = readAt(bucket)) {
                present = m.containsKey(key);
                oldValue = m.get(key);
            }
            if (!present) {
                return null;
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final Float newValue = remappingFunction.apply(Integer.valueOf(key), Float.valueOf(oldValue));
            try (ICloseableLock lock = writeAt(bucket)) {
                if (!m.containsKey(key) || !Objects.equals(m.get(key), oldValue)) {
                    continue;
                }
                if (newValue == null) {
                    m.remove(key);
                    size.decrementAndGet();
                    return null;
                }
                m.put(key, newValue.floatValue());
                return newValue;
            }
        }
    }

    public Float computeAtomic(final int key, final BiFunction<? super Integer, ? super Float, ? extends Float> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int bucket = getBucket(key);
        final Int2FloatOpenHashMap m = maps[bucket];
        while (true) {
            final float oldValue;
            final boolean present;
            try (ICloseableLock lock = readAt(bucket)) {
                present = m.containsKey(key);
                oldValue = m.get(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final Float newValue = remappingFunction.apply(Integer.valueOf(key),
                    present ? Float.valueOf(oldValue) : null);
            try (ICloseableLock lock = writeAt(bucket)) {
                if (m.containsKey(key) != present || (present && !Objects.equals(m.get(key), oldValue))) {
                    continue;
                }
                if (newValue == null) {
                    if (present) {
                        m.remove(key);
                        size.decrementAndGet();
                    }
                    return null;
                }
                final boolean wasPresent = present;
                m.put(key, newValue.floatValue());
                if (!wasPresent) {
                    size.incrementAndGet();
                }
                return newValue;
            }
        }
    }

    public Float mergeAtomic(final int key, final Float value, final BiFunction<? super Float, ? super Float, ? extends Float> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        java.util.Objects.requireNonNull(value);
        final int bucket = getBucket(key);
        final Int2FloatOpenHashMap m = maps[bucket];
        while (true) {
            final float oldValue;
            final boolean present;
            try (ICloseableLock lock = readAt(bucket)) {
                present = m.containsKey(key);
                oldValue = m.get(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final Float newValue = present ? remappingFunction.apply(Float.valueOf(oldValue), value) : value;
            try (ICloseableLock lock = writeAt(bucket)) {
                if (m.containsKey(key) != present || (present && !Objects.equals(m.get(key), oldValue))) {
                    continue;
                }
                if (present && newValue == null) {
                    m.remove(key);
                    size.decrementAndGet();
                    return null;
                }
                m.put(key, newValue.floatValue());
                if (!present) {
                    size.incrementAndGet();
                }
                return newValue;
            }
        }
    }

    public float mergeFloatAtomic(final int key, final float value, final FloatBinaryOperator remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int bucket = getBucket(key);
        final Int2FloatOpenHashMap m = maps[bucket];
        while (true) {
            final float oldValue;
            final boolean present;
            try (ICloseableLock lock = readAt(bucket)) {
                present = m.containsKey(key);
                oldValue = m.get(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final float newValue = present ? remappingFunction.apply(oldValue, value) : value;
            try (ICloseableLock lock = writeAt(bucket)) {
                if (m.containsKey(key) != present || (present && !Objects.equals(m.get(key), oldValue))) {
                    continue;
                }
                m.put(key, newValue);
                if (!present) {
                    size.incrementAndGet();
                }
                return newValue;
            }
        }
    }

    @SuppressWarnings("deprecation")
    @Override
    public ObjectSet<Map.Entry<Integer, Float>> entrySet() {
        return Int2FloatMap.super.entrySet();
    }

    @Override
    public ObjectSet<Int2FloatMap.Entry> int2FloatEntrySet() {
        return int2FloatEntrySet;
    }

    @Override
    public IntSet keySet() {
        return keySet;
    }

    @Override
    public FloatCollection values() {
        return values;
    }

    private final class ValuesCollection extends AbstractCollection<Float> implements FloatCollection {
        private final FloatCollection[] delegates;

        private ValuesCollection() {
            this.delegates = new FloatCollection[maps.length];
            for (int i = 0; i < maps.length; i++) {
                delegates[i] = maps[i].values();
            }
        }

        @Override
        public boolean add(final float key) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean add(final Float k) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean rem(final float key) {
            throw newUnmodifiableException();
        }

        @Override
    public boolean remove(final Object k) {
        final Iterator<Int2FloatMap.Entry> it = int2FloatEntrySet.iterator();
        while (it.hasNext()) {
            final Int2FloatMap.Entry next = it.next();
            if (Objects.equals(k, next.getValue())) {
                return ConcurrentInt2FloatMap.this.remove(next.getKey(), next.getValue());
            }
        }
        return false;
    }

        @Override
        public int size() {
            return ConcurrentInt2FloatMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return ConcurrentInt2FloatMap.this.isEmpty();
        }

        @Override
        public boolean contains(final Object o) {
            return containsValue(o);
        }

        @Override
        public boolean contains(final float value) {
            return containsValue(value);
        }

        @Override
        public FloatIterator iterator() {
            final Iterator<Int2FloatMap.Entry> it = int2FloatEntrySet.iterator();
            return new FloatIterator() {
                @Override
                public boolean hasNext() {
                    return it.hasNext();
                }

                @Deprecated
                @Override
                public Float next() {
                    return it.next().getValue();
                }

                @Override
                public float nextFloat() {
                    return it.next().getFloatValue();
                }

                @Override
                public void remove() {
                    it.remove();
                }

                @Override
                public String toString() {
                    return it.toString();
                }
            };
        }

        @Override
    public void clear() {
        ConcurrentInt2FloatMap.this.clear();
    }

        @Override
        public boolean addAll(final Collection<? extends Float> c) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean removeAll(final Collection<?> c) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean retainAll(final Collection<?> c) {
            throw newUnmodifiableException();
        }

        @Override
        public float[] toFloatArray() {
            return Floats.checkedCastVector(toArray(Floats.EMPTY_ARRAY_OBJ));
        }

        @Override
        public float[] toArray(final float[] a) {
            if (a.length != 0) {
                throw new IllegalArgumentException("a.length needs to be 0, but " + a.length);
            }
            return toFloatArray();
        }

        @Override
        public boolean addAll(final FloatCollection c) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean containsAll(final FloatCollection c) {
            final FloatIterator it = c.iterator();
            while (it.hasNext()) {
                final float e = it.nextFloat();
                if (!contains(e)) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public boolean removeAll(final FloatCollection c) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean retainAll(final FloatCollection c) {
            throw newUnmodifiableException();
        }

    }

    private final class KeySet extends AbstractSet<Integer> implements IntSet {

        private final IntSet[] delegates;

        private KeySet() {
            this.delegates = new IntSet[maps.length];
            for (int i = 0; i < maps.length; i++) {
                delegates[i] = maps[i].keySet();
            }
        }

        @Override
        public int size() {
            return ConcurrentInt2FloatMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return ConcurrentInt2FloatMap.this.isEmpty();
        }

        @Deprecated
        @Override
        public boolean contains(final Object o) {
            return containsKey(o);
        }

        @Override
        public boolean contains(final int key) {
            return containsKey(key);
        }

        @Override
        public IntIterator iterator() {
            final Iterator<Int2FloatMap.Entry> it = int2FloatEntrySet.iterator();
            return new IntIterator() {
                @Override
                public boolean hasNext() {
                    return it.hasNext();
                }

                @Deprecated
                @Override
                public Integer next() {
                    return it.next().getKey();
                }

                @Override
                public int nextInt() {
                    return it.next().getIntKey();
                }

                @Override
                public void remove() {
                    it.remove();
                }

                @Override
                public String toString() {
                    return it.toString();
                }

            };
        }

        @Override
        public boolean add(final Integer e) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean add(final int key) {
            throw newUnmodifiableException();
        }

        @Override
    public boolean remove(final Object o) {
        final int bucket = getBucket(o);
        try (ICloseableLock lock = writeAt(bucket)) {
            final boolean existed = maps[bucket].containsKey(o);
            if (!existed) {
                return false;
            }
            maps[bucket].remove(o);
            size.decrementAndGet();
            return true;
        }
    }

        @Override
    public boolean remove(final int k) {
        final int bucket = getBucket(k);
        try (ICloseableLock lock = writeAt(bucket)) {
            final boolean existed = maps[bucket].containsKey(k);
            if (!existed) {
                return false;
            }
            maps[bucket].remove(k);
            size.decrementAndGet();
            return true;
        }
    }

        @Override
        public boolean addAll(final Collection<? extends Integer> c) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean retainAll(final Collection<?> c) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean removeAll(final Collection<?> c) {
            throw newUnmodifiableException();
        }

        @Override
    public void clear() {
        ConcurrentInt2FloatMap.this.clear();
    }

        @Override
        public int[] toIntArray() {
            return Integers.checkedCastVector(toArray(Integers.EMPTY_ARRAY_OBJ));
        }

        @Override
        public int[] toArray(final int[] a) {
            if (a.length != 0) {
                throw new IllegalArgumentException("a.length needs to be 0, but " + a.length);
            }
            return toIntArray();
        }

        @Override
        public boolean addAll(final IntCollection c) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean containsAll(final IntCollection c) {
            final IntIterator it = c.iterator();
            while (it.hasNext()) {
                final long e = it.nextInt();
                if (!contains(e)) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public boolean removeAll(final IntCollection c) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean retainAll(final IntCollection c) {
            throw newUnmodifiableException();
        }

    }

    private final class Int2FloatEntrySet extends AbstractSet<Int2FloatMap.Entry>
            implements ObjectSet<Int2FloatMap.Entry> {

        private final ObjectSet<Int2FloatMap.Entry>[] delegates;

        @SuppressWarnings("unchecked")
        private Int2FloatEntrySet() {
            this.delegates = new ObjectSet[maps.length];
            for (int i = 0; i < maps.length; i++) {
                delegates[i] = maps[i].int2FloatEntrySet();
            }
        }

        @Override
        public int size() {
            return ConcurrentInt2FloatMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return ConcurrentInt2FloatMap.this.isEmpty();
        }

        @Override
        public boolean contains(final Object o) {
            if (!(o instanceof Map.Entry)) {
                return false;
            }
            final Map.Entry<?, ?> entry = (Map.Entry<?, ?>) o;
            final int bucket = getBucket(entry.getKey());
            try (ICloseableLock lock = readAt(bucket)) {
                if (delegates[bucket].contains(entry)) {
                    return true;
                }
            }
            return false;
        }

        @Override
        public ObjectIterator<Int2FloatMap.Entry> iterator() {
            return new IObjectIterator<Int2FloatMap.Entry>() {
                private int bucketIndex = -1;
                private Iterator<? extends Int2FloatMap.Entry> currentIterator = it.unimi.dsi.fastutil.objects.ObjectIterators
                        .emptyIterator();
                private int seenKey;
                private boolean seenValid;

                @Override
                public boolean hasNext() {
                    while (!currentIterator.hasNext()) {
                        bucketIndex++;
                        if (bucketIndex >= delegates.length) {
                            return false;
                        }
                        currentIterator = newIterator(bucketIndex);
                    }
                    return true;
                }

                private Iterator<? extends Int2FloatMap.Entry> newIterator(final int bucket) {
                    try (ICloseableLock lock = readAt(bucket)) {
                        final NodeBufferingIterator<NodeImmutableInt2FloatEntry> buffer = new NodeBufferingIterator<NodeImmutableInt2FloatEntry>();
                        final ObjectIterator<Int2FloatMap.Entry> it = delegates[bucket].iterator();
                        while (it.hasNext()) {
                            final Int2FloatMap.Entry next = it.next();
                            buffer.add(NodeImmutableInt2FloatEntry.of(next.getIntKey(), next.getFloatValue()));
                        }
                        return buffer;
                    }
                }

                @Override
                public Int2FloatMap.Entry next() {
                    if (!hasNext()) {
                        throw FastNoSuchElementException.getInstance("No more elements");
                    }
                    final Int2FloatMap.Entry entry = currentIterator.next();
                    seenKey = entry.getIntKey();
                    seenValid = true;
                    return entry;
                }

                @Override
    public void remove() {
        if (!seenValid) {
            throw new IllegalStateException("remove() called before next() or twice");
        }
        seenValid = false;
        ConcurrentInt2FloatMap.this.remove(seenKey);
    }

                @Override
                public String toString() {
                    return bucketIndex + ": " + currentIterator;
                }
            };
        }

        @Override
        public boolean add(final Int2FloatMap.Entry e) {
            throw newUnmodifiableException();
        }

        @Override
    public boolean remove(final Object o) {
        if (!(o instanceof Map.Entry)) {
            return false;
        }
        final Map.Entry<?, ?> entry = (Map.Entry<?, ?>) o;
        return ConcurrentInt2FloatMap.this.remove(entry.getKey(), entry.getValue());
    }

        @Override
        public boolean addAll(final Collection<? extends Int2FloatMap.Entry> c) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean retainAll(final Collection<?> c) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean removeAll(final Collection<?> c) {
            throw newUnmodifiableException();
        }

        @Override
    public void clear() {
        ConcurrentInt2FloatMap.this.clear();
    }

    }

}