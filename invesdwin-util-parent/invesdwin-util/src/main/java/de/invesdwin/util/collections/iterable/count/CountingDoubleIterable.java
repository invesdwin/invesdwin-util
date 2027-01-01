package de.invesdwin.util.collections.iterable.count;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.iterable.IDoubleIterable;
import de.invesdwin.util.collections.iterable.IDoubleIterator;
import de.invesdwin.util.lang.string.description.TextDescription;
import de.invesdwin.util.log.ILog;
import de.invesdwin.util.time.duration.Duration;

@NotThreadSafe
public class CountingDoubleIterable implements IDoubleIterable {

    public static final Duration DEFAULT_CHECK_INTERVAL = CountingDoubleIterator.DEFAULT_CHECK_INTERVAL;

    private final ILog log;
    private final TextDescription name;
    private final IDoubleIterable delegate;

    public CountingDoubleIterable(final ILog log, final TextDescription name, final IDoubleIterable delegate) {
        this.log = log;
        this.name = name;
        this.delegate = delegate;
    }

    @Override
    public IDoubleIterator iterator() {
        return new CountingDoubleIterator(log, name, delegate.iterator()) {
            @Override
            protected Duration newCheckInterval() {
                return CountingDoubleIterable.this.newCheckInterval();
            }
        };
    }

    protected Duration newCheckInterval() {
        return DEFAULT_CHECK_INTERVAL;
    }

}
