package de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.filter;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.iterable.ICloseableIterator;
import de.invesdwin.util.collections.iterable.skip.ATimeRangeSkippingIterable;
import de.invesdwin.util.time.date.FDate;

@NotThreadSafe
abstract class AFilterSkippingIterable<E> extends ATimeRangeSkippingIterable<E> {

    AFilterSkippingIterable(final ICloseableIterable<? extends E> delegate, final FDate from, final FDate to) {
        super(delegate, from, to);
    }

    @SuppressWarnings("unchecked")
    @Override
    public ICloseableIterator<E> iterator() {
        if (delegate instanceof AFilterSkippingIterable) {
            return (ICloseableIterator<E>) delegate.iterator();
        } else {
            return super.iterator();
        }
    }

}
