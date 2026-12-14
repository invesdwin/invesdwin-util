package de.invesdwin.util.concurrent.pool.timeout;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.time.date.FTimeUnit;
import de.invesdwin.util.time.duration.Duration;

/**
 * Both timeout pools run their expiry check as a fixed-rate task
 * ({@code ATimeoutObjectPool:48} and {@code ASingletonTimeoutObjectPool:34}), and a repeating task that throws is
 * cancelled for good by {@code ScheduledThreadPoolExecutor} — the house wrapper does not save it either, since every
 * {@code IExecutorExceptionHandler} returns the throwable and {@code WrappedRunnable} rethrows it. Nothing reads the
 * future, so the death is silent.
 * <p>
 * The blast radius is not cosmetic: {@code invalidateObject} is a subclass hook, and in this workspace its
 * implementations close sockets, shut gateway processes and tear scripting runtimes down — exactly the operations that
 * throw on a resource which is already half dead. Once the sweep is gone, every later object sits in the pool untimed
 * for the life of the JVM. And for the singleton pool there is a second consequence visible at the lines: the throw
 * used to skip {@code singleton = null}, so the dead object was handed straight back to the next borrower.
 */
@NotThreadSafe
public class TimeoutObjectPoolExpirySweepTest {

    /**
     * The multi-object pool: one invalidation that throws must cost that object only, and the next pass must still run.
     */
    @Test
    public void testTheExpirySweepKeepsGoingPastAnInvalidationThatThrows() throws InterruptedException {
        final PoisonedPool pool = new PoisonedPool();
        try {
            waitOutOfInitialSweep(pool);
            pool.returnObject("poison-1");
            pool.returnObject("good-2");
            pool.returnObject("good-3");
            Assertions.assertThat(pool.size()).as("the three objects are buffered as references").isEqualTo(3);

            pool.sweepExpectingNoThrow();

            Assertions.assertThat(pool.invalidated)
                    .as("the sweep must attempt every expired object, not stop at the first failure")
                    .contains("poison-1", "good-2", "good-3");
            Assertions.assertThat(pool.size())
                    .as("and an object leaves the buffer either way - the pool must not keep the poison")
                    .isZero();

            pool.returnObject("good-4");
            pool.sweepExpectingNoThrow();

            Assertions.assertThat(pool.invalidated)
                    .as("a second sweep still runs, which is what a cancelled fixed-rate task would take away")
                    .hasSize(4)
                    .contains("good-4");
        } finally {
            pool.close();
        }
    }

    /**
     * The singleton pool: a failed invalidation must still drop the dead singleton, or the next borrower gets it back.
     */
    @Test
    public void testASingletonInvalidationThatThrowsStillDropsTheDeadObject() throws InterruptedException {
        final PoisonedSingletonPool pool = new PoisonedSingletonPool();
        try {
            waitOutOfInitialSweep(pool);
            final String borrowed = pool.borrowObject();
            pool.returnObject(borrowed);
            Assertions.assertThat(pool.isTimeoutExceeded()).as("with a zero timeout the singleton is expired").isTrue();

            pool.sweepExpectingNoThrow();

            Assertions.assertThat(pool.invalidated).as("the invalidation was attempted").containsExactly("fresh");
            Assertions.assertThat(pool.singleton)
                    .as("and the dead singleton is gone even though invalidation threw - otherwise borrowObject()"
                            + " hands the same broken object to the next caller")
                    .isNull();

            final String borrowedAgain = pool.borrowObject();
            Assertions.assertThat(borrowedAgain)
                    .as("and the pool is usable again - the dead singleton really went away")
                    .isEqualTo("fresh");
            pool.returnObject(borrowedAgain);
            pool.sweepExpectingNoThrow();
            Assertions.assertThat(pool.invalidated)
                    .as("a second expiry check still runs - the fixed-rate task is alive")
                    .hasSize(2);
        } finally {
            pool.close();
        }
    }

    /**
     * Both pools schedule with initial delay == period, so the first run fires at t=0 on this thread's pool. The cell
     * uses a one-hour period, which makes that first run the only one that can interfere - waiting for it to have
     * happened (on an empty buffer) is what makes the three manual sweeps below the only ones that consume anything.
     */
    private static void waitOutOfInitialSweep(final Object pool) throws InterruptedException {
        Thread.sleep(250L);
    }

    @NotThreadSafe
    private static final class PoisonedPool extends ATimeoutObjectPool<String> {

        private final List<String> invalidated = new ArrayList<>();

        private PoisonedPool() {
            //timeout 0 so every buffered object is expired at once; a one-hour check interval keeps THIS pool's own
            // scheduled sweep out of the cell, so the sweeps below are the only ones that run.
            super(new Duration(0, FTimeUnit.MILLISECONDS), new Duration(3600, FTimeUnit.SECONDS));
        }

        @Override
        protected String newObject() {
            return "fresh";
        }

        @Override
        protected boolean passivateObject(final String element) {
            return true;
        }

        @Override
        public void invalidateObject(final String element) {
            invalidated.add(element);
            if (element.startsWith("poison")) {
                throw new IllegalStateException("invalidateObject failed for [" + element + "]");
            }
        }

        private void sweepExpectingNoThrow() {
            try {
                checkTimeouts();
            } catch (final Throwable t) {
                Assertions.fail("the expiry sweep died with [" + t + "] - in production that cancels the fixed-rate"
                        + " task, so from here on the pool never times anything out again", t);
            }
        }
    }

    @NotThreadSafe
    private static final class PoisonedSingletonPool extends ASingletonTimeoutObjectPool<String> {

        private final List<String> invalidated = new ArrayList<>();

        private PoisonedSingletonPool() {
            //timeout 0 so every buffered object is expired at once; a one-hour check interval keeps THIS pool's own
            // scheduled sweep out of the cell, so the sweeps below are the only ones that run.
            super(new Duration(0, FTimeUnit.MILLISECONDS), new Duration(3600, FTimeUnit.SECONDS));
        }

        @Override
        protected String newObject() {
            return "fresh";
        }

        @Override
        protected boolean passivateObject(final String element) {
            return true;
        }

        @Override
        public void invalidateObject(final String element) {
            invalidated.add(element);
            throw new IllegalStateException("invalidateObject failed for the singleton [" + element + "]");
        }

        private void sweepExpectingNoThrow() {
            try {
                checkTimeout();
            } catch (final Throwable t) {
                Assertions.fail("the singleton expiry check died with [" + t + "] - and it also left the dead"
                        + " singleton in place for the next borrower", t);
            }
        }
    }
}
