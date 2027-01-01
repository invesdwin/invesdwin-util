package de.invesdwin.util.collections.primitive.longkey;

import java.util.AbstractCollection;
import java.util.AbstractSet;
import java.util.Collection;
import java.util.Iterator;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.LongFunction;
import java.util.function.Predicate;
import java.util.stream.Stream;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.iterable.buffer.NodeBufferingIterator;
import de.invesdwin.util.collections.primitive.APrimitiveConcurrentMap;
import de.invesdwin.util.collections.primitive.PrimitiveConcurrentMapConfig;
import de.invesdwin.util.collections.primitive.longkey.entry.NodeImmutableLong2ObjectEntry;
import de.invesdwin.util.collections.primitive.objkey.striped.IObjectIterator;
import de.invesdwin.util.concurrent.lock.ICloseableLock;
import de.invesdwin.util.concurrent.lock.strategy.DefaultLockingStrategy;
import de.invesdwin.util.concurrent.lock.strategy.ILockingStrategy;
import de.invesdwin.util.error.FastNoSuchElementException;
import de.invesdwin.util.lang.Objects;
import de.invesdwin.util.math.Longs;
import it.unimi.dsi.fastutil.longs.Long2ObjectFunction;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongCollection;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.objects.ObjectCollection;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.ObjectSet;

@ThreadSafe
public class ConcurrentLong2ObjectMap<V> extends APrimitiveConcurrentMap<Long, V> implements Long2ObjectMap<V> {
    protected final Long2ObjectOpenHashMap<V>[] maps;
    protected final V defaultValue;
    private final ObjectSet<Long2ObjectMap.Entry<V>> long2ObjectEntrySet;
    private final LongSet keySet;
    private final ObjectCollection<V> values;

    public ConcurrentLong2ObjectMap() {
        this(PrimitiveConcurrentMapConfig.DEFAULT);
    }

    public ConcurrentLong2ObjectMap(final PrimitiveConcurrentMapConfig config) {
        this(config, null);
    }

    public ConcurrentLong2ObjectMap(final int concurrencyLevel, final int initialCapacity, final float loadFactor) {
        this(concurrencyLevel, initialCapacity, loadFactor, null);
    }

    public ConcurrentLong2ObjectMap(final int concurrencyLevel, final int initialCapacity, final float loadFactor,
            final V defaultValue) {
        this(concurrencyLevel, initialCapacity, loadFactor, defaultValue,
                DefaultLockingStrategy.INSTANCE);
    }

    @SuppressWarnings("unchecked")
    private ConcurrentLong2ObjectMap(final int concurrencyLevel, final int initialCapacity, final float loadFactor,
            final V defaultValue,
            final ILockingStrategy lockingStrategy) {
        super(concurrencyLevel, lockingStrategy);
        this.maps = new Long2ObjectOpenHashMap[concurrencyLevel];
        this.defaultValue = defaultValue;
        final int bucketCapacity = newBucketCapacity(initialCapacity, concurrencyLevel);
        for (int i = 0; i < concurrencyLevel; i++) {
            final Long2ObjectOpenHashMap<V> map = new Long2ObjectOpenHashMap<>(bucketCapacity, loadFactor);
            map.defaultReturnValue(defaultValue);
            maps[i] = map;
        }
        this.long2ObjectEntrySet = new Long2ObjectEntrySet();
        this.keySet = new KeySet();
        this.values = new ValuesCollection();
    }

    public ConcurrentLong2ObjectMap(final PrimitiveConcurrentMapConfig config, final V defaultValue) {
        this(config.getConcurrencyLevel(), config.getInitialCapacity(), config.getLoadFactor(), defaultValue,
                config.getLockingStrategy());
    }

