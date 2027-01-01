package de.invesdwin.util.collections.fast;

import de.invesdwin.norva.marker.ISerializableValueObject;
import de.invesdwin.util.collections.iterable.IGenericIterable;

public interface IFastIterable<E> extends IGenericIterable<E>, ISerializableValueObject {

    boolean isEmpty();

    boolean contains(Object value);

    E[] asArray(E[] emptyArray);

}
