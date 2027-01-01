package de.invesdwin.util.collections.primitive.objkey;

import java.util.AbstractCollection;
import java.util.AbstractSet;
import java.util.Collection;
import java.util.Iterator;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.DoubleBinaryOperator;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.iterable.buffer.NodeBufferingIterator;
import de.invesdwin.util.collections.primitive.APrimitiveConcurrentMap;
import de.invesdwin.util.collections.primitive.PrimitiveConcurrentMapConfig;
import de.invesdwin.util.collections.primitive.objkey.entry.NodeImmutableObject2DoubleEntry;
import de.invesdwin.util.collections.primitive.objkey.striped.IObjectIterator;
import de.invesdwin.util.concurrent.lock.ICloseableLock;
import de.invesdwin.util.concurrent.lock.strategy.DefaultLockingStrategy;
import de.invesdwin.util.concurrent.lock.strategy.ILockingStrategy;
import de.invesdwin.util.error.FastNoSuchElementException;
import de.invesdwin.util.lang.Objects;
import de.invesdwin.util.math.Doubles;
import it.unimi.dsi.fastutil.doubles.DoubleCollection;
import it.unimi.dsi.fastutil.doubles.DoubleIterator;
import it.unimi.dsi.fastutil.objects.Object2DoubleFunction;
import it.unimi.dsi.fastutil.objects.Object2DoubleMap;
import it.unimi.dsi.fastutil.objects.Object2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.ObjectSet;

@ThreadSafe
public class ConcurrentObject2DoubleMap<K> extends APrimitiveConcurrentMap<K, Double> implements Object2DoubleMap<K> {
    public static final double DEFAULT_VALUE = Doubles.DEFAULT_MISSING_VALUE;

    protected final Object2DoubleOpenHashMap<K>[] maps;
    protected final double defaultValue;
    private final ObjectSet<Object2DoubleMap.Entry<K>> object2DoubleEntrySet;
    private final ObjectSet<K> keySet;
    private final DoubleCollection values;

    public ConcurrentObject2DoubleMap() {
        this(PrimitiveConcurrentMapConfig.DEFAULT);
    }

    public ConcurrentObject2DoubleMap(final PrimitiveConcurrentMapConfig config) {
        this(config, DEFAULT_VALUE);
    }

    public ConcurrentObject2DoubleMap(final int concurrencyLevel, final int initialCapacity, final float loadFactor) {
        this(concurrencyLevel, initialCapacity, loadFactor, DEFAULT_VALUE);
    }

    public ConcurrentObject2DoubleMap(final int concurrencyLevel, final int initialCapacity, final float loadFactor,
            final double defaultValue) {
        this(concurrencyLevel, initialCapacity, loadFactor, defaultValue,
                DefaultLockingStrategy.INSTANCE);
    }

    @SuppressWarnings("unchecked")
    private ConcurrentObject2DoubleMap(final int concurrencyLevel, final int initialCapacity, final float loadFactor,
            final double defaultValue,
            final ILockingStrategy lockingStrategy) {
        super(concurrencyLevel, lockingStrategy);
        this.maps = new Object2DoubleOpenHashMap[concurrencyLevel];
        this.defaultValue = defaultValue;
        final int bucketCapacity = newBucketCapacity(initialCapacity, concurrencyLevel);
        for (int i = 0; i < concurrencyLevel; i++) {
            final Object2DoubleOpenHashMap<K> map = new Object2DoubleOpenHashMap<>(bucketCapacity, loadFactor);
            map.defaultReturnValue(defaultValue);
            maps[i] = map;
        }
        this.object2DoubleEntrySet = new Object2DoubleEntrySet();
        this.keySet = new KeySet();
        this.values = new ValuesCollection();
    }

    public ConcurrentObject2DoubleMap(final PrimitiveConcurrentMapConfig config, final double defaultValue) {
        this(config.getConcurrencyLevel(), config.getInitialCapacity(), config.getLoadFactor(), defaultValue,
                config.getLockingStrategy());
    }

    @Override
    protected final Object2DoubleOpenHashMap<K> mapAt(final int index) {
        return maps[index];
    }

    @Override
    public boolean containsKey(final Object key) {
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
    public boolean containsValue(final double value) {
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
    public Double get(final Object key) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = readAt(bucket)) {
            return maps[bucket].get(key);
        }
    }

