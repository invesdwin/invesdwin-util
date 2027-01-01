package de.invesdwin.util.collections.primitive.longkey;

import java.util.AbstractCollection;
import java.util.AbstractSet;
import java.util.Collection;
import java.util.Iterator;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.IntBinaryOperator;
import java.util.function.LongFunction;
import java.util.function.LongToIntFunction;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.iterable.buffer.NodeBufferingIterator;
import de.invesdwin.util.collections.primitive.APrimitiveConcurrentMap;
import de.invesdwin.util.collections.primitive.PrimitiveConcurrentMapConfig;
import de.invesdwin.util.collections.primitive.longkey.entry.NodeImmutableLong2IntEntry;
import de.invesdwin.util.collections.primitive.objkey.striped.IObjectIterator;
import de.invesdwin.util.concurrent.lock.ICloseableLock;
import de.invesdwin.util.concurrent.lock.strategy.DefaultLockingStrategy;
import de.invesdwin.util.concurrent.lock.strategy.ILockingStrategy;
import de.invesdwin.util.error.FastNoSuchElementException;
import de.invesdwin.util.lang.Objects;
import de.invesdwin.util.math.Integers;
import de.invesdwin.util.math.Longs;
import it.unimi.dsi.fastutil.ints.IntCollection;
import it.unimi.dsi.fastutil.ints.IntIterator;
import it.unimi.dsi.fastutil.longs.Long2IntFunction;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongCollection;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.ObjectSet;

@ThreadSafe
public class ConcurrentLong2IntMap extends APrimitiveConcurrentMap<Long, Integer> implements Long2IntMap {
    public static final int DEFAULT_VALUE = Integers.DEFAULT_MISSING_VALUE;

    protected final Long2IntOpenHashMap[] maps;
    protected final int defaultValue;
    private final ObjectSet<Long2IntMap.Entry> long2IntEntrySet;
    private final LongSet keySet;
    private final IntCollection values;

    public ConcurrentLong2IntMap() {
        this(PrimitiveConcurrentMapConfig.DEFAULT);
    }

    public ConcurrentLong2IntMap(final PrimitiveConcurrentMapConfig config) {
        this(config, DEFAULT_VALUE);
    }

    public ConcurrentLong2IntMap(final int concurrencyLevel, final int initialCapacity, final float loadFactor) {
        this(concurrencyLevel, initialCapacity, loadFactor, DEFAULT_VALUE);
    }

    public ConcurrentLong2IntMap(final int concurrencyLevel, final int initialCapacity, final float loadFactor,
            final int defaultValue) {
        this(concurrencyLevel, initialCapacity, loadFactor, defaultValue,
                DefaultLockingStrategy.INSTANCE);
    }

    private ConcurrentLong2IntMap(final int concurrencyLevel, final int initialCapacity, final float loadFactor,
            final int defaultValue,
            final ILockingStrategy lockingStrategy) {
        super(concurrencyLevel, lockingStrategy);
        this.maps = new Long2IntOpenHashMap[concurrencyLevel];
        this.defaultValue = defaultValue;
        final int bucketCapacity = newBucketCapacity(initialCapacity, concurrencyLevel);
        for (int i = 0; i < concurrencyLevel; i++) {
            final Long2IntOpenHashMap map = new Long2IntOpenHashMap(bucketCapacity, loadFactor);
            map.defaultReturnValue(defaultValue);
            maps[i] = map;
        }
        this.long2IntEntrySet = new Long2IntEntrySet();
        this.keySet = new KeySet();
        this.values = new ValuesCollection();
    }

    public ConcurrentLong2IntMap(final PrimitiveConcurrentMapConfig config, final int defaultValue) {
        this(config.getConcurrencyLevel(), config.getInitialCapacity(), config.getLoadFactor(), defaultValue,
                config.getLockingStrategy());
    }

