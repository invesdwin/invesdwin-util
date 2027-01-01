package de.invesdwin.util.collections.iterable.count.progress;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.iterable.IBooleanIterable;
import de.invesdwin.util.collections.iterable.IBooleanIterator;
import de.invesdwin.util.lang.string.description.TextDescription;
import de.invesdwin.util.log.ILog;
import de.invesdwin.util.time.duration.Duration;

@NotThreadSafe
public class ProgressCountingBooleanIterable implements IBooleanIterable {

    public static final Duration DEFAULT_CHECK_INTERVAL = ProgressCountingBooleanIterator.DEFAULT_CHECK_INTERVAL;

    private final ILog log;
    private final TextDescription name;
    private final IBooleanIterable delegate;
    private final long size;

    public ProgressCountingBooleanIterable(final ILog log, final TextDescription name, final IBooleanIterable delegate,
            final long size) {
        this.log = log;
        this.name = name;
        this.delegate = delegate;
        this.size = size;
    }

    @Override
    public IBooleanIterator iterator() {
        return new ProgressCountingBooleanIterator(log, name, delegate.iterator(), size) {
            @Override
            protected Duration newCheckInterval() {
                return ProgressCountingBooleanIterable.this.newCheckInterval();
            }
        };
    }

    protected Duration newCheckInterval() {
        return DEFAULT_CHECK_INTERVAL;
    }

}
