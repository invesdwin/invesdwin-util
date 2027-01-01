package de.invesdwin.util.collections.primitive.objkey;

import java.util.AbstractCollection;
import java.util.AbstractSet;
import java.util.Collection;
import java.util.Iterator;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.IntBinaryOperator;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.iterable.buffer.NodeBufferingIterator;
import de.invesdwin.util.collections.primitive.APrimitiveConcurrentMap;
import de.invesdwin.util.collections.primitive.PrimitiveConcurrentMapConfig;
import de.invesdwin.util.collections.primitive.objkey.entry.NodeImmutableObject2IntEntry;
import de.invesdwin.util.collections.primitive.objkey.striped.IObjectIterator;
import de.invesdwin.util.concurrent.lock.ICloseableLock;
import de.invesdwin.util.concurrent.lock.strategy.DefaultLockingStrategy;
import de.invesdwin.util.concurrent.lock.strategy.ILockingStrategy;
import de.invesdwin.util.error.FastNoSuchElementException;
import de.invesdwin.util.lang.Objects;
import de.invesdwin.util.math.Integers;
import it.unimi.dsi.fastutil.ints.IntCollection;
import it.unimi.dsi.fastutil.ints.IntIterator;
import it.unimi.dsi.fastutil.objects.Object2IntFunction;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.ObjectSet;

@ThreadSafe
public class ConcurrentObject2IntMap<K> extends APrimitiveConcurrentMap<K, Integer> implements Object2IntMap<K> {
    public static final int DEFAULT_VALUE = Integers.DEFAULT_MISSING_VALUE;

    protected final Object2IntOpenHashMap<K>[] maps;
    protected final int defaultValue;
    private final ObjectSet<Object2IntMap.Entry<K>> object2IntEntrySet;
    private final ObjectSet<K> keySet;
    private final IntCollection values;

    public ConcurrentObject2IntMap() {
        this(PrimitiveConcurrentMapConfig.DEFAULT);
    }

    public ConcurrentObject2IntMap(final PrimitiveConcurrentMapConfig config) {
        this(config, DEFAULT_VALUE);
    }

    public ConcurrentObject2IntMap(final int concurrencyLevel, final int initialCapacity, final float loadFactor) {
        this(concurrencyLevel, initialCapacity, loadFactor, DEFAULT_VALUE);
    }

    public ConcurrentObject2IntMap(final int concurrencyLevel, final int initialCapacity, final float loadFactor,
            final int defaultValue) {
        this(concurrencyLevel, initialCapacity, loadFactor, defaultValue,
                DefaultLockingStrategy.INSTANCE);
    }

    @SuppressWarnings("unchecked")
    private ConcurrentObject2IntMap(final int concurrencyLevel, final int initialCapacity, final float loadFactor,
            final int defaultValue,
            final ILockingStrategy lockingStrategy) {
        super(concurrencyLevel, lockingStrategy);
        this.maps = new Object2IntOpenHashMap[concurrencyLevel];
        this.defaultValue = defaultValue;
        final int bucketCapacity = newBucketCapacity(initialCapacity, concurrencyLevel);
        for (int i = 0; i < concurrencyLevel; i++) {
            final Object2IntOpenHashMap<K> map = new Object2IntOpenHashMap<>(bucketCapacity, loadFactor);
            map.defaultReturnValue(defaultValue);
            maps[i] = map;
        }
        this.object2IntEntrySet = new Object2IntEntrySet();
        this.keySet = new KeySet();
        this.values = new ValuesCollection();
    }

    public ConcurrentObject2IntMap(final PrimitiveConcurrentMapConfig config, final int defaultValue) {
        this(config.getConcurrencyLevel(), config.getInitialCapacity(), config.getLoadFactor(), defaultValue,
                config.getLockingStrategy());
    }

    @Override
    protected final Object2IntOpenHashMap<K> mapAt(final int index) {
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
    public boolean containsValue(final int value) {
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
    public Integer get(final Object key) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = readAt(bucket)) {
            return maps[bucket].get(key);
        }
    }