    @Override
    protected final Long2ObjectOpenHashMap<V> mapAt(final int index) {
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
    public boolean containsKey(final long key) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = readAt(bucket)) {
            return maps[bucket].containsKey(key);
        }
    }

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

    @Deprecated
    @Override
    public V get(final Object key) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = readAt(bucket)) {
            return maps[bucket].get(key);
        }
    }

    @Override
    public V get(final long key) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = readAt(bucket)) {
            return maps[bucket].get(key);
        }
    }

    @Deprecated
    @Override
    public V getOrDefault(final Object key, final V defaultValue) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = readAt(bucket)) {
            return maps[bucket].getOrDefault(key, defaultValue);
        }
    }

    @Override
    public V getOrDefault(final long key, final V defaultValue) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = readAt(bucket)) {
            return maps[bucket].getOrDefault(key, defaultValue);
        }
    }

    @Deprecated
    @Override
    public V put(final Long key, final V value) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            final boolean existed = maps[bucket].containsKey(key);
            final V existing = maps[bucket].put(key, value);
            if (!existed) {
                size.incrementAndGet();
            }
            return existing;
        }
    }

    @Override
    public V put(final long key, final V value) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            final boolean existed = maps[bucket].containsKey(key);
            final V existing = maps[bucket].put(key, value);
            if (!existed) {
                size.incrementAndGet();
            }
            return existing;
        }
    }

    @Deprecated
    @Override
    public V remove(final Object key) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            final boolean existed = maps[bucket].containsKey(key);
            final V removed = maps[bucket].remove(key);
            if (existed) {
                size.decrementAndGet();
            }
            return removed;
        }
    }

    @Override
    public V remove(final long key) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            final boolean existed = maps[bucket].containsKey(key);
            final V removed = maps[bucket].remove(key);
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
    public boolean remove(final long key, final Object value) {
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
    public void defaultReturnValue(final V rv) {
        throw new UnsupportedOperationException();
    }

    @Override
    public V defaultReturnValue() {
        return defaultValue;
    }

    @Deprecated
    @Override
    public V computeIfAbsent(final Long key, final Function<? super Long, ? extends V> mappingFunction) {
        java.util.Objects.requireNonNull(mappingFunction);
        final long unboxedKey = key.longValue();
        final int bucket = getBucket(unboxedKey);
        final Long2ObjectOpenHashMap<V> m = maps[bucket];
        V v;
        try (ICloseableLock lock = readAt(bucket)) {
            v = m.get(key);
        }
        if (v == null) {
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            v = mappingFunction.apply(key);
            if (v != null) {
                try (ICloseableLock lock = writeAt(bucket)) {
                    final V oldV = m.get(key);
                    if (oldV != null) {
                        v = oldV;
                    } else {
                        final boolean existed = m.containsKey(key);
                        m.put(unboxedKey, v);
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
    public V computeIfAbsent(final long key, final Long2ObjectFunction<? extends V> mappingFunction) {
        java.util.Objects.requireNonNull(mappingFunction);
        final int bucket = getBucket(key);
        final Long2ObjectOpenHashMap<V> m = maps[bucket];
        final V oldValue;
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
        final V newValue = mappingFunction.get(key);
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
    public V computeIfAbsent(final long key, final LongFunction<? extends V> mappingFunction) {
        java.util.Objects.requireNonNull(mappingFunction);
        final int bucket = getBucket(key);
        final Long2ObjectOpenHashMap<V> m = maps[bucket];
        final V oldValue;
        final boolean present;
        try (ICloseableLock lock = readAt(bucket)) {
            present = m.containsKey(key);
            oldValue = m.get(key);
        }
        if (present) {
            return oldValue;
        }
        //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
        final V newValue = mappingFunction.apply(Long.valueOf(key));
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
    public V putIfAbsent(final long key, final V value) {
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
    public V putIfAbsent(final Long key, final V value) {
        final long unboxedKey = key.longValue();
        final int bucket = getBucket(unboxedKey);
        try (ICloseableLock lock = writeAt(bucket)) {
            final V existing = maps[bucket].get(key);
            if (existing != null) {
                return existing;
            }
            final boolean existed = maps[bucket].containsKey(key);
            maps[bucket].put(unboxedKey, value);
            if (!existed) {
                size.incrementAndGet();
            }
            return null;
        }
    }

    @Override
    public boolean replace(final long key, final V oldValue, final V newValue) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            final Long2ObjectOpenHashMap<V> m = maps[bucket];
            if (!m.containsKey(key) || !Objects.equals(m.get(key), oldValue)) {
                return false;
            }
            m.put(key, newValue);
            return true;
        }
    }

    @Override
    public V replace(final long key, final V value) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            final Long2ObjectOpenHashMap<V> m = maps[bucket];
            if (!m.containsKey(key)) {
                return defaultValue;
            }
            final V oldValue = m.get(key);
            m.put(key, value);
            return oldValue;
        }
    }

    @Deprecated
    @Override
    public boolean replace(final Long key, final V oldValue, final V newValue) {
        final long unboxedKey = key.longValue();
        final int bucket = getBucket(unboxedKey);
        try (ICloseableLock lock = writeAt(bucket)) {
            if (!maps[bucket].containsKey(key) || !Objects.equals(maps[bucket].get(key), oldValue)) {
                return false;
            }
            maps[bucket].put(unboxedKey, newValue);
            return true;
        }
    }

    @Deprecated
    @Override
    public V replace(final Long key, final V value) {
        final long unboxedKey = key.longValue();
        final int bucket = getBucket(unboxedKey);
        try (ICloseableLock lock = writeAt(bucket)) {
            final Long2ObjectOpenHashMap<V> m = maps[bucket];
            if (!m.containsKey(key)) {
                return null;
            }
            final V oldValue = m.get(key);
            m.put(unboxedKey, value);
            return oldValue;
        }
    }

    @Override
    public V computeIfPresent(final long key, final BiFunction<? super Long, ? super V, ? extends V> remappingFunction) {
        return computeIfPresentTypedAtomic(key, remappingFunction);
    }

    @Deprecated
    @Override
    public V computeIfPresent(final Long key, final BiFunction<? super Long, ? super V, ? extends V> remappingFunction) {
        return computeIfPresentJDKAtomic(key, remappingFunction);
    }

    @Override
    public V compute(final long key, final BiFunction<? super Long, ? super V, ? extends V> remappingFunction) {
        return computeTypedAtomic(key, remappingFunction);
    }

    @Deprecated
    @Override
    public V compute(final Long key, final BiFunction<? super Long, ? super V, ? extends V> remappingFunction) {
        return computeJDKAtomic(key, remappingFunction);
    }

    @Override
    public V merge(final long key, final V value, final BiFunction<? super V, ? super V, ? extends V> remappingFunction) {
        return mergeTypedAtomic(key, value, remappingFunction);
    }

    @Deprecated
    @Override
    public V merge(final Long key, final V value, final BiFunction<? super V, ? super V, ? extends V> remappingFunction) {
        return mergeJDKAtomic(key, value, remappingFunction);
    }

    @Override
    public void replaceAll(final BiFunction<? super Long, ? super V, ? extends V> function) {
        java.util.Objects.requireNonNull(function);
        final Iterator<Long2ObjectMap.Entry<V>> it = long2ObjectEntrySet.iterator();
        while (it.hasNext()) {
            final Long2ObjectMap.Entry<V> snapshot = it.next();
            final long key = snapshot.getLongKey();
            final int bucket = getBucket(key);
            final Long2ObjectOpenHashMap<V> m = maps[bucket];
            while (true) {
                final V current;
                final boolean present;
                try (ICloseableLock lock = readAt(bucket)) {
                    present = m.containsKey(key);
                    current = m.get(key);
                }
                if (!present) {
                    break;
                }
                //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
                final V newValue = function.apply(Long.valueOf(key), current);
                try (ICloseableLock lock = writeAt(bucket)) {
                    if (!m.containsKey(key) || !Objects.equals(current, m.get(key))) {
                        continue;
                    }
                    if (newValue == null) {
                        m.remove(key);
                        size.decrementAndGet();
                    } else {
                        m.put(key, newValue);
                    }
                    break;
                }
            }
        }
    }

    public V computeIfPresentTypedAtomic(final long key, final BiFunction<? super Long, ? super V, ? extends V> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int bucket = getBucket(key);
        final Long2ObjectOpenHashMap<V> m = maps[bucket];
        while (true) {
            final V oldValue;
            final boolean present;
            try (ICloseableLock lock = readAt(bucket)) {
                present = m.containsKey(key);
                oldValue = m.get(key);
            }
            if (!present) {
                return defaultValue;
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final V newValue = remappingFunction.apply(Long.valueOf(key), oldValue);
            try (ICloseableLock lock = writeAt(bucket)) {
                if (!m.containsKey(key) || !Objects.equals(oldValue, m.get(key))) {
                    continue;
                }
                if (newValue == null) {
                    m.remove(key);
                    size.decrementAndGet();
                    return defaultValue;
                }
                m.put(key, newValue);
                return newValue;
            }
        }
    }

    public V computeTypedAtomic(final long key, final BiFunction<? super Long, ? super V, ? extends V> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int bucket = getBucket(key);
        final Long2ObjectOpenHashMap<V> m = maps[bucket];
        while (true) {
            final V oldValue;
            final boolean present;
            try (ICloseableLock lock = readAt(bucket)) {
                present = m.containsKey(key);
                oldValue = m.get(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final V newValue = remappingFunction.apply(Long.valueOf(key), present ? oldValue : null);
            try (ICloseableLock lock = writeAt(bucket)) {
                if (m.containsKey(key) != present || (present && !Objects.equals(oldValue, m.get(key)))) {
                    continue;
                }
                if (newValue == null) {
                    if (present) {
                        m.remove(key);
                        size.decrementAndGet();
                    }
                    return defaultValue;
                }
                final boolean wasPresent = present;
                m.put(key, newValue);
                if (!wasPresent) {
                    size.incrementAndGet();
                }
                return newValue;
            }
        }
    }

    public V mergeTypedAtomic(final long key, final V value, final BiFunction<? super V, ? super V, ? extends V> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        java.util.Objects.requireNonNull(value);
        final int bucket = getBucket(key);
        final Long2ObjectOpenHashMap<V> m = maps[bucket];
        while (true) {
            final V oldValue;
            final boolean present;
            try (ICloseableLock lock = readAt(bucket)) {
                present = m.containsKey(key);
                oldValue = m.get(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final V newValue = present ? remappingFunction.apply(oldValue, value) : value;
            try (ICloseableLock lock = writeAt(bucket)) {
                if (m.containsKey(key) != present || (present && !Objects.equals(oldValue, m.get(key)))) {
                    continue;
                }
                if (present && newValue == null) {
                    m.remove(key);
                    size.decrementAndGet();
                    return defaultValue;
                }
                m.put(key, newValue);
                if (!present) {
                    size.incrementAndGet();
                }
                return newValue;
            }
        }
    }

    public V computeIfPresentJDKAtomic(final Long key, final BiFunction<? super Long, ? super V, ? extends V> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final long unboxedKey = key.longValue();
        final int bucket = getBucket(unboxedKey);
        final Long2ObjectOpenHashMap<V> m = maps[bucket];
        while (true) {
            final V oldValue;
            try (ICloseableLock lock = readAt(bucket)) {
                oldValue = m.get(key);
            }
            if (oldValue == null) {
                return null;
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final V newValue = remappingFunction.apply(key, oldValue);
            try (ICloseableLock lock = writeAt(bucket)) {
                final V current = m.get(key);
                if (current == null || !Objects.equals(oldValue, current)) {
                    continue;
                }
                if (newValue == null) {
                    m.remove(unboxedKey);
                    size.decrementAndGet();
                    return null;
                }
                m.put(unboxedKey, newValue);
                return newValue;
            }
        }
    }

    public V computeJDKAtomic(final Long key, final BiFunction<? super Long, ? super V, ? extends V> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final long unboxedKey = key.longValue();
        final int bucket = getBucket(unboxedKey);
        final Long2ObjectOpenHashMap<V> m = maps[bucket];
        while (true) {
            final V oldValue;
            try (ICloseableLock lock = readAt(bucket)) {
                oldValue = m.get(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final V newValue = remappingFunction.apply(key, oldValue);
            try (ICloseableLock lock = writeAt(bucket)) {
                if (!Objects.equals(oldValue, m.get(key))) {
                    continue;
                }
                if (newValue == null) {
                    if (oldValue != null) {
                        m.remove(unboxedKey);
                        size.decrementAndGet();
                    }
                    return null;
                }
                final boolean existed = m.containsKey(key);
                m.put(unboxedKey, newValue);
                if (!existed) {
                    size.incrementAndGet();
                }
                return newValue;
            }
        }
    }

    public V mergeJDKAtomic(final Long key, final V value, final BiFunction<? super V, ? super V, ? extends V> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        java.util.Objects.requireNonNull(value);
        final long unboxedKey = key.longValue();
        final int bucket = getBucket(unboxedKey);
        final Long2ObjectOpenHashMap<V> m = maps[bucket];
        while (true) {
            final V oldValue;
            try (ICloseableLock lock = readAt(bucket)) {
                oldValue = m.get(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final V newValue = oldValue != null ? remappingFunction.apply(oldValue, value) : value;
            try (ICloseableLock lock = writeAt(bucket)) {
                if (!Objects.equals(oldValue, m.get(key))) {
                    continue;
                }
                if (oldValue != null && newValue == null) {
                    m.remove(unboxedKey);
                    size.decrementAndGet();
                    return null;
                }
                final boolean existed = m.containsKey(key);
                m.put(unboxedKey, newValue);
                if (!existed) {
                    size.incrementAndGet();
                }
                return newValue;
            }
        }
    }

    @SuppressWarnings("deprecation")
    @Override
    public ObjectSet<Map.Entry<Long, V>> entrySet() {
        return Long2ObjectMap.super.entrySet();
    }

    @Override
    public ObjectSet<Long2ObjectMap.Entry<V>> long2ObjectEntrySet() {
        return long2ObjectEntrySet;
    }

    @Override
    public LongSet keySet() {
        return keySet;
    }

    @Override
    public ObjectCollection<V> values() {
        return values;
    }

    private final class ValuesCollection extends AbstractCollection<V> implements ObjectCollection<V> {
        private final Collection<V>[] delegates;

        @SuppressWarnings("unchecked")
        private ValuesCollection() {
            this.delegates = new Collection[maps.length];
            for (int i = 0; i < maps.length; i++) {
                delegates[i] = maps[i].values();
            }
        }

        @Override
        public boolean add(final V k) {
            throw newUnmodifiableException();
        }

        @Override
    public boolean remove(final Object k) {
        final Iterator<Long2ObjectMap.Entry<V>> it = long2ObjectEntrySet.iterator();
        while (it.hasNext()) {
            final Long2ObjectMap.Entry<V> next = it.next();
            if (Objects.equals(k, next.getValue())) {
                return ConcurrentLong2ObjectMap.this.remove(next.getKey(), next.getValue());
            }
        }
        return false;
    }

        @Override
        public int size() {
            return ConcurrentLong2ObjectMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return ConcurrentLong2ObjectMap.this.isEmpty();
        }

        @Override
        public boolean contains(final Object o) {
            return containsValue(o);
        }

        @Override
        public IObjectIterator<V> iterator() {
            final Iterator<Long2ObjectMap.Entry<V>> it = long2ObjectEntrySet.iterator();
            return new IObjectIterator<V>() {
                @Override
                public boolean hasNext() {
                    return it.hasNext();
                }

                @Override
                public V next() {
                    return it.next().getValue();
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
        public IObjectIterator<V> spliterator() {
            return iterator();
        }

        @Override
        public Stream<V> stream() {
            return iterator().stream();
        }

        @Override
        public Stream<V> parallelStream() {
            return iterator().stream().parallel();
        }

        @Override
    public void clear() {
        ConcurrentLong2ObjectMap.this.clear();
    }

        @Override
        public boolean addAll(final Collection<? extends V> c) {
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
    public boolean removeIf(final Predicate<? super V> filter) {
        java.util.Objects.requireNonNull(filter);
        final Iterator<Long2ObjectMap.Entry<V>> it = long2ObjectEntrySet.iterator();
        boolean removed = false;
        while (it.hasNext()) {
            final Long2ObjectMap.Entry<V> next = it.next();
            if (filter.test(next.getValue())) {
                removed = ConcurrentLong2ObjectMap.this.remove(next.getKey(), next.getValue()) || removed;
            }
        }
        return removed;
    }

    }

    private final class KeySet extends AbstractSet<Long> implements LongSet {

        private final LongSet[] delegates;

        private KeySet() {
            this.delegates = new LongSet[maps.length];
            for (int i = 0; i < maps.length; i++) {
                delegates[i] = maps[i].keySet();
            }
        }

        @Override
        public int size() {
            return ConcurrentLong2ObjectMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return ConcurrentLong2ObjectMap.this.isEmpty();
        }

        @Deprecated
        @Override
        public boolean contains(final Object o) {
            return containsKey(o);
        }

        @Override
        public boolean contains(final long key) {
            return containsKey(key);
        }

        @Override
        public LongIterator iterator() {
            final Iterator<Long2ObjectMap.Entry<V>> it = long2ObjectEntrySet.iterator();
            return new LongIterator() {
                @Override
                public boolean hasNext() {
                    return it.hasNext();
                }

                @Deprecated
                @Override
                public Long next() {
                    return it.next().getKey();
                }

                @Override
                public long nextLong() {
                    return it.next().getLongKey();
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
        public boolean add(final Long e) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean add(final long key) {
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
    public boolean remove(final long k) {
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
        public boolean addAll(final Collection<? extends Long> c) {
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
        ConcurrentLong2ObjectMap.this.clear();
    }

        @Override
        public long[] toLongArray() {
            return Longs.checkedCastVector(toArray(Longs.EMPTY_ARRAY_OBJ));
        }

        @Override
        public long[] toArray(final long[] a) {
            if (a.length != 0) {
                throw new IllegalArgumentException("a.length needs to be 0, but " + a.length);
            }
            return toLongArray();
        }

        @Override
        public boolean addAll(final LongCollection c) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean containsAll(final LongCollection c) {
            final LongIterator it = c.iterator();
            while (it.hasNext()) {
                final long e = it.nextLong();
                if (!contains(e)) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public boolean removeAll(final LongCollection c) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean retainAll(final LongCollection c) {
            throw newUnmodifiableException();
        }

    }

    private final class Long2ObjectEntrySet extends AbstractSet<Long2ObjectMap.Entry<V>>
            implements ObjectSet<Long2ObjectMap.Entry<V>> {

        private final ObjectSet<Long2ObjectMap.Entry<V>>[] delegates;

        @SuppressWarnings("unchecked")
        private Long2ObjectEntrySet() {
            this.delegates = new ObjectSet[maps.length];
            for (int i = 0; i < maps.length; i++) {
                delegates[i] = maps[i].long2ObjectEntrySet();
            }
        }

        @Override
        public int size() {
            return ConcurrentLong2ObjectMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return ConcurrentLong2ObjectMap.this.isEmpty();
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
        public ObjectIterator<Long2ObjectMap.Entry<V>> iterator() {
            return new IObjectIterator<Long2ObjectMap.Entry<V>>() {
                private int bucketIndex = -1;
                private Iterator<? extends Long2ObjectMap.Entry<V>> currentIterator = it.unimi.dsi.fastutil.objects.ObjectIterators
                        .emptyIterator();
                private long seenKey;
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

                private Iterator<? extends Long2ObjectMap.Entry<V>> newIterator(final int bucket) {
                    try (ICloseableLock lock = readAt(bucket)) {
                        final NodeBufferingIterator<NodeImmutableLong2ObjectEntry<V>> buffer = new NodeBufferingIterator<NodeImmutableLong2ObjectEntry<V>>();
                        final ObjectIterator<Long2ObjectMap.Entry<V>> it = delegates[bucket].iterator();
                        while (it.hasNext()) {
                            final Long2ObjectMap.Entry<V> next = it.next();
                            buffer.add(NodeImmutableLong2ObjectEntry.of(next.getLongKey(), next.getValue()));
                        }
                        return buffer;
                    }
                }

                @Override
                public Long2ObjectMap.Entry<V> next() {
                    if (!hasNext()) {
                        throw FastNoSuchElementException.getInstance("No more elements");
                    }
                    final Long2ObjectMap.Entry<V> next = currentIterator.next();
                    seenKey = next.getLongKey();
                    seenValid = true;
                    return next;
                }

                @Override
    public void remove() {
        if (!seenValid) {
            throw new IllegalStateException("remove() called before next() or twice");
        }
        seenValid = false;
        ConcurrentLong2ObjectMap.this.remove(seenKey);
    }

                @Override
                public String toString() {
                    return bucketIndex + ": " + currentIterator;
                }
            };
        }

        @Override
        public boolean add(final Long2ObjectMap.Entry<V> e) {
            throw newUnmodifiableException();
        }

        @Override
    public boolean remove(final Object o) {
        if (!(o instanceof Map.Entry)) {
            return false;
        }
        final Map.Entry<?, ?> entry = (Map.Entry<?, ?>) o;
        return ConcurrentLong2ObjectMap.this.remove(entry.getKey(), entry.getValue());
    }

        @Override
        public boolean addAll(final Collection<? extends Long2ObjectMap.Entry<V>> c) {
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
        ConcurrentLong2ObjectMap.this.clear();
    }

    }

}