    @Override
    protected Long2IntOpenHashMap mapAt(final int index) {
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
    public int get(final long key) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = readAt(bucket)) {
            return maps[bucket].get(key);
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
    public int getOrDefault(final long key, final int defaultValue) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = readAt(bucket)) {
            return maps[bucket].getOrDefault(key, defaultValue);
        }
    }

    @Deprecated
    @Override
    public Integer put(final Long key, final Integer value) {
        final long unboxedKey = key.longValue();
        final int bucket = getBucket(unboxedKey);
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
    public int put(final long key, final int value) {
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
    public int remove(final long key) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            final boolean existed = maps[bucket].containsKey(key);
            final int removed = maps[bucket].remove(key);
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
    public boolean remove(final long key, final int value) {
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
    public Integer computeIfAbsent(final Long key, final Function<? super Long, ? extends Integer> mappingFunction) {
        java.util.Objects.requireNonNull(mappingFunction);
        final long unboxedKey = key.longValue();
        final int bucket = getBucket(unboxedKey);
        final Long2IntOpenHashMap m = maps[bucket];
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
                        m.put(unboxedKey, v.intValue());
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
    public int computeIfAbsent(final long key, final Long2IntFunction mappingFunction) {
        java.util.Objects.requireNonNull(mappingFunction);
        final int bucket = getBucket(key);
        final Long2IntOpenHashMap m = maps[bucket];
        final int oldValue;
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
        final int newValue = mappingFunction.get(key);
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
    public int computeIfAbsent(final long key, final LongToIntFunction mappingFunction) {
        java.util.Objects.requireNonNull(mappingFunction);
        final int bucket = getBucket(key);
        final Long2IntOpenHashMap m = maps[bucket];
        final int oldValue;
        final boolean present;
        try (ICloseableLock lock = readAt(bucket)) {
            present = m.containsKey(key);
            oldValue = m.get(key);
        }
        if (present) {
            return oldValue;
        }
        //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
        final int newValue = mappingFunction.applyAsInt(key);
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
    public int computeIfAbsentNullable(final long key, final LongFunction<? extends Integer> mappingFunction) {
        java.util.Objects.requireNonNull(mappingFunction);
        final int bucket = getBucket(key);
        final Long2IntOpenHashMap m = maps[bucket];
        final int oldValue;
        final boolean present;
        try (ICloseableLock lock = readAt(bucket)) {
            present = m.containsKey(key);
            oldValue = m.get(key);
        }
        if (present) {
            return oldValue;
        }
        //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
        final Integer mappedValue = mappingFunction.apply(Long.valueOf(key));
        if (mappedValue == null) {
            return defaultValue;
        }
        final int newValue = mappedValue.intValue();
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
    public int putIfAbsent(final long key, final int value) {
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
    public Integer putIfAbsent(final Long key, final Integer value) {
        final long unboxedKey = key.longValue();
        final int bucket = getBucket(unboxedKey);
        try (ICloseableLock lock = writeAt(bucket)) {
            final boolean existed = maps[bucket].containsKey(key);
            final Integer existing = maps[bucket].putIfAbsent(key, value);
            if (!existed) {
                size.incrementAndGet();
            }
            return existing;
        }
    }

    @Override
    public boolean replace(final long key, final int oldValue, final int newValue) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            return maps[bucket].replace(key, oldValue, newValue);
        }
    }

    @Override
    public int replace(final long key, final int value) {
        final int bucket = getBucket(key);
        try (ICloseableLock lock = writeAt(bucket)) {
            return maps[bucket].replace(key, value);
        }
    }

    @Deprecated
    @Override
    public boolean replace(final Long key, final Integer oldValue, final Integer newValue) {
        final long unboxedKey = key.longValue();
        final int bucket = getBucket(unboxedKey);
        try (ICloseableLock lock = writeAt(bucket)) {
            return maps[bucket].replace(key, oldValue, newValue);
        }
    }

    @Deprecated
    @Override
    public Integer replace(final Long key, final Integer value) {
        final long unboxedKey = key.longValue();
        final int bucket = getBucket(unboxedKey);
        try (ICloseableLock lock = writeAt(bucket)) {
            return maps[bucket].replace(key, value);
        }
    }

    @Override
    public int computeIfPresent(final long key, final BiFunction<? super Long, ? super Integer, ? extends Integer> remappingFunction) {
        final Integer newValue = computeIfPresentAtomic(key, remappingFunction);
        return newValue == null ? defaultValue : newValue.intValue();
    }

    @Deprecated
    @Override
    public Integer computeIfPresent(final Long key, final BiFunction<? super Long, ? super Integer, ? extends Integer> remappingFunction) {
        return computeIfPresentAtomic(key.longValue(), remappingFunction);
    }

    @Override
    public int compute(final long key, final BiFunction<? super Long, ? super Integer, ? extends Integer> remappingFunction) {
        final Integer newValue = computeAtomic(key, remappingFunction);
        return newValue == null ? defaultValue : newValue.intValue();
    }

    @Deprecated
    @Override
    public Integer compute(final Long key, final BiFunction<? super Long, ? super Integer, ? extends Integer> remappingFunction) {
        return computeAtomic(key.longValue(), remappingFunction);
    }

    @Override
    public int merge(final long key, final int value, final BiFunction<? super Integer, ? super Integer, ? extends Integer> remappingFunction) {
        final Integer newValue = mergeAtomic(key, Integer.valueOf(value), remappingFunction);
        return newValue == null ? defaultValue : newValue.intValue();
    }

    @Deprecated
    @Override
    public Integer merge(final Long key, final Integer value, final BiFunction<? super Integer, ? super Integer, ? extends Integer> remappingFunction) {
        return mergeAtomic(key.longValue(), value, remappingFunction);
    }

    @Override
    public int mergeInt(final long key, final int value, final IntBinaryOperator remappingFunction) {
        return mergeIntAtomic(key, value, remappingFunction);
    }

    @Override
    public void replaceAll(final BiFunction<? super Long, ? super Integer, ? extends Integer> function) {
        java.util.Objects.requireNonNull(function);
        final Iterator<Long2IntMap.Entry> it = long2IntEntrySet.iterator();
        while (it.hasNext()) {
            final Long2IntMap.Entry snapshot = it.next();
            final long key = snapshot.getLongKey();
            final int bucket = getBucket(key);
            final Long2IntOpenHashMap m = maps[bucket];
            while (true) {
                final int current;
                final boolean present;
                try (ICloseableLock lock = readAt(bucket)) {
                    present = m.containsKey(key);
                    current = m.get(key);
                }
                if (!present) {
                    break;
                }
                //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
                final Integer newValue = function.apply(Long.valueOf(key), Integer.valueOf(current));
                try (ICloseableLock lock = writeAt(bucket)) {
                    if (!m.containsKey(key) || m.get(key) != current) {
                        continue;
                    }
                    if (newValue == null) {
                        m.remove(key);
                        size.decrementAndGet();
                    } else {
                        m.put(key, newValue.intValue());
                    }
                    break;
                }
            }
        }
    }

    public Integer computeIfPresentAtomic(final long key, final BiFunction<? super Long, ? super Integer, ? extends Integer> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int bucket = getBucket(key);
        final Long2IntOpenHashMap m = maps[bucket];
        while (true) {
            final int oldValue;
            final boolean present;
            try (ICloseableLock lock = readAt(bucket)) {
                present = m.containsKey(key);
                oldValue = m.get(key);
            }
            if (!present) {
                return null;
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final Integer newValue = remappingFunction.apply(Long.valueOf(key), Integer.valueOf(oldValue));
            try (ICloseableLock lock = writeAt(bucket)) {
                if (!m.containsKey(key) || m.get(key) != oldValue) {
                    continue;
                }
                if (newValue == null) {
                    m.remove(key);
                    size.decrementAndGet();
                    return null;
                }
                m.put(key, newValue.intValue());
                return newValue;
            }
        }
    }

    public Integer computeAtomic(final long key, final BiFunction<? super Long, ? super Integer, ? extends Integer> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int bucket = getBucket(key);
        final Long2IntOpenHashMap m = maps[bucket];
        while (true) {
            final int oldValue;
            final boolean present;
            try (ICloseableLock lock = readAt(bucket)) {
                present = m.containsKey(key);
                oldValue = m.get(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final Integer newValue = remappingFunction.apply(Long.valueOf(key),
                    present ? Integer.valueOf(oldValue) : null);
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
                m.put(key, newValue.intValue());
                if (!wasPresent) {
                    size.incrementAndGet();
                }
                return newValue;
            }
        }
    }

    public Integer mergeAtomic(final long key, final Integer value, final BiFunction<? super Integer, ? super Integer, ? extends Integer> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        java.util.Objects.requireNonNull(value);
        final int bucket = getBucket(key);
        final Long2IntOpenHashMap m = maps[bucket];
        while (true) {
            final int oldValue;
            final boolean present;
            try (ICloseableLock lock = readAt(bucket)) {
                present = m.containsKey(key);
                oldValue = m.get(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final Integer newValue = present ? remappingFunction.apply(Integer.valueOf(oldValue), value) : value;
            try (ICloseableLock lock = writeAt(bucket)) {
                if (m.containsKey(key) != present || (present && m.get(key) != oldValue)) {
                    continue;
                }
                if (present && newValue == null) {
                    m.remove(key);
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

    public int mergeIntAtomic(final long key, final int value, final IntBinaryOperator remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int bucket = getBucket(key);
        final Long2IntOpenHashMap m = maps[bucket];
        while (true) {
            final int oldValue;
            final boolean present;
            try (ICloseableLock lock = readAt(bucket)) {
                present = m.containsKey(key);
                oldValue = m.get(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final int newValue = present ? remappingFunction.applyAsInt(oldValue, value) : value;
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
    public ObjectSet<Map.Entry<Long, Integer>> entrySet() {
        return Long2IntMap.super.entrySet();
    }

    @Override
    public ObjectSet<Long2IntMap.Entry> long2IntEntrySet() {
        return long2IntEntrySet;
    }

    @Override
    public LongSet keySet() {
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
        public boolean add(final int key) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean add(final Integer k) {
            throw newUnmodifiableException();
        }

        @Override
        public boolean rem(final int key) {
            throw newUnmodifiableException();
        }

        @Override
    public boolean remove(final Object k) {
        final Iterator<Long2IntMap.Entry> it = long2IntEntrySet.iterator();
        while (it.hasNext()) {
            final Long2IntMap.Entry next = it.next();
            if (Objects.equals(k, next.getValue())) {
                return ConcurrentLong2IntMap.this.remove(next.getKey(), next.getValue());
            }
        }
        return false;
    }

        @Override
        public int size() {
            return ConcurrentLong2IntMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return ConcurrentLong2IntMap.this.isEmpty();
        }

        @Override
        public boolean contains(final Object o) {
            return containsValue(o);
        }

        @Override
        public boolean contains(final int value) {
            return containsValue(value);
        }

        @Override
        public IntIterator iterator() {
            final Iterator<Long2IntMap.Entry> it = long2IntEntrySet.iterator();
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
        ConcurrentLong2IntMap.this.clear();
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
            return ConcurrentLong2IntMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return ConcurrentLong2IntMap.this.isEmpty();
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
            final Iterator<Long2IntMap.Entry> it = long2IntEntrySet.iterator();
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
        ConcurrentLong2IntMap.this.clear();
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

    private final class Long2IntEntrySet extends AbstractSet<Long2IntMap.Entry>
            implements ObjectSet<Long2IntMap.Entry> {

        private final ObjectSet<Long2IntMap.Entry>[] delegates;

        @SuppressWarnings("unchecked")
        private Long2IntEntrySet() {
            this.delegates = new ObjectSet[maps.length];
            for (int i = 0; i < maps.length; i++) {
                delegates[i] = maps[i].long2IntEntrySet();
            }
        }

        @Override
        public int size() {
            return ConcurrentLong2IntMap.this.size();
        }

        @Override
        public boolean isEmpty() {
            return ConcurrentLong2IntMap.this.isEmpty();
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
        public ObjectIterator<Long2IntMap.Entry> iterator() {
            return new IObjectIterator<Long2IntMap.Entry>() {
                private int bucketIndex = -1;
                private Iterator<? extends Long2IntMap.Entry> currentIterator = it.unimi.dsi.fastutil.objects.ObjectIterators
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

                private Iterator<? extends Long2IntMap.Entry> newIterator(final int bucket) {
                    try (ICloseableLock lock = readAt(bucket)) {
                        final NodeBufferingIterator<NodeImmutableLong2IntEntry> buffer = new NodeBufferingIterator<NodeImmutableLong2IntEntry>();
                        final ObjectIterator<Long2IntMap.Entry> it = delegates[bucket].iterator();
                        while (it.hasNext()) {
                            final Long2IntMap.Entry next = it.next();
                            buffer.add(NodeImmutableLong2IntEntry.of(next.getLongKey(), next.getIntValue()));
                        }
                        return buffer;
                    }
                }

                @Override
                public Long2IntMap.Entry next() {
                    if (!hasNext()) {
                        throw FastNoSuchElementException.getInstance("No more elements");
                    }
                    final Long2IntMap.Entry next = currentIterator.next();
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
        ConcurrentLong2IntMap.this.remove(seenKey);
    }

                @Override
                public String toString() {
                    return bucketIndex + ": " + currentIterator;
                }
            };
        }

        @Override
        public boolean add(final Long2IntMap.Entry e) {
            throw newUnmodifiableException();
        }

        @Override
    public boolean remove(final Object o) {
        if (!(o instanceof Map.Entry)) {
            return false;
        }
        final Map.Entry<?, ?> entry = (Map.Entry<?, ?>) o;
        return ConcurrentLong2IntMap.this.remove(entry.getKey(), entry.getValue());
    }

        @Override
        public boolean addAll(final Collection<? extends Long2IntMap.Entry> c) {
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
        ConcurrentLong2IntMap.this.clear();
    }

    }

}