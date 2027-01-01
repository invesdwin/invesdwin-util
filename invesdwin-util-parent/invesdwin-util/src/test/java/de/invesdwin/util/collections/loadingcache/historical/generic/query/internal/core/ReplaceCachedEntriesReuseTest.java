package de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.core;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.loadingcache.historical.generic.AGenericGapHistoricalCache;
import de.invesdwin.util.collections.loadingcache.historical.generic.IGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.ImmutableGenericHistoricalEntry;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.index.IndexedFDate;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.index.QueryCoreIndex;
import de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.IGenericHistoricalCacheInternalMethods;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDateBuilder;

//CHECKSTYLE:OFF
@NotThreadSafe
public class ReplaceCachedEntriesReuseTest {
    //CHECKSTYLE:ON

    private static final long DAY_MILLIS = 24L * 60L * 60L * 1000L;
    private static final long BASE_MILLIS = FDateBuilder.newDate(2000, 1, 1).millisValue();

    @Test
    public void repeatedFillReusesImmutableWrapperWithOwnedIndexedKey() {
        final ReuseFixture fixture = new ReuseFixture();
        final CachedGenericHistoricalCacheQueryCore<FDate> otherCore = new CachedGenericHistoricalCacheQueryCore<FDate>(
                fixture.internalMethods());
        final ReuseCore reuseCore = fixture.core();
        final IndexedFDate ownedKey = new IndexedFDate(day(2));
        ownedKey.putQueryCoreIndex(otherCore, 42, 7);
        final IGenericHistoricalEntry<FDate> immutableEntry = ImmutableGenericHistoricalEntry.of(ownedKey, day(2));

        final List<IGenericHistoricalEntry<FDate>> firstTrailing = new ArrayList<>();
        firstTrailing.add(immutableEntry);
        reuseCore.replace(day(2), firstTrailing);
        Assertions.assertThat(reuseCore.cachedPreviousEntries).hasSize(1);
        Assertions.assertThat(reuseCore.cachedPreviousEntries.get(0)).isSameAs(immutableEntry);
        Assertions.assertThat(firstTrailing.get(0)).isSameAs(immutableEntry);
        final int firstModCount = reuseCore.cachedPreviousEntries_modCount;
        final QueryCoreIndex firstSlot = ownedKey.getQueryCoreIndex(reuseCore);
        Assertions.assertThat(firstSlot).isNotNull();
        Assertions.assertThat(firstSlot.getModCount()).isEqualTo(firstModCount);
        Assertions.assertThat(firstSlot.getIndex()).isZero();
        assertOtherSlotPreserved(ownedKey, otherCore);

        final List<IGenericHistoricalEntry<FDate>> secondTrailing = new ArrayList<>();
        secondTrailing.add(immutableEntry);
        reuseCore.replace(day(2), secondTrailing);
        Assertions.assertThat(reuseCore.cachedPreviousEntries.get(0)).isSameAs(immutableEntry);
        Assertions.assertThat(reuseCore.cachedPreviousEntries_modCount).isGreaterThan(firstModCount);
        final QueryCoreIndex secondSlot = ownedKey.getQueryCoreIndex(reuseCore);
        Assertions.assertThat(secondSlot).isNotNull();
        Assertions.assertThat(secondSlot.getModCount()).isEqualTo(reuseCore.cachedPreviousEntries_modCount);
        Assertions.assertThat(secondSlot.getIndex()).isZero();
        assertOtherSlotPreserved(ownedKey, otherCore);
    }

    @Test
    public void thirdDistinctCoreOverwritesTheOlderRoundRobinSlot() {
        final ReuseFixture fixture = new ReuseFixture();
        final CachedGenericHistoricalCacheQueryCore<FDate> coreA = new CachedGenericHistoricalCacheQueryCore<FDate>(
                fixture.internalMethods());
        final CachedGenericHistoricalCacheQueryCore<FDate> coreB = new CachedGenericHistoricalCacheQueryCore<FDate>(
                fixture.internalMethods());
        final CachedGenericHistoricalCacheQueryCore<FDate> coreC = new CachedGenericHistoricalCacheQueryCore<FDate>(
                fixture.internalMethods());
        final IndexedFDate ownedKey = new IndexedFDate(day(2));

        ownedKey.putQueryCoreIndex(coreA, 10, 1);
        ownedKey.putQueryCoreIndex(coreB, 20, 2);
        Assertions.assertThat(ownedKey.getQueryCoreIndex(coreA)).isNotNull();
        Assertions.assertThat(ownedKey.getQueryCoreIndex(coreB)).isNotNull();

        ownedKey.putQueryCoreIndex(coreC, 30, 3);
        Assertions.assertThat(ownedKey.getQueryCoreIndex(coreA))
                .as("the third distinct core evicts the older round-robin slot")
                .isNull();
        Assertions.assertThat(ownedKey.getQueryCoreIndex(coreB)).isNotNull();
        Assertions.assertThat(ownedKey.getQueryCoreIndex(coreC)).isNotNull();
    }

    @Test
    public void rawKeyEntryIsStillWrappedAndAttachesIndexedExtension() {
        final ReuseFixture fixture = new ReuseFixture();
        final ReuseCore reuseCore = fixture.core();
        final FDate rawKey = day(4);
        final IGenericHistoricalEntry<FDate> rawEntry = ImmutableGenericHistoricalEntry.of(rawKey, day(4));
        final List<IGenericHistoricalEntry<FDate>> trailing = new ArrayList<>();
        trailing.add(rawEntry);

        reuseCore.replace(day(4), trailing);
        final IGenericHistoricalEntry<FDate> cached = reuseCore.cachedPreviousEntries.get(0);
        Assertions.assertThat(cached).isNotSameAs(rawEntry);
        Assertions.assertThat(cached.getKey()).isInstanceOf(IndexedFDate.class);
        Assertions.assertThat(IndexedFDate.maybeUnwrap(rawKey)).isSameAs(cached.getKey());
        Assertions.assertThat(trailing.get(0)).isSameAs(cached);
    }

    private static void assertOtherSlotPreserved(final IndexedFDate ownedKey,
            final CachedGenericHistoricalCacheQueryCore<FDate> otherCore) {
        final QueryCoreIndex otherSlot = ownedKey.getQueryCoreIndex(otherCore);
        Assertions.assertThat(otherSlot).isNotNull();
        Assertions.assertThat(otherSlot.getModCount()).isEqualTo(42);
        Assertions.assertThat(otherSlot.getIndex()).isEqualTo(7);
    }

    private static FDate day(final int day) {
        return new FDate(BASE_MILLIS + day * DAY_MILLIS, 0);
    }

    private static class ReuseFixture extends AGenericGapHistoricalCache<FDate> {
        private ReuseCore core;

        ReuseFixture() {
        }

        @Override
        protected IGenericHistoricalCacheQueryCore<FDate> newQueryCore() {
            final ReuseCore newCore = new ReuseCore(internalMethods);
            this.core = newCore;
            return newCore;
        }

        IGenericHistoricalCacheInternalMethods<FDate> internalMethods() {
            return internalMethods;
        }

        ReuseCore core() {
            return core;
        }

        @Override
        protected Iterable<FDate> readAllValuesAscendingFrom(final FDate key) {
            return new ArrayList<>();
        }

        @Override
        protected FDate readLatestValueFor(final FDate key) {
            return key;
        }

        @Override
        protected FDate innerExtractKey(final FDate value) {
            return value;
        }

        @Override
        protected FDate innerCalculatePreviousKey(final FDate key) {
            return key.addDays(-1);
        }

        @Override
        protected FDate innerCalculateNextKey(final FDate key) {
            return key.addDays(1);
        }
    }

    private static final class ReuseCore extends CachedGenericHistoricalCacheQueryCore<FDate> {
        ReuseCore(final IGenericHistoricalCacheInternalMethods<FDate> parent) {
            super(parent);
        }

        IndexedFDate replace(final FDate key, final List<IGenericHistoricalEntry<FDate>> trailing) {
            return super.replaceCachedEntries(key, trailing);
        }
    }
}
