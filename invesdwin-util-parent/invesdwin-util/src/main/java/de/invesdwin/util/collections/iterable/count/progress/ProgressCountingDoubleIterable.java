package de.invesdwin.util.collections.iterable.count.progress;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.iterable.IDoubleIterable;
import de.invesdwin.util.collections.iterable.IDoubleIterator;
import de.invesdwin.util.lang.string.description.TextDescription;
import de.invesdwin.util.log.ILog;
import de.invesdwin.util.time.duration.Duration;

@NotThreadSafe
public class ProgressCountingDoubleIterable implements IDoubleIterable {

    public static final Duration DEFAULT_CHECK_INTERVAL = ProgressCountingDoubleIterator.DEFAULT_CHECK_INTERVAL;

    private final ILog log;
    private final TextDescription name;
    private final IDoubleIterable delegate;
    private final long size;

    public ProgressCountingDoubleIterable(final ILog log, final TextDescription name, final IDoubleIterable delegate,
            final long size) {
        this.log = log;
        this.name = name;
        this.delegate = delegate;
        this.size = size;
    }

    @Override
    public IDoubleIterator iterator() {
        return new ProgressCountingDoubleIterator(log, name, delegate.iterator(), size) {
            @Override
            protected Duration newCheckInterval() {
                return ProgressCountingDoubleIterable.this.newCheckInterval();
            }
        };
    }

    protected Duration newCheckInterval() {
        return DEFAULT_CHECK_INTERVAL;
    }

}
