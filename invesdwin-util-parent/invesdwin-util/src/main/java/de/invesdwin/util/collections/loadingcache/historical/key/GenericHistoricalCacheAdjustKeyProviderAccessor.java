package de.invesdwin.util.collections.loadingcache.historical.key;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.loadingcache.historical.generic.key.IGenericHistoricalCacheAdjustKeyProvider;

@Immutable
public final class GenericHistoricalCacheAdjustKeyProviderAccessor {

    private GenericHistoricalCacheAdjustKeyProviderAccessor() {}

    public static IGenericHistoricalCacheAdjustKeyProvider toGeneric(
            final IHistoricalCacheAdjustKeyProvider adjustKeyProvider) {
        if (adjustKeyProvider == null) {
            return null;
        }
        if (adjustKeyProvider instanceof IGenericHistoricalCacheAdjustKeyProvider) {
            return (IGenericHistoricalCacheAdjustKeyProvider) adjustKeyProvider;
        }
        throw new IllegalStateException("Generic cache requires a generic adjust-key provider: "
                + adjustKeyProvider.getClass().getName());
    }

}
