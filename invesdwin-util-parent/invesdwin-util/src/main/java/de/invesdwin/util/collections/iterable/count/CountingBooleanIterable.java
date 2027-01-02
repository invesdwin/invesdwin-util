package de.invesdwin.util.collections.iterable.count;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.iterable.IBooleanIterable;
import de.invesdwin.util.collections.iterable.IBooleanIterator;
import de.invesdwin.util.lang.string.description.TextDescription;
import de.invesdwin.util.log.ILog;
import de.invesdwin.util.time.duration.Duration;

@NotThreadSafe
public class CountingBooleanIterable implements IBooleanIterable {

    public static final Duration DEFAULT_CHECK_INTERVAL = CountingBooleanIterator.DEFAULT_CHECK_INTERVAL;

    private final ILog log;
    private final TextDescription name;
    private final IBooleanIterable delegate;

    public CountingBooleanIterable(final ILog log, final TextDescription name, final IBooleanIterable delegate) {
        this.log = log;
        this.name = name;
        this.delegate = delegate;
    }

    @Override
    public IBooleanIterator iterator() {
        return new CountingBooleanIterator(log, name, delegate.iterator()) {
            @Override
            protected Duration newCheckInterval() {
                return CountingBooleanIterable.this.newCheckInterval();
            }
        };
    }

    protected Duration newCheckInterval() {
        return DEFAULT_CHECK_INTERVAL;
    }

}
