package de.invesdwin.util.collections.iterable.collection;

import java.util.List;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.iterable.ICloseableIterable;
import de.invesdwin.util.collections.iterable.ICloseableIterator;
import de.invesdwin.util.collections.list.IFastToListProvider;
import de.invesdwin.util.lang.reflection.Reflections;

@NotThreadSafe
public class ArraySubListCloseableIterable<E> implements ICloseableIterable<E>, IFastToListProvider<E> {

    public static final Class<?> SUBLIST_CLASS;

    static {
        SUBLIST_CLASS = Reflections.classForName("java.util.ArrayList$SubList");
    }

    private final List<? extends E> arraySubList;

    public ArraySubListCloseableIterable(final List<? extends E> arraySubList) {
        if (!arraySubList.getClass().equals(SUBLIST_CLASS)) {
            throw new IllegalArgumentException(
                    "Not an instance of [" + SUBLIST_CLASS.getName() + "]: " + arraySubList.getClass().getName());
        }
        this.arraySubList = arraySubList;
    }

    @Override
    public ICloseableIterator<E> iterator() {
        return new ListCloseableIterator<E>(arraySubList) {
            @Override
            public List<E> toList() {
                return ArraySubListCloseableIterable.this.toList();
            }

            @Override
            public List<E> toList(final List<E> list) {
                return ArraySubListCloseableIterable.this.toList(list);
            }
        };
    }

    public void reset() {}

    @SuppressWarnings("unchecked")
    @Override
    public List<E> toList() {
        return (List<E>) arraySubList;
    }

    @Override
    public List<E> toList(final List<E> list) {
        list.addAll(this.arraySubList);
        return list;
    }

}
