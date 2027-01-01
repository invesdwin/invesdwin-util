package de.invesdwin.util.collections.primitive.objkey;

import java.util.AbstractCollection;
import java.util.AbstractSet;
import java.util.Collection;
import java.util.Iterator;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.LongBinaryOperator;
import java.util.function.Predicate;
import java.util.function.ToLongFunction;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.iterable.buffer.NodeBufferingIterator;
import de.invesdwin.util.collections.primitive.APrimitiveConcurrentMap;
import de.invesdwin.util.collections.primitive.PrimitiveConcurrentMapConfig;
import de.invesdwin.util.collections.primitive.objkey.entry.NodeImmutableObject2LongEntry;
import de.invesdwin.util.collections.primitive.objkey.striped.IObjectIterator;
import de.invesdwin.util.concurrent.lock.ICloseableLock;
import de.invesdwin.util.concurrent.lock.strategy.DefaultLockingStrategy;
import de.invesdwin.util.concurrent.lock.strategy.ILockingStrategy;
import de.invesdwin.util.error.FastNoSuchElementException;
import de.invesdwin.util.lang.Objects;
import de.invesdwin.util.math.Longs;
import it.unimi.dsi.fastutil.longs.LongCollection;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.objects.Object2LongFunction;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.ObjectSet;

@ThreadSafe
public class ConcurrentObject2LongMap<K> extends APrimitiveConcurrentMap<K, Long> implements Object2LongMap<K> {
    public static final long DEFAULT_VALUE = Longs.DEFAULT_MISSING_VALUE;

    protected final Object2LongOpenHashMap<K>[] maps;
    protected final long defaultValue;
    private final ObjectSet<Object2LongMap.Entry<K>> object2LongEntrySet;
    private final ObjectSet<K> keySet;
    private final LongCollection values;

    public ConcurrentObject2LongMap() {
        this(PrimitiveConcurrentMapConfig.DEFAULT);
    }

    public ConcurrentObject2LongMap(final PrimitiveConcurrentMapConfig config) {
        this(config, DEFAULT_VALUE);
    }

    public ConcurrentObject2LongMap(final int concurrencyLevel, final int initialCapacity, final float loadFactor) {
        this(concurrencyLevel, initialCapacity, loadFactor, DEFAULT_VALUE);
    }

    public ConcurrentObject2LongMap(final int concurrencyLevel, final int initialCapacity, final float loadFactor,
            final long defaultValue) {
        this(concurrencyLevel, initialCapacity, loadFactor, defaultValue,
                DefaultLockingStrategy.INSTANCE);
    }

    @SuppressWarnings("unchecked")
    private ConcurrentObject2LongMap(final int concurrencyLevel, final int initialCapacity, final float loadFactor,
            final long defaultValue,
            final ILockingStrategy lockingStrategy) {
        super(concurrencyLevel, lockingStrategy);
        this.maps = new Object2LongOpenHashMap[concurrencyLevel];
        this.defaultValue = defaultValue;
        final int bucketCapacity = newBucketCapacity(initialCapacity, concurrencyLevel);
        for (int i = 0; i < concurrencyLevel; i++) {
            final Object2LongOpenHashMap<K> map = new Object2LongOpenHashMap<>(bucketCapacity, loadFactor);
            map.defaultReturnValue(defaultValue);
            maps[i] = map;
        }
        this.object2LongEntrySet = new Object2LongEntrySet();
        this.keySet = new KeySet();
        this.values = new ValuesCollection();
    }

    public ConcurrentObject2LongMap(final PrimitiveConcurrentMapConfig config, final long defaultValue) {
        this(config.getConcurrencyLevel(), config.getInitialCapacity(), config.getLoadFactor(), defaultValue,
                config.getLockingStrategy());
    }

    @Override
    protected final Object2LongOpenHashMap<K> mapAt(final int index) {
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
    public boolean containsValue(final long value) {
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
    public Long get(final Object key) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = readAt(bucket)) {
            return maps[bucket].get(key);
        }
    }

