package de.invesdwin.util.collections.primitive.longkey;

import java.util.AbstractCollection;
import java.util.AbstractSet;
import java.util.Collection;
import java.util.Iterator;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.LongBinaryOperator;
import java.util.function.LongFunction;
import java.util.function.LongUnaryOperator;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.iterable.buffer.NodeBufferingIterator;
import de.invesdwin.util.collections.primitive.APrimitiveConcurrentMap;
import de.invesdwin.util.collections.primitive.PrimitiveConcurrentMapConfig;
import de.invesdwin.util.collections.primitive.longkey.entry.NodeImmutableLong2LongEntry;
import de.invesdwin.util.collections.primitive.objkey.striped.IObjectIterator;
import de.invesdwin.util.concurrent.lock.ICloseableLock;
import de.invesdwin.util.concurrent.lock.strategy.DefaultLockingStrategy;
import de.invesdwin.util.concurrent.lock.strategy.ILockingStrategy;
import de.invesdwin.util.error.FastNoSuchElementException;
import de.invesdwin.util.lang.Objects;
import de.invesdwin.util.math.Longs;
import it.unimi.dsi.fastutil.longs.Long2LongFunction;
import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongCollection;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.ObjectSet;

@ThreadSafe
public class ConcurrentLong2LongMap extends APrimitiveConcurrentMap<Long, Long> implements Long2LongMap {
    public static final long DEFAULT_VALUE = Longs.DEFAULT_MISSING_VALUE;

    protected final Long2LongOpenHashMap[] maps;
    protected final long defaultValue;
    private final ObjectSet<Long2LongMap.Entry> long2LongEntrySet;
    private final LongSet keySet;
    private final LongCollection values;

    public ConcurrentLong2LongMap() {
        this(PrimitiveConcurrentMapConfig.DEFAULT);
    }

    public ConcurrentLong2LongMap(final PrimitiveConcurrentMapConfig config) {
        this(config, DEFAULT_VALUE);
    }

    public ConcurrentLong2LongMap(final int concurrencyLevel, final int initialCapacity, final float loadFactor) {
        this(concurrencyLevel, initialCapacity, loadFactor, DEFAULT_VALUE);
    }

    public ConcurrentLong2LongMap(final int concurrencyLevel, final int initialCapacity, final float loadFactor,
            final long defaultValue) {
        this(concurrencyLevel, initialCapacity, loadFactor, defaultValue,
                DefaultLockingStrategy.INSTANCE);
    }

    private ConcurrentLong2LongMap(final int concurrencyLevel, final int initialCapacity, final float loadFactor,
            final long defaultValue,
            final ILockingStrategy lockingStrategy) {
        super(concurrencyLevel, lockingStrategy);
        this.maps = new Long2LongOpenHashMap[concurrencyLevel];
        this.defaultValue = defaultValue;
        final int bucketCapacity = newBucketCapacity(initialCapacity, concurrencyLevel);
        for (int i = 0; i < concurrencyLevel; i++) {
            final Long2LongOpenHashMap map = new Long2LongOpenHashMap(bucketCapacity, loadFactor);
            map.defaultReturnValue(defaultValue);
            maps[i] = map;
        }
        this.long2LongEntrySet = new Long2LongEntrySet();
        this.keySet = new KeySet();
        this.values = new ValuesCollection();
    }

    public ConcurrentLong2LongMap(final PrimitiveConcurrentMapConfig config, final long defaultValue) {
        this(config.getConcurrencyLevel(), config.getInitialCapacity(), config.getLoadFactor(), defaultValue,
                config.getLockingStrategy());
    }

