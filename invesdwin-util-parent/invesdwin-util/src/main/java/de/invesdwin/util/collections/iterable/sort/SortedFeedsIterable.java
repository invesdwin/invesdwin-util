package de.invesdwin.util.collections.iterable.sort;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.Arrays;
import de.invesdwin.util.collections.iterable.ATransformingIterable;
import de.invesdwin.util.collections.iterable.IGenericIterable;
import de.invesdwin.util.collections.iterable.IGenericIterator;
import de.invesdwin.util.collections.iterable.WrapperCloseableIterable;
import de.invesdwin.util.lang.comparator.IComparator;

@NotThreadSafe
public class SortedFeedsIterable<E> implements IGenericIterable<E> {

    private final IComparator<? super E> comparator;
    private final Iterable<Iterable<E>> feeds;

    @SuppressWarnings("unchecked")
    public SortedFeedsIterable(final IComparator<? super E> comparator, final Iterable<? extends E>... feeds) {
        this(comparator, Arrays.asList(feeds));
    }

    @SuppressWarnings("unchecked")
    public SortedFeedsIterable(final IComparator<? super E> comparator,
            final Iterable<? extends Iterable<? extends E>> feeds) {
        this.comparator = comparator;
        this.feeds = (Iterable<Iterable<E>>) feeds;
    }

    @Override
    public IGenericIterator<E> iterator() {
        final ATransformingIterable<Iterable<E>, IGenericIterator<E>> iterators = new ATransformingIterable<Iterable<E>, IGenericIterator<E>>(
                WrapperCloseableIterable.maybeWrap(feeds)) {
            @Override
            protected IGenericIterator<E> transform(final Iterable<E> value) {
                return WrapperCloseableIterable.maybeWrap(value).iterator();
            }
        };
        return new SortedFeedsIterator<E>(comparator, iterators);
    }

}
