package de.invesdwin.util.collections.loadingcache.historical.generic;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.time.date.FDate;
import de.invesdwin.util.time.date.FDateBuilder;

//CHECKSTYLE:OFF
@NotThreadSafe
public class AIterableGapHistoricalCacheTest {
    //CHECKSTYLE:ON

    private static final long DAY_MILLIS = 24L * 60L * 60L * 1000L;
    private static final long BASE_MILLIS = FDateBuilder.newDate(2000, 1, 1).millisValue();

    @Test
    public void sequentialAndRepeatedLookupsReuseOneSnapshotScanAndKeepParity() {
        final List<TimedEntry> entries = timeline(10);
        final Fixture fixture = new Fixture(entries, 4096);
        Assertions.assertThat(fixture.delegateCreateCalls()).isZero();
        Assertions.assertThat(fixture.delegateIteratorCalls()).isZero();

        Assertions.assertThat(entryId(fixture.latest(day(5)))).isEqualTo(4);
        Assertions.assertThat(entryId(fixture.latest(day(5)))).isEqualTo(4);
        Assertions.assertThat(entryId(fixture.latest(day(0)))).isEqualTo(0);
        Assertions.assertThat(entryId(fixture.latest(day(9)))).isEqualTo(8);
        Assertions.assertThat(entryId(fixture.latest(day(20)))).isEqualTo(9);
        Assertions.assertThat(fixture.nextKey(day(1))).isEqualTo(day(2));
        Assertions.assertThat(fixture.nextKey(day(2))).isEqualTo(day(3));
        Assertions.assertThat(fixture.nextKey(day(9))).isEqualTo(day(9));
        Assertions.assertThat(fixture.nextKey(day(20))).isEqualTo(day(20));
        Assertions.assertThat(fixture.delegateCreateCalls()).isEqualTo(1);
        Assertions.assertThat(fixture.delegateIteratorCalls()).isEqualTo(1);
    }

    @Test
    public void emptyDelegateKeepsNullLatestAndReturnsKeyForMissingNext() {
        final Fixture fixture = new Fixture(new ArrayList<TimedEntry>(), 4096);
        Assertions.assertThat(fixture.latest(day(5))).isNull();
        Assertions.assertThat(fixture.nextKey(day(5))).isEqualTo(day(5));
        Assertions.assertThat(fixture.latest(null)).isNull();
        Assertions.assertThat(fixture.nextKey(null)).isNull();
        Assertions.assertThat(fixture.delegateCreateCalls()).isEqualTo(1);
    }

    @Test
    public void nullDelegateElementPreservesScanFailure() {
        final List<TimedEntry> entries = new ArrayList<>();
        entries.add(null);
        entries.add(new TimedEntry(day(1), 7));
        final Fixture fixture = new Fixture(entries, 4096);
        try {
            fixture.latest(day(5));
            Assertions.fail("null delegate element should raise the iterator failure");
        } catch (final NullPointerException e) {
            Assertions.assertThat(e.getMessage()).contains("delegate.next() returned null");
        }
        Assertions.assertThat(fixture.delegateIteratorCalls()).isEqualTo(1);
        try {
            fixture.latest(day(5));
            Assertions.fail("null delegate element should keep raising the iterator failure");
        } catch (final NullPointerException e) {
            Assertions.assertThat(e.getMessage()).contains("delegate.next() returned null");
        }
        try {
            fixture.nextKey(day(0));
            Assertions.fail("next-key lookup should raise the same iterator failure");
        } catch (final NullPointerException e) {
            Assertions.assertThat(e.getMessage()).contains("delegate.next() returned null");
        }
        Assertions.assertThat(fixture.delegateIteratorCalls()).isEqualTo(3);
    }

    @Test
    public void unsortedDelegateFallsBackToScanSemantics() {
        final List<TimedEntry> entries = new ArrayList<>();
        entries.add(new TimedEntry(day(0), 0));
        entries.add(new TimedEntry(day(2), 2));
        entries.add(new TimedEntry(day(1), 1));
        final Fixture fixture = new Fixture(entries, 4096);
        Assertions.assertThat(entryId(fixture.latest(day(3)))).isEqualTo(1);
        Assertions.assertThat(fixture.nextKey(day(0))).isEqualTo(day(2));
        Assertions.assertThat(fixture.delegateIteratorCalls()).isEqualTo(3);
        Assertions.assertThat(entryId(fixture.latest(day(3)))).isEqualTo(1);
        Assertions.assertThat(fixture.delegateIteratorCalls()).isEqualTo(4);
    }

    @Test
    public void duplicateDelegateFallsBackToScanSemantics() {
        final List<TimedEntry> entries = new ArrayList<>();
        entries.add(new TimedEntry(day(1), 10));
        entries.add(new TimedEntry(day(1), 11));
        entries.add(new TimedEntry(day(3), 12));
        final Fixture fixture = new Fixture(entries, 4096);
        Assertions.assertThat(entryId(fixture.latest(day(1)))).isEqualTo(10);
        Assertions.assertThat(fixture.nextKey(day(1))).isEqualTo(day(3));
        Assertions.assertThat(entryId(fixture.latest(day(2)))).isEqualTo(11);
        Assertions.assertThat(fixture.delegateIteratorCalls()).isEqualTo(4);
    }

    @Test
    public void boundExceededAndDisabledSnapshotFallBackToScans() {
        final Fixture exceeded = new Fixture(timeline(5), 3);
        Assertions.assertThat(entryId(exceeded.latest(day(4)))).isEqualTo(3);
        Assertions.assertThat(exceeded.delegateIteratorCalls()).isEqualTo(2);
        Assertions.assertThat(entryId(exceeded.latest(day(4)))).isEqualTo(3);
        Assertions.assertThat(exceeded.delegateIteratorCalls()).isEqualTo(3);

        final Fixture disabled = new Fixture(timeline(3), 0);
        Assertions.assertThat(entryId(disabled.latest(day(2)))).isEqualTo(1);
        Assertions.assertThat(disabled.delegateIteratorCalls()).isEqualTo(1);
        Assertions.assertThat(entryId(disabled.latest(day(2)))).isEqualTo(1);
        Assertions.assertThat(disabled.delegateIteratorCalls()).isEqualTo(2);
    }

    private static int entryId(final TimedEntry entry) {
        return entry.id;
    }

    private static List<TimedEntry> timeline(final int size) {
        final List<TimedEntry> entries = new ArrayList<>(size);
        for (int day = 0; day < size; day++) {
            entries.add(new TimedEntry(day(day), day));
        }
        return entries;
    }

    private static FDate day(final int day) {
        return new FDate(BASE_MILLIS + day * DAY_MILLIS, 0);
    }

    private static final class TimedEntry {
        private final FDate key;
        private final int id;

        TimedEntry(final FDate key, final int id) {
            this.key = key;
            this.id = id;
        }
    }

    private static final class CountingIterable implements Iterable<TimedEntry> {
        private final List<TimedEntry> entries;
        private final Fixture fixture;

        CountingIterable(final List<TimedEntry> entries, final Fixture fixture) {
            this.entries = entries;
            this.fixture = fixture;
        }

        @Override
        public Iterator<TimedEntry> iterator() {
            fixture.delegateIteratorCalls++;
            return entries.iterator();
        }
    }

    private static final class Fixture extends AIterableGenericGapHistoricalCache<TimedEntry> {
        private final List<TimedEntry> entries;
        private final int snapshotMaximumSize;
        private int delegateCreateCalls;
        private int delegateIteratorCalls;

        Fixture(final List<TimedEntry> entries, final int snapshotMaximumSize) {
            this.entries = entries;
            this.snapshotMaximumSize = snapshotMaximumSize;
        }

        TimedEntry latest(final FDate key) {
            return readLatestValueFor(key);
        }

        FDate nextKey(final FDate key) {
            return innerCalculateNextKey(key);
        }

        int delegateCreateCalls() {
            return delegateCreateCalls;
        }

        int delegateIteratorCalls() {
            return delegateIteratorCalls;
        }

        @Override
        protected int getDelegateSnapshotMaximumSize() {
            return snapshotMaximumSize;
        }

        @Override
        protected Iterable<TimedEntry> createDelegate() {
            delegateCreateCalls++;
            return new CountingIterable(entries, this);
        }

        @Override
        protected FDate innerExtractKey(final TimedEntry value) {
            return value.key;
        }
    }
}
