package de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.iterable.skip.ASkippingIterable;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.ImmutableGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.GenericHistoricalCacheAssertValue;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.GenericHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.IGenericHistoricalCacheInternalMethods;
import de.invesdwin.util.time.date.FDate;

/**
 * Filters away entries that contain null values.
 */
@Immutable
public abstract class AFilteringDelegateGenericHistoricalCacheQueryCore<V> implements IGenericHistoricalCacheQueryCore<V> {

    protected abstract IGenericHistoricalCacheQueryCore<V> getDelegate();

    @Override
    public IGenericHistoricalEntry<V> getPreviousEntry(final IGenericHistoricalCacheQueryInternalMethods<V> query, final FDate key,
            final int shiftBackUnits) {
        return filter(getDelegate().getPreviousEntry(query, key, shiftBackUnits));
    }

    private IGenericHistoricalEntry<V> filter(final IGenericHistoricalEntry<V> entry) {
        if (entry == null) {
            return null;
        }
        //check if present to prevent stack overflow during lazy loading
        if (entry.isValuePresent() && entry.getValueIfPresent() == null) {
            if (entry.getKey() != null) {
                if (entry instanceof ImmutableGenericHistoricalEntry) {
                    return entry;
                } else {
                    return ImmutableGenericHistoricalEntry.of(entry.getKey(), null);
                }
            } else {
                return null;
            }
        }
        return entry;
    }

    private ICloseableIterable<IGenericHistoricalEntry<V>> filter(final ICloseableIterable<IGenericHistoricalEntry<V>> entries) {
        return new ASkippingIterable<IGenericHistoricalEntry<V>>(entries) {
            @Override
            protected boolean skip(final IGenericHistoricalEntry<V> element) {
                if (element == null) {
                    return true;
                }
                /*
                 * converting to ImmutableGenericHistoricalEntry here causes errors because the upstream code has different
                 * expectations. If this becomes a requirement due to specific null values being required, this needs to
                 * be investigated in more detail.
                 */
                if (element.isValuePresent() && element.getValueIfPresent() == null) {
                    return true;
                }
                return false;
            }
        };
    }

    @Override
    public ICloseableIterable<IGenericHistoricalEntry<V>> getPreviousEntries(
            final IGenericHistoricalCacheQueryInternalMethods<V> query, final FDate key, final int shiftBackUnits) {
        return filter(getDelegate().getPreviousEntries(query, key, shiftBackUnits));
    }

    @Override
    public IGenericHistoricalCacheInternalMethods<V> getParent() {
        return getDelegate().getParent();
    }

    @Override
    public void clear() {
        getDelegate().clear();
    }

    @Override
    public void increaseMaximumSize(final int maximumSize) {
        getDelegate().increaseMaximumSize(maximumSize);
    }

    @Override
    public V getValue(final IGenericHistoricalCacheQueryInternalMethods<V> query, final FDate key,
            final GenericHistoricalCacheAssertValue assertValue) {
        return getDelegate().getValue(query, key, assertValue);
    }

    @Override
    public IGenericHistoricalEntry<V> getEntry(final IGenericHistoricalCacheQueryInternalMethods<V> query, final FDate key,
            final GenericHistoricalCacheAssertValue assertValue) {
        return filter(getDelegate().getEntry(query, key, assertValue));
    }

    @Override
    public ICloseableIterable<IGenericHistoricalEntry<V>> getNextEntries(final IGenericHistoricalCacheQueryInternalMethods<V> query,
            final FDate key, final int shiftForwardUnits) {
        return filter(getDelegate().getNextEntries(query, key, shiftForwardUnits));
    }

    @Override
    public IGenericHistoricalEntry<V> getNextEntry(final IGenericHistoricalCacheQueryInternalMethods<V> query, final FDate key,
            final int shiftForwardUnits) {
        return filter(getDelegate().getNextEntry(query, key, shiftForwardUnits));
    }

    @Override
    public IGenericHistoricalEntry<V> computeEntry(final GenericHistoricalCacheQuery<V> historicalCacheQuery, final FDate key,
            final GenericHistoricalCacheAssertValue assertValue) {
        return filter(getDelegate().computeEntry(historicalCacheQuery, key, assertValue));
    }

    @Override
    public void putPrevious(final FDate previousKey, final V value, final FDate valueKey) {
        getDelegate().putPrevious(previousKey, value, valueKey);
    }

    @Override
    public void putPreviousKey(final FDate previousKey, final FDate valueKey) {
        getDelegate().putPreviousKey(previousKey, valueKey);
    }

}
