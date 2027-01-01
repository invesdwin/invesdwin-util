package de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core;

import java.util.List;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.Collections;
import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.iterable.WrapperCloseableIterable;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.DisabledGenericHistoricalCacheQueryElementFilter;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.IGenericHistoricalCacheQueryElementFilter;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.GenericHistoricalCacheAssertValue;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.GenericHistoricalCacheQuery;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.IGenericHistoricalCacheInternalMethods;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core.impl.GetNextEntryQueryLoop;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core.impl.GetPreviousEntryQueryLoop;
import de.invesdwin.util.math.expression.lambda.IEvaluateGenericFDate;
import de.invesdwin.util.time.date.FDate;

@Immutable
public class DefaultGenericHistoricalCacheQueryCore<V> implements IGenericHistoricalCacheQueryCore<V> {

    private final IGenericHistoricalCacheInternalMethods<V> parent;

    public DefaultGenericHistoricalCacheQueryCore(final IGenericHistoricalCacheInternalMethods<V> parent) {
        this.parent = parent;
    }

    @Override
    public IGenericHistoricalCacheInternalMethods<V> getParent() {
        return parent;
    }

    @Override
    public final IGenericHistoricalEntry<V> getEntry(final IGenericHistoricalCacheQueryInternalMethods<V> query, final FDate key,
            final GenericHistoricalCacheAssertValue assertValue) {
        IGenericHistoricalEntry<V> entry = parent.getValuesMap().get(key);
        if (entry != null) {
            final IGenericHistoricalCacheQueryElementFilter<V> elementFilter = query.getElementFilter();
            if (elementFilter != null && !(elementFilter instanceof DisabledGenericHistoricalCacheQueryElementFilter)) {
                FDate entryKey = entry.getKey();
                while (!elementFilter.isValid(entryKey, entry.getValue())) {
                    entry = null;
                    //try earlier dates to find a valid element
                    final FDate previousKey = parent.calculatePreviousKey(entryKey);
                    final IGenericHistoricalEntry<V> previousEntry = parent.getValuesMap().get(previousKey);
                    if (previousEntry == null) {
                        break;
                    }
                    if (previousEntry.getKey().equals(entryKey)) {
                        break;
                    }
                    entry = previousEntry;
                    entryKey = previousEntry.getKey();
                }
            }
        }
        return assertValue.assertValue(parent, key, entry);
    }

    @Override
    public final V getValue(final IGenericHistoricalCacheQueryInternalMethods<V> query, final FDate key,
            final GenericHistoricalCacheAssertValue assertValue) {
        if (key == null) {
            return null;
        }
        return IGenericHistoricalEntry.unwrapEntryValue(getEntry(query, key, assertValue));
    }

    @Override
    public IGenericHistoricalEntry<V> getPreviousEntry(final IGenericHistoricalCacheQueryInternalMethods<V> query, final FDate key,
            final int shiftBackUnits) {
        final GetPreviousEntryQueryLoop<V> loop = new GetPreviousEntryQueryLoop<V>(this, query, key, shiftBackUnits);
        //CHECKSTYLE:OFF
        while (!loop.iterationFinished()) {
            //noop
        }
        //CHECKSTYLE:ON
        return loop.getResult();
    }

    /**
     * Skips null values for keys.
     * 
     * Fills the list with values from the past.
     */
    @Override
    public ICloseableIterable<IGenericHistoricalEntry<V>> getPreviousEntries(
            final IGenericHistoricalCacheQueryInternalMethods<V> query, final FDate key, final int shiftBackUnits) {
        //This has to work with lists internally to support FilterDuplicateKeys option
        final List<IGenericHistoricalEntry<V>> trailing = newEntriesList(shiftBackUnits);
        //With 10 units this iterates from 9 to 0
        //to go from past to future so that queries get minimized
        //only on the first call we risk multiple queries
        final GetPreviousEntryQueryLoop<V> loop = new GetPreviousEntryQueryLoop<V>(this, query, key, shiftBackUnits);
        for (int unitsBack = shiftBackUnits - 1; unitsBack >= 0 && !loop.iterationFinished(); unitsBack--) {
            final IGenericHistoricalEntry<V> value = loop.getResult();
            if (value != null) {
                if (!trailing.add(value)) {
                    break;
                }
            } else {
                break;
            }
        }
        Collections.reverse(trailing);
        return WrapperCloseableIterable.maybeWrap(trailing);
    }

    @Override
    public ICloseableIterable<IGenericHistoricalEntry<V>> getNextEntries(final IGenericHistoricalCacheQueryInternalMethods<V> query,
            final FDate key, final int shiftForwardUnits) {
        //This has to work with lists internally to support FilterDuplicateKeys option
        final List<IGenericHistoricalEntry<V>> trailing = newEntriesList(shiftForwardUnits);
        //With 10 units this iterates from 9 to 0
        //to go from past to future so that queries get minimized
        //only on the first call we risk multiple queries
        final GetNextEntryQueryLoop<V> loop = new GetNextEntryQueryLoop<V>(this, query, key, shiftForwardUnits);
        for (int unitsBack = shiftForwardUnits - 1; unitsBack >= 0 && !loop.iterationFinished(); unitsBack--) {
            final IGenericHistoricalEntry<V> value = loop.getResult();
            if (value != null) {
                if (!trailing.add(value)) {
                    break;
                }
            } else {
                break;
            }
        }
        return WrapperCloseableIterable.maybeWrap(trailing);
    }

    @Override
    public IGenericHistoricalEntry<V> getNextEntry(final IGenericHistoricalCacheQueryInternalMethods<V> query, final FDate key,
            final int shiftForwardUnits) {
        final GetNextEntryQueryLoop<V> loop = new GetNextEntryQueryLoop<V>(this, query, key, shiftForwardUnits);
        //CHECKSTYLE:OFF
        while (!loop.iterationFinished()) {
            //noop
        }
        //CHECKSTYLE:ON
        return loop.getResult();
    }

    @Override
    public void clear() {
        //noop since not caching anything
    }

    @Override
    public void increaseMaximumSize(final int maximumSize) {
        //noop since not caching anything
    }

    @Override
    public IGenericHistoricalEntry<V> computeEntry(final GenericHistoricalCacheQuery<V> query, final FDate key,
            final GenericHistoricalCacheAssertValue assertValue) {
        final IEvaluateGenericFDate<IGenericHistoricalEntry<V>> computeEntryF = parent.newComputeEntry();
        IGenericHistoricalEntry<V> entry = computeEntryF.evaluateGeneric(key);
        if (entry != null) {
            final IGenericHistoricalCacheQueryElementFilter<V> elementFilter = query.getElementFilter();
            if (elementFilter != null && !(elementFilter instanceof DisabledGenericHistoricalCacheQueryElementFilter)) {
                FDate entryKey = entry.getKey();
                while (!elementFilter.isValid(entryKey, entry.getValue())) {
                    entry = null;
                    //try earlier dates to find a valid element
                    final FDate previousKey = parent.calculatePreviousKey(entryKey);
                    final IGenericHistoricalEntry<V> previousEntry = computeEntryF.evaluateGeneric(previousKey);
                    if (previousEntry == null) {
                        break;
                    }
                    if (previousEntry.getKey().equals(entryKey)) {
                        break;
                    }
                    entry = previousEntry;
                    entryKey = previousEntry.getKey();
                }
            }
        }
        return assertValue.assertValue(parent, key, entry);
    }

    @Override
    public void putPrevious(final FDate previousKey, final V value, final FDate valueKey) {
        //ignore
    }

    @Override
    public void putPreviousKey(final FDate previousKey, final FDate valueKey) {
        //ignore
    }

}
