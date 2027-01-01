package de.invesdwin.util.collections.loadingcache.historical.generic.query.index;

import java.util.concurrent.atomic.AtomicReferenceFieldUpdater;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.factory.ILockCollectionFactory;
import de.invesdwin.util.collections.loadingcache.historical.generic.key.IGenericHistoricalCacheAdjustKeyProvider;
import de.invesdwin.util.concurrent.lock.ILock;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.IFDateProvider;

@NotThreadSafe
public class IndexedFDate extends FDate {

    private static final ILock EXTENSION_LOCK = ILockCollectionFactory.getInstance(true)
            .newLock(IndexedFDate.class.getSimpleName() + "_extensionLock");
    private static final AtomicReferenceFieldUpdater<IndexedFDate, ILock> LOCK_UPDATER = AtomicReferenceFieldUpdater
            .newUpdater(IndexedFDate.class, ILock.class, "lock");
    private transient volatile ILock lock;
    private transient IdentityQueryCoreIndex indexFalse;
    private transient IdentityQueryCoreIndex indexTrue;
    private transient boolean indexesRoundRobin;
    private transient int extractKeyProviderHashCode;
    private transient FDate extractKeyProviderExtractedKey;

    @SuppressWarnings("deprecation")
    public IndexedFDate(final FDate key) {
        this(key, true);
    }

    @SuppressWarnings("deprecation")
    public IndexedFDate(final FDate key, final boolean threadSafe) {
        super(key);
        if (key instanceof IndexedFDate) {
            final IndexedFDate indexedKey = (IndexedFDate) key;
            if (threadSafe) {
                final ILock lock = indexedKey.getLock();
                lock.lock();
                try {
                    copyFields(indexedKey);
                } finally {
                    lock.unlock();
                }
            } else {
                copyFields(indexedKey);
            }
        } else {
            if (threadSafe) {
                EXTENSION_LOCK.lock();
                try {
                    attachExtension(key);
                } finally {
                    EXTENSION_LOCK.unlock();
                }
            } else {
                attachExtension(key);
            }
            this.indexesRoundRobin = true;
        }
    }

    @SuppressWarnings("deprecation")
    private void copyFields(final IndexedFDate indexedKey) {
        this.indexFalse = indexedKey.indexFalse;
        this.indexTrue = indexedKey.indexTrue;
        this.indexesRoundRobin = indexedKey.indexesRoundRobin;
        this.extractKeyProviderHashCode = indexedKey.extractKeyProviderHashCode;
        this.extractKeyProviderExtractedKey = indexedKey.extractKeyProviderExtractedKey;
    }

    @SuppressWarnings("deprecation")
    private void attachExtension(final FDate key) {
        final Object existingExtension = key.getExtension();
        //don't replace an existing extension
        if (existingExtension == null || existingExtension instanceof IndexedFDate) {
            key.setExtension(this);
        } else {
            setExtension(existingExtension);
        }
    }

    private ILock getLock() {
        final ILock lockCopy = lock;
        if (lockCopy != null) {
            return lockCopy;
        }
        final ILock created = ILockCollectionFactory.getInstance(true)
                .newLock(IndexedFDate.class.getSimpleName() + "_stateLock");
        if (LOCK_UPDATER.compareAndSet(this, null, created)) {
            return created;
        }
        return lock;
    }

    public static IndexedFDate maybeWrap(final IFDateProvider pKey) {
        return maybeWrap(pKey, true);
    }

    public static IndexedFDate maybeWrap(final IFDateProvider pKey, final boolean threadSafe) {
        if (pKey instanceof IndexedFDate) {
            return (IndexedFDate) pKey;
        }
        final FDate key = pKey.asFDate();
        if (key instanceof IndexedFDate) {
            return (IndexedFDate) key;
        }
        if (threadSafe) {
            final IndexedFDate existingExtension = getExtension(key);
            if (existingExtension != null) {
                return existingExtension;
            }
            EXTENSION_LOCK.lock();
            try {
                return wrapExtension(key, true);
            } finally {
                EXTENSION_LOCK.unlock();
            }
        }
        return wrapExtension(key, false);
    }

    private static IndexedFDate wrapExtension(final FDate key, final boolean threadSafe) {
        final IndexedFDate indexedFDate = getExtension(key);
        if (indexedFDate != null) {
            return indexedFDate;
        }
        return new IndexedFDate(key, threadSafe);
    }

    @SuppressWarnings("deprecation")
    private static IndexedFDate getExtension(final FDate key) {
        final Object extension = key.getExtension();
        if (extension instanceof IndexedFDate) {
            return (IndexedFDate) extension;
        } else {
            return null;
        }
    }

    @SuppressWarnings("deprecation")
    public static IndexedFDate maybeUnwrap(final FDate key) {
        if (key instanceof IndexedFDate) {
            return (IndexedFDate) key;
        } else {
            final IndexedFDate indexedFDate = getExtension(key);
            if (indexedFDate != null) {
                return indexedFDate;
            } else {
                return null;
            }
        }
    }

    public QueryCoreIndex getQueryCoreIndex(
            final de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core.IGenericHistoricalCacheQueryCore<?> queryCore) {
        if (!queryCore.getParent().isThreadSafe()) {
            return getQueryCoreIndexUnlocked(queryCore);
        }
        final ILock lock = getLock();
        lock.lock();
        try {
            return getQueryCoreIndexUnlocked(queryCore);
        } finally {
            lock.unlock();
        }
    }

    private QueryCoreIndex getQueryCoreIndexUnlocked(
            final de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core.IGenericHistoricalCacheQueryCore<?> queryCore) {
        if (indexFalse == null) {
            return null;
        }
        final int identityHashCode = queryCore.hashCode();
        if (indexFalse.getQueryCoreIdentityHashCode() == identityHashCode) {
            return indexFalse;
        }
        if (indexTrue == null) {
            return null;
        }
        if (indexTrue.getQueryCoreIdentityHashCode() == identityHashCode) {
            return indexTrue;
        }
        return null;
    }

    public void putQueryCoreIndex(
            final de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core.IGenericHistoricalCacheQueryCore<?> queryCore,
            final QueryCoreIndex queryCoreIndex) {
        putQueryCoreIndex(queryCore, queryCoreIndex.getModCount(), queryCoreIndex.getIndex());
    }

    public void putQueryCoreIndex(
            final de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core.IGenericHistoricalCacheQueryCore<?> queryCore,
            final int modCount, final int index) {
        if (!queryCore.getParent().isThreadSafe()) {
            putQueryCoreIndexUnlocked(queryCore, modCount, index);
            return;
        }
        final ILock lock = getLock();
        lock.lock();
        try {
            putQueryCoreIndexUnlocked(queryCore, modCount, index);
        } finally {
            lock.unlock();
        }
    }

    private void putQueryCoreIndexUnlocked(
            final de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core.IGenericHistoricalCacheQueryCore<?> queryCore,
            final int modCount, final int index) {
        final int identityHashCode = queryCore.hashCode();
        put(new IdentityQueryCoreIndex(identityHashCode, modCount, index));
    }

    private void put(final IdentityQueryCoreIndex identityQueryCoreIndex) {
        if (!update(identityQueryCoreIndex)) {
            if (indexesRoundRobin) {
                indexFalse = identityQueryCoreIndex;
                indexesRoundRobin = false;
            } else {
                indexTrue = identityQueryCoreIndex;
                indexesRoundRobin = true;
            }
        }
    }

    private boolean update(final IdentityQueryCoreIndex identityQueryCoreIndex) {
        if (indexFalse == null) {
            return false;
        }
        if (indexFalse.getQueryCoreIdentityHashCode() == identityQueryCoreIndex.getQueryCoreIdentityHashCode()) {
            indexFalse = identityQueryCoreIndex;
            indexesRoundRobin = false;
            return true;
        }
        if (indexTrue == null) {
            return false;
        }
        if (indexTrue.getQueryCoreIdentityHashCode() == identityQueryCoreIndex.getQueryCoreIdentityHashCode()) {
            indexTrue = identityQueryCoreIndex;
            indexesRoundRobin = true;
            return true;
        }
        return false;
    }