    @Override
    public int getInt(final Object key) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = readAt(bucket)) {
            return maps[bucket].getInt(key);
        }
    }

    @Deprecated
    @Override
    public Integer getOrDefault(final Object key, final Integer defaultValue) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = readAt(bucket)) {
            return maps[bucket].getOrDefault(key, defaultValue);
        }
    }

    @Override
    public int getOrDefault(final Object key, final int defaultValue) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = readAt(bucket)) {
            return maps[bucket].getOrDefault(key, defaultValue);
        }
    }

    @Deprecated
    @Override
    public Integer put(final K key, final Integer value) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            final boolean existed = maps[bucket].containsKey(key);
            final Integer existing = maps[bucket].put(key, value);
            if (!existed) {
                size.incrementAndGet();
            }
            return existing;
        }
    }

    @Override
    public int put(final K key, final int value) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            final boolean existed = maps[bucket].containsKey(key);
            final int existing = maps[bucket].put(key, value);
            if (!existed) {
                size.incrementAndGet();
            }
            return existing;
        }
    }

    @Deprecated
    @Override
    public Integer remove(final Object key) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            final boolean existed = maps[bucket].containsKey(key);
            final Integer removed = maps[bucket].remove(key);
            if (existed) {
                size.decrementAndGet();
            }
            return removed;
        }
    }

    @Override
    public int removeInt(final Object key) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            final boolean existed = maps[bucket].containsKey(key);
            final int removed = maps[bucket].removeInt(key);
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
    public boolean remove(final Object key, final int value) {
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
    public void defaultReturnValue(final int rv) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int defaultReturnValue() {
        return defaultValue;
    }

    @Deprecated
    @Override
    public Integer computeIfAbsent(final K key, final Function<? super K, ? extends Integer> mappingFunction) {
        java.util.Objects.requireNonNull(mappingFunction);
        final int bucket = getBucket(key);
        final Object2IntOpenHashMap<K> m = maps[bucket];
        Integer v;
        try (ICloseableLock lock = readAt(bucket)) {
            v = m.get(key);
        }
        if (v == null) {
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            v = mappingFunction.apply(key);
            if (v != null) {
                try (ICloseableLock lock = writeAt(bucket)) {
                    final Integer oldV = m.get(key);
                    if (oldV != null) {
                        v = oldV;
                    } else {
                        final boolean existed = m.containsKey(key);
                        m.put(key, v.intValue());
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
    public int computeIfAbsent(final K key, final Object2IntFunction<? super K> mappingFunction) {
        java.util.Objects.requireNonNull(mappingFunction);
        final int bucket = getBucket(key);
        final Object2IntOpenHashMap<K> m = maps[bucket];
        final int oldValue;
        final boolean present;
        try (ICloseableLock lock = readAt(bucket)) {
            present = m.containsKey(key);
            oldValue = m.getInt(key);
        }
        if (present) {
            return oldValue;
        }
        if (!mappingFunction.containsKey(key)) {
            return defaultValue;
        }
        //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
        final int newValue = mappingFunction.get(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            if (m.containsKey(key)) {
                return m.getInt(key);
            }
            m.put(key, newValue);
            size.incrementAndGet();
            return newValue;
        }
    }

    @Override
    public int computeIfAbsent(final K key, final ToIntFunction<? super K> mappingFunction) {
        java.util.Objects.requireNonNull(mappingFunction);
        final int bucket = getBucket(key);
        final Object2IntOpenHashMap<K> m = maps[bucket];
        final int oldValue;
        final boolean present;
        try (ICloseableLock lock = readAt(bucket)) {
            present = m.containsKey(key);
            oldValue = m.getInt(key);
        }
        if (present) {
            return oldValue;
        }
        //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
        final int newValue = mappingFunction.applyAsInt(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            if (m.containsKey(key)) {
                return m.getInt(key);
            }
            m.put(key, newValue);
            size.incrementAndGet();
            return newValue;
        }
    }

    @Override
    public int putIfAbsent(final K key, final int value) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            if (maps[bucket].containsKey(key)) {
                return maps[bucket].getInt(key);
            }
            maps[bucket].put(key, value);
            size.incrementAndGet();
            return defaultValue;
        }
    }

    @Deprecated
    @Override
    public Integer putIfAbsent(final K key, final Integer value) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            final Integer existing = maps[bucket].get(key);
            if (existing != null) {
                return existing;
            }
            final boolean existed = maps[bucket].containsKey(key);
            maps[bucket].put(key, value.intValue());
            if (!existed) {
                size.incrementAndGet();
            }
            return null;
        }
    }

    @Override
    public boolean replace(final K key, final int oldValue, final int newValue) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            return maps[bucket].replace(key, oldValue, newValue);
        }
    }

    @Override
    public int replace(final K key, final int value) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            return maps[bucket].replace(key, value);
        }
    }

    @Deprecated
    @Override
    public boolean replace(final K key, final Integer oldValue, final Integer newValue) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            return maps[bucket].replace(key, oldValue, newValue);
        }
    }

    @Deprecated
    @Override
    public Integer replace(final K key, final Integer value) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            return maps[bucket].replace(key, value);
        }
    }

    @Override
    public int computeIntIfPresent(final K key, final BiFunction<? super K, ? super Integer, ? extends Integer> remappingFunction) {
        final Integer newValue = computeIntIfPresentTypedAtomic(key, remappingFunction);
        return newValue == null ? defaultValue : newValue.intValue();
    }

    @Deprecated
    @Override
    public Integer computeIfPresent(final K key, final BiFunction<? super K, ? super Integer, ? extends Integer> remappingFunction) {
        return computeIfPresentJDKAtomic(key, remappingFunction);
    }

    @Override
    public int computeInt(final K key, final BiFunction<? super K, ? super Integer, ? extends Integer> remappingFunction) {
        final Integer newValue = computeIntTypedAtomic(key, remappingFunction);
        return newValue == null ? defaultValue : newValue.intValue();
    }

    @Deprecated
    @Override
    public Integer compute(final K key, final BiFunction<? super K, ? super Integer, ? extends Integer> remappingFunction) {
        return computeJDKAtomic(key, remappingFunction);
    }

    @Override
    public int merge(final K key, final int value, final BiFunction<? super Integer, ? super Integer, ? extends Integer> remappingFunction) {
        final Integer newValue = mergeIntTypedAtomic(key, value, remappingFunction);
        return newValue == null ? defaultValue : newValue.intValue();
    }

    @Deprecated
    @Override
    public Integer merge(final K key, final Integer value, final BiFunction<? super Integer, ? super Integer, ? extends Integer> remappingFunction) {
        return mergeJDKAtomic(key, value, remappingFunction);
    }

    @Override
    public int mergeInt(final K key, final int value, final IntBinaryOperator remappingFunction) {
        return mergeIntPrimitiveAtomic(key, value, remappingFunction);
    }

    @Override
    public void replaceAll(final BiFunction<? super K, ? super Integer, ? extends Integer> function) {
        java.util.Objects.requireNonNull(function);
        final Iterator<Object2IntMap.Entry<K>> it = object2IntEntrySet.iterator();
        while (it.hasNext()) {
            final Object2IntMap.Entry<K> snapshot = it.next();
            final K key = snapshot.getKey();
            final int bucket = getBucket(key);
            final Object2IntOpenHashMap<K> m = maps[bucket];
            while (true) {
                final int current;
                final boolean present;
                try (ICloseableLock lock = readAt(bucket)) {
                    present = m.containsKey(key);
                    current = m.getInt(key);
                }
                if (!present) {
                    break;
                }
                //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
                final Integer newValue = function.apply(key, Integer.valueOf(current));
                try (ICloseableLock lock = writeAt(bucket)) {
                    if (!m.containsKey(key) || m.getInt(key) != current) {
                        continue;
                    }
                    if (newValue == null) {
                        m.removeInt(key);
                        size.decrementAndGet();
                    } else {
                        m.put(key, newValue.intValue());
                    }
                    break;
                }
            }
        }
    }

    public Integer computeIntIfPresentTypedAtomic(final K key, final BiFunction<? super K, ? super Integer, ? extends Integer> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int bucket = getBucket(key);
        final Object2IntOpenHashMap<K> m = maps[bucket];
        while (true) {
            final int oldValue;
            final boolean present;
            try (ICloseableLock lock = readAt(bucket)) {
                present = m.containsKey(key);
                oldValue = m.getInt(key);
            }
            if (!present) {
                return null;
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final Integer newValue = remappingFunction.apply(key, Integer.valueOf(oldValue));
            try (ICloseableLock lock = writeAt(bucket)) {
                if (!m.containsKey(key) || m.getInt(key) != oldValue) {
                    continue;
                }
                if (newValue == null) {
                    m.removeInt(key);
                    size.decrementAndGet();
                    return null;
                }
                m.put(key, newValue.intValue());
                return newValue;
            }
        }
    }

    public Integer computeIntTypedAtomic(final K key, final BiFunction<? super K, ? super Integer, ? extends Integer> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int bucket = getBucket(key);
        final Object2IntOpenHashMap<K> m = maps[bucket];
        while (true) {
            final int oldValue;
            final boolean present;
            try (ICloseableLock lock = readAt(bucket)) {
                present = m.containsKey(key);
                oldValue = m.getInt(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final Integer newValue = remappingFunction.apply(key, present ? Integer.valueOf(oldValue) : null);
            try (ICloseableLock lock = writeAt(bucket)) {
                if (m.containsKey(key) != present || (present && m.getInt(key) != oldValue)) {
                    continue;
                }
                if (newValue == null) {
                    if (present) {
                        m.removeInt(key);
                        size.decrementAndGet();
                    }
                    return null;
                }
                final boolean wasPresent = present;
                m.put(key, newValue.intValue());
                if (!wasPresent) {
                    size.incrementAndGet();
                }
                return newValue;
            }
        }
    }

    public Integer mergeIntTypedAtomic(final K key, final int value, final BiFunction<? super Integer, ? super Integer, ? extends Integer> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int bucket = getBucket(key);
        final Object2IntOpenHashMap<K> m = maps[bucket];
        while (true) {
            final int oldValue;
            final boolean present;
            try (ICloseableLock lock = readAt(bucket)) {
                present = m.containsKey(key);
                oldValue = m.getInt(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final Integer newValue = present ? remappingFunction.apply(Integer.valueOf(oldValue), Integer.valueOf(value)) : Integer.valueOf(value);
            try (ICloseableLock lock = writeAt(bucket)) {
                if (m.containsKey(key) != present || (present && m.getInt(key) != oldValue)) {
                    continue;
                }
                if (present && newValue == null) {
                    m.removeInt(key);
                    size.decrementAndGet();
                    return null;
                }
                m.put(key, newValue.intValue());
                if (!present) {
                    size.incrementAndGet();
                }
                return newValue;
            }
        }
    }

    public int mergeIntPrimitiveAtomic(final K key, final int value, final IntBinaryOperator remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int bucket = getBucket(key);
        final Object2IntOpenHashMap<K> m = maps[bucket];
        while (true) {
            final int oldValue;
            final boolean present;
            try (ICloseableLock lock = readAt(bucket)) {
                present = m.containsKey(key);
                oldValue = m.getInt(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final int newValue = present ? remappingFunction.applyAsInt(oldValue, value) : value;
            try (ICloseableLock lock = writeAt(bucket)) {
                if (m.containsKey(key) != present || (present && m.getInt(key) != oldValue)) {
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

    public Integer computeIfPresentJDKAtomic(final K key, final BiFunction<? super K, ? super Integer, ? extends Integer> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int bucket = getBucket(key);
        final Object2IntOpenHashMap<K> m = maps[bucket];
        while (true) {
            final Integer oldValue;
            try (ICloseableLock lock = readAt(bucket)) {
                oldValue = m.get(key);
            }
            if (oldValue == null) {
                return null;
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final Integer newValue = remappingFunction.apply(key, oldValue);
            try (ICloseableLock lock = writeAt(bucket)) {
                final Integer current = m.get(key);
                if (current == null || !Objects.equals(oldValue, current)) {
                    continue;
                }
                if (newValue == null) {
                    m.removeInt(key);
                    size.decrementAndGet();
                    return null;
                }
                m.put(key, newValue.intValue());
                return newValue;
            }
        }
    }

    public Integer computeJDKAtomic(final K key, final BiFunction<? super K, ? super Integer, ? extends Integer> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int bucket = getBucket(key);
        final Object2IntOpenHashMap<K> m = maps[bucket];
        while (true) {
            final Integer oldValue;
            try (ICloseableLock lock = readAt(bucket)) {
                oldValue = m.get(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final Integer newValue = remappingFunction.apply(key, oldValue);
            try (ICloseableLock lock = writeAt(bucket)) {
                if (!Objects.equals(oldValue, m.get(key))) {
                    continue;
                }
                if (newValue == null) {
                    if (oldValue != null) {
                        m.removeInt(key);
                        size.decrementAndGet();
                    }
                    return null;
                }
                final boolean existed = m.containsKey(key);
                m.put(key, newValue.intValue());
                if (!existed) {
                    size.incrementAndGet();
                }
                return newValue;
            }
        }
    }

    public Integer mergeJDKAtomic(final K key, final Integer value, final BiFunction<? super Integer, ? super Integer, ? extends Integer> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        java.util.Objects.requireNonNull(value);
        final int bucket = getBucket(key);
        final Object2IntOpenHashMap<K> m = maps[bucket];
        while (true) {
            final Integer oldValue;
            try (ICloseableLock lock = readAt(bucket)) {
                oldValue = m.get(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final Integer newValue = oldValue != null ? remappingFunction.apply(oldValue, value) : value;
            try (ICloseableLock lock = writeAt(bucket)) {
                if (!Objects.equals(oldValue, m.get(key))) {
                    continue;
                }
                if (oldValue != null && newValue == null) {
                    m.removeInt(key);
                    size.decrementAndGet();
                    return null;
                }
                final boolean existed = m.containsKey(key);
                m.put(key, newValue.intValue());
                if (!existed) {
                    size.incrementAndGet();
                }
                return newValue;
            }
        }
    }

    @Deprecated
    @Override
    public ObjectSet<Map.Entry<K, Integer>> entrySet() {
        return Object2IntMap.super.entrySet();
    }

    @Override
    public ObjectSet<Object2IntMap.Entry<K>> object2IntEntrySet() {
        return object2IntEntrySet;
    }

    @Override
    public ObjectSet<K> keySet() {
        return keySet;
    }

    @Override
    public IntCollection values() {
        return values;
    }

    private final class ValuesCollection extends AbstractCollection<Integer> implements IntCollection {
        private final IntCollection[] delegates;

        private ValuesCollection() {
            this.delegates = new IntCollection[maps.length];
            for (int i = 0; i < maps.length; i++) {
                delegates[i] = maps[i].values();
            }
        }

        @Override
        public boolean add(final Integer k) {
            throw newUnmodifiableException();
        }

        @Override
    public boolean remove(final Object k) {
        final Iterator<Object2IntMap.Entry<K>> it = object2IntEntrySet.iterator();
        while (it.hasNext()) {
            final Object2IntMap.Entry<K> next = it.next();
            if (Objects.equals(k, next.getValue())) {
                return ConcurrentObject2IntMap.this.remove(next.getKey(), next.getValue());
            }
        }
        return false;
    }

        @Override
        public int size() {
            return ConcurrentObject2IntMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return ConcurrentObject2IntMap.this.isEmpty();
        }

        @Deprecated
        @Override
        public boolean contains(final Object o) {
            return containsValue(o);
        }

        @Override
        public boolean contains(final int key) {
            return containsValue(key);
        }

        @Override
        public IntIterator iterator() {
            final Iterator<Object2IntMap.Entry<K>> it = object2IntEntrySet.iterator();
            return new IntIterator() {
                @Override
                public boolean hasNext() {
                    return it.hasNext();
                }

                @Deprecated
                @Override
                public Integer next() {
                    return it.next().getValue();
                }

                @Override
                public int nextInt() {
                    return it.next().getIntValue();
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
        ConcurrentObject2IntMap.this.clear();
    }

        @Override
        public boolean addAll(final Collection<? extends Integer> c) {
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
    public boolean removeIf(final Predicate<? super Integer> filter) {
        java.util.Objects.requireNonNull(filter);
        final Iterator<Object2IntMap.Entry<K>> it = object2IntEntrySet.iterator();
        boolean removed = false;
        while (it.hasNext()) {
            final Object2IntMap.Entry<K> next = it.next();
            if (filter.test(next.getValue())) {
                removed = ConcurrentObject2IntMap.this.remove(next.getKey(), next.getValue()) || removed;
            }
        }
        return removed;
    }

        @Override
        public boolean add(final int key) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean rem(final int key) {
            throw newUnmodifiableException();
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
                final int e = it.nextInt();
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
            return ConcurrentObject2IntMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return ConcurrentObject2IntMap.this.isEmpty();
        }

        @Override
        public boolean contains(final Object o) {
            return containsKey(o);
        }

        @Override
        public ObjectIterator<K> iterator() {
            final Iterator<Object2IntMap.Entry<K>> it = object2IntEntrySet.iterator();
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
        ConcurrentObject2IntMap.this.clear();
    }

    }

    private final class Object2IntEntrySet extends AbstractSet<Object2IntMap.Entry<K>>
            implements ObjectSet<Object2IntMap.Entry<K>> {

        private final ObjectSet<Object2IntMap.Entry<K>>[] delegates;

        @SuppressWarnings("unchecked")
        private Object2IntEntrySet() {
            this.delegates = new ObjectSet[maps.length];
            for (int i = 0; i < maps.length; i++) {
                delegates[i] = maps[i].object2IntEntrySet();
            }
        }

        @Override
        public int size() {
            return ConcurrentObject2IntMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return ConcurrentObject2IntMap.this.isEmpty();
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
        public ObjectIterator<Object2IntMap.Entry<K>> iterator() {
            return new IObjectIterator<Object2IntMap.Entry<K>>() {
                private int bucketIndex = -1;
                private Iterator<? extends Object2IntMap.Entry<K>> currentIterator = it.unimi.dsi.fastutil.objects.ObjectIterators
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

                private Iterator<? extends Object2IntMap.Entry<K>> newIterator(final int bucket) {
                    try (ICloseableLock lock = readAt(bucket)) {
                        final NodeBufferingIterator<NodeImmutableObject2IntEntry<K>> buffer = new NodeBufferingIterator<NodeImmutableObject2IntEntry<K>>();
                        final ObjectIterator<Object2IntMap.Entry<K>> it = delegates[bucket].iterator();
                        while (it.hasNext()) {
                            final Object2IntMap.Entry<K> next = it.next();
                            buffer.add(NodeImmutableObject2IntEntry.of(next.getKey(), next.getIntValue()));
                        }
                        return buffer;
                    }
                }

                @Override
                public Object2IntMap.Entry<K> next() {
                    if (!hasNext()) {
                        throw FastNoSuchElementException.getInstance("No more elements");
                    }
                    final Object2IntMap.Entry<K> next = currentIterator.next();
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
        ConcurrentObject2IntMap.this.removeInt(seenKey);
    }

                @Override
                public String toString() {
                    return bucketIndex + ": " + currentIterator;
                }
            };
        }

        @Override
        public boolean add(final Object2IntMap.Entry<K> e) {
            throw newUnmodifiableException();
        }

        @Override
    public boolean remove(final Object o) {
        if (!(o instanceof Map.Entry)) {
            return false;
        }
        final Map.Entry<?, ?> entry = (Map.Entry<?, ?>) o;
        return ConcurrentObject2IntMap.this.remove(entry.getKey(), entry.getValue());
    }

        @Override
        public boolean addAll(final Collection<? extends Object2IntMap.Entry<K>> c) {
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
        ConcurrentObject2IntMap.this.clear();
    }

    }

}