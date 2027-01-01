package de.invesdwin.util.collections.loadingcache.historical.generic.query.internal;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.Arrays;
import de.invesdwin.util.collections.Collections;
import de.invesdwin.util.collections.delegate.ADelegateList;
import de.invesdwin.util.collections.list.Lists;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;

/**
 * A very fast duplicate key filtering list implementation that is designed to be only used by GenericHistoricalCacheQuery. It
 * only works correctly when addAll is used with a List that has a descending order.
 */
@NotThreadSafe
public class FilterDuplicateKeysList<V> extends ADelegateList<IGenericHistoricalEntry<V>> {
    private final int initialCapacity;
    private IGenericHistoricalEntry<V> minEntry;
    private IGenericHistoricalEntry<V> maxEntry;

    public FilterDuplicateKeysList(final int initialCapacity) {
        this.initialCapacity = initialCapacity;
    }

    @Override
    protected List<IGenericHistoricalEntry<V>> newDelegate() {
        return new ArrayList<IGenericHistoricalEntry<V>>(initialCapacity);
    }

    @Override
    public List<IGenericHistoricalEntry<V>> getDelegate() {
        return super.getDelegate();
    }

    public IGenericHistoricalEntry<V> getMinEntry() {
        return minEntry;
    }

    public IGenericHistoricalEntry<V> getMaxEntry() {
        return maxEntry;
    }

    @Override
    protected List<IGenericHistoricalEntry<V>> filterAllowedElements(final Collection<? extends IGenericHistoricalEntry<V>> c) {
        if (c.isEmpty()) {
            return Collections.emptyList();
        }
        final List<IGenericHistoricalEntry<V>> cList = Lists.toList(c);
        final int highestIndexFirst = 0;
        final IGenericHistoricalEntry<V> highestEntryFirst = cList.get(highestIndexFirst);
        final int lowestIndexLast = cList.size() - 1;
        final IGenericHistoricalEntry<V> lowestEntryLast = cList.get(lowestIndexLast);
        if (highestEntryFirst.getKey().isBeforeNotNullSafe(lowestEntryLast.getKey())) {
            return filterAllowedElementsReverse(cList);
        } else if (highestEntryFirst.getKey().equalsNotNullSafe(lowestEntryLast.getKey())) {
            final IGenericHistoricalEntry<V> onlyEntry = cList.get(0);
            if (isAddAllowed(onlyEntry)) {
                final List<IGenericHistoricalEntry<V>> onlyEntryList = Arrays.asList(onlyEntry);
                return onlyEntryList;
            } else {
                return Collections.emptyList();
            }
        }

        final Integer minIndex = determineMinIndex(cList, lowestEntryLast, highestIndexFirst, lowestIndexLast);
        if (minIndex == null) {
            return Collections.emptyList();
        }

        final Integer maxIndex = determineMaxIndex(cList, highestEntryFirst, highestIndexFirst, lowestIndexLast);
        if (maxIndex == null) {
            return Collections.emptyList();
        }
        return cList.subList(maxIndex, minIndex + 1);
    }

    private List<IGenericHistoricalEntry<V>> filterAllowedElementsReverse(final List<IGenericHistoricalEntry<V>> cList) {
        final int highestIndexLast = cList.size() - 1;
        final IGenericHistoricalEntry<V> highestEntryLast = cList.get(highestIndexLast);
        final int lowestIndexFirst = 0;
        final IGenericHistoricalEntry<V> lowestEntryFirst = cList.get(lowestIndexFirst);
        if (highestEntryLast.getKey().isBeforeOrEqualToNotNullSafe(lowestEntryFirst.getKey())) {
            throw new IllegalArgumentException("Expecting ascending order: first[" + lowestEntryFirst.getKey()
                    + "] < last[" + highestEntryLast.getKey() + "]");
        }

        final Integer minIndex = determineMinIndexReverse(cList, lowestEntryFirst, highestIndexLast, lowestIndexFirst);
        if (minIndex == null) {
            return Collections.emptyList();
        }

        final Integer maxIndex = determineMaxIndexReverse(cList, highestEntryLast, highestIndexLast, lowestIndexFirst);
        if (maxIndex == null) {
            return Collections.emptyList();
        }
        return cList.subList(minIndex, maxIndex + 1);
    }

    private Integer determineMaxIndex(final List<IGenericHistoricalEntry<V>> cList,
            final IGenericHistoricalEntry<V> highestEntryFirst, final int highestIndexFirst, final int lowestIndexLast) {
        final boolean newMaxEntry;
        Integer maxIndex = null;
        if (maxEntry == null || maxEntry.getKey().isBeforeNotNullSafe(highestEntryFirst.getKey())) {
            maxEntry = highestEntryFirst;
            maxIndex = highestIndexFirst;
            newMaxEntry = true;
        } else {
            newMaxEntry = false;
        }
        //from 0 until cList.size()-1
        for (int i = highestIndexFirst; i < lowestIndexLast; i++) {
            final IGenericHistoricalEntry<V> curEntry = cList.get(i);
            if (maxEntry.getKey().isAfterNotNullSafe(curEntry.getKey())) {
                maxIndex = i;
                if (newMaxEntry) {
                    maxIndex--;
                }
                break;
            }
        }
        return maxIndex;
    }

    private Integer determineMaxIndexReverse(final List<IGenericHistoricalEntry<V>> cList,
            final IGenericHistoricalEntry<V> highestEntryLast, final int highestIndexLast, final int lowestIndexFirst) {
        final boolean newMaxEntry;
        Integer maxIndex = null;
        if (maxEntry == null || maxEntry.getKey().isBeforeNotNullSafe(highestEntryLast.getKey())) {
            maxEntry = highestEntryLast;
            maxIndex = highestIndexLast;
            newMaxEntry = true;
        } else {
            newMaxEntry = false;
        }
        //from cList.size()-1 until 0
        //from lowstIndexLast until highestIndexFirst
        for (int i = highestIndexLast; i >= lowestIndexFirst; i--) {
            final IGenericHistoricalEntry<V> curEntry = cList.get(i);
            if (maxEntry.getKey().isAfterNotNullSafe(curEntry.getKey())) {
                maxIndex = i;
                if (newMaxEntry) {
                    maxIndex++;
                }
                break;
            }
        }
        return maxIndex;
    }

    private Integer determineMinIndex(final List<IGenericHistoricalEntry<V>> cList, final IGenericHistoricalEntry<V> lowestEntryLast,
            final int highestIndexFirst, final int lowestIndexLast) {
        final boolean newMinEntry;
        Integer minIndex = null;
        if (minEntry == null || minEntry.getKey().isAfterNotNullSafe(lowestEntryLast.getKey())) {
            minEntry = lowestEntryLast;
            minIndex = lowestIndexLast;
            newMinEntry = true;
        } else {
            newMinEntry = false;
        }
        //from cList.size()-1 until 0
        //from lowstIndexLast until highestIndexFirst
        for (int i = lowestIndexLast; i >= highestIndexFirst; i--) {
            final IGenericHistoricalEntry<V> curEntry = cList.get(i);
            if (minEntry.getKey().isBeforeNotNullSafe(curEntry.getKey())) {
                minIndex = i;
                if (newMinEntry) {
                    minIndex++;
                }
                break;
            }
        }
        return minIndex;
    }

    private Integer determineMinIndexReverse(final List<IGenericHistoricalEntry<V>> cList,
            final IGenericHistoricalEntry<V> lowestEntryLast, final int highestIndexFirst, final int lowestIndexLast) {
        final boolean newMinEntry;
        Integer minIndex = null;
        if (minEntry == null || minEntry.getKey().isAfterNotNullSafe(lowestEntryLast.getKey())) {
            minEntry = lowestEntryLast;
            minIndex = lowestIndexLast;
            newMinEntry = true;
        } else {
            newMinEntry = false;
        }

        //from 0 until cList.size()-1
        for (int i = lowestIndexLast; i < highestIndexFirst; i++) {
            final IGenericHistoricalEntry<V> curEntry = cList.get(i);
            if (minEntry.getKey().isBeforeNotNullSafe(curEntry.getKey())) {
                minIndex = i;
                if (newMinEntry) {
                    minIndex--;
                }
                break;
            }
        }
        return minIndex;
    }

    @Override
    protected boolean isSetAllowed(final int index, final IGenericHistoricalEntry<V> e) {
        //we need to support reversal, thus allowing set in all cases
        return true;
    }

    @Override
    public boolean isAddAllowed(final IGenericHistoricalEntry<V> e) {
        if (minEntry == null) {
            minEntry = e;
            maxEntry = e;
            return true;
        } else {
            if (e.getKey().equalsNotNullSafe(minEntry.getKey()) || e.getKey().equalsNotNullSafe(maxEntry.getKey())) {
                return false;
            } else {
                if (e.getKey().isBeforeNotNullSafe(minEntry.getKey())) {
                    minEntry = e;
                } else if (e.getKey().isAfterNotNullSafe(maxEntry.getKey())) {
                    maxEntry = e;
                }
                return true;
            }
        }
    }

}