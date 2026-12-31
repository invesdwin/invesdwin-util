package de.invesdwin.util.collections.primitive.readwrite;

import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.ObjIntConsumer;

import javax.annotation.concurrent.ThreadSafe;

import org.jspecify.annotations.Nullable;

import de.invesdwin.util.collections.primitive.intkey.entry.NodeImmutableInt2ObjectEntry;
import de.invesdwin.util.concurrent.lock.ICloseableLock;
import de.invesdwin.util.concurrent.lock.padded.CloseableReentrantReadWriteLock;
import de.invesdwin.util.lang.Objects;
import it.unimi.dsi.fastutil.ints.Int2ObjectFunction;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectSortedMap;
import it.unimi.dsi.fastutil.ints.IntComparator;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSortedSet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectSortedSet;

/**
 * Origin:
 * https://github.com/magicprinc/fastutil-concurrent-wrapper/blob/master/src/main/java/com/trivago/fastutilconcurrentwrapper/intkey/SynchronizedInt2ObjLinkedHashMap.java
 * 
 * @see java.util.Collections#synchronizedMap(Map)
 * @see java.util.LinkedHashMap
 * @see it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap
 */
@ThreadSafe
public class ReadWriteLockedInt2ObjectLinkedMap<V> implements Int2ObjectSortedMap<V> {
    protected final Int2ObjectLinkedOpenHashMap<V> m;
    protected final CloseableReentrantReadWriteLock lock = new CloseableReentrantReadWriteLock();

    public ReadWriteLockedInt2ObjectLinkedMap(final int expected, final float f) {
        m = new Int2ObjectLinkedOpenHashMap<>(expected, f);
    }//new

    public ReadWriteLockedInt2ObjectLinkedMap() {
        m = new Int2ObjectLinkedOpenHashMap<>();
    }//new

    protected ICloseableLock read() {
        return lock.readLocked();
    }

    protected ICloseableLock write() {
        return lock.writeLocked();
    }

    @Override
    public int size() {
        try (ICloseableLock lock = read()) {
            return m.size();
        }
    }

    @Override
    public boolean isEmpty() {
        try (ICloseableLock lock = read()) {
            return m.isEmpty();
        }
    }

    public int[] keyArray() {
        try (ICloseableLock lock = read()) {
            return m.keySet().toIntArray();
        }
    }

    public V[] valueArray(final V[] valueArray) {
        try (ICloseableLock lock = read()) {
            return m.values().toArray(valueArray);
        }
    }

    public void forEachKey(final IntConsumer action) {
        try (ICloseableLock lock = read()) {
            m.keySet().forEach(action);
        }
    }

    public void forEachValue(final Consumer<V> action) {
        try (ICloseableLock lock = read()) {
            m.values().forEach(action);
        }
    }

    public void forEachEntry(final ObjIntConsumer<V> action) {
        try (ICloseableLock lock = read()) {
            for (final Int2ObjectMap.Entry<V> e : m.int2ObjectEntrySet()) {
                action.accept(e.getValue(), e.getIntKey());
            }
        }
    }

    @SuppressWarnings("deprecation")
    @Override
    public void forEach(final BiConsumer<? super Integer, ? super V> action) {
        try (ICloseableLock lock = read()) {
            m.forEach(action);
        }
    }

    @Override
    public int firstIntKey() {
        try (ICloseableLock lock = read()) {
            return m.firstIntKey();
        }
    }

    @Override
    public int lastIntKey() {
        try (ICloseableLock lock = read()) {
            return m.lastIntKey();
        }
    }

    @Override
    public boolean containsKey(final int key) {
        try (ICloseableLock lock = read()) {
            return m.containsKey(key);
        }
    }

    @Override
    public V get(final int key) {
        try (ICloseableLock lock = read()) {
            return m.get(key);
        }
    }

    @Override
    public boolean containsValue(final Object value) {
        try (ICloseableLock lock = read()) {
            return m.containsValue(value);
        }
    }

    @Override
    @Deprecated
    public V get(final Object key) {
        try (ICloseableLock lock = read()) {
            return m.get(key);
        }
    }

    @Override
    @Deprecated
    public boolean containsKey(final Object key) {
        try (ICloseableLock lock = read()) {
            return m.containsKey(key);
        }
    }

    @Override
    public String toString() {
        try (ICloseableLock lock = read()) {
            return m.toString();
        }
    }

