package de.invesdwin.util.collections.loadingcache.historical.generic.query.internal;

import java.util.Optional;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.iterable.ICloseableIterator;
import de.invesdwin.util.collections.iterable.skip.ASkippingIterable;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.DisabledGenericHistoricalCacheQueryElementFilter;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQueryElementFilter;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQueryWithFuture;
import de.invesdwin.util.error.FastNoSuchElementException;
import de.invesdwin.util.time.date.FDate;

@NotThreadSafe
public class GenericHistoricalCacheQueryWithFuture<V> extends GenericHistoricalCacheQuery<V>
        implements IGenericHistoricalCacheQueryWithFuture<V> {

    private IGenericHistoricalCacheQueryWithFuture<?> futureKeysQueryInterceptor;
    private IGenericHistoricalCacheQuery<?> futureKeysQueryInterceptorSource;

    public GenericHistoricalCacheQueryWithFuture(final IGenericHistoricalCacheInternalMethods<V> internalMethods) {
        super(internalMethods);
    }

    protected IGenericHistoricalCacheQueryWithFuture<?> getFutureKeysQueryInterceptor() {
        final IGenericHistoricalCacheQuery<?> keysQueryInterceptor = getKeysQueryInterceptor();
        if (keysQueryInterceptor == null) {
            return null;
        }
        if (futureKeysQueryInterceptorSource != keysQueryInterceptor) {
            futureKeysQueryInterceptorSource = keysQueryInterceptor;
            futureKeysQueryInterceptor = keysQueryInterceptor.setFutureEnabled();
        }
        return futureKeysQueryInterceptor;
    }

    private void clearFutureKeysQueryInterceptorCache() {
        futureKeysQueryInterceptorSource = null;
        futureKeysQueryInterceptor = null;
    }

    @Override
    public void copyQuerySettings(final IGenericHistoricalCacheQuery copyFrom) {
        super.copyQuerySettings(copyFrom);
        clearFutureKeysQueryInterceptorCache();
    }

    @Override
    public void resetQuerySettings() {
        super.resetQuerySettings();
        clearFutureKeysQueryInterceptorCache();
    }

    @Override
    public IGenericHistoricalCacheQueryWithFuture<V> setElementFilter(
            final IGenericHistoricalCacheQueryElementFilter<V> elementFilter) {
        final IGenericHistoricalCacheQueryWithFuture<V> result = (IGenericHistoricalCacheQueryWithFuture<V>) super
                .setElementFilter(elementFilter);
        clearFutureKeysQueryInterceptorCache();
        return result;
    }

    @Deprecated
    @Override
    public IGenericHistoricalCacheQueryWithFuture<V> setFutureNullEnabled() {
        throw new IllegalStateException(
                "withFuture() has already been called. Please create a new query for this and call withFutureNull() directly");
    }

    @Override
    public V getValue(final FDate key) {
        return super.getValue(key);
    }

    @Override
    public final FDate getNextKey(final FDate key, final int shiftForwardUnits) {
        final IGenericHistoricalCacheQueryWithFuture<?> interceptor = getFutureKeysQueryInterceptor();
        if (interceptor != null) {
            return interceptor.getNextKey(key, shiftForwardUnits);
        }
        assertShiftUnitsPositive(shiftForwardUnits);
        return IGenericHistoricalEntry.unwrapEntryKey(getNextEntry(key, shiftForwardUnits));
    }

    @Override
    public ICloseableIterable<FDate> getNextKeys(final FDate key, final int shiftForwardUnits) {
        final IGenericHistoricalCacheQueryWithFuture<?> interceptor = getFutureKeysQueryInterceptor();
        if (interceptor != null) {
            return interceptor.getNextKeys(key, shiftForwardUnits);
        }
        assertShiftUnitsPositiveNonZero(shiftForwardUnits);
        return new ICloseableIterable<FDate>() {
            @Override
            public ICloseableIterator<FDate> iterator() {
                return new ICloseableIterator<FDate>() {
                    private final ICloseableIterator<IGenericHistoricalEntry<V>> nextEntries = getNextEntries(key,
                            shiftForwardUnits).iterator();

                    @Override
                    public boolean hasNext() {
                        return nextEntries.hasNext();
                    }

                    @Override
                    public FDate next() {
                        return nextEntries.next().getKey();
                    }

                    @Override
                    public void close() {
                        nextEntries.close();
                    }
                };
            }
        };
    }

    @Override
    public IGenericHistoricalEntry<V> getNextEntry(final FDate key, final int shiftForwardUnits) {
        assertShiftUnitsPositive(shiftForwardUnits);
        final Optional<? extends IGenericHistoricalEntry<V>> optionalInterceptor = internalMethods.getQueryCore()
                .getParent()
                .getNextQueryInterceptor()
                .getNextEntry(key, shiftForwardUnits);
        if (optionalInterceptor != null) {
            final IGenericHistoricalCacheQueryElementFilter<V> elementFilter = getElementFilter();
            if (elementFilter == null || elementFilter instanceof DisabledGenericHistoricalCacheQueryElementFilter) {
                return optionalInterceptor.orElse(null);
            } else {
                final IGenericHistoricalEntry<V> element = optionalInterceptor.orElse(null);
                if (element == null) {
                    return null;
                } else if (!elementFilter.isValid(element.getKey(), element.getValue())) {
                    return null;
                } else {
                    return element;
                }
            }
        } else {
            return getNextEntryCached(key, shiftForwardUnits);
        }
    }

    @Override
    public V getNextValue(final FDate key, final int shiftForwardUnits) {
        assertShiftUnitsPositive(shiftForwardUnits);
        return IGenericHistoricalEntry.unwrapEntryValue(getNextEntry(key, shiftForwardUnits));
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    @Override
    public ICloseableIterable<IGenericHistoricalEntry<V>> getNextEntries(final FDate key, final int shiftForwardUnits) {
        assertShiftUnitsPositiveNonZero(shiftForwardUnits);
        final ICloseableIterable<? extends IGenericHistoricalEntry<V>> iterableInterceptor = internalMethods.getQueryCore()
                .getParent()
                .getNextQueryInterceptor()
                .getNextEntries(key, shiftForwardUnits);
        if (iterableInterceptor != null) {
            final IGenericHistoricalCacheQueryElementFilter<V> elementFilter = getElementFilter();
            if (elementFilter == null || elementFilter instanceof DisabledGenericHistoricalCacheQueryElementFilter) {
                return (ICloseableIterable) iterableInterceptor;
            } else {
                return new ASkippingIterable<IGenericHistoricalEntry<V>>(iterableInterceptor) {
                    @Override
                    protected boolean skip(final IGenericHistoricalEntry<V> element) {
                        if (!elementFilter.isValid(element.getKey(), element.getValue())) {
                            throw FastNoSuchElementException.getInstance(
                                    "GenericHistoricalCacheQuery: getNextEntries elementFilter found not valid element");
                        }
                        return false;
                    }
                };
            }
        } else {
            return getNextEntriesCached(key, shiftForwardUnits);
        }
    }

    @Override
    public ICloseableIterable<V> getNextValues(final FDate key, final int shiftForwardUnits) {
        assertShiftUnitsPositiveNonZero(shiftForwardUnits);
        return new ICloseableIterable<V>() {
            @Override
            public ICloseableIterator<V> iterator() {
                return new ICloseableIterator<V>() {
                    private final ICloseableIterator<IGenericHistoricalEntry<V>> nextEntries = getNextEntries(key,
                            shiftForwardUnits).iterator();

                    @Override
                    public boolean hasNext() {
                        return nextEntries.hasNext();
                    }

                    @Override
                    public V next() {
                        return nextEntries.next().getValue();
                    }

                    @Override
                    public void close() {
                        nextEntries.close();
                    }
                };
            }
        };
    }

    @Override
    public final FDate getNextKeyCached(final FDate key, final int shiftForwardUnits) {
        final IGenericHistoricalCacheQueryWithFuture<?> interceptor = getFutureKeysQueryInterceptor();
        if (interceptor != null) {
            return interceptor.getNextKeyCached(key, shiftForwardUnits);
        }
        assertShiftUnitsPositive(shiftForwardUnits);
        return IGenericHistoricalEntry.unwrapEntryKey(getNextEntryCached(key, shiftForwardUnits));
    }

    @Override
    public ICloseableIterable<FDate> getNextKeysCached(final FDate key, final int shiftForwardUnits) {
        final IGenericHistoricalCacheQueryWithFuture<?> interceptor = getFutureKeysQueryInterceptor();
        if (interceptor != null) {
            return interceptor.getNextKeysCached(key, shiftForwardUnits);
        }
        assertShiftUnitsPositiveNonZero(shiftForwardUnits);
        return new ICloseableIterable<FDate>() {
            @Override
            public ICloseableIterator<FDate> iterator() {
                return new ICloseableIterator<FDate>() {
                    private final ICloseableIterator<IGenericHistoricalEntry<V>> nextEntries = getNextEntriesCached(key,
                            shiftForwardUnits).iterator();

                    @Override
                    public boolean hasNext() {
                        return nextEntries.hasNext();
                    }

                    @Override
                    public FDate next() {
                        return nextEntries.next().getKey();
                    }

                    @Override
                    public void close() {
                        nextEntries.close();
                    }
                };
            }
        };
    }

    @Override
    public IGenericHistoricalEntry<V> getNextEntryCached(final FDate key, final int shiftForwardUnits) {
        assertShiftUnitsPositive(shiftForwardUnits);
        return internalMethods.getQueryCore().getNextEntry(this, key, shiftForwardUnits);
    }

    @Override
    public V getNextValueCached(final FDate key, final int shiftForwardUnits) {
        assertShiftUnitsPositive(shiftForwardUnits);
        return IGenericHistoricalEntry.unwrapEntryValue(getNextEntryCached(key, shiftForwardUnits));
    }

    @Override
    public ICloseableIterable<IGenericHistoricalEntry<V>> getNextEntriesCached(final FDate key, final int shiftForwardUnits) {
        assertShiftUnitsPositiveNonZero(shiftForwardUnits);
        return internalMethods.getQueryCore().getNextEntries(this, key, shiftForwardUnits);
    }

    @Override
    public ICloseableIterable<V> getNextValuesCached(final FDate key, final int shiftForwardUnits) {
        assertShiftUnitsPositiveNonZero(shiftForwardUnits);
        return new ICloseableIterable<V>() {
            @Override
            public ICloseableIterator<V> iterator() {
                return new ICloseableIterator<V>() {
                    private final ICloseableIterator<IGenericHistoricalEntry<V>> nextEntries = getNextEntriesCached(key,
                            shiftForwardUnits).iterator();

                    @Override
                    public boolean hasNext() {
                        return nextEntries.hasNext();
                    }

                    @Override
                    public V next() {
                        return nextEntries.next().getValue();
                    }

                    @Override
                    public void close() {
                        nextEntries.close();
                    }
                };
            }
        };
    }

    @Override
    protected GenericHistoricalCacheQueryWithFuture<V> newFutureQuery() {
        return this;
    }

    @Override
    protected GenericHistoricalCacheQueryWithFuture<V> newFutureEnabledQuery() {
        //Already future-enabled: setFutureNullEnabled() throws on this type, so there is no other mode to arm and no
        //copy to build - and this keeps the base implementation from writing onto an instance a caller retains.
        return this;
    }

    @Override
    protected GenericHistoricalCacheQueryWithFuture<V> newFutureEnabledQuery(final FDate highestAllowedKeySnapshot) {
        //the range iterator carries its own snapshot state so a caller-owned future query is never mutated
        final GenericHistoricalCacheQueryWithFuture<V> query = new GenericHistoricalCacheQueryWithFuture<V>(internalMethods);
        query.copyQuerySettings(this);
        query.setNextEntryWalkState(highestAllowedKeySnapshot, 0, null);
        return query;
    }

}
