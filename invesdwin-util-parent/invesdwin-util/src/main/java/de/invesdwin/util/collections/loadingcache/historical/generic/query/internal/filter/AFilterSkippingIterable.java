package de.invesdwin.util.collections.loadingcache.historical.generic.query.internal.filter;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.collections.iterable.IGenericIterator;
import de.invesdwin.util.collections.iterable.skip.ATimeRangeSkippingIterable;
import de.invesdwin.util.time.date.FDate;

@NotThreadSafe
abstract class AFilterSkippingIterable<E> extends ATimeRangeSkippingIterable<E> {

    AFilterSkippingIterable(final IGenericIterable<? extends E> delegate, final FDate from, final FDate to) {
        super(delegate, from, to);
    }

    @SuppressWarnings("unchecked")
    @Override
    public IGenericIterator<E> iterator() {
        if (delegate instanceof AFilterSkippingIterable) {
            return (IGenericIterator<E>) delegate.iterator();
        } else {
            return super.iterator();
        }
    }

}