    @Override
    public int hashCode() {
        try (ICloseableLock lock = read()) {
            return m.hashCode();
        }
    }

    @Override
    public boolean equals(final Object obj) {
        if (this == obj) {
            return true;
        }
        try (ICloseableLock lock = read()) {
            return m.equals(obj);
        }
    }

    @Override
    public IntComparator comparator() {
        return m.comparator();
    }

    /** Full copy ~ snapshot! */
    @Override
    public IntSortedSet keySet() {
        try (ICloseableLock lock = read()) {
            return new IntLinkedOpenHashSet(m.keySet());
        }
    }

    /** Full copy ~ snapshot! */
    @Override
    public ObjectArrayList<V> values() {
        try (ICloseableLock lock = read()) {
            return new ObjectArrayList<>(m.values());
        }
    }

    /** Full copy ~ snapshot! */
    @Override
    public ObjectSortedSet<Int2ObjectMap.Entry<V>> int2ObjectEntrySet() {
        try (ICloseableLock lock = read()) {
            final ObjectLinkedOpenHashSet<Int2ObjectMap.Entry<V>> entries = new ObjectLinkedOpenHashSet<>(m.size());
            for (final Int2ObjectMap.Entry<V> entry : m.int2ObjectEntrySet()) {
                entries.add(NodeImmutableInt2ObjectEntry.of(entry.getIntKey(), entry.getValue()));
            }
            return entries;
        }
    }

    @Override
    public void defaultReturnValue(final V rv) {
        try (ICloseableLock lock = write()) {
            m.defaultReturnValue(rv);
        }
    }

    @Override
    public @Nullable V defaultReturnValue() {
        try (ICloseableLock lock = read()) {
            return m.defaultReturnValue();
        }
    }

    @Override
    public Int2ObjectSortedMap<V> subMap(final int fromKey, final int toKey) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Int2ObjectSortedMap<V> headMap(final int toKey) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Int2ObjectSortedMap<V> tailMap(final int fromKey) {
        throw new UnsupportedOperationException();
    }

    public void forEachKeyWrite(final IntConsumer action) {
        try (ICloseableLock lock = write()) {
            m.keySet().forEach(action);
        }
    }

    public void forEachValueWrite(final Consumer<V> action) {
        try (ICloseableLock lock = write()) {
            m.values().forEach(action);
        }
    }

    public void forEachEntryWrite(final ObjIntConsumer<V> action) {
        try (ICloseableLock lock = write()) {
            for (final Int2ObjectMap.Entry<V> e : m.int2ObjectEntrySet()) {
                action.accept(e.getValue(), e.getIntKey());
            }
        }
    }

    //CHECKSTYLE:OFF
    public <R> R withWriteLock(final Function<Int2ObjectLinkedOpenHashMap<V>, R> exclusiveAccess) {
        //CHECKSTYLE:ON
        try (ICloseableLock lock = write()) {
            return exclusiveAccess.apply(m);
        }
    }

    @Override
    public void putAll(final Map<? extends Integer, ? extends V> from) {
        try (ICloseableLock lock = write()) {
            m.putAll(from);
        }
    }

    @Override
    public void clear() {
        try (ICloseableLock lock = write()) {
            m.clear();
        }
    }

    @Override
    public V putIfAbsent(final int key, final V value) {
        try (ICloseableLock lock = write()) {
            return m.putIfAbsent(key, value);
        }
    }

    @Override
    public boolean remove(final int key, final Object value) {
        try (ICloseableLock lock = write()) {
            return m.remove(key, value);
        }
    }

    @Override
    public boolean replace(final int key, final V oldValue, final V newValue) {
        try (ICloseableLock lock = write()) {
            return m.replace(key, oldValue, newValue);
        }
    }

    @Override
    public V replace(final int key, final V value) {
        try (ICloseableLock lock = write()) {
            return m.replace(key, value);
        }
    }

    @Override
    public V computeIfAbsent(final int key, final IntFunction<? extends V> mappingFunction) {
        java.util.Objects.requireNonNull(mappingFunction);
        final V oldValue;
        final boolean present;
        try (ICloseableLock lock = read()) {
            present = m.containsKey(key);
            oldValue = m.get(key);
        }
        if (present) {
            return oldValue;
        }
        //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
        final V newValue = mappingFunction.apply(key);
        try (ICloseableLock lock = write()) {
            if (m.containsKey(key)) {
                return m.get(key);
            }
            m.put(key, newValue);
            return newValue;
        }
    }

