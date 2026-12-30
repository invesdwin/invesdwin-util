package de.invesdwin.util.collections.attributes;

import java.util.Map;
import java.util.function.Function;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Supplier;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.delegate.ADelegateMap;
import de.invesdwin.util.collections.factory.ILockCollectionFactory;

@ThreadSafe
public class AttributesMap extends ADelegateMap<String, Object> implements IAttributesMap {

    @Override
    protected Map<String, Object> newDelegate() {
        return ILockCollectionFactory.getInstance(true).newConcurrentMap();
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

    @Override
    public SoftAttributesMap getSoft() {
        return getOrCreate(SoftAttributesMap.class.getSimpleName() + "_INSTANCE", () -> new SoftAttributesMap());
    }

    @Override
    public WeakAttributesMap getWeak() {
        return getOrCreate(WeakAttributesMap.class.getSimpleName() + "_INSTANCE", () -> new WeakAttributesMap());
    }
}
