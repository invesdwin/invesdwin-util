package de.invesdwin.util.collections.iterable.collection;

import java.util.List;
import java.util.ListIterator;
import java.util.RandomAccess;

import javax.annotation.concurrent.Immutable;

import de.invesdwin.util.collections.iterable.ICloseableIterator;
import de.invesdwin.util.collections.list.Lists;
import de.invesdwin.util.error.FastNoSuchElementException;

/**
 * List closeable-iterable facade: selects {@link RandomAccessListCloseableIterator} for random-access lists and
 * {@link ListIteratorCloseableIterator} for all other list implementations.
 */
@Immutable
public class ListCloseableIterable<E> implements IListCloseableIterable<E> {

    private final List<? extends E> list;

    public ListCloseableIterable(final List<? extends E> list) {
        this.list = list;
    }

    @Override
    public ICloseableIterator<E> iterator() {
        if (list instanceof RandomAccess) {
            return new RandomAccessListCloseableIterator<E>(list);
        } else {
            return new ListIteratorCloseableIterator<E>(list);
        }
    }

    @Override
    public ICloseableIterator<E> iterator(final int lowIndex, final int highIndex) {
        if (list instanceof RandomAccess) {
            return new RandomAccessListCloseableIterator<E>(list, lowIndex, highIndex - lowIndex + 1) {
                @Override
                public List<E> toList() {
                    return ListCloseableIterable.this.toList(lowIndex, highIndex);
                }

                @Override
                public List<E> toList(final List<E> list) {
                    return ListCloseableIterable.this.toList(lowIndex, highIndex);
                }
            };
        } else {
            return new ListIteratorCloseableIterator<E>(list, lowIndex, highIndex - lowIndex + 1);
        }
    }

    @Override
    public ICloseableIterator<E> reverseIterator() {
        if (list instanceof RandomAccess) {
            return new ReverseListCloseableIterator<E>(list);
        } else {
            return new ReverseListIteratorCloseableIterator<E>(list, list.size() - 1, list.size());
        }
    }

    @Override
    public ICloseableIterator<E> reverseIterator(final int highIndex, final int lowIndex) {
        if (list instanceof RandomAccess) {
            return new ReverseListCloseableIterator<E>(list, highIndex, highIndex - lowIndex + 1) {
                @Override
                public List<E> toList() {
                    return Lists.reverse(ListCloseableIterable.this.toList(lowIndex, highIndex));
                }

                @Override
                public List<E> toList(final List<E> list) {
                    return Lists.reverse(ListCloseableIterable.this.toList(lowIndex, highIndex));
                }
            };
        } else {
            return new ReverseListIteratorCloseableIterator<E>(list, highIndex, highIndex - lowIndex + 1);
        }
    }

    @SuppressWarnings("unchecked")
    @Override
    public List<E> toList() {
        return (List<E>) list;
    }

    @Override
    public List<E> toList(final List<E> list) {
        list.addAll(this.list);
        return list;
    }

    @SuppressWarnings("unchecked")
    public List<E> toList(final int lowIndex, final int highIndex) {
        return (List<E>) list.subList(lowIndex, highIndex + 1);
    }

    @Override
    public List<? extends E> getList() {
        return list;
    }

    private static final class ReverseListIteratorCloseableIterator<E> implements ICloseableIterator<E> {

        private final ListIterator<? extends E> iterator;
        private int remaining;

        private ReverseListIteratorCloseableIterator(final List<? extends E> list, final int highIndex,
                final int count) {
            this.iterator = list.listIterator(highIndex + 1);
            this.remaining = count;
        }

        @Override
        public boolean hasNext() {
            return remaining > 0 && iterator.hasPrevious();
        }

        @Override
        public E next() {
            if (!hasNext()) {
                throw FastNoSuchElementException.getInstance("ReverseListIteratorCloseableIterator: hasNext is false");
            }
            remaining--;
            return iterator.previous();
        }

        @Override
        public void close() {
            remaining = 0;
        }

    }

}
