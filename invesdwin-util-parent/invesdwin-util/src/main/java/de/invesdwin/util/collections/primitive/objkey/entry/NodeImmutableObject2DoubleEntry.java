package de.invesdwin.util.collections.primitive.objkey.entry;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.iterable.buffer.NodeBufferingIterator.INode;

@NotThreadSafe
public class NodeImmutableObject2DoubleEntry<K> extends ImmutableObject2DoubleEntry<K>
        implements INode<NodeImmutableObject2DoubleEntry<K>> {

    private NodeImmutableObject2DoubleEntry<K> next;
    private NodeImmutableObject2DoubleEntry<K> prev;

    protected NodeImmutableObject2DoubleEntry(final K key, final double value) {
        super(key, value);
    }

    public static <K> NodeImmutableObject2DoubleEntry<K> of(final K key, final double value) {
        return new NodeImmutableObject2DoubleEntry<K>(key, value);
    }

    @Override
    public NodeImmutableObject2DoubleEntry<K> getNext() {
        return next;
    }

    @Override
    public void setNext(final NodeImmutableObject2DoubleEntry<K> next) {
        this.next = next;
    }

    @Override
    public NodeImmutableObject2DoubleEntry<K> getPrev() {
        return prev;
    }

    @Override
    public void setPrev(final NodeImmutableObject2DoubleEntry<K> prev) {
        this.prev = prev;
    }

}