    @Override
    public double getDouble(final Object key) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = readAt(bucket)) {
            return maps[bucket].getDouble(key);
        }
    }

    @Deprecated
    @Override
    public Double getOrDefault(final Object key, final Double defaultValue) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = readAt(bucket)) {
            return maps[bucket].getOrDefault(key, defaultValue);
        }
    }

    @Override
    public double getOrDefault(final Object key, final double defaultValue) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = readAt(bucket)) {
            return maps[bucket].getOrDefault(key, defaultValue);
        }
    }

    @Deprecated
    @Override
    public Double put(final K key, final Double value) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            final boolean existed = maps[bucket].containsKey(key);
            final Double existing = maps[bucket].put(key, value);
            if (!existed) {
                size.incrementAndGet();
            }
            return existing;
        }
    }

    @Override
    public double put(final K key, final double value) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            final boolean existed = maps[bucket].containsKey(key);
            final double existing = maps[bucket].put(key, value);
            if (!existed) {
                size.incrementAndGet();
            }
            return existing;
        }
    }

    @Deprecated
    @Override
    public Double remove(final Object key) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            final boolean existed = maps[bucket].containsKey(key);
            final Double removed = maps[bucket].remove(key);
            if (existed) {
                size.decrementAndGet();
            }
            return removed;
        }
    }

    @Override
    public double removeDouble(final Object key) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            final boolean existed = maps[bucket].containsKey(key);
            final double removed = maps[bucket].removeDouble(key);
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
    public boolean remove(final Object key, final double value) {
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
    public void defaultReturnValue(final double rv) {
        throw new UnsupportedOperationException();
    }

    @Override
    public double defaultReturnValue() {
        return defaultValue;
    }

    @Deprecated
    @Override
    public Double computeIfAbsent(final K key, final Function<? super K, ? extends Double> mappingFunction) {
        java.util.Objects.requireNonNull(mappingFunction);
        final int bucket = getBucket(key);
        final Object2DoubleOpenHashMap<K> m = maps[bucket];
        Double v;
        try (ICloseableLock lock = readAt(bucket)) {
            v = m.get(key);
        }
        if (v == null) {
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            v = mappingFunction.apply(key);
            if (v != null) {
                try (ICloseableLock lock = writeAt(bucket)) {
                    final Double oldV = m.get(key);
                    if (oldV != null) {
                        v = oldV;
                    } else {
                        final boolean existed = m.containsKey(key);
                        m.put(key, v.doubleValue());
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
    public double computeIfAbsent(final K key, final Object2DoubleFunction<? super K> mappingFunction) {
        java.util.Objects.requireNonNull(mappingFunction);
        final int bucket = getBucket(key);
        final Object2DoubleOpenHashMap<K> m = maps[bucket];
        final double oldValue;
        final boolean present;
        try (ICloseableLock lock = readAt(bucket)) {
            present = m.containsKey(key);
            oldValue = m.getDouble(key);
        }
        if (present) {
            return oldValue;
        }
        if (!mappingFunction.containsKey(key)) {
            return defaultValue;
        }
        //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
        final double newValue = mappingFunction.get(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            if (m.containsKey(key)) {
                return m.getDouble(key);
            }
            m.put(key, newValue);
            size.incrementAndGet();
            return newValue;
        }
    }

    @Override
    public double computeIfAbsent(final K key, final ToDoubleFunction<? super K> mappingFunction) {
        java.util.Objects.requireNonNull(mappingFunction);
        final int bucket = getBucket(key);
        final Object2DoubleOpenHashMap<K> m = maps[bucket];
        final double oldValue;
        final boolean present;
        try (ICloseableLock lock = readAt(bucket)) {
            present = m.containsKey(key);
            oldValue = m.getDouble(key);
        }
        if (present) {
            return oldValue;
        }
        //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
        final double newValue = mappingFunction.applyAsDouble(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            if (m.containsKey(key)) {
                return m.getDouble(key);
            }
            m.put(key, newValue);
            size.incrementAndGet();
            return newValue;
        }
    }

    @Override
    public double putIfAbsent(final K key, final double value) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            if (maps[bucket].containsKey(key)) {
                return maps[bucket].getDouble(key);
            }
            maps[bucket].put(key, value);
            size.incrementAndGet();
            return defaultValue;
        }
    }

    @Deprecated
    @Override
    public Double putIfAbsent(final K key, final Double value) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            final Double existing = maps[bucket].get(key);
            if (existing != null) {
                return existing;
            }
            final boolean existed = maps[bucket].containsKey(key);
            maps[bucket].put(key, value.doubleValue());
            if (!existed) {
                size.incrementAndGet();
            }
            return null;
        }
    }

    @Override
    public boolean replace(final K key, final double oldValue, final double newValue) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            return maps[bucket].replace(key, oldValue, newValue);
        }
    }

    @Override
    public double replace(final K key, final double value) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            return maps[bucket].replace(key, value);
        }
    }

    @Deprecated
    @Override
    public boolean replace(final K key, final Double oldValue, final Double newValue) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            return maps[bucket].replace(key, oldValue, newValue);
        }
    }

    @Deprecated
    @Override
    public Double replace(final K key, final Double value) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            return maps[bucket].replace(key, value);
        }
    }

    @Override
    public double computeDoubleIfPresent(final K key, final BiFunction<? super K, ? super Double, ? extends Double> remappingFunction) {
        final Double newValue = computeDoubleIfPresentTypedAtomic(key, remappingFunction);
        return newValue == null ? defaultValue : newValue.doubleValue();
    }

    @Deprecated
    @Override
    public Double computeIfPresent(final K key, final BiFunction<? super K, ? super Double, ? extends Double> remappingFunction) {
        return computeIfPresentJDKAtomic(key, remappingFunction);
    }

    @Override
    public double computeDouble(final K key, final BiFunction<? super K, ? super Double, ? extends Double> remappingFunction) {
        final Double newValue = computeDoubleTypedAtomic(key, remappingFunction);
        return newValue == null ? defaultValue : newValue.doubleValue();
    }

    @Deprecated
    @Override
    public Double compute(final K key, final BiFunction<? super K, ? super Double, ? extends Double> remappingFunction) {
        return computeJDKAtomic(key, remappingFunction);
    }

    @Override
    public double merge(final K key, final double value, final BiFunction<? super Double, ? super Double, ? extends Double> remappingFunction) {
        final Double newValue = mergeDoubleTypedAtomic(key, value, remappingFunction);
        return newValue == null ? defaultValue : newValue.doubleValue();
    }

    @Deprecated
    @Override
    public Double merge(final K key, final Double value, final BiFunction<? super Double, ? super Double, ? extends Double> remappingFunction) {
        return mergeJDKAtomic(key, value, remappingFunction);
    }

    @Override
    public double mergeDouble(final K key, final double value, final DoubleBinaryOperator remappingFunction) {
        return mergeDoublePrimitiveAtomic(key, value, remappingFunction);
    }

    @Override
    public void replaceAll(final BiFunction<? super K, ? super Double, ? extends Double> function) {
        java.util.Objects.requireNonNull(function);
        final Iterator<Object2DoubleMap.Entry<K>> it = object2DoubleEntrySet.iterator();
        while (it.hasNext()) {
            final Object2DoubleMap.Entry<K> snapshot = it.next();
            final K key = snapshot.getKey();
            final int bucket = getBucket(key);
            final Object2DoubleOpenHashMap<K> m = maps[bucket];
            while (true) {
                final double current;
                final boolean present;
                try (ICloseableLock lock = readAt(bucket)) {
                    present = m.containsKey(key);
                    current = m.getDouble(key);
                }
                if (!present) {
                    break;
                }
                //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
                final Double newValue = function.apply(key, Double.valueOf(current));
                try (ICloseableLock lock = writeAt(bucket)) {
                    if (!m.containsKey(key) || !Objects.equals(m.getDouble(key), current)) {
                        continue;
                    }
                    if (newValue == null) {
                        m.removeDouble(key);
                        size.decrementAndGet();
                    } else {
                        m.put(key, newValue.doubleValue());
                    }
                    break;
                }
            }
        }
    }

    public Double computeDoubleIfPresentTypedAtomic(final K key, final BiFunction<? super K, ? super Double, ? extends Double> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int bucket = getBucket(key);
        final Object2DoubleOpenHashMap<K> m = maps[bucket];
        while (true) {
            final double oldValue;
            final boolean present;
            try (ICloseableLock lock = readAt(bucket)) {
                present = m.containsKey(key);
                oldValue = m.getDouble(key);
            }
            if (!present) {
                return null;
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final Double newValue = remappingFunction.apply(key, Double.valueOf(oldValue));
            try (ICloseableLock lock = writeAt(bucket)) {
                if (!m.containsKey(key) || !Objects.equals(m.getDouble(key), oldValue)) {
                    continue;
                }
                if (newValue == null) {
                    m.removeDouble(key);
                    size.decrementAndGet();
                    return null;
                }
                m.put(key, newValue.doubleValue());
                return newValue;
            }
        }
    }

    public Double computeDoubleTypedAtomic(final K key, final BiFunction<? super K, ? super Double, ? extends Double> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int bucket = getBucket(key);
        final Object2DoubleOpenHashMap<K> m = maps[bucket];
        while (true) {
            final double oldValue;
            final boolean present;
            try (ICloseableLock lock = readAt(bucket)) {
                present = m.containsKey(key);
                oldValue = m.getDouble(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final Double newValue = remappingFunction.apply(key, present ? Double.valueOf(oldValue) : null);
            try (ICloseableLock lock = writeAt(bucket)) {
                if (m.containsKey(key) != present || (present && !Objects.equals(m.getDouble(key), oldValue))) {
                    continue;
                }
                if (newValue == null) {
                    if (present) {
                        m.removeDouble(key);
                        size.decrementAndGet();
                    }
                    return null;
                }
                final boolean wasPresent = present;
                m.put(key, newValue.doubleValue());
                if (!wasPresent) {
                    size.incrementAndGet();
                }
                return newValue;
            }
        }
    }

    public Double mergeDoubleTypedAtomic(final K key, final double value, final BiFunction<? super Double, ? super Double, ? extends Double> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int bucket = getBucket(key);
        final Object2DoubleOpenHashMap<K> m = maps[bucket];
        while (true) {
            final double oldValue;
            final boolean present;
            try (ICloseableLock lock = readAt(bucket)) {
                present = m.containsKey(key);
                oldValue = m.getDouble(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final Double newValue = present ? remappingFunction.apply(Double.valueOf(oldValue), Double.valueOf(value)) : Double.valueOf(value);
            try (ICloseableLock lock = writeAt(bucket)) {
                if (m.containsKey(key) != present || (present && !Objects.equals(m.getDouble(key), oldValue))) {
                    continue;
                }
                if (present && newValue == null) {
                    m.removeDouble(key);
                    size.decrementAndGet();
                    return null;
                }
                m.put(key, newValue.doubleValue());
                if (!present) {
                    size.incrementAndGet();
                }
                return newValue;
            }
        }
    }

    public double mergeDoublePrimitiveAtomic(final K key, final double value, final DoubleBinaryOperator remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int bucket = getBucket(key);
        final Object2DoubleOpenHashMap<K> m = maps[bucket];
        while (true) {
            final double oldValue;
            final boolean present;
            try (ICloseableLock lock = readAt(bucket)) {
                present = m.containsKey(key);
                oldValue = m.getDouble(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final double newValue = present ? remappingFunction.applyAsDouble(oldValue, value) : value;
            try (ICloseableLock lock = writeAt(bucket)) {
                if (m.containsKey(key) != present || (present && !Objects.equals(m.getDouble(key), oldValue))) {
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

    public Double computeIfPresentJDKAtomic(final K key, final BiFunction<? super K, ? super Double, ? extends Double> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int bucket = getBucket(key);
        final Object2DoubleOpenHashMap<K> m = maps[bucket];
        while (true) {
            final Double oldValue;
            try (ICloseableLock lock = readAt(bucket)) {
                oldValue = m.get(key);
            }
            if (oldValue == null) {
                return null;
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final Double newValue = remappingFunction.apply(key, oldValue);
            try (ICloseableLock lock = writeAt(bucket)) {
                final Double current = m.get(key);
                if (current == null || !Objects.equals(oldValue, current)) {
                    continue;
                }
                if (newValue == null) {
                    m.removeDouble(key);
                    size.decrementAndGet();
                    return null;
                }
                m.put(key, newValue.doubleValue());
                return newValue;
            }
        }
    }

    public Double computeJDKAtomic(final K key, final BiFunction<? super K, ? super Double, ? extends Double> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int bucket = getBucket(key);
        final Object2DoubleOpenHashMap<K> m = maps[bucket];
        while (true) {
            final Double oldValue;
            try (ICloseableLock lock = readAt(bucket)) {
                oldValue = m.get(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final Double newValue = remappingFunction.apply(key, oldValue);
            try (ICloseableLock lock = writeAt(bucket)) {
                if (!Objects.equals(oldValue, m.get(key))) {
                    continue;
                }
                if (newValue == null) {
                    if (oldValue != null) {
                        m.removeDouble(key);
                        size.decrementAndGet();
                    }
                    return null;
                }
                final boolean existed = m.containsKey(key);
                m.put(key, newValue.doubleValue());
                if (!existed) {
                    size.incrementAndGet();
                }
                return newValue;
            }
        }
    }

    public Double mergeJDKAtomic(final K key, final Double value, final BiFunction<? super Double, ? super Double, ? extends Double> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        java.util.Objects.requireNonNull(value);
        final int bucket = getBucket(key);
        final Object2DoubleOpenHashMap<K> m = maps[bucket];
        while (true) {
            final Double oldValue;
            try (ICloseableLock lock = readAt(bucket)) {
                oldValue = m.get(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final Double newValue = oldValue != null ? remappingFunction.apply(oldValue, value) : value;
            try (ICloseableLock lock = writeAt(bucket)) {
                if (!Objects.equals(oldValue, m.get(key))) {
                    continue;
                }
                if (oldValue != null && newValue == null) {
                    m.removeDouble(key);
                    size.decrementAndGet();
                    return null;
                }
                final boolean existed = m.containsKey(key);
                m.put(key, newValue.doubleValue());
                if (!existed) {
                    size.incrementAndGet();
                }
                return newValue;
            }
        }
    }

    @Deprecated
    @Override
    public ObjectSet<Map.Entry<K, Double>> entrySet() {
        return Object2DoubleMap.super.entrySet();
    }

    @Override
    public ObjectSet<Object2DoubleMap.Entry<K>> object2DoubleEntrySet() {
        return object2DoubleEntrySet;
    }

    @Override
    public ObjectSet<K> keySet() {
        return keySet;
    }

    @Override
    public DoubleCollection values() {
        return values;
    }

    private final class ValuesCollection extends AbstractCollection<Double> implements DoubleCollection {
        private final DoubleCollection[] delegates;

        private ValuesCollection() {
            this.delegates = new DoubleCollection[maps.length];
            for (int i = 0; i < maps.length; i++) {
                delegates[i] = maps[i].values();
            }
        }

        @Override
        public boolean add(final Double k) {
            throw newUnmodifiableException();
        }

        @Override
    public boolean remove(final Object k) {
        final Iterator<Object2DoubleMap.Entry<K>> it = object2DoubleEntrySet.iterator();
        while (it.hasNext()) {
            final Object2DoubleMap.Entry<K> next = it.next();
            if (Objects.equals(k, next.getValue())) {
                return ConcurrentObject2DoubleMap.this.remove(next.getKey(), next.getValue());
            }
        }
        return false;
    }

        @Override
        public int size() {
            return ConcurrentObject2DoubleMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return ConcurrentObject2DoubleMap.this.isEmpty();
        }

        @Deprecated
        @Override
        public boolean contains(final Object o) {
            return containsValue(o);
        }

        @Override
        public boolean contains(final double key) {
            return containsValue(key);
        }

        @Override
        public DoubleIterator iterator() {
            final Iterator<Object2DoubleMap.Entry<K>> it = object2DoubleEntrySet.iterator();
            return new DoubleIterator() {
                @Override
                public boolean hasNext() {
                    return it.hasNext();
                }

                @Deprecated
                @Override
                public Double next() {
                    return it.next().getValue();
                }

                @Override
                public double nextDouble() {
                    return it.next().getDoubleValue();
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
        ConcurrentObject2DoubleMap.this.clear();
    }

        @Override
        public boolean addAll(final Collection<? extends Double> c) {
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
    public boolean removeIf(final Predicate<? super Double> filter) {
        java.util.Objects.requireNonNull(filter);
        final Iterator<Object2DoubleMap.Entry<K>> it = object2DoubleEntrySet.iterator();
        boolean removed = false;
        while (it.hasNext()) {
            final Object2DoubleMap.Entry<K> next = it.next();
            if (filter.test(next.getValue())) {
                removed = ConcurrentObject2DoubleMap.this.remove(next.getKey(), next.getValue()) || removed;
            }
        }
        return removed;
    }

        @Override
        public boolean add(final double key) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean rem(final double key) {
            throw newUnmodifiableException();
        }

        @Override
        public double[] toDoubleArray() {
            return Doubles.checkedCastVector(toArray(Doubles.EMPTY_ARRAY_OBJ));
        }

        @Override
        public double[] toArray(final double[] a) {
            if (a.length != 0) {
                throw new IllegalArgumentException("a.length needs to be 0, but " + a.length);
            }
            return toDoubleArray();
        }

        @Override
        public boolean addAll(final DoubleCollection c) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean containsAll(final DoubleCollection c) {
            final DoubleIterator it = c.iterator();
            while (it.hasNext()) {
                final double e = it.nextDouble();
                if (!contains(e)) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public boolean removeAll(final DoubleCollection c) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean retainAll(final DoubleCollection c) {
            throw newUnmodifiableException();
        }

    }

    private final class KeySet extends AbstractSet<K> implements ObjectSet<K> {

        private final ObjectSet<K>[] delegates;

        @SuppressWarnings("unchecked")
        private KeySet() {
            this.delegates = new ObjectSet[maps.length];
            for (int i = 0; i < maps.length; i++) {
                delegates[i] = maps[i].keySet();
            }
        }

        @Override
        public int size() {
            return ConcurrentObject2DoubleMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return ConcurrentObject2DoubleMap.this.isEmpty();
        }

        @Override
        public boolean contains(final Object o) {
            return containsKey(o);
        }

        @Override
        public ObjectIterator<K> iterator() {
            final Iterator<Object2DoubleMap.Entry<K>> it = object2DoubleEntrySet.iterator();
            return new IObjectIterator<K>() {
                @Override
                public boolean hasNext() {
                    return it.hasNext();
                }

                @Override
                public K next() {
                    return it.next().getKey();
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
        public boolean add(final K e) {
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
        public boolean addAll(final Collection<? extends K> c) {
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
        ConcurrentObject2DoubleMap.this.clear();
    }

    }

    private final class Object2DoubleEntrySet extends AbstractSet<Object2DoubleMap.Entry<K>>
            implements ObjectSet<Object2DoubleMap.Entry<K>> {

        private final ObjectSet<Object2DoubleMap.Entry<K>>[] delegates;

        @SuppressWarnings("unchecked")
        private Object2DoubleEntrySet() {
            this.delegates = new ObjectSet[maps.length];
            for (int i = 0; i < maps.length; i++) {
                delegates[i] = maps[i].object2DoubleEntrySet();
            }
        }

        @Override
        public int size() {
            return ConcurrentObject2DoubleMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return ConcurrentObject2DoubleMap.this.isEmpty();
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
        public ObjectIterator<Object2DoubleMap.Entry<K>> iterator() {
            return new IObjectIterator<Object2DoubleMap.Entry<K>>() {
                private int bucketIndex = -1;
                private Iterator<? extends Object2DoubleMap.Entry<K>> currentIterator = it.unimi.dsi.fastutil.objects.ObjectIterators
                        .emptyIterator();
                private K seenKey;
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

                private Iterator<? extends Object2DoubleMap.Entry<K>> newIterator(final int bucket) {
                    try (ICloseableLock lock = readAt(bucket)) {
                        final NodeBufferingIterator<NodeImmutableObject2DoubleEntry<K>> buffer = new NodeBufferingIterator<NodeImmutableObject2DoubleEntry<K>>();
                        final ObjectIterator<Object2DoubleMap.Entry<K>> it = delegates[bucket].iterator();
                        while (it.hasNext()) {
                            final Object2DoubleMap.Entry<K> next = it.next();
                            buffer.add(NodeImmutableObject2DoubleEntry.of(next.getKey(), next.getDoubleValue()));
                        }
                        return buffer;
                    }
                }

                @Override
                public Object2DoubleMap.Entry<K> next() {
                    if (!hasNext()) {
                        throw FastNoSuchElementException.getInstance("No more elements");
                    }
                    final Object2DoubleMap.Entry<K> next = currentIterator.next();
                    seenKey = next.getKey();
                    seenValid = true;
                    return next;
                }

                @Override
    public void remove() {
        if (!seenValid) {
            throw new IllegalStateException("remove() called before next() or twice");
        }
        seenValid = false;
        ConcurrentObject2DoubleMap.this.removeDouble(seenKey);
    }

                @Override
                public String toString() {
                    return bucketIndex + ": " + currentIterator;
                }
            };
        }

        @Override
        public boolean add(final Object2DoubleMap.Entry<K> e) {
            throw newUnmodifiableException();
        }

        @Override
    public boolean remove(final Object o) {
        if (!(o instanceof Map.Entry)) {
            return false;
        }
        final Map.Entry<?, ?> entry = (Map.Entry<?, ?>) o;
        return ConcurrentObject2DoubleMap.this.remove(entry.getKey(), entry.getValue());
    }

        @Override
        public boolean addAll(final Collection<? extends Object2DoubleMap.Entry<K>> c) {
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
        ConcurrentObject2DoubleMap.this.clear();
    }

    }

}