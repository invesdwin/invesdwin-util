package de.invesdwin.util.collections.loadingcache.historical.generic.key;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.loadingcache.historical.generic.AGenericHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.index.IndexedFDate;
import de.invesdwin.util.time.date.FDate;

@ThreadSafe
public class AdjustedFDate extends IndexedFDate {

    private final int adjustKeyProviderIdentityHashCode;

    public AdjustedFDate(final IGenericHistoricalCacheAdjustKeyProvider adjustKeyProvider, final FDate adjustedKey) {
        this(adjustKeyProvider, adjustedKey, true);
    }

    public AdjustedFDate(final IGenericHistoricalCacheAdjustKeyProvider adjustKeyProvider, final FDate adjustedKey,
            final boolean threadSafe) {
        super(adjustedKey, threadSafe);
        this.adjustKeyProviderIdentityHashCode = adjustKeyProvider.hashCode();
    }

    @SuppressWarnings("deprecation")
    public static FDate newAdjustedKey(final IGenericHistoricalCacheAdjustKeyProvider adjustKeyProvider, final FDate key) {
        if (key == null) {
            return null;
        }
        final int adjustKeyProviderIdentityHashCode = adjustKeyProvider.hashCode();
        if (key instanceof AdjustedFDate) {
            final AdjustedFDate cKey = (AdjustedFDate) key;
            if (cKey.adjustKeyProviderIdentityHashCode == adjustKeyProviderIdentityHashCode) {
                return cKey;
            }
        } else {
            final Object extension = key.getExtension();
            if (extension instanceof AdjustedFDate) {
                final AdjustedFDate cKey = (AdjustedFDate) extension;
                if (cKey.adjustKeyProviderIdentityHashCode == adjustKeyProviderIdentityHashCode) {
                    return cKey;
                }
            }
        }
        return new AdjustedFDate(adjustKeyProvider, key, isThreadSafe(adjustKeyProvider));
    }

    private static boolean isThreadSafe(final IGenericHistoricalCacheAdjustKeyProvider adjustKeyProvider) {
        final AGenericHistoricalCache<?> parent = adjustKeyProvider.getParent();
        return parent == null || parent.isThreadSafe();
    }

    @SuppressWarnings("deprecation")
    public static FDate maybeAdjustKey(final IGenericHistoricalCacheAdjustKeyProvider adjustKeyProvider, final FDate key) {
        if (key == null) {
            return null;
        }
        if (key instanceof AdjustedFDate) {
            final AdjustedFDate cKey = (AdjustedFDate) key;
            return maybeAdjust(adjustKeyProvider, cKey);
        } else {
            final Object extension = key.getExtension();
            if (extension instanceof AdjustedFDate) {
                final AdjustedFDate cKey = (AdjustedFDate) extension;
                return maybeAdjust(adjustKeyProvider, cKey);
            } else {
                return adjustKeyProvider.adjustKey(key);
            }
        }
    }

    private static FDate maybeAdjust(final IGenericHistoricalCacheAdjustKeyProvider adjustKeyProvider,
            final AdjustedFDate cKey) {
        //only when we move to a different adjust key provider
        if (adjustKeyProvider.hashCode() != cKey.adjustKeyProviderIdentityHashCode) {
            return adjustKeyProvider.adjustKey(cKey);
        } else {
            return cKey;
        }
    }

    @SuppressWarnings("deprecation")
    public static boolean isAdjustedKey(final IGenericHistoricalCacheAdjustKeyProvider adjustKeyProvider, final FDate key) {
        if (key == null) {
            return false;
        }
        if (key instanceof AdjustedFDate) {
            final AdjustedFDate cKey = (AdjustedFDate) key;
            return isAdjustedKey(adjustKeyProvider, cKey);
        } else {
            final Object extension = key.getExtension();
            if (extension instanceof AdjustedFDate) {
                final AdjustedFDate cKey = (AdjustedFDate) extension;
                return isAdjustedKey(adjustKeyProvider, cKey);
            } else {
                return false;
            }
        }
    }

    private static boolean isAdjustedKey(final IGenericHistoricalCacheAdjustKeyProvider adjustKeyProvider,
            final AdjustedFDate cKey) {
        return adjustKeyProvider.hashCode() == cKey.adjustKeyProviderIdentityHashCode;
    }

}
