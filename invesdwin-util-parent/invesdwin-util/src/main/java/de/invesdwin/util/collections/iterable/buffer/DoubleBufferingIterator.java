package de.invesdwin.util.collections.iterable.buffer;

import java.util.NoSuchElementException;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.norva.marker.ISerializableValueObject;
import de.invesdwin.util.collections.iterable.EmptyDoubleIterator;
import de.invesdwin.util.collections.iterable.IDoubleIterable;
import de.invesdwin.util.collections.iterable.IDoubleIterator;
import de.invesdwin.util.collections.list.Lists;
import de.invesdwin.util.error.FastNoSuchElementException;
import de.invesdwin.util.math.Doubles;

/**
 * This iterator can be used to buffer another iterator. Useful to load from a file immediately to keep the file open as
 * shorty as possible, then serve the items from memory and removing them on the go to keep memory consumption low.
 * 
 * Helpful to fix too many open files during iteration of lots of files in parallel without too much of a performance
 * overhead. This is not a replacement for classic lists, since those can be iterated faster if no item removal is
 * required. Though BufferingIterator beats HashSets in raw iteration speed.
 * 
 * Also a faster alternative to any list when only iteration is needed.
 */
@NotThreadSafe
public class DoubleBufferingIterator implements IDoubleBufferingIterator, ISerializableValueObject {

    private Node head;
    private Node tail;
    private int size = 0;

    public DoubleBufferingIterator() {}

    public DoubleBufferingIterator(final IDoubleBufferingIterator iterable) {
        addAll(iterable);
    }

    public DoubleBufferingIterator(final IDoubleIterator iterator) {
        addAll(iterator);
    }

    public DoubleBufferingIterator(final IDoubleIterable iterable) {
        addAll(iterable);
    }

    @Override
    public boolean hasNext() {
        return head != null;
    }

    @Override
    public boolean isEmpty() {
        return head == null;
    }

    @Override
    public double next() {
        if (head == null) {
            throw FastNoSuchElementException.getInstance("BufferingIterator next() head is null");
        }
        final double value = getHead();
        head = head.getNext();
        size--;
        return value;
    }

    @Override
    public double getHead() {
        if (head == null) {
            return Double.NaN;
        } else {
            return head.getValue();
        }
    }

    @Override
    public double getTail() {
        if (tail == null) {
            return Double.NaN;
        } else {
            return tail.getValue();
        }
    }

    @Override
    public boolean prepend(final double element) {
        if (Doubles.isNaN(element)) {
            throw new IllegalArgumentException("element should not be NaN");
        }
        final Node newHead = new Node(element);
        newHead.setNext(head);
        head = newHead;
        size++;
        return true;
    }

    @Override
    public boolean add(final double element) {
        if (Doubles.isNaN(element)) {
            throw new IllegalArgumentException("element should not be NaN");
        }
        final Node newTail = new Node(element);
        if (head == null) {
            head = newTail;
        } else {
            tail.setNext(newTail);
        }
        size++;
        tail = newTail;
        return true;
    }

    @Override
    public boolean addAll(final IDoubleIterable iterable) {
        if (iterable == null) {
            return false;
        } else {
            return addAll(iterable.iterator());
        }
    }

    @Override
    public boolean addAll(final IDoubleBufferingIterator iterable) {
        if (iterable == null) {
            return false;
        } else {
            return addAll(iterable.iterator());
        }
    }

    @Override
    public boolean addAll(final IDoubleIterator iterator) {
        if (iterator == null) {
            return false;
        } else {
            Node prev = tail;
            final int sizeBefore = size;
            try {
                if (tail == null) {
                    prev = new Node(iterator.next());
                    size++;
                }
                if (head == null) {
                    head = prev;
                }
                while (true) {
                    final Node next = new Node(iterator.next());
                    prev.setNext(next);
                    prev = next;
                    size++;
                }
            } catch (final NoSuchElementException e) {
                //end reached
            } finally {
                iterator.close();
            }
            tail = prev;
            return sizeBefore < size;
        }
    }

    @Override
    public boolean consume(final IDoubleIterable iterable) {
        if (iterable == null) {
            return false;
        } else if (iterable instanceof DoubleBufferingIterator) {
            final DoubleBufferingIterator cIterable = (DoubleBufferingIterator) iterable;
            return consume(cIterable);
        } else {
            return addAll(iterable);
        }
    }

    @Deprecated
    @Override
    public boolean consume(final IDoubleIterator iterator) {
        if (iterator == null) {
            return false;
        } else if (iterator instanceof DoubleBufferingIterator) {
            final DoubleBufferingIterator cIterable = (DoubleBufferingIterator) iterator;
            return consume(cIterable);
        } else {
            return addAll(iterator);
        }
    }

    @Override
    public boolean consume(final DoubleBufferingIterator iterator) {
        final int sizeBefore = size;
        size += iterator.size;
        if (head == null) {
            head = iterator.head;
        } else {
            tail.setNext(iterator.head);
        }
        tail = iterator.tail;
        iterator.clear();
        return sizeBefore < size;
    }

    @Override
    public void close() {
        clear();
    }

    @Override
    public void clear() {
        head = null;
        tail = null;
        size = 0;
    }

    @Override
    public int size() {
        return size;
    }

    private static class Node implements ISerializableValueObject {
        private final double value;
        private Node next;

        Node(final double value) {
            this.value = value;
        }

        public double getValue() {
            return value;
        }

        public Node getNext() {
            return next;
        }

        public void setNext(final Node next) {
            this.next = next;
        }

        @Override
        public String toString() {
            return Double.toString(value);
        }
    }

    @Override
    public String toString() {
        return Lists.toListWithoutHasNext(iterator().asCloseableIterator()).toString();
    }

    @Override
    public IDoubleIterator iterator() {
        if (head == null) {
            return EmptyDoubleIterator.getInstance();
        } else {
            return new BufferingIteratorIterator(head);
        }
    }

    private static final class BufferingIteratorIterator implements IDoubleIterator {
        private Node innerHead;

        private BufferingIteratorIterator(final Node head) {
            this.innerHead = head;
        }

        @Override
        public boolean hasNext() {
            return innerHead != null;
        }

        @Override
        public double next() {
            if (!hasNext()) {
                throw FastNoSuchElementException.getInstance("BufferingIterator: hasNext is false");
            }
            final double value = innerHead.getValue();
            innerHead = innerHead.getNext();
            return value;
        }

        @Override
        public void close() {
            innerHead = null;
        }
    }

    private static final class SnapshotBufferingIteratorIterator implements IDoubleIterator {
        private Node innerHead;
        private final Node innerTail;

        private SnapshotBufferingIteratorIterator(final Node head, final Node tail) {
            this.innerHead = head;
            this.innerTail = tail;
        }

        @Override
        public boolean hasNext() {
            return innerHead != null;
        }

        @Override
        public double next() {
            if (!hasNext()) {
                throw FastNoSuchElementException.getInstance("BufferingIterator: hasNext is false");
            }
            final double value = innerHead.getValue();
            if (innerHead == innerTail) {
                innerHead = null;
            } else {
                innerHead = innerHead.getNext();
            }
            return value;
        }

        @Override
        public void close() {
            innerHead = null;
        }
    }

    public IDoubleIterable snapshot() {
        final Node head = this.head;
        final Node tail = this.tail;
        return new IDoubleIterable() {
            @Override
            public IDoubleIterator iterator() {
                return new SnapshotBufferingIteratorIterator(head, tail);
            }
        };
    }

}
