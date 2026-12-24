package de.invesdwin.util.collections.iterable;

import java.util.NoSuchElementException;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.iterable.internal.ADebugCloseableIteratorImpl;
import de.invesdwin.util.collections.iterable.internal.ICloseableIteratorImpl;
import de.invesdwin.util.error.FastNoSuchElementException;
import de.invesdwin.util.error.Throwables;
import de.invesdwin.util.lang.finalizer.AFinalizer;
import de.invesdwin.util.lang.string.description.TextDescription;

@NotThreadSafe
public abstract class ACloseableIterator<E> implements ICloseableIterator<E> {

    private static final org.apache.logging.log4j.Logger LOGGER = org.apache.logging.log4j.LogManager
            .getLogger(ACloseableIterator.class);

    private final ICloseableIteratorImpl<E> debugImpl;
    private final FastCloseableIteratorFinalizer fastFinalizer;

    public ACloseableIterator(final TextDescription name) {
        if (Throwables.isDebugStackTraceEnabled()) {
            this.debugImpl = new ADebugCloseableIteratorImpl<E>(name, getClass().getName()) {

                @Override
                protected boolean innerHasNext() {
                    return ACloseableIterator.this.innerHasNext();
                }

                @Override
                protected E innerNext() {
                    return ACloseableIterator.this.innerNext();
                }

                @Override
                protected void innerRemove() {
                    ACloseableIterator.this.innerRemove();
                }

                @Override
                public void close() {
                    super.close();
                    ACloseableIterator.this.innerClose();
                }

            };
            this.fastFinalizer = null;
        } else {
            this.debugImpl = null;
            this.fastFinalizer = new FastCloseableIteratorFinalizer(name, getClass().getName());
            this.fastFinalizer.register(this);
        }
    }

    @Override
    public final boolean hasNext() {
        if (debugImpl != null) {
            return debugImpl.hasNext();
        }
        if (fastFinalizer.isClosedUnsafe()) {
            return false;
        }
        final boolean hasNext = innerHasNext();
        if (!hasNext) {
            close();
        }
        return hasNext;
    }

    protected abstract boolean innerHasNext();

    @Override
    public final E next() {
        if (debugImpl != null) {
            return debugImpl.next();
        }
        if (fastFinalizer.isClosedUnsafe()) {
            throw FastNoSuchElementException.getInstance("ACloseableIterator: next blocked because already closed");
        }
        final E next;
        try {
            next = innerNext();
        } catch (final NoSuchElementException e) {
            close();
            throw FastNoSuchElementException.maybeReplace(e, "ACloseableIterator: innerNext threw");
        }
        if (next == null) {
            close();
            throw new NullPointerException("ACloseableIterator: next is null");
        }
        return next;
    }

    protected abstract E innerNext();

    @Override
    public final void remove() {
        if (debugImpl != null) {
            debugImpl.remove();
            return;
        }
        if (fastFinalizer.isClosedUnsafe()) {
            throw FastNoSuchElementException.getInstance("ACloseableIterator: remove blocked because already closed");
        }
        innerRemove();
    }

    protected void innerRemove() {
        throw new UnsupportedOperationException();
    }

    @Override
    public final void close() {
        if (debugImpl != null) {
            debugImpl.close();
            return;
        }
        fastFinalizer.close();
        innerClose();
    }

    protected abstract void innerClose();

    public boolean isClosed() {
        if (debugImpl != null) {
            return debugImpl.isClosed();
        }
        return fastFinalizer.isClosedUnsafe();
    }

    private static final class FastCloseableIteratorFinalizer extends AFinalizer {

        private final TextDescription name;
        private final String className;
        private volatile boolean closed;

        private FastCloseableIteratorFinalizer(final TextDescription name, final String className) {
            this.name = name;
            this.className = className;
        }

        private boolean isClosedUnsafe() {
            return closed;
        }

        @Override
        protected void clean() {
            closed = true;
        }

        @Override
        protected void onFinalize() {
            super.onFinalize();
            createUnclosedFinalizeMessageLog();
        }

        private void createUnclosedFinalizeMessageLog() {
            final String warning = "Finalizing unclosed iterator [" + className + "]: " + name;
            LOGGER.warn(warning);
        }

        @Override
        protected boolean isCleaned() {
            return closed;
        }

        @Override
        public boolean isThreadLocal() {
            return true;
        }

    }

}
