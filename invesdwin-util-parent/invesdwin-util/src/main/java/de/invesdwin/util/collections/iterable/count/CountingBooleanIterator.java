package de.invesdwin.util.collections.iterable.count;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.iterable.IBooleanIterator;
import de.invesdwin.util.concurrent.loop.LoopInterruptedCheck;
import de.invesdwin.util.lang.string.ProcessedEventsRateString;
import de.invesdwin.util.lang.string.description.TextDescription;
import de.invesdwin.util.log.ILog;
import de.invesdwin.util.time.date.FTimeUnit;
import de.invesdwin.util.time.date.millis.FDateNanos;
import de.invesdwin.util.time.duration.Duration;

@NotThreadSafe
public class CountingBooleanIterator implements IBooleanIterator {

    public static final Duration DEFAULT_CHECK_INTERVAL = CountingCloseableIterator.DEFAULT_CHECK_INTERVAL;

    private final ILog log;
    private final TextDescription name;
    private final IBooleanIterator delegate;

    private final LoopInterruptedCheck loopInterruptedCheck;
    private final long startNanos;
    private boolean logged;
    private long count;

    public CountingBooleanIterator(final ILog log, final TextDescription name, final IBooleanIterator delegate) {
        this.log = log;
        this.name = name;
        this.delegate = delegate;
        this.loopInterruptedCheck = new LoopInterruptedCheck(newCheckInterval());
        this.startNanos = FDateNanos.elapsedNanos();
    }

    protected Duration newCheckInterval() {
        return DEFAULT_CHECK_INTERVAL;
    }

    @Override
    public boolean hasNext() {
        return delegate.hasNext();
    }

    @Override
    public boolean next() {
        final boolean next = delegate.next();
        count++;
        if (log.isInfoEnabled() && loopInterruptedCheck.checkNoInterrupt()) {
            final long elapsedNanos = FDateNanos.elapsedNanos() - startNanos;
            final Duration duration = new Duration(elapsedNanos, FTimeUnit.NANOSECONDS);
            log.info("%s(%s) loading at %s processing %s during %s", CountingBooleanIterator.class.getSimpleName(),
                    name, count, new ProcessedEventsRateString(count, duration), duration);
            logged = true;
        }
        return next;
    }

    @Override
    public void close() {
        delegate.close();
        if (logged) {
            final long elapsedNanos = FDateNanos.elapsedNanos() - startNanos;
            final Duration duration = new Duration(elapsedNanos, FTimeUnit.NANOSECONDS);
            log.info("%s(%s) finished at %s processing %s after %s", CountingBooleanIterator.class.getSimpleName(),
                    name, count, new ProcessedEventsRateString(count, duration), duration);
            logged = false;
        }
    }

    public long getCount() {
        return count;
    }

}
