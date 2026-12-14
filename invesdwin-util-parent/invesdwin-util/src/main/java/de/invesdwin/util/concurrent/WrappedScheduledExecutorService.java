package de.invesdwin.util.concurrent;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import javax.annotation.concurrent.ThreadSafe;

import com.google.common.util.concurrent.ListenableScheduledFuture;
import com.google.common.util.concurrent.ListeningExecutorService;
import com.google.common.util.concurrent.ListeningScheduledExecutorService;
import com.google.common.util.concurrent.MoreExecutors;

import de.invesdwin.util.concurrent.future.InterruptingFuture;
import de.invesdwin.util.concurrent.handler.IExecutorExceptionHandler;
import de.invesdwin.util.concurrent.internal.IWrappedExecutorServiceInternal;
import de.invesdwin.util.concurrent.internal.WrappedCallable;
import de.invesdwin.util.concurrent.internal.WrappedRunnable;

@ThreadSafe
public class WrappedScheduledExecutorService extends WrappedExecutorService
        implements ListeningScheduledExecutorService {

    /** Consecutive failed runs of any periodic task on this pool; reset by a successful run. */
    private final AtomicLong periodicFailureStreak = new AtomicLong();

    private final IWrappedExecutorServiceInternal scheduledInternal = new IWrappedExecutorServiceInternal() {

        @Override
        public IExecutorExceptionHandler getExecutorExceptionHandler() {
            return internal.getExecutorExceptionHandler();
        }

        @Override
        public boolean isKeepThreadLocals() {
            return internal.isKeepThreadLocals();
        }

        @Override
        public AtomicBoolean getDynamicThreadName() {
            return internal.getDynamicThreadName();
        }

        @Override
        public void incrementPendingCount(final boolean skipWaitOnFullPendingCount) throws InterruptedException {
            //noop, don't count scheduled tasks, would not work anyway
        }

        @Override
        public String getName() {
            return internal.getName();
        }

        @Override
        public void decrementPendingCount() {
            //noop, don't count scheduled tasks, would not work anyway
        }
    };

    WrappedScheduledExecutorService(final java.util.concurrent.ScheduledThreadPoolExecutor delegate,
            final String name) {
        super(delegate, name);
    }

    @Override
    protected ListeningExecutorService decorate(final ExecutorService delegate) {
        final java.util.concurrent.ScheduledThreadPoolExecutor scheduled = (java.util.concurrent.ScheduledThreadPoolExecutor) delegate;
        return MoreExecutors.listeningDecorator(scheduled);
    }

    @Override
    public ListeningScheduledExecutorService getWrappedInstance() {
        return (ListeningScheduledExecutorService) super.getWrappedInstance();
    }

    @Override
    public ListenableScheduledFuture<?> schedule(final Runnable command, final long delay, final TimeUnit unit) {
        try {
            return getWrappedInstance().schedule(WrappedRunnable.newInstance(scheduledInternal, false, command), delay,
                    unit);
        } catch (final InterruptedException e) {
            return new InterruptingFuture<Object>();
        }
    }

    @Override
    public <V> ListenableScheduledFuture<V> schedule(final Callable<V> callable, final long delay,
            final TimeUnit unit) {
        try {
            return getWrappedInstance().schedule(WrappedCallable.newInstance(scheduledInternal, false, callable), delay,
                    unit);
        } catch (final InterruptedException e) {
            return new InterruptingFuture<V>();
        }
    }

    @Override
    public ListenableScheduledFuture<?> scheduleAtFixedRate(final Runnable command, final long initialDelay,
            final long period, final TimeUnit unit) {
        try {
            return getWrappedInstance().scheduleAtFixedRate(
                    WrappedRunnable.newInstance(scheduledInternal, false, keepingPeriod(command)), initialDelay, period,
                    unit);
        } catch (final InterruptedException e) {
            return new InterruptingFuture<Object>();
        }
    }

    @Override
    public ListenableScheduledFuture<?> scheduleWithFixedDelay(final Runnable command, final long initialDelay,
            final long delay, final TimeUnit unit) {
        try {
            return getWrappedInstance().scheduleWithFixedDelay(
                    WrappedRunnable.newInstance(scheduledInternal, false, keepingPeriod(command)), initialDelay, delay,
                    unit);
        } catch (final InterruptedException e) {
            return new InterruptingFuture<Object>();
        }
    }

    /**
     * Keeps this pool's PERIODIC runs alive past a throwable from the task body.
     * <p>
     * The reason is a JDK rule plus a house one. {@code ScheduledThreadPoolExecutor} cancels every later run of a
     * repeating task whose run ended with a throwable, and the future that says so is never read by any caller of these
     * methods. The house wrapper does not intercept it either: {@code WrappedRunnable} hands the throwable to the pool's
     * {@code IExecutorExceptionHandler} and rethrows whatever comes back, and scheduled work is submitted with
     * {@code executeCalledWithoutFuture = false} (:77,:88,:100,:111) - which is exactly the branch where every handler
     * declines to report and simply returns the throwable ({@code UncaughtExecutorExceptionHandler:15-18} only reaches
     * the thread's uncaught handler when that flag is true; {@code ErrUncaughtExecutorExceptionHandler} in
     * invsdwin-context records only when it is true, otherwise it returns the throwable). So today a periodic throw is
     * both fatal and silent: the schedule stops for the life of the JVM and no log line says it happened.
     * <p>
     * Here the throwable goes through the pool's handler the same way an {@code execute()}-d task's does - with
     * {@code executeCalledWithoutFuture = true}, which is the branch the fleet's Err handler records under - and the
     * schedule continues. The consecutive-failure count is carried in the message because a task that is permanently
     * broken now reports once per period instead of vanishing: the streak is what tells a reader "this one is stuck",
     * and the count resets on a successful run. A one-shot {@code schedule()}, {@code execute()} and {@code submit()}
     * keep propagating to their future - only repeating work gets this, because only repeating work can lose a schedule.
     */
    private Runnable keepingPeriod(final Runnable command) {
        return () -> {
            try {
                command.run();
                periodicFailureStreak.set(0);
            } catch (final Throwable t) {
                final long streak = periodicFailureStreak.incrementAndGet();
                getExecutorExceptionHandler().handleExecutorException(
                        new RuntimeException("Scheduled task of pool [" + getName() + "] failed " + streak
                                + " time(s) in a row; the schedule is kept and will run again", t), true, false);
            }
        };
    }

    @Override
    public WrappedScheduledExecutorService setExecutorExceptionHandler(
            final IExecutorExceptionHandler exceptionHandler) {
        return (WrappedScheduledExecutorService) super.setExecutorExceptionHandler(exceptionHandler);
    }

    @Override
    public WrappedScheduledExecutorService setWaitOnFullPendingCount(final boolean waitOnFullPendingCount) {
        return (WrappedScheduledExecutorService) super.setWaitOnFullPendingCount(waitOnFullPendingCount);
    }

    @Override
    public WrappedScheduledExecutorService setDynamicThreadName(final boolean dynamicThreadName) {
        return (WrappedScheduledExecutorService) super.setDynamicThreadName(dynamicThreadName);
    }

    @Override
    public WrappedScheduledExecutorService setCloseable(final boolean closeable) {
        return (WrappedScheduledExecutorService) super.setCloseable(closeable);
    }

    @Override
    public WrappedScheduledExecutorService setFinalizerEnabled(final boolean finalizerEnabled) {
        return (WrappedScheduledExecutorService) super.setFinalizerEnabled(finalizerEnabled);
    }

    @Override
    public WrappedScheduledExecutorService setKeepThreadLocals(final boolean keepThreadLocals) {
        return (WrappedScheduledExecutorService) super.setKeepThreadLocals(keepThreadLocals);
    }

    @Override
    public WrappedScheduledExecutorService setWaitOnFullPendingCount(final int waitOnFullPendingCount) {
        return (WrappedScheduledExecutorService) super.setWaitOnFullPendingCount(waitOnFullPendingCount);
    }

}
