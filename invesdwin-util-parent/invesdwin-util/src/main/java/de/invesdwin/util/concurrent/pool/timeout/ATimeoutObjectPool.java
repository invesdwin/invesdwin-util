package de.invesdwin.util.concurrent.pool.timeout;

import java.util.NoSuchElementException;

import javax.annotation.concurrent.ThreadSafe;

import com.google.common.util.concurrent.ListenableScheduledFuture;

import org.slf4j.helpers.Reporter;

import de.invesdwin.util.collections.iterable.ICloseableIterator;
import de.invesdwin.util.collections.iterable.buffer.IBufferingIterator;
import de.invesdwin.util.collections.iterable.buffer.NodeBufferingIterator;
import de.invesdwin.util.concurrent.Executors;
import de.invesdwin.util.concurrent.WrappedScheduledExecutorService;
import de.invesdwin.util.concurrent.pool.AReferenceCountedObjectPool;
import de.invesdwin.util.concurrent.pool.ICloseableObjectPool;
import de.invesdwin.util.concurrent.pool.IObjectPool;
import de.invesdwin.util.time.date.FTimeUnit;
import de.invesdwin.util.time.duration.Duration;

@ThreadSafe
public abstract class ATimeoutObjectPool<E> implements ICloseableObjectPool<E> {

    public static final IObjectPool<WrappedScheduledExecutorService> SCHEDULED_EXECUTOR_POOL = new AReferenceCountedObjectPool<WrappedScheduledExecutorService>() {

        @Override
        public void invalidateObject(final WrappedScheduledExecutorService element) {
            element.shutdownNow();
        }

        @Override
        protected WrappedScheduledExecutorService newObject() {
            //reduce cpu load by using max 1 thread
            return Executors.newScheduledThreadPool(ATimeoutObjectPool.class.getSimpleName() + "_SCHEDULED", 1)
                    .setDynamicThreadName(false);
        }
    };

    protected IBufferingIterator<TimeoutReference<E>> bufferingIterator;
    private final long timeoutMillis;
    private WrappedScheduledExecutorService scheduledExecutor;
    private ListenableScheduledFuture<?> scheduledFuture;

    public ATimeoutObjectPool(final Duration timeout, final Duration checkInverval) {
        this.bufferingIterator = new NodeBufferingIterator<>();
        this.timeoutMillis = timeout.longValue(FTimeUnit.MILLISECONDS);

        this.scheduledExecutor = SCHEDULED_EXECUTOR_POOL.borrowObject();
        this.scheduledFuture = scheduledExecutor.scheduleAtFixedRate(this::checkTimeouts, 0, checkInverval.longValue(),
                checkInverval.getTimeUnit().timeUnitValue());
    }

    protected int getMinimumSize() {
        return 0;
    }

    protected synchronized void checkTimeouts() {
        final int minimumSize = getMinimumSize();
        if (bufferingIterator.size() > minimumSize) {
            final ICloseableIterator<TimeoutReference<E>> iterator = bufferingIterator.iterator();
            try {
                while (true) {
                    final TimeoutReference<E> reference = iterator.next();
                    if (reference.isTimeoutExceeded(timeoutMillis)) {
                        iterator.remove();
                        final E element = reference.get();
                        try {
                            if (element != null) {
                                invalidateObject(element);
                            }
                        } catch (final Throwable t) {
                            //invalidateObject() is a subclass hook, and in this workspace it closes sockets, kills
                            //gateway processes and shuts scripting runtimes - all of which can throw on something that
                            //is already half dead. A ScheduledExecutorService cancels every later run of a repeating
                            //task that throws and nothing reads this future, so one bad object would end the expiry
                            //sweep for the life of the JVM and every later object would sit in the pool untimed.
                            //The object is already out of the buffer, so the pool does not keep the poison.
                            Reporter.error("ATimeoutObjectPool: invalidation of one expired object failed;"
                                    + " the expiry sweep continues", t);
                        } finally {
                            if (element != null) {
                                reference.clear();
                            }
                        }
                        if (bufferingIterator.size() <= minimumSize) {
                            return;
                        }
                    }
                }
            } catch (final NoSuchElementException e) {
                //end reached
            }
        }
    }

    @Override
    public synchronized E borrowObject() {
        try {
            final TimeoutReference<E> reference = bufferingIterator.next();
            if (reference != null) {
                final E element = reference.get();
                if (element == null) {
                    return newObject();
                } else {
                    reference.clear();
                    return element;
                }
            } else {
                return newObject();
            }
        } catch (final NoSuchElementException e) {
            return newObject();
        }
    }

    protected abstract E newObject();

    @Override
    public synchronized void returnObject(final E element) {
        if (element == null) {
            return;
        }
        if (passivateObject(element)) {
            final TimeoutReference<E> reference = TimeoutReferenceObjectPool.<E> getInstance().borrowObject();
            reference.set(element);
            bufferingIterator.add(reference);
        } else {
            invalidateObject(element);
        }
    }

    protected abstract boolean passivateObject(E element);

    @Override
    public synchronized void clear() {
        try {
            while (true) {
                final TimeoutReference<E> reference = bufferingIterator.next();
                final E element = reference.get();
                if (element != null) {
                    invalidateObject(element);
                    reference.clear();
                }
            }
        } catch (final NoSuchElementException e) {
            //end reached
        }
    }

    @Override
    public synchronized int size() {
        return bufferingIterator.size();
    }

    @Override
    public synchronized void close() {
        final ListenableScheduledFuture<?> scheduledFutureCopy = scheduledFuture;
        if (scheduledFutureCopy != null) {
            clear();
            scheduledFutureCopy.cancel(true);
            scheduledFuture = null;
        }
        final WrappedScheduledExecutorService scheduledExecutorCopy = scheduledExecutor;
        if (scheduledExecutorCopy != null) {
            SCHEDULED_EXECUTOR_POOL.returnObject(scheduledExecutorCopy);
            scheduledExecutor = null;
        }
    }

}
