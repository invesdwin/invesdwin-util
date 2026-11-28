package de.invesdwin.util.collections.iterable.concurrent;

import java.util.NoSuchElementException;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.Lock;
import java.util.function.Consumer;

import javax.annotation.concurrent.GuardedBy;
import javax.annotation.concurrent.NotThreadSafe;


import de.invesdwin.util.assertions.Assertions;
import de.invesdwin.util.collections.iterable.ACloseableIterator;
import de.invesdwin.util.concurrent.Executors;
import de.invesdwin.util.concurrent.Threads;
import de.invesdwin.util.concurrent.WrappedExecutorService;
import de.invesdwin.util.concurrent.graph.WaitForGraph;
import de.invesdwin.util.concurrent.lock.Locks;
import de.invesdwin.util.error.FastNoSuchElementException;
import de.invesdwin.util.lang.finalizer.AFinalizer;
import de.invesdwin.util.lang.string.Strings;
import de.invesdwin.util.lang.string.description.TextDescription;
import de.invesdwin.util.log.ILog;
import de.invesdwin.util.log.adaptor.Log4j2DelegateLog;
import de.invesdwin.util.time.date.FTimeUnit;
import de.invesdwin.util.time.date.millis.FDateMillis;
import de.invesdwin.util.time.duration.Duration;

@NotThreadSafe
public abstract class AGenericProducerQueueIterator<E> extends ACloseableIterator<E> {

    public static final boolean DEFAULT_SHUTDOWN_EXECUTOR = true;

    private final class ProducerRunnable implements Runnable {

        @Override
        public void run() {
            //this thread FEEDS the queue. The graph needs that as an edge: a consumer parked on an empty queue is only
            //traversable back to the producer that is supposed to serve it if the queue says who that producer is
            WaitForGraph.registerQueueProducer(graphQueueKey);
            try {
                final Consumer<E> consumer = new Consumer<E>() {
                    @Override
                    public void accept(final E t) {
                        onElement(t);
                    }
                };
                AGenericProducerQueueIterator.this.internalProduce(consumer);
            } catch (final NoSuchElementException e) {
                //end reached
            } catch (final Throwable e) {
                //propagate exception to other thread
                producerException = e;
            } finally {
                //closing does not prevent queue from getting drained completely
                finalizer.close();
                internalCloseProducer();
                WaitForGraph.unregisterQueueProducer(graphQueueKey);
            }
        }

        private void onElement(final E element) {
            try {
                Assertions.assertThat(element).isNotNull();
                while (!isInnerClosed()) {
                    final boolean added = queue.offer(element);
                    if (!added && queue.remainingCapacity() == 0) {
                        if (utilizationDebugEnabled) {
                            LOG.info(TextDescription.format("%s: queue is full", finalizer.name));
                        }
                        //register the producer-side queue wait in the wait-for graph: this thread needs the consumer to drain; the graph can now see cycles that pass through this queue edge (a parked consumer would otherwise stall the producer forever)
                        WaitForGraph.beginWait(graphQueueKey);
                        drainedLock.lock();
                        try {
                            //wait till queue is drained again, start work immediately when a bit of space is free again
                            int lastQueueSize = Integer.MAX_VALUE;
                            long stallDeadlineMillis = FDateMillis.nowMillis() + producerStallTimeout.millisValue();
                            while (!isInnerClosed() && queue.size() >= queueSize) {
                                final int currentQueueSize = queue.size();
                                if (currentQueueSize < lastQueueSize) {
                                    //consumer is draining (maybe just slowly): keep the stall deadline fresh
                                    lastQueueSize = currentQueueSize;
                                    stallDeadlineMillis = FDateMillis.nowMillis() + producerStallTimeout.millisValue();
                                } else if (FDateMillis.nowMillis() >= stallDeadlineMillis) {
                                    //queue has not shrunk for the stall timeout: the consumer is parked behind some lock/future - abort the producer instead of deadlock-waiting forever; the resulting update failure is expected to be retried by the caller from a clean state
                                    throw new ProducerStalledException("Producer [" + finalizer.name
                                            + "] could not deliver into its queue (" + currentQueueSize + "/"
                                            + queueSize + ") because the consumer made no draining progress in "
                                            + producerStallTimeout
                                            + " - assuming a parked consumer and aborting instead of holding the chain forever");
                                }
                                drainedCondition.await(1, TimeUnit.MILLISECONDS);
                            }
                        } finally {
                            drainedLock.unlock();
                            WaitForGraph.endWait(graphQueueKey);
                        }
                    }
                    if (added) {
                        return;
                    }
                }
            } catch (final InterruptedException e) {
                Thread.currentThread().interrupt();
                finalizer.close();
                internalCloseProducer();
            }
        }
    }

