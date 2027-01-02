package de.invesdwin.util.collections.iterable.bytebuffer;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.iterable.IGenericIterator;
import de.invesdwin.util.collections.iterable.IReverseCloseableIterable;
import de.invesdwin.util.marshallers.serde.ISerde;
import de.invesdwin.util.streams.buffer.bytes.IByteBuffer;

@NotThreadSafe
public abstract class AByteBufferCloseableIterable<E> implements IReverseCloseableIterable<E> {

    protected abstract ISerde<E> getSerde();

    protected abstract int getFixedLength();

    protected abstract IByteBuffer getBuffer();

    @Override
    public IGenericIterator<E> iterator() {
        return new ByteBufferCloseableIterator<>(getBuffer(), getSerde(), getFixedLength());
    }

    @Override
    public IGenericIterator<E> reverseIterator() {
        return new ReverseByteBufferCloseableIterator<>(getBuffer(), getSerde(), getFixedLength());
    }

}