    public <V> FDate maybeExtractKey(
            final de.invesdwin.util.collections.loadingcache.historical.generic.key.internal.IGenericHistoricalCacheExtractKeyProvider<V> extractKeyProvider,
            final IGenericHistoricalCacheAdjustKeyProvider adjustKeyProvider, final V value) {
        return maybeExtractKey(extractKeyProvider, adjustKeyProvider, value, true);
    }

    public <V> FDate maybeExtractKey(
            final de.invesdwin.util.collections.loadingcache.historical.generic.key.internal.IGenericHistoricalCacheExtractKeyProvider<V> extractKeyProvider,
            final IGenericHistoricalCacheAdjustKeyProvider adjustKeyProvider, final V value, final boolean threadSafe) {
        if (value == null) {
            return null;
        }
        if (!threadSafe) {
            return maybeExtractKeyUnlocked(extractKeyProvider, value);
        }
        final ILock lock = getLock();
        lock.lock();
        try {
            return maybeExtractKeyUnlocked(extractKeyProvider, value);
        } finally {
            lock.unlock();
        }
    }

    private <V> FDate maybeExtractKeyUnlocked(
            final de.invesdwin.util.collections.loadingcache.historical.generic.key.internal.IGenericHistoricalCacheExtractKeyProvider<V> extractKeyProvider,
            final V value) {
        final int identityHashCode = extractKeyProvider.hashCode();
        if (identityHashCode != extractKeyProviderHashCode) {
            extractKeyProviderExtractedKey = extractKeyProvider.extractKey(this, value);
            if (extractKeyProviderExtractedKey == null) {
                throw new IllegalStateException("extractKeyProviderExtractedKey should not be null");
            }
            extractKeyProviderHashCode = identityHashCode;
        }
        return extractKeyProviderExtractedKey;
    }

    public IndexedFDate putExtractedKey(
            final de.invesdwin.util.collections.loadingcache.historical.generic.key.internal.IGenericHistoricalCacheExtractKeyProvider<?> extractKeyProvider,
            final IGenericHistoricalCacheAdjustKeyProvider adjustKeyProvider) {
        return putExtractedKey(extractKeyProvider, adjustKeyProvider, true);
    }

    public IndexedFDate putExtractedKey(
            final de.invesdwin.util.collections.loadingcache.historical.generic.key.internal.IGenericHistoricalCacheExtractKeyProvider<?> extractKeyProvider,
            final IGenericHistoricalCacheAdjustKeyProvider adjustKeyProvider, final boolean threadSafe) {
        if (!threadSafe) {
            putExtractedKeyUnlocked(extractKeyProvider, adjustKeyProvider);
            return this;
        }
        final ILock lock = getLock();
        lock.lock();
        try {
            putExtractedKeyUnlocked(extractKeyProvider, adjustKeyProvider);
        } finally {
            lock.unlock();
        }
        return this;
    }

    private void putExtractedKeyUnlocked(
            final de.invesdwin.util.collections.loadingcache.historical.generic.key.internal.IGenericHistoricalCacheExtractKeyProvider<?> extractKeyProvider,
            final IGenericHistoricalCacheAdjustKeyProvider adjustKeyProvider) {
        final int identityHashCode = extractKeyProvider.hashCode();
        if (extractKeyProviderHashCode != identityHashCode) {
            extractKeyProviderExtractedKey = adjustKeyProvider.newAlreadyAdjustedKey(this);
            if (extractKeyProviderExtractedKey == null) {
                throw new IllegalStateException("extractKeyProviderExtractedKey should not be null");
            }
            extractKeyProviderHashCode = identityHashCode;
        }
    }

}
