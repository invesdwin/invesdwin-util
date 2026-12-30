package de.invesdwin.util.collections.fast.concurrent;

import java.util.Map;

import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe
public class SynchronizedFastIterableDelegateMap<K, V> extends ASynchronizedFastIterableDelegateMap<K, V> {

    public SynchronizedFastIterableDelegateMap(final Map<K, V> delegate) {
        this(delegate, false);
    }

    public SynchronizedFastIterableDelegateMap(final Map<K, V> delegate, final boolean concurrentDelegate) {
        super(delegate, concurrentDelegate);
    }

    @Override
    protected Map<K, V> newDelegate() {
        throw new UnsupportedOperationException();
    }

}