    @Override
    public V computeIfAbsent(final int key, final Int2ObjectFunction<? extends V> mappingFunction) {
        java.util.Objects.requireNonNull(mappingFunction);
        final V oldValue;
        final boolean present;
        try (ICloseableLock lock = read()) {
            present = m.containsKey(key);
            oldValue = m.get(key);
        }
        if (present) {
            return oldValue;
        }
        if (!mappingFunction.containsKey(key)) {
            return defaultReturnValue();
        }
        //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
        final V newValue = mappingFunction.apply(key);
        try (ICloseableLock lock = write()) {
            if (m.containsKey(key)) {
                return m.get(key);
            }
            m.put(key, newValue);
            return newValue;
        }
    }

    @Override
    public V computeIfPresent(final int key, final BiFunction<? super Integer, ? super V, ? extends V> remappingFunction) {
        final V newValue = computeIfPresentTypedAtomic(key, remappingFunction);
        return newValue == null ? defaultReturnValue() : newValue;
    }

    @Override
    public V compute(final int key, final BiFunction<? super Integer, ? super V, ? extends V> remappingFunction) {
        final V newValue = computeTypedAtomic(key, remappingFunction);
        return newValue == null ? defaultReturnValue() : newValue;
    }

    @Override
    public V merge(final int key, final V value, final BiFunction<? super V, ? super V, ? extends V> remappingFunction) {
        final V newValue = mergeTypedAtomic(key, value, remappingFunction);
        return newValue == null ? defaultReturnValue() : newValue;
    }