    @Override
    protected final Long2LongOpenHashMap mapAt(final int index) {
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
    public long get(final long key) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = readAt(bucket)) {
            return maps[bucket].get(key);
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
    public long getOrDefault(final long key, final long defaultValue) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = readAt(bucket)) {
            return maps[bucket].getOrDefault(key, defaultValue);
        }
    }

    @Deprecated
    @Override
    public Long put(final Long key, final Long value) {
        final long unboxedKey = key.longValue();
        final int bucket = getBucket(unboxedKey);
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
    public long put(final long key, final long value) {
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
    public long remove(final long key) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            final boolean existed = maps[bucket].containsKey(key);
            final long removed = maps[bucket].remove(key);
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
    public boolean remove(final long key, final long value) {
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
    public Long computeIfAbsent(final Long key, final Function<? super Long, ? extends Long> mappingFunction) {
        java.util.Objects.requireNonNull(mappingFunction);
        final long unboxedKey = key.longValue();
        final int bucket = getBucket(unboxedKey);
        final Long2LongOpenHashMap m = maps[bucket];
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
                        m.put(unboxedKey, v.longValue());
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
    public long computeIfAbsent(final long key, final Long2LongFunction mappingFunction) {
        java.util.Objects.requireNonNull(mappingFunction);
        final int bucket = getBucket(key);
        final Long2LongOpenHashMap m = maps[bucket];
        final long oldValue;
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
        final long newValue = mappingFunction.get(key);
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
    public long computeIfAbsent(final long key, final LongUnaryOperator mappingFunction) {
        java.util.Objects.requireNonNull(mappingFunction);
        final int bucket = getBucket(key);
        final Long2LongOpenHashMap m = maps[bucket];
        final long oldValue;
        final boolean present;
        try (ICloseableLock lock = readAt(bucket)) {
            present = m.containsKey(key);
            oldValue = m.get(key);
        }
        if (present) {
            return oldValue;
        }
        //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
        final long newValue = mappingFunction.applyAsLong(key);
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
    public long computeIfAbsentNullable(final long key, final LongFunction<? extends Long> mappingFunction) {
        java.util.Objects.requireNonNull(mappingFunction);
        final int bucket = getBucket(key);
        final Long2LongOpenHashMap m = maps[bucket];
        final long oldValue;
        final boolean present;
        try (ICloseableLock lock = readAt(bucket)) {
            present = m.containsKey(key);
            oldValue = m.get(key);
        }
        if (present) {
            return oldValue;
        }
        //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
        final Long mappedValue = mappingFunction.apply(Long.valueOf(key));
        if (mappedValue == null) {
            return defaultValue;
        }
        final long newValue = mappedValue.longValue();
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
    public long putIfAbsent(final long key, final long value) {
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
    public Long putIfAbsent(final Long key, final Long value) {
        final long unboxedKey = key.longValue();
        final int bucket = getBucket(unboxedKey);
        try (ICloseableLock lock = writeAt(bucket)) {
            final boolean existed = maps[bucket].containsKey(key);
            final Long existing = maps[bucket].putIfAbsent(key, value);
            if (!existed) {
                size.incrementAndGet();
            }
            return existing;
        }
    }

    @Override
    public boolean replace(final long key, final long oldValue, final long newValue) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            return maps[bucket].replace(key, oldValue, newValue);
        }
    }

    @Override
    public long replace(final long key, final long value) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            return maps[bucket].replace(key, value);
        }
    }

    @Deprecated
    @Override
    public boolean replace(final Long key, final Long oldValue, final Long newValue) {
        final long unboxedKey = key.longValue();
        final int bucket = getBucket(unboxedKey);
        try (ICloseableLock lock = writeAt(bucket)) {
            return maps[bucket].replace(key, oldValue, newValue);
        }
    }

    @Deprecated
    @Override
    public Long replace(final Long key, final Long value) {
        final long unboxedKey = key.longValue();
        final int bucket = getBucket(unboxedKey);
        try (ICloseableLock lock = writeAt(bucket)) {
            return maps[bucket].replace(key, value);
        }
    }

    @Override
    public long computeIfPresent(final long key, final BiFunction<? super Long, ? super Long, ? extends Long> remappingFunction) {
        final Long newValue = computeIfPresentAtomic(key, remappingFunction);
        return newValue == null ? defaultValue : newValue.longValue();
    }

    @Deprecated
    @Override
    public Long computeIfPresent(final Long key, final BiFunction<? super Long, ? super Long, ? extends Long> remappingFunction) {
        return computeIfPresentAtomic(key.longValue(), remappingFunction);
    }

    @Override
    public long compute(final long key, final BiFunction<? super Long, ? super Long, ? extends Long> remappingFunction) {
        final Long newValue = computeAtomic(key, remappingFunction);
        return newValue == null ? defaultValue : newValue.longValue();
    }

    @Deprecated
    @Override
    public Long compute(final Long key, final BiFunction<? super Long, ? super Long, ? extends Long> remappingFunction) {
        return computeAtomic(key.longValue(), remappingFunction);
    }

    @Override
    public long merge(final long key, final long value, final BiFunction<? super Long, ? super Long, ? extends Long> remappingFunction) {
        final Long newValue = mergeAtomic(key, Long.valueOf(value), remappingFunction);
        return newValue == null ? defaultValue : newValue.longValue();
    }

    @Deprecated
    @Override
    public Long merge(final Long key, final Long value, final BiFunction<? super Long, ? super Long, ? extends Long> remappingFunction) {
        return mergeAtomic(key.longValue(), value, remappingFunction);
    }

    @Override
    public long mergeLong(final long key, final long value, final LongBinaryOperator remappingFunction) {
        return mergeLongAtomic(key, value, remappingFunction);
    }

    @Override
    public void replaceAll(final BiFunction<? super Long, ? super Long, ? extends Long> function) {
        java.util.Objects.requireNonNull(function);
        final Iterator<Long2LongMap.Entry> it = long2LongEntrySet.iterator();
        while (it.hasNext()) {
            final Long2LongMap.Entry snapshot = it.next();
            final long key = snapshot.getLongKey();
            final int bucket = getBucket(key);
            final Long2LongOpenHashMap m = maps[bucket];
            while (true) {
                final long current;
                final boolean present;
                try (ICloseableLock lock = readAt(bucket)) {
                    present = m.containsKey(key);
                    current = m.get(key);
                }
                if (!present) {
                    break;
                }
                //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
                final Long newValue = function.apply(Long.valueOf(key), Long.valueOf(current));
                try (ICloseableLock lock = writeAt(bucket)) {
                    if (!m.containsKey(key) || m.get(key) != current) {
                        continue;
                    }
                    if (newValue == null) {
                        m.remove(key);
                        size.decrementAndGet();
                    } else {
                        m.put(key, newValue.longValue());
                    }
                    break;
                }
            }
        }
    }

    public Long computeIfPresentAtomic(final long key, final BiFunction<? super Long, ? super Long, ? extends Long> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int bucket = getBucket(key);
        final Long2LongOpenHashMap m = maps[bucket];
        while (true) {
            final long oldValue;
            final boolean present;
            try (ICloseableLock lock = readAt(bucket)) {
                present = m.containsKey(key);
                oldValue = m.get(key);
            }
            if (!present) {
                return null;
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final Long newValue = remappingFunction.apply(Long.valueOf(key), Long.valueOf(oldValue));
            try (ICloseableLock lock = writeAt(bucket)) {
                if (!m.containsKey(key) || m.get(key) != oldValue) {
                    continue;
                }
                if (newValue == null) {
                    m.remove(key);
                    size.decrementAndGet();
                    return null;
                }
                m.put(key, newValue.longValue());
                return newValue;
            }
        }
    }

    public Long computeAtomic(final long key, final BiFunction<? super Long, ? super Long, ? extends Long> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int bucket = getBucket(key);
        final Long2LongOpenHashMap m = maps[bucket];
        while (true) {
            final long oldValue;
            final boolean present;
            try (ICloseableLock lock = readAt(bucket)) {
                present = m.containsKey(key);
                oldValue = m.get(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final Long newValue = remappingFunction.apply(Long.valueOf(key),
                    present ? Long.valueOf(oldValue) : null);
            try (ICloseableLock lock = writeAt(bucket)) {
                if (m.containsKey(key) != present || (present && m.get(key) != oldValue)) {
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
                m.put(key, newValue.longValue());
                if (!wasPresent) {
                    size.incrementAndGet();
                }
                return newValue;
            }
        }
    }

    public Long mergeAtomic(final long key, final Long value, final BiFunction<? super Long, ? super Long, ? extends Long> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        java.util.Objects.requireNonNull(value);
        final int bucket = getBucket(key);
        final Long2LongOpenHashMap m = maps[bucket];
        while (true) {
            final long oldValue;
            final boolean present;
            try (ICloseableLock lock = readAt(bucket)) {
                present = m.containsKey(key);
                oldValue = m.get(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final Long newValue = present ? remappingFunction.apply(Long.valueOf(oldValue), value) : value;
            try (ICloseableLock lock = writeAt(bucket)) {
                if (m.containsKey(key) != present || (present && m.get(key) != oldValue)) {
                    continue;
                }
                if (present && newValue == null) {
                    m.remove(key);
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

    public long mergeLongAtomic(final long key, final long value, final LongBinaryOperator remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int bucket = getBucket(key);
        final Long2LongOpenHashMap m = maps[bucket];
        while (true) {
            final long oldValue;
            final boolean present;
            try (ICloseableLock lock = readAt(bucket)) {
                present = m.containsKey(key);
                oldValue = m.get(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final long newValue = present ? remappingFunction.applyAsLong(oldValue, value) : value;
            try (ICloseableLock lock = writeAt(bucket)) {
                if (m.containsKey(key) != present || (present && m.get(key) != oldValue)) {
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
    public ObjectSet<Map.Entry<Long, Long>> entrySet() {
        return Long2LongMap.super.entrySet();
    }

    @Override
    public ObjectSet<Long2LongMap.Entry> long2LongEntrySet() {
        return long2LongEntrySet;
    }

    @Override
    public LongSet keySet() {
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
        public boolean add(final long key) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean add(final Long k) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean rem(final long key) {
            throw newUnmodifiableException();
        }

        @Override
    public boolean remove(final Object k) {
        final Iterator<Long2LongMap.Entry> it = long2LongEntrySet.iterator();
        while (it.hasNext()) {
            final Long2LongMap.Entry next = it.next();
            if (Objects.equals(k, next.getValue())) {
                return ConcurrentLong2LongMap.this.remove(next.getKey(), next.getValue());
            }
        }
        return false;
    }

        @Override
        public int size() {
            return ConcurrentLong2LongMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return ConcurrentLong2LongMap.this.isEmpty();
        }

        @Override
        public boolean contains(final Object o) {
            return containsValue(o);
        }

        @Override
        public boolean contains(final long value) {
            return containsValue(value);
        }

        @Override
        public LongIterator iterator() {
            final Iterator<Long2LongMap.Entry> it = long2LongEntrySet.iterator();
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
        ConcurrentLong2LongMap.this.clear();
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
            return ConcurrentLong2LongMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return ConcurrentLong2LongMap.this.isEmpty();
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
            final Iterator<Long2LongMap.Entry> it = long2LongEntrySet.iterator();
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
        ConcurrentLong2LongMap.this.clear();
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

    private final class Long2LongEntrySet extends AbstractSet<Long2LongMap.Entry>
            implements ObjectSet<Long2LongMap.Entry> {

        private final ObjectSet<Long2LongMap.Entry>[] delegates;

        @SuppressWarnings("unchecked")
        private Long2LongEntrySet() {
            this.delegates = new ObjectSet[maps.length];
            for (int i = 0; i < maps.length; i++) {
                delegates[i] = maps[i].long2LongEntrySet();
            }
        }

        @Override
        public int size() {
            return ConcurrentLong2LongMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return ConcurrentLong2LongMap.this.isEmpty();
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
        public ObjectIterator<Long2LongMap.Entry> iterator() {
            return new IObjectIterator<Long2LongMap.Entry>() {
                private int bucketIndex = -1;
                private Iterator<? extends Long2LongMap.Entry> currentIterator = it.unimi.dsi.fastutil.objects.ObjectIterators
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

                private Iterator<? extends Long2LongMap.Entry> newIterator(final int bucket) {
                    try (ICloseableLock lock = readAt(bucket)) {
                        final NodeBufferingIterator<NodeImmutableLong2LongEntry> buffer = new NodeBufferingIterator<NodeImmutableLong2LongEntry>();
                        final ObjectIterator<Long2LongMap.Entry> it = delegates[bucket].iterator();
                        while (it.hasNext()) {
                            final Long2LongMap.Entry next = it.next();
                            buffer.add(NodeImmutableLong2LongEntry.of(next.getLongKey(), next.getLongValue()));
                        }
                        return buffer;
                    }
                }

                @Override
                public Long2LongMap.Entry next() {
                    if (!hasNext()) {
                        throw FastNoSuchElementException.getInstance("No more elements");
                    }
                    final Long2LongMap.Entry next = currentIterator.next();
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
        ConcurrentLong2LongMap.this.remove(seenKey);
    }

                @Override
                public String toString() {
                    return bucketIndex + ": " + currentIterator;
                }
            };
        }

        @Override
        public boolean add(final Long2LongMap.Entry e) {
            throw newUnmodifiableException();
        }

        @Override
    public boolean remove(final Object o) {
        if (!(o instanceof Map.Entry)) {
            return false;
        }
        final Map.Entry<?, ?> entry = (Map.Entry<?, ?>) o;
        return ConcurrentLong2LongMap.this.remove(entry.getKey(), entry.getValue());
    }

        @Override
        public boolean addAll(final Collection<? extends Long2LongMap.Entry> c) {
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
        ConcurrentLong2LongMap.this.clear();
    }

    }

}