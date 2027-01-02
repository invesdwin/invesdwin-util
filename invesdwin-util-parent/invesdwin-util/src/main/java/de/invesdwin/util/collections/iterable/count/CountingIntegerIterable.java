package de.invesdwin.util.collections.iterable.count;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.iterable.IIntegerIterable;
import de.invesdwin.util.collections.iterable.IIntegerIterator;
import de.invesdwin.util.lang.string.description.TextDescription;
import de.invesdwin.util.log.ILog;
import de.invesdwin.util.time.duration.Duration;

@NotThreadSafe
public class CountingIntegerIterable implements IIntegerIterable {

    public static final Duration DEFAULT_CHECK_INTERVAL = CountingIntegerIterator.DEFAULT_CHECK_INTERVAL;

    private final ILog log;
    private final TextDescription name;
    private final IIntegerIterable delegate;

    public CountingIntegerIterable(final ILog log, final TextDescription name, final IIntegerIterable delegate) {
        this.log = log;
        this.name = name;
        this.delegate = delegate;
    }

    @Override
    public IIntegerIterator iterator() {
        return new CountingIntegerIterator(log, name, delegate.iterator()) {
            @Override
            protected Duration newCheckInterval() {
                return CountingIntegerIterable.this.newCheckInterval();
            }
        };
    }

    protected Duration newCheckInterval() {
        return DEFAULT_CHECK_INTERVAL;
    }

}
