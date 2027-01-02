package de.invesdwin.util.collections.iterable.collection;

import java.util.List;

import de.invesdwin.util.collections.iterable.IGenericIterator;
import de.invesdwin.util.collections.iterable.IReverseCloseableIterable;
import de.invesdwin.util.collections.list.IFastToListProvider;

public interface IListCloseableIterable<E> extends IReverseCloseableIterable<E>, IFastToListProvider<E> {

    List<? extends E> getList();

    IGenericIterator<E> iterator(int lowIndex, int highIndex);

    IGenericIterator<E> reverseIterator(int highIndex, int lowIndex);

}
