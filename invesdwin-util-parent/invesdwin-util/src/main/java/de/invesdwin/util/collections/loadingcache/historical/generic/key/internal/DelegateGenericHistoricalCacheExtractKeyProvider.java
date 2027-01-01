package de.invesdwin.util.collections.loadingcache.historical.generic.key.internal;

import java.util.Map.Entry;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalValue;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQueryWithFuture;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.IFDateProvider;

@Immutable
public final class DelegateGenericHistoricalCacheExtractKeyProvider<V> implements IGenericHistoricalCacheExtractKeyProvider<V> {

    private final IGenericHistoricalCache<Object> delegate;
    private final IGenericHistoricalCacheQueryWithFuture<Object> delegateQueryWithFuture;
    private final int hashCode;

    private DelegateGenericHistoricalCacheExtractKeyProvider(final IGenericHistoricalCache<Object> delegate) {
        this.delegate = delegate;
        this.delegateQueryWithFuture = delegate.query().setFutureEnabled();
        this.hashCode = delegate.getExtractKeyProvider().hashCode();
    }

    public IGenericHistoricalCache<Object> getDelegate() {
        return delegate;
    }

    @Override
    public FDate extractKey(final IFDateProvider pKey, final V value) {
        if (value == null) {
            return null;
        }
        final FDate key = pKey.asFDate();
        FDate extractedKey;
        if (value instanceof IGenericHistoricalEntry) {
            final IGenericHistoricalEntry<?> cValue = (IGenericHistoricalEntry<?>) value;
            extractedKey = cValue.getKey();
        } else if (value instanceof IGenericHistoricalValue) {
            final IGenericHistoricalValue<?> cValue = (IGenericHistoricalValue<?>) value;
            extractedKey = cValue.asHistoricalEntry().getKey();
        } else {
            //might be a value key we got inside here which would obviously already be adjusted
            final FDate adjKey = delegate.getAdjustKeyProvider().newAlreadyAdjustedKey(key);
            final Entry<FDate, Object> shiftKeysEntry = delegateQueryWithFuture.getEntry(adjKey);
            if (shiftKeysEntry != null) {
                extractedKey = shiftKeysEntry.getKey();
            } else {
                return adjKey;
            }
        }
        if (extractedKey.equalsNotNullSafe(key)) {
            extractedKey = key;
        }
        extractedKey = delegate.getAdjustKeyProvider().newAlreadyAdjustedKey(extractedKey);
        return extractedKey;
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    public static <T> DelegateGenericHistoricalCacheExtractKeyProvider<T> maybeWrap(final IGenericHistoricalCache shiftKeyDelegate) {
        if (shiftKeyDelegate.getExtractKeyProvider() instanceof DelegateGenericHistoricalCacheExtractKeyProvider) {
            final DelegateGenericHistoricalCacheExtractKeyProvider extractKeyProvider = (DelegateGenericHistoricalCacheExtractKeyProvider) shiftKeyDelegate
                    .getExtractKeyProvider();
            if (extractKeyProvider.delegate.getAdjustKeyProvider()
                    .getParent() == shiftKeyDelegate.getAdjustKeyProvider().getParent()) {
                return extractKeyProvider;
            } else {
                return new DelegateGenericHistoricalCacheExtractKeyProvider<T>(shiftKeyDelegate);
            }
        } else {
            return new DelegateGenericHistoricalCacheExtractKeyProvider<T>(shiftKeyDelegate);
        }
    }

    @Override
    public int hashCode() {
        return hashCode;
    }

    @Override
    public boolean equals(final Object obj) {
        return delegate.equals(obj);
    }

}