    public static final int DEFAULT_QUEUE_SIZE = 10000;
    //how long the queue may stay full WITHOUT any draining progress before the producer aborts itself (a parked consumer would otherwise deadlock the whole producer-consumer-updater chain forever); a slow-but-draining consumer resets the deadline continuously
    private static volatile Duration producerStallTimeout = new Duration(10,
            FTimeUnit.MINUTES);
    private static final ILog LOG = new Log4j2DelegateLog(AGenericProducerQueueIterator.class);

    //unique identity of this queue in the wait-for graph (producer waits and consumer drain edges)
    private final String graphQueueKey;
    private final BlockingQueue<E> queue;
    private final GenericProducerQueueIteratorFinalizer finalizer;

    @GuardedBy("this")
    private E nextElement;
    private final Lock drainedLock;
    @GuardedBy("drainedLock")
    private final Condition drainedCondition;
    private volatile Throwable producerException;

    private final int queueSize;

    private boolean utilizationDebugEnabled;

    public AGenericProducerQueueIterator(final String name) {
        this(name, DEFAULT_QUEUE_SIZE);
    }

    public AGenericProducerQueueIterator(final String name, final int queueSize) {
        super(new TextDescription(name));
        this.graphQueueKey = "queue:" + name + "@" + Integer.toHexString(System.identityHashCode(this));
        final String truncatedName = Strings.truncate(name, Threads.SAFE_THREAD_NAME_LENGTH);
        this.finalizer = new GenericProducerQueueIteratorFinalizer(name, newExecutor(truncatedName),
                isShutdownExecutor());
        this.queue = new LinkedBlockingDeque<E>(queueSize);
        this.queueSize = queueSize;
        this.drainedLock = Locks
                .newReentrantLock(AGenericProducerQueueIterator.class.getSimpleName() + "_" + name + "_drainedLock");
        this.drainedCondition = drainedLock.newCondition();
    }

    protected boolean isShutdownExecutor() {
        return DEFAULT_SHUTDOWN_EXECUTOR;
    };

    public static Duration getProducerStallTimeout() {
        return producerStallTimeout;
    }

    public static void setProducerStallTimeout(final Duration timeout) {
        producerStallTimeout = timeout;
    }

    protected ExecutorService newExecutor(final String name) {
        return newDefaultExecutor(name);
    }

    public static WrappedExecutorService newDefaultExecutor(final String name) {
        return Executors.newFixedThreadPool(name, 1).setDynamicThreadName(false);
    }

    protected void start() {
        finalizer.started = true;
        finalizer.executor.execute(new ProducerRunnable());
        this.finalizer.register(this);
        //read first element
        this.nextElement = readNext();
    }

    protected abstract void internalProduce(Consumer<E> consumer);

    /**
     * Only the opening thread is supposed to close the producer.
     */
    protected abstract void internalCloseProducer();

    public AGenericProducerQueueIterator<E> setUtilizationDebugEnabled() {
        this.utilizationDebugEnabled = true;
        return this;
    }

    public boolean isUtilizationDebugEnabled() {
        return utilizationDebugEnabled;
    }

