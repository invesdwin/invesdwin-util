package de.invesdwin.util.collections.delegate;

import java.util.Map;

import javax.annotation.concurrent.Immutable;

@Immutable
public class NullSafeDelegateMap<K, V> extends DelegateMap<K, V> {

    public NullSafeDelegateMap(final Map<K, V> delegate) {
        super(delegate);
    }

    @Override
    public V put(final K key, final V value) {
        if (value == null) {
            // JDK ConcurrentHashMap delegates reject null writes; the null-safe contract removes the mapping.
            return getDelegate().remove(key);
        }
        return super.put(key, value);
    }

    @Override
    public V putIfAbsent(final K key, final V value) {
        if (value == null) {
            return getDelegate().remove(key);
        }
        return super.putIfAbsent(key, value);
    }

    @Override
    public boolean isPutAllowed(final K key, final V value) {
        return key != null;
    }

}
