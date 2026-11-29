package de.invesdwin.util.collections.iterable.concurrent;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import javax.annotation.concurrent.NotThreadSafe;

import org.junit.jupiter.api.Test;

import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.iterable.ICloseableIterator;
import de.invesdwin.util.error.FastNoSuchElementException;
import de.invesdwin.util.time.date.FTimeUnit;

/**
 * What interrupting a consumer of a producer queue is allowed to produce.
 * <p>
 * The state is the ordinary one for a live pull: {@code AProducerQueueIterator}'s constructor already drains
 * ({@code start()} peeks the first element), so the constructing thread is parked inside {@code readNext()} polling an
 * empty queue while the producer is still working. Cancel that thread and the queue used to answer with a null peek
 * while the stream stayed open - {@code innerHasNext()} then still says true, and {@code innerNext()} has nothing to
 * return, so it throws an unmarked {@code NullPointerException: ProducerQueueIterator: curElement is null}. Measured
 * 2026-11-28 in a live demo run, where exactly that happened at shutdown and the caller upstream swallowed the fault
 * into a null last-tick-time answer - a cancellation masquerading as a product fault, and invisible because it was
 * caught by a {@code catch (Throwable)}.
 * <p>
 * The fix is symmetric with the producer side, which closes on its own interrupt ({@code onElement}'s catch): the
 * consumer's interrupt closes the queue too, so the iteration ends, nothing leaks, and the interrupt flag stays set.
 */
@NotThreadSafe
public class ProducerQueueIteratorInterruptTest {

    private final CountDownLatch releaseProducer = new CountDownLatch(1);
    private final AtomicReference<Throwable> failure = new AtomicReference<>();
    private final AtomicReference<Boolean> hasNextAfterInterrupt = new AtomicReference<>();
    private final AtomicBoolean interruptFlagKept = new AtomicBoolean();
    private final CountDownLatch producerAsked = new CountDownLatch(1);

    @Test
    public void anInterruptedConsumerEndsTheIterationWithoutAnUnmarkedFault() throws Exception {
        final Thread consumer = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    //the constructor parks this thread in its first readNext(): the producer has delivered nothing yet
                    final SilentProducerQueueIterator iterator = new SilentProducerQueueIterator();
                    hasNextAfterInterrupt.set(iterator.hasNext());
                    if (Boolean.TRUE.equals(hasNextAfterInterrupt.get())) {
                        iterator.next();
                    }
                } catch (final Throwable t) {
                    failure.set(t);
                } finally {
                    interruptFlagKept.set(Thread.currentThread().isInterrupted());
                }
            }
        }, "ProducerQueueInterruptTest-consumer");
        consumer.start();
        //no timing assumption: the constructor parks within the first poll loop, and the interrupt is re-checked by
        //every queue.poll, so the outcome class below holds whenever the interrupt lands during that read
        Assertions.checkTrue(producerAsked.await(10, TimeUnit.SECONDS),
                "precondition: the producer must have been asked, so a consumer really is draining a live queue");
        FTimeUnit.MILLISECONDS.sleep(200);
        consumer.interrupt();
        consumer.join(15000L);
        releaseProducer.countDown();

        Assertions.checkTrue(!consumer.isAlive(),
                "the interrupted consumer must return; failure=" + failure.get());
        Assertions.assertThat(failure.get())
                .as("a cancellation must not surface as an unmarked fault: " + failure.get())
                .isNull();
        Assertions.assertThat(hasNextAfterInterrupt.get()).as("the cancelled iteration ends cleanly").isFalse();
        Assertions.assertThat(interruptFlagKept.get())
                .as("the interrupt stays visible to the cancelling thread")
                .isTrue();
    }

    /** A producer that asks once and then blocks until the test releases it, delivering nothing. */
    @NotThreadSafe
    private final class SilentProducerQueueIterator extends AProducerQueueIterator<String> {

        private SilentProducerQueueIterator() {
            super("ProducerQueueInterruptTest");
        }

        @Override
        protected ICloseableIterator<String> newProducer() {
            return new ICloseableIterator<String>() {

                @Override
                public boolean hasNext() {
                    producerAsked.countDown();
                    try {
                        releaseProducer.await(30, TimeUnit.SECONDS);
                    } catch (final InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    return false;
                }

                @Override
                public String next() {
                    throw FastNoSuchElementException.getInstance("ProducerQueueInterruptTest produces nothing");
                }

                @Override
                public void close() {
                    //nothing to release
                }

            };
        }

    }

}
