package de.invesdwin.util.lang.string;

import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import javax.annotation.concurrent.ThreadSafe;

import de.invesdwin.util.collections.factory.ILockCollectionFactory;

@ThreadSafe
public class UniqueNameGenerator {

    public static final String SEPARATOR = "_";
    private final Map<String, AtomicLong> name_sequencenumber = ILockCollectionFactory.getInstance(true)
            .newConcurrentMap(ILockCollectionFactory.DEFAULT_INITIAL_SIZE, ILockCollectionFactory.DEFAULT_LOAD_FACTOR,
                    ILockCollectionFactory.DEFAULT_CONCURRENCY_LEVEL);

    /**
     * Generates IDs in the schema of [Name]_[SequenceNumber].
     */
    public String get(final String name) {
        final long nextSequenceNumber = nextSequenceNumber(name);
        if (nextSequenceNumber == 1) {
            return name;
        } else {
            return addSuffix(name, wrapSequenceNumber(nextSequenceNumber - 1));
        }
    }

    protected String addSuffix(final String name, final String suffix) {
        return Strings.addSuffixToFileName(name, suffix);
    }

    protected String wrapSequenceNumber(final long sequenceNumber) {
        return SEPARATOR + sequenceNumber;
    }

    private AtomicLong getOrCreateSequencenumber(final String name) {
        final AtomicLong existing = name_sequencenumber.get(name);
        if (existing != null) {
            return existing;
        }
        final AtomicLong created = new AtomicLong(getInitialValue());
        final AtomicLong old = name_sequencenumber.putIfAbsent(name, created);
        return old != null ? old : created;
    }

    public long nextSequenceNumber(final String name) {
        final AtomicLong sequenceNumber = getOrCreateSequencenumber(name);
        final long resetAtValue = getResetAtValue();
        while (true) {
            final long current = sequenceNumber.get();
            long next = current + 1;
            if (next == resetAtValue) {
                next = getInitialValue() + 1;
            }
            if (sequenceNumber.compareAndSet(current, next)) {
                return next;
            }
        }
    }

    /**
     * Initialize with 1 to skip the first value without a number
     */
    protected long getInitialValue() {
        return 0;
    }

    protected long getResetAtValue() {
        return Long.MAX_VALUE;
    }

    public boolean revertSequenceNumber(final String name, final int lastSequenceNumer) {
        final AtomicLong sequenceNumber = getOrCreateSequencenumber(name);
        if (sequenceNumber.get() == lastSequenceNumer) {
            sequenceNumber.decrementAndGet();
            return true;
        } else {
            return false;
        }
    }

}
