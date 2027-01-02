package de.invesdwin.util.collections.iterable.count.progress;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.iterable.IIntegerIterable;
import de.invesdwin.util.collections.iterable.IIntegerIterator;
import de.invesdwin.util.lang.string.description.TextDescription;
import de.invesdwin.util.log.ILog;
import de.invesdwin.util.time.duration.Duration;

@NotThreadSafe
public class ProgressCountingIntegerIterable implements IIntegerIterable {

    public static final Duration DEFAULT_CHECK_INTERVAL = ProgressCountingIntegerIterator.DEFAULT_CHECK_INTERVAL;

    private final ILog log;
    private final TextDescription name;
    private final IIntegerIterable delegate;
    private final long size;

    public ProgressCountingIntegerIterable(final ILog log, final TextDescription name, final IIntegerIterable delegate,
            final long size) {
        this.log = log;
        this.name = name;
        this.delegate = delegate;
        this.size = size;
    }

    @Override
    public IIntegerIterator iterator() {
        return new ProgressCountingIntegerIterator(log, name, delegate.iterator(), size) {
            @Override
            protected Duration newCheckInterval() {
                return ProgressCountingIntegerIterable.this.newCheckInterval();
            }
        };
    }

    protected Duration newCheckInterval() {
        return DEFAULT_CHECK_INTERVAL;
    }

}
