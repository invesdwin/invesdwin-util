package de.invesdwin.util.concurrent;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import com.google.common.util.concurrent.ListenableScheduledFuture;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.concurrent.handler.IExecutorExceptionHandler;

/**
 * A repeating task that throws used to take its schedule down with it, silently:
 * {@code ScheduledThreadPoolExecutor} cancels every later run of a periodic task whose run ended with a throwable, and
 * {@code WrappedRunnable} rethrows whatever the pool's handler returns - which for scheduled work is always the
 * throwable itself, because scheduled tasks are submitted with {@code executeCalledWithoutFuture = false} and that is
 * the branch where no handler reports (the fleet's {@code ErrUncaughtExecutorExceptionHandler} records only when the
 * flag is true). Nothing reads the returned future, so both the death and its cause were invisible.
 * <p>
 * The rule this pins: a periodic task that throws is reported through the pool's handler exactly like an
 * {@code execute()}-d task's failure is, and the schedule survives to run again. One-shot work keeps propagating to its
 * future - only repeating work can lose a schedule, so only repeating work is treated this way.
 */
@NotThreadSafe
public class WrappedScheduledExecutorServicePeriodicSurvivalTest {

    /** Records what the pool was handed (and how), without deciding anything about it. */
    @NotThreadSafe
    private static final class CountingHandler implements IExecutorExceptionHandler {

        private final List<Throwable> seen = new CopyOnWriteArrayList<>();
        private final List<Boolean> asUncaught = new CopyOnWriteArrayList<>();

        @Override
        public Throwable handleExecutorException(final Throwable t, final boolean executeCalledWithoutFuture,
                final boolean callableRequiresReturnValue) {
            seen.add(t);
            asUncaught.add(Boolean.valueOf(executeCalledWithoutFuture));
            return t;
        }
    }

    @Test
    public void testAPeriodicTaskThatThrowsKeepsItsScheduleAndIsReported() throws Exception {
        final WrappedScheduledExecutorService pool = Executors
                .newScheduledThreadPool(WrappedScheduledExecutorServicePeriodicSurvivalTest.class.getSimpleName(), 1);
        final CountingHandler handler = new CountingHandler();
        pool.setExecutorExceptionHandler(handler);
        final AtomicInteger runs = new AtomicInteger();
        final CountDownLatch ranAgain = new CountDownLatch(2);
        final ListenableScheduledFuture<?> future = pool.scheduleAtFixedRate(new Runnable() {
            @Override
            public void run() {
                if (runs.incrementAndGet() == 1) {
                    throw new IllegalStateException("the first periodic run fails");
                }
                ranAgain.countDown();
            }
        }, 0, 20, TimeUnit.MILLISECONDS);
        try {
            Assertions.assertThat(ranAgain.await(5, TimeUnit.SECONDS))
                    .as("the schedule must survive the throw: runs so far " + runs.get())
                    .isTrue();
            Assertions.assertThat(handler.seen).as("the failure must be reported, not swallowed")
                    .hasSize(1);
            Assertions.assertThat(handler.asUncaught)
                    .as("a periodic failure must be routed as an uncaught one, or no handler reports it")
                    .containsExactly(Boolean.TRUE);
            final Throwable reported = handler.seen.get(0);
            Assertions.assertThat(reported.getMessage())
                    .as("the report must say the streak and that the schedule continues")
                    .contains("failed 1 time(s) in a row")
                    .contains("the schedule is kept and will run again");
            Assertions.assertThat(reported.getCause())
                    .as("and it must carry the task's own throwable as the cause")
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("the first periodic run fails");
        } finally {
            future.cancel(true);
            pool.shutdown();
        }
    }

    @Test
    public void testTheStreakCountsConsecutiveFailuresAndResetsOnASuccess() throws Exception {
        final WrappedScheduledExecutorService pool = Executors
                .newScheduledThreadPool(WrappedScheduledExecutorServicePeriodicSurvivalTest.class.getSimpleName(), 1);
        final CountingHandler handler = new CountingHandler();
        pool.setExecutorExceptionHandler(handler);
        final AtomicInteger runs = new AtomicInteger();
        final CountDownLatch fourRuns = new CountDownLatch(4);
        final ListenableScheduledFuture<?> future = pool.scheduleWithFixedDelay(new Runnable() {
            @Override
            public void run() {
                final int run = runs.incrementAndGet();
                fourRuns.countDown();
                //run 1 and 2 fail, run 3 succeeds, run 4 fails again: the fourth report must read a streak of 1, not of 3
                if (run == 1 || run == 2 || run == 4) {
                    throw new IllegalStateException("planned failure in run " + run);
                }
            }
        }, 0, 20, TimeUnit.MILLISECONDS);
        try {
            Assertions.assertThat(fourRuns.await(5, TimeUnit.SECONDS))
                    .as("four runs must have happened; runs so far " + runs.get())
                    .isTrue();
            Assertions.assertThat(handler.seen).as("three failures, three reports").hasSize(3);
            Assertions.assertThat(handler.seen.get(0).getMessage()).contains("failed 1 time(s) in a row");
            Assertions.assertThat(handler.seen.get(1).getMessage()).contains("failed 2 time(s) in a row");
            Assertions.assertThat(handler.seen.get(2).getMessage())
                    .as("the successful run between them must have reset the streak")
                    .contains("failed 1 time(s) in a row");
            Assertions.assertThat(handler.asUncaught).containsOnly(Boolean.TRUE);
        } finally {
            future.cancel(true);
            pool.shutdown();
        }
    }

    /** The boundary of the change: one-shot scheduled work still fails its future. */
    @Test
    public void testAScheduledOneShotStillPropagatesToItsFuture() throws Exception {
        final WrappedScheduledExecutorService pool = Executors
                .newScheduledThreadPool(WrappedScheduledExecutorServicePeriodicSurvivalTest.class.getSimpleName(), 1);
        final CountingHandler handler = new CountingHandler();
        pool.setExecutorExceptionHandler(handler);
        try {
            final ListenableScheduledFuture<?> future = pool.schedule(() -> {
                throw new IllegalStateException("the one-shot run fails");
            }, 10, TimeUnit.MILLISECONDS);
            Throwable fromFuture = null;
            try {
                future.get(5, TimeUnit.SECONDS);
            } catch (final ExecutionException e) {
                fromFuture = e;
            }
            Assertions.assertThat(fromFuture)
                    .as("a one-shot failure belongs to its future - only repeating work is kept alive")
                    .isNotNull();
            Assertions.assertThat(fromFuture.getCause()).isInstanceOf(IllegalStateException.class);
            Assertions.assertThat(handler.seen).as("it is still reported once").hasSize(1);
            Assertions.assertThat(handler.asUncaught)
                    .as("and it keeps the old routing - the future carries it, so it is not an uncaught failure")
                    .containsExactly(Boolean.FALSE);
        } finally {
            pool.shutdown();
        }
    }
}