    public V computeIfPresentTypedAtomic(final int key, final BiFunction<? super Integer, ? super V, ? extends V> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        while (true) {
            final V oldValue;
            final boolean present;
            try (ICloseableLock lock = read()) {
                present = m.containsKey(key);
                oldValue = m.get(key);
            }
            if (!present) {
                return null;
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final V newValue = remappingFunction.apply(Integer.valueOf(key), oldValue);
            try (ICloseableLock lock = write()) {
                if (!m.containsKey(key) || !Objects.equals(oldValue, m.get(key))) {
                    continue;
                }
                if (newValue == null) {
                    m.remove(key);
                    return null;
                }
                m.put(key, newValue);
                return newValue;
            }
        }
    }

    public V computeTypedAtomic(final int key, final BiFunction<? super Integer, ? super V, ? extends V> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        while (true) {
            final V oldValue;
            final boolean present;
            try (ICloseableLock lock = read()) {
                present = m.containsKey(key);
                oldValue = m.get(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final V newValue = remappingFunction.apply(Integer.valueOf(key), present ? oldValue : null);
            try (ICloseableLock lock = write()) {
                if (m.containsKey(key) != present || (present && !Objects.equals(oldValue, m.get(key)))) {
                    continue;
                }
                if (newValue == null) {
                    if (present) {
                        m.remove(key);
                    }
                    return null;
                }
                m.put(key, newValue);
                return newValue;
            }
        }
    }

    public V mergeTypedAtomic(final int key, final V value, final BiFunction<? super V, ? super V, ? extends V> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        java.util.Objects.requireNonNull(value);
        while (true) {
            final V oldValue;
            final boolean present;
            try (ICloseableLock lock = read()) {
                present = m.containsKey(key);
                oldValue = m.get(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final V newValue = present ? remappingFunction.apply(oldValue, value) : value;
            try (ICloseableLock lock = write()) {
                if (m.containsKey(key) != present || (present && !Objects.equals(oldValue, m.get(key)))) {
                    continue;
                }
                if (present && newValue == null) {
                    m.remove(key);
                    return null;
                }
                m.put(key, newValue);
                return newValue;
            }
        }
    }

    public V computeIfPresentJDKAtomic(final Integer key, final BiFunction<? super Integer, ? super V, ? extends V> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int unboxedKey = key.intValue();
        while (true) {
            final V oldValue;
            try (ICloseableLock lock = read()) {
                oldValue = m.get(key);
            }
            if (oldValue == null) {
                return null;
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final V newValue = remappingFunction.apply(key, oldValue);
            try (ICloseableLock lock = write()) {
                final V current = m.get(key);
                if (current == null || !Objects.equals(oldValue, current)) {
                    continue;
                }
                if (newValue == null) {
                    m.remove(unboxedKey);
                    return null;
                }
                m.put(unboxedKey, newValue);
                return newValue;
            }
        }
    }

    public V computeJDKAtomic(final Integer key, final BiFunction<? super Integer, ? super V, ? extends V> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        final int unboxedKey = key.intValue();
        while (true) {
            final V oldValue;
            try (ICloseableLock lock = read()) {
                oldValue = m.get(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final V newValue = remappingFunction.apply(key, oldValue);
            try (ICloseableLock lock = write()) {
                if (!Objects.equals(oldValue, m.get(key))) {
                    continue;
                }
                if (newValue == null) {
                    if (oldValue != null) {
                        m.remove(unboxedKey);
                    }
                    return null;
                }
                m.put(unboxedKey, newValue);
                return newValue;
            }
        }
    }

    public V mergeJDKAtomic(final Integer key, final V value, final BiFunction<? super V, ? super V, ? extends V> remappingFunction) {
        java.util.Objects.requireNonNull(remappingFunction);
        java.util.Objects.requireNonNull(value);
        final int unboxedKey = key.intValue();
        while (true) {
            final V oldValue;
            try (ICloseableLock lock = read()) {
                oldValue = m.get(key);
            }
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            final V newValue = oldValue != null ? remappingFunction.apply(oldValue, value) : value;
            try (ICloseableLock lock = write()) {
                if (!Objects.equals(oldValue, m.get(key))) {
                    continue;
                }
                if (oldValue != null && newValue == null) {
                    m.remove(unboxedKey);
                    return null;
                }
                m.put(unboxedKey, newValue);
                return newValue;
            }
        }
    }

    @Override
    public V put(final int key, final V value) {
        try (ICloseableLock lock = write()) {
            return m.put(key, value);
        }
    }

    @Override
    public V remove(final int key) {
        try (ICloseableLock lock = write()) {
            return m.remove(key);
        }
    }

    @Override
    @Deprecated
    public V remove(final Object key) {
        try (ICloseableLock lock = write()) {
            return m.remove(key);
        }
    }

    @Override
    @Deprecated
    public V put(final Integer key, final V value) {
        try (ICloseableLock lock = write()) {
            return m.put(key, value);
        }
    }

    @Override
    public void replaceAll(final BiFunction<? super Integer, ? super V, ? extends V> function) {
        try (ICloseableLock lock = write()) {
            m.replaceAll(function);
        }
    }

    @Override
    public V putIfAbsent(final Integer key, final V value) {
        try (ICloseableLock lock = write()) {
            return m.putIfAbsent(key, value);
        }
    }

    @Override
    public boolean remove(final Object key, final Object value) {
        try (ICloseableLock lock = write()) {
            return m.remove(key, value);
        }
    }

    @Override
    public boolean replace(final Integer key, final V oldValue, final V newValue) {
        try (ICloseableLock lock = write()) {
            return m.replace(key, oldValue, newValue);
        }
    }

    @Override
    public V replace(final Integer key, final V value) {
        try (ICloseableLock lock = write()) {
            return m.replace(key, value);
        }
    }

    @Override
    public V computeIfAbsent(final Integer key, final Function<? super Integer, ? extends V> mappingFunction) {
        java.util.Objects.requireNonNull(mappingFunction);
        final int unboxedKey = key.intValue();
        V v;
        try (ICloseableLock lock = read()) {
            v = m.get(key);
        }
        if (v == null) {
            //bad idea to synchronize in apply, this might cause deadlocks when threads are used inside of it
            v = mappingFunction.apply(key);
            if (v != null) {
                try (ICloseableLock lock = write()) {
                    if (m.get(key) != null) {
                        return m.get(key);
                    }
                    m.put(unboxedKey, v);
                    return v;
                }
            }
        }
        return v;
    }

    @Override
    public V computeIfPresent(final Integer key, final BiFunction<? super Integer, ? super V, ? extends V> remappingFunction) {
        return computeIfPresentJDKAtomic(key, remappingFunction);
    }

    @Override
    public V compute(final Integer key, final BiFunction<? super Integer, ? super V, ? extends V> remappingFunction) {
        return computeJDKAtomic(key, remappingFunction);
    }

    @Override
    public V merge(final Integer key, final V value, final BiFunction<? super V, ? super V, ? extends V> remappingFunction) {
        return mergeJDKAtomic(key, value, remappingFunction);
    }
}