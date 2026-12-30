package de.invesdwin.util.collections.attributes;

import java.util.Map;
import java.util.function.Function;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Supplier;

import javax.annotation.concurrent.ThreadSafe;

import com.github.benmanes.caffeine.cache.Caffeine;

import de.invesdwin.util.collections.delegate.ADelegateMap;

@ThreadSafe
public class SoftAttributesMap extends ADelegateMap<String, Object> implements IAttributesMapContract {

    @Override
    protected Map<String, Object> newDelegate() {
        return Caffeine.newBuilder().softValues().<String, Object> build().asMap();
    }

    /**
     * Use getOrCreate instead
     */
    @Deprecated
    @Override
    @SuppressWarnings("unchecked")
    public Object computeIfAbsent(final String key, final Function<? super String, ? extends Object> mappingFunction) {
        Object v;
        final ConcurrentMap<String, Object> delegate = (ConcurrentMap<String, Object>) getDelegate();
        v = delegate.get(key);
        if (v == null) {
            //bad idea to evaluate in the map operation, this might cause deadlocks when threads are used inside of it
            v = mappingFunction.apply(key);
            if (v != null) {
                final Object oldV = delegate.putIfAbsent(key, v);
                if (oldV != null) {
                    v = oldV;
                }
            }
        }
        return v;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T getOrCreate(final String key, final Supplier<T> createSupplier) {
        T v;
        final ConcurrentMap<String, Object> delegate = (ConcurrentMap<String, Object>) getDelegate();
        v = (T) delegate.get(key);
        if (v == null) {
            //bad idea to evaluate in the map operation, this might cause deadlocks when threads are used inside of it
            v = createSupplier.get();
            if (v != null) {
                final T oldV = (T) delegate.putIfAbsent(key, v);
                if (oldV != null) {
                    v = oldV;
                }
            }
        }
        return v;
    }

}