    @Override
    protected synchronized boolean innerHasNext() {
        final Throwable rethrow = producerException;
        if (rethrow != null) {
            producerException = null;
            throw new RuntimeException("Rethrowing async producer exception: " + rethrow, rethrow);
        }
        final boolean hasNext = !isInnerClosed() || !queue.isEmpty() || nextElement != null;
        if (!hasNext) {
            finalizer.close();
        }
        return hasNext;
    }

    /*
     * always peek next and return current to prevent reaching end while being in next and thus having to return null or
     * throw NoSuchElementException without the caller expecting this
     */
    @Override
    protected synchronized E innerNext() {
        if (hasNext()) {
            final E curElement = nextElement;
            nextElement = null;
            if (curElement == null) {
                throw new NullPointerException("ProducerQueueIterator: curElement is null");
            }
            nextElement = readNext();
            return curElement;
        } else {
            throw FastNoSuchElementException.getInstance("ProducerQueueIterator: hasNext is false");
        }
    }

    private E readNext() {
        //the thread calling readNext is the queue's consumer (drain edge target in the wait-for graph)
        WaitForGraph.registerQueueConsumer(graphQueueKey);
        //and this is the consumer's WAIT edge on that queue. Before it, the graph only knew the producer-side wait (the
        //queue being full). A thread holding a store's write lock while polling for the next element, with the task
        //that would deliver it blocked demanding that same lock, was therefore invisible to the cycle check at
        //ALazyDataUpdater/ATimeSeriesUpdater - both sides waited, nothing was ever reported as cyclic, and the run died
        //at the runner's fork timeout with a dump nobody had asked for
        WaitForGraph.beginWait(graphQueueKey);
        try {
            boolean firstPoll = true;
            while (hasNext()) {
                if (!firstPoll && utilizationDebugEnabled) {
                    LOG.info(TextDescription.format("%s: queue is empty", finalizer.name));
                }
                firstPoll = false;
                final E element = queue.poll(1, TimeUnit.MILLISECONDS);
                if (element != null) {
                    drainedLock.lock();
                    try {
                        drainedCondition.signalAll();
                    } finally {
                        drainedLock.unlock();
                    }
                    return element;
                }
            }
        } catch (final InterruptedException e) {
            Thread.currentThread().interrupt();
            //the interrupt means THIS consumer is being cancelled, so the queue ends here - the producer side answers
            //its own interrupt exactly this way (onElement's catch). Returning a bare null instead leaves the stream
            //open with nothing peeked, which makes innerHasNext() answer true and innerNext() throw an unmarked
            //NullPointerException ("ProducerQueueIterator: curElement is null"); measured 2026-11-28 in a live demo
            //run, where the interrupt at shutdown surfaced that way and the caller upstream swallowed it into a null
            //last-tick-time answer. The interrupt flag stays set, so the cancelling thread still sees the cancelled.
            close();
            return null;
        } finally {
            WaitForGraph.endWait(graphQueueKey);
        }
        return null;
    }

    protected boolean isInnerClosed() {
        return finalizer.isClosed();
    }

    private static final class GenericProducerQueueIteratorFinalizer extends AFinalizer {

        private final String name;
        private ExecutorService executor;
        private final boolean shutdownExecutor;
        private boolean started;
        private volatile boolean cleaned;

        private GenericProducerQueueIteratorFinalizer(final String name, final ExecutorService executor,
                final boolean shutdownExecutor) {
            this.name = name;
            this.executor = executor;
            this.shutdownExecutor = shutdownExecutor;
        }

        @Override
        protected void onClose() {
            super.onClose();
            if (!started) {
                throw new IllegalStateException("start() was forgotten to be called right after the constructor");
            }
        }

        @Override
        protected void clean() {
            //cannot wait here for executor to close completely since the thread could trigger it himself
            if (shutdownExecutor) {
                executor.shutdown();
            }
            executor = null;
            cleaned = true;
        }

        @Override
        protected boolean isCleaned() {
            return cleaned;
        }

        @Override
        public boolean isThreadLocal() {
            return true;
        }

    }

    @Override
    protected void innerClose() {
        finalizer.close();
    }

}