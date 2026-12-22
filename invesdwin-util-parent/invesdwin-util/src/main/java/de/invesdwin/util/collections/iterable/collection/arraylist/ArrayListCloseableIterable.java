package de.invesdwin.util.collections.iterable.collection.arraylist;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.iterable.ICloseableIterator;
import de.invesdwin.util.collections.iterable.collection.ListCloseableIterator;
import de.invesdwin.util.collections.iterable.collection.ReverseListCloseableIterator;
import de.invesdwin.util.collections.list.Lists;

@NotThreadSafe
public class ArrayListCloseableIterable<E> implements IArrayListCloseableIterable<E> {

    private final ArrayList<? extends E> arrayList;

    public ArrayListCloseableIterable(final ArrayList<? extends E> arrayList) {
        this.arrayList = arrayList;
    }

    @Override
    public ICloseableIterator<E> iterator() {
        return new ListCloseableIterator<E>(arrayList);
    }

    @Override
    public ICloseableIterator<E> iterator(final int lowIndex, final int highIndex) {
        return new ListCloseableIterator<E>(arrayList, lowIndex, highIndex - lowIndex + 1) {
            @Override
            public List<E> toList() {
                return ArrayListCloseableIterable.this.toList(lowIndex, highIndex);
            }

            @Override
            public List<E> toList(final List<E> list) {
                return ArrayListCloseableIterable.this.toList(lowIndex, highIndex);
            }
        };
    }

    @Override
    public ICloseableIterator<E> reverseIterator() {
        return new ReverseListCloseableIterator<E>(arrayList, arrayList.size() - 1, arrayList.size()) {
            @Override
            public List<E> toList() {
                return Lists.reverse(ArrayListCloseableIterable.this.toList());
            }

            @Override
            public List<E> toList(final List<E> list) {
                return Lists.reverse(ArrayListCloseableIterable.this.toList());
            }
        };
    }

    @Override
    public ICloseableIterator<E> reverseIterator(final int highIndex, final int lowIndex) {
        return new ReverseListCloseableIterator<E>(arrayList, highIndex, highIndex - lowIndex + 1) {
            @Override
            public List<E> toList() {
                return Lists.reverse(ArrayListCloseableIterable.this.toList(lowIndex, highIndex));
            }

            @Override
            public List<E> toList(final List<E> list) {
                return Lists.reverse(ArrayListCloseableIterable.this.toList(lowIndex, highIndex));
            }
        };
    }

    @Override
    public void reset() {}

    @SuppressWarnings("unchecked")
    @Override
    public List<E> toList() {
        return (List<E>) arrayList;
    }

    @SuppressWarnings("unchecked")
    public List<E> toList(final int lowIndex, final int highIndex) {
        return (List<E>) arrayList.subList(lowIndex, highIndex + 1);
    }

    @Override
    public List<E> toList(final List<E> list) {
        list.addAll(this.arrayList);
        return list;
    }

    @Override
    public ArrayList<? extends E> getList() {
        return arrayList;
    }

}