    @Override
    public long getLong(final Object key) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = readAt(bucket)) {
            return maps[bucket].getLong(key);
        }
    }

    @Deprecated
    @Override
    public Long getOrDefault(final Object key, final Long defaultValue) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = readAt(bucket)) {
            return maps[bucket].getOrDefault(key, defaultValue);
        }
    }

    @Override
    public long getOrDefault(final Object key, final long defaultValue) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = readAt(bucket)) {
            return maps[bucket].getOrDefault(key, defaultValue);
        }
    }

    @Deprecated
    @Override
    public Long put(final K key, final Long value) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            final boolean existed = maps[bucket].containsKey(key);
            final Long existing = maps[bucket].put(key, value);
            if (!existed) {
                size.incrementAndGet();
            }
            return existing;
        }
    }

    @Override
    public long put(final K key, final long value) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            final boolean existed = maps[bucket].containsKey(key);
            final long existing = maps[bucket].put(key, value);
            if (!existed) {
                size.incrementAndGet();
            }
            return existing;
        }
    }

    @Deprecated
    @Override
    public Long remove(final Object key) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            final boolean existed = maps[bucket].containsKey(key);
            final Long removed = maps[bucket].remove(key);
            if (existed) {
                size.decrementAndGet();
            }
            return removed;
        }
    }

    @Override
    public long removeLong(final Object key) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            final boolean existed = maps[bucket].containsKey(key);
            final long removed = maps[bucket].removeLong(key);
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
    public boolean remove(final Object key, final long value) {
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
    public void defaultReturnValue(final long rv) {
        throw new UnsupportedOperationException();
    }

    @Override
    public long defaultReturnValue() {
        return defaultValue;
    }

    @Deprecated
    @Override
    public Long computeIfAbsent(final K key, final Function<? super K, ? extends Long> mappingFunction) {
        java.util.Objects.requireNonNull(mappingFunction);
        final int bucket = getBucket(key);
        final Object2LongOpenHashMap<K> m = maps[bucket];
        Long v;
        try (ICloseableLock lock = readAt(bucket)) {
            v = m.get(key);
        }
        if (v == null) {
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            v = mappingFunction.apply(key);
            if (v != null) {
                try (ICloseableLock lock = writeAt(bucket)) {
                    final Long oldV = m.get(key);
                    if (oldV != null) {
                        v = oldV;
                    } else {
                        final boolean existed = m.containsKey(key);
                        m.put(key, v.longValue());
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
    public long computeIfAbsent(final K key, final Object2LongFunction<? super K> mappingFunction) {
        java.util.Objects.requireNonNull(mappingFunction);
        final int bucket = getBucket(key);
        final Object2LongOpenHashMap<K> m = maps[bucket];
        final long oldValue;
        final boolean present;
        try (ICloseableLock lock = readAt(bucket)) {
            present = m.containsKey(key);
            oldValue = m.getLong(key);
        }
        if (present) {
            return oldValue;
        }
        if (!mappingFunction.containsKey(key)) {
            return defaultValue;
        }
        //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
        final long newValue = mappingFunction.get(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            if (m.containsKey(key)) {
                return m.getLong(key);
            }
            m.put(key, newValue);
            size.incrementAndGet();
            return newValue;
        }
    }

    @Override
    public long computeIfAbsent(final K key, final ToLongFunction<? super K> mappingFunction) {
        java.util.Objects.requireNonNull(mappingFunction);
        final int bucket = getBucket(key);
        final Object2LongOpenHashMap<K> m = maps[bucket];
        final long oldValue;
        final boolean present;
        try (ICloseableLock lock = readAt(bucket)) {
            present = m.containsKey(key);
            oldValue = m.getLong(key);
        }
        if (present) {
            return oldValue;
        }
        //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
        final long newValue = mappingFunction.applyAsLong(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            if (m.containsKey(key)) {
                return m.getLong(key);
            }
            m.put(key, newValue);
            size.incrementAndGet();
            return newValue;
        }
    }

    @Override
    public long putIfAbsent(final K key, final long value) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            if (maps[bucket].containsKey(key)) {
                return maps[bucket].getLong(key);
            }
            maps[bucket].put(key, value);
            size.incrementAndGet();
            return defaultValue;
        }
    }

    @Deprecated
    @Override
    public Long putIfAbsent(final K key, final Long value) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            final Long existing = maps[bucket].get(key);
            if (existing != null) {
                return existing;
            }
            final boolean existed = maps[bucket].containsKey(key);
            maps[bucket].put(key, value.longValue());
            if (!existed) {
                size.incrementAndGet();
            }
            return null;
        }
    }

    @Override
    public boolean replace(final K key, final long oldValue, final long newValue) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            return maps[bucket].replace(key, oldValue, newValue);
        }
    }

    @Override
    public long replace(final K key, final long value) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            return maps[bucket].replace(key, value);
        }
    }

    @Deprecated
    @Override
    public boolean replace(final K key, final Long oldValue, final Long newValue) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            return maps[bucket].replace(key, oldValue, newValue);
        }
    }

    @Deprecated
    @Override
    public Long replace(final K key, final Long value) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            return maps[bucket].replace(key, value);
        }
    }

    @Override
    public long computeLongIfPresent(final K key, final BiFunction<? super K, ? super Long, ? extends Long> remappingFunction) {
        final Long newValue = computeLongIfPresentTypedAtomic(key, remappingFunction);
        return newValue == null ? defaultValue : newValue.longValue();
    }

    @Deprecated
    @Override
    public Long computeIfPresent(final K key, final BiFunction<? super K, ? super Long, ? extends Long> remappingFunction) {
        return computeIfPresentJDKAtomic(key, remappingFunction);
    }

    @Override
    public long computeLong(final K key, final BiFunction<? super K, ? super Long, ? extends Long> remappingFunction) {
        final Long newValue = computeLongTypedAtomic(key, remappingFunction);
        return newValue == null ? defaultValue : newValue.longValue();
    }

    @Deprecated
    @Override
    public Long compute(final K key, final BiFunction<? super K, ? super Long, ? extends Long> remappingFunction) {
        return computeJDKAtomic(key, remappingFunction);
    }

    @Override
    public long merge(final K key, final long value, final BiFunction<? super Long, ? super Long, ? extends Long> remappingFunction) {
        final Long newValue = mergeLongTypedAtomic(key, value, remappingFunction);
        return newValue == null ? defaultValue : newValue.longValue();
    }

    @Deprecated
    @Override
    public Long merge(final K key, final Long value, final BiFunction<? super Long, ? super Long, ? extends Long> remappingFunction) {
        return mergeJDKAtomic(key, value, remappingFunction);
    }

    @Override
    public long mergeLong(final K key, final long value, final LongBinaryOperator remappingFunction) {
        return mergeLongPrimitiveAtomic(key, value, remappingFunction);
    }

    @Override
    public void replaceAll(final BiFunction<? super K, ? super Long, ? extends Long> function) {
        java.util.Objects.requireNonNull(function);
        final Iterator<Object2LongMap.Entry<K>> it = object2LongEntrySet.iterator();
        while (it.hasNext()) {
            final Object2LongMap.Entry<K> snapshot = it.next();
            final K key = snapshot.getKey();
            final int bucket = getBucket(key);
            final Object2LongOpenHashMap<K> m = maps[bucket];
            while (true) {
                final long current;
                final boolean present;
                try (ICloseableLock lock = readAt(bucket)) {
                    present = m.containsKey(key);
                    current = m.getLong(key);
                }
                if (!present) {
                    break;
                }
                //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
                final Long newValue = function.apply(key, Long.valueOf(current));
                try (ICloseableLock lock = writeAt(bucket)) {
                    if (!m.containsKey(key) || m.getLong(key) != current) {
                        continue;
                    }
                    if (newValue == null) {
                        m.removeLong(key);
                        size.decrementAndGet();
                    } else {
                        m.put(key, newValue.longValue());
                    }
                    break;
                }
            }
        }
    }

    public Long computeLongIfPresentTypedAtomic(final K key, final BiFunction<? super K, ? super Long, ? extends Long> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int bucket = getBucket(key);
        final Object2LongOpenHashMap<K> m = maps[bucket];
        while (true) {
            final long oldValue;
            final boolean present;
            try (ICloseableLock lock = readAt(bucket)) {
                present = m.containsKey(key);
                oldValue = m.getLong(key);
            }
            if (!present) {
                return null;
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final Long newValue = remappingFunction.apply(key, Long.valueOf(oldValue));
            try (ICloseableLock lock = writeAt(bucket)) {
                if (!m.containsKey(key) || m.getLong(key) != oldValue) {
                    continue;
                }
                if (newValue == null) {
                    m.removeLong(key);
                    size.decrementAndGet();
                    return null;
                }
                m.put(key, newValue.longValue());
                return newValue;
            }
        }
    }

    public Long computeLongTypedAtomic(final K key, final BiFunction<? super K, ? super Long, ? extends Long> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int bucket = getBucket(key);
        final Object2LongOpenHashMap<K> m = maps[bucket];
        while (true) {
            final long oldValue;
            final boolean present;
            try (ICloseableLock lock = readAt(bucket)) {
                present = m.containsKey(key);
                oldValue = m.getLong(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final Long newValue = remappingFunction.apply(key, present ? Long.valueOf(oldValue) : null);
            try (ICloseableLock lock = writeAt(bucket)) {
                if (m.containsKey(key) != present || (present && m.getLong(key) != oldValue)) {
                    continue;
                }
                if (newValue == null) {
                    if (present) {
                        m.removeLong(key);
                        size.decrementAndGet();
                    }
                    return null;
                }
                final boolean wasPresent = present;
                m.put(key, newValue.longValue());
                if (!wasPresent) {
                    size.incrementAndGet();
                }
                return newValue;
            }
        }
    }

    public Long mergeLongTypedAtomic(final K key, final long value, final BiFunction<? super Long, ? super Long, ? extends Long> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int bucket = getBucket(key);
        final Object2LongOpenHashMap<K> m = maps[bucket];
        while (true) {
            final long oldValue;
            final boolean present;
            try (ICloseableLock lock = readAt(bucket)) {
                present = m.containsKey(key);
                oldValue = m.getLong(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final Long newValue = present ? remappingFunction.apply(Long.valueOf(oldValue), Long.valueOf(value)) : Long.valueOf(value);
            try (ICloseableLock lock = writeAt(bucket)) {
                if (m.containsKey(key) != present || (present && m.getLong(key) != oldValue)) {
                    continue;
                }
                if (present && newValue == null) {
                    m.removeLong(key);
                    size.decrementAndGet();
                    return null;
                }
                m.put(key, newValue.longValue());
                if (!present) {
                    size.incrementAndGet();
                }
                return newValue;
            }
        }
    }

    public long mergeLongPrimitiveAtomic(final K key, final long value, final LongBinaryOperator remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int bucket = getBucket(key);
        final Object2LongOpenHashMap<K> m = maps[bucket];
        while (true) {
            final long oldValue;
            final boolean present;
            try (ICloseableLock lock = readAt(bucket)) {
                present = m.containsKey(key);
                oldValue = m.getLong(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final long newValue = present ? remappingFunction.applyAsLong(oldValue, value) : value;
            try (ICloseableLock lock = writeAt(bucket)) {
                if (m.containsKey(key) != present || (present && m.getLong(key) != oldValue)) {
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

    public Long computeIfPresentJDKAtomic(final K key, final BiFunction<? super K, ? super Long, ? extends Long> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int bucket = getBucket(key);
        final Object2LongOpenHashMap<K> m = maps[bucket];
        while (true) {
            final Long oldValue;
            try (ICloseableLock lock = readAt(bucket)) {
                oldValue = m.get(key);
            }
            if (oldValue == null) {
                return null;
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final Long newValue = remappingFunction.apply(key, oldValue);
            try (ICloseableLock lock = writeAt(bucket)) {
                final Long current = m.get(key);
                if (current == null || !Objects.equals(oldValue, current)) {
                    continue;
                }
                if (newValue == null) {
                    m.removeLong(key);
                    size.decrementAndGet();
                    return null;
                }
                m.put(key, newValue.longValue());
                return newValue;
            }
        }
    }

    public Long computeJDKAtomic(final K key, final BiFunction<? super K, ? super Long, ? extends Long> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int bucket = getBucket(key);
        final Object2LongOpenHashMap<K> m = maps[bucket];
        while (true) {
            final Long oldValue;
            try (ICloseableLock lock = readAt(bucket)) {
                oldValue = m.get(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final Long newValue = remappingFunction.apply(key, oldValue);
            try (ICloseableLock lock = writeAt(bucket)) {
                if (!Objects.equals(oldValue, m.get(key))) {
                    continue;
                }
                if (newValue == null) {
                    if (oldValue != null) {
                        m.removeLong(key);
                        size.decrementAndGet();
                    }
                    return null;
                }
                final boolean existed = m.containsKey(key);
                m.put(key, newValue.longValue());
                if (!existed) {
                    size.incrementAndGet();
                }
                return newValue;
            }
        }
    }

    public Long mergeJDKAtomic(final K key, final Long value, final BiFunction<? super Long, ? super Long, ? extends Long> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        java.util.Objects.requireNonNull(value);
        final int bucket = getBucket(key);
        final Object2LongOpenHashMap<K> m = maps[bucket];
        while (true) {
            final Long oldValue;
            try (ICloseableLock lock = readAt(bucket)) {
                oldValue = m.get(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final Long newValue = oldValue != null ? remappingFunction.apply(oldValue, value) : value;
            try (ICloseableLock lock = writeAt(bucket)) {
                if (!Objects.equals(oldValue, m.get(key))) {
                    continue;
                }
                if (oldValue != null && newValue == null) {
                    m.removeLong(key);
                    size.decrementAndGet();
                    return null;
                }
                final boolean existed = m.containsKey(key);
                m.put(key, newValue.longValue());
                if (!existed) {
                    size.incrementAndGet();
                }
                return newValue;
            }
        }
    }

    @Deprecated
    @Override
    public ObjectSet<Map.Entry<K, Long>> entrySet() {
        return Object2LongMap.super.entrySet();
    }

    @Override
    public ObjectSet<Object2LongMap.Entry<K>> object2LongEntrySet() {
        return object2LongEntrySet;
    }

    @Override
    public ObjectSet<K> keySet() {
        return keySet;
    }

    @Override
    public LongCollection values() {
        return values;
    }

    private final class ValuesCollection extends AbstractCollection<Long> implements LongCollection {
        private final LongCollection[] delegates;

        private ValuesCollection() {
            this.delegates = new LongCollection[maps.length];
            for (int i = 0; i < maps.length; i++) {
                delegates[i] = maps[i].values();
            }
        }

        @Override
        public boolean add(final Long k) {
            throw newUnmodifiableException();
        }

        @Override
    public boolean remove(final Object k) {
        final Iterator<Object2LongMap.Entry<K>> it = object2LongEntrySet.iterator();
        while (it.hasNext()) {
            final Object2LongMap.Entry<K> next = it.next();
            if (Objects.equals(k, next.getValue())) {
                return ConcurrentObject2LongMap.this.remove(next.getKey(), next.getValue());
            }
        }
        return false;
    }

        @Override
        public int size() {
            return ConcurrentObject2LongMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return ConcurrentObject2LongMap.this.isEmpty();
        }

        @Deprecated
        @Override
        public boolean contains(final Object o) {
            return containsValue(o);
        }

        @Override
        public boolean contains(final long key) {
            return containsValue(key);
        }

        @Override
        public LongIterator iterator() {
            final Iterator<Object2LongMap.Entry<K>> it = object2LongEntrySet.iterator();
            return new LongIterator() {
                @Override
                public boolean hasNext() {
                    return it.hasNext();
                }

                @Deprecated
                @Override
                public Long next() {
                    return it.next().getValue();
                }

                @Override
                public long nextLong() {
                    return it.next().getLongValue();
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
        ConcurrentObject2LongMap.this.clear();
    }

        @Override
        public boolean addAll(final Collection<? extends Long> c) {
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
    public boolean removeIf(final Predicate<? super Long> filter) {
        java.util.Objects.requireNonNull(filter);
        final Iterator<Object2LongMap.Entry<K>> it = object2LongEntrySet.iterator();
        boolean removed = false;
        while (it.hasNext()) {
            final Object2LongMap.Entry<K> next = it.next();
            if (filter.test(next.getValue())) {
                removed = ConcurrentObject2LongMap.this.remove(next.getKey(), next.getValue()) || removed;
            }
        }
        return removed;
    }

        @Override
        public boolean add(final long key) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean rem(final long key) {
            throw newUnmodifiableException();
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
            return ConcurrentObject2LongMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return ConcurrentObject2LongMap.this.isEmpty();
        }

        @Override
        public boolean contains(final Object o) {
            return containsKey(o);
        }

        @Override
        public ObjectIterator<K> iterator() {
            final Iterator<Object2LongMap.Entry<K>> it = object2LongEntrySet.iterator();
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
        ConcurrentObject2LongMap.this.clear();
    }

    }

    private final class Object2LongEntrySet extends AbstractSet<Object2LongMap.Entry<K>>
            implements ObjectSet<Object2LongMap.Entry<K>> {

        private final ObjectSet<Object2LongMap.Entry<K>>[] delegates;

        @SuppressWarnings("unchecked")
        private Object2LongEntrySet() {
            this.delegates = new ObjectSet[maps.length];
            for (int i = 0; i < maps.length; i++) {
                delegates[i] = maps[i].object2LongEntrySet();
            }
        }

        @Override
        public int size() {
            return ConcurrentObject2LongMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return ConcurrentObject2LongMap.this.isEmpty();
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
        public ObjectIterator<Object2LongMap.Entry<K>> iterator() {
            return new IObjectIterator<Object2LongMap.Entry<K>>() {
                private int bucketIndex = -1;
                private Iterator<? extends Object2LongMap.Entry<K>> currentIterator = it.unimi.dsi.fastutil.objects.ObjectIterators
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

                private Iterator<? extends Object2LongMap.Entry<K>> newIterator(final int bucket) {
                    try (ICloseableLock lock = readAt(bucket)) {
                        final NodeBufferingIterator<NodeImmutableObject2LongEntry<K>> buffer = new NodeBufferingIterator<NodeImmutableObject2LongEntry<K>>();
                        final ObjectIterator<Object2LongMap.Entry<K>> it = delegates[bucket].iterator();
                        while (it.hasNext()) {
                            final Object2LongMap.Entry<K> next = it.next();
                            buffer.add(NodeImmutableObject2LongEntry.of(next.getKey(), next.getLongValue()));
                        }
                        return buffer;
                    }
                }

                @Override
                public Object2LongMap.Entry<K> next() {
                    if (!hasNext()) {
                        throw FastNoSuchElementException.getInstance("No more elements");
                    }
                    final Object2LongMap.Entry<K> next = currentIterator.next();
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
        ConcurrentObject2LongMap.this.removeLong(seenKey);
    }

                @Override
                public String toString() {
                    return bucketIndex + ": " + currentIterator;
                }
            };
        }

        @Override
        public boolean add(final Object2LongMap.Entry<K> e) {
            throw newUnmodifiableException();
        }

        @Override
    public boolean remove(final Object o) {
        if (!(o instanceof Map.Entry)) {
            return false;
        }
        final Map.Entry<?, ?> entry = (Map.Entry<?, ?>) o;
        return ConcurrentObject2LongMap.this.remove(entry.getKey(), entry.getValue());
    }

        @Override
        public boolean addAll(final Collection<? extends Object2LongMap.Entry<K>> c) {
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
        ConcurrentObject2LongMap.this.clear();
    }

    }

}