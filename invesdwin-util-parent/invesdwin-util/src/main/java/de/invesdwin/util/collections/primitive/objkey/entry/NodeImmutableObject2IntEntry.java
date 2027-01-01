package de.invesdwin.util.collections.primitive.objkey.entry;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.iterable.buffer.NodeBufferingIterator.INode;

@NotThreadSafe
public class NodeImmutableObject2IntEntry<K> extends ImmutableObject2IntEntry<K>
        implements INode<NodeImmutableObject2IntEntry<K>> {

    private NodeImmutableObject2IntEntry<K> next;
    private NodeImmutableObject2IntEntry<K> prev;

    protected NodeImmutableObject2IntEntry(final K key, final int value) {
        super(key, value);
    }

    public static <K> NodeImmutableObject2IntEntry<K> of(final K key, final int value) {
        return new NodeImmutableObject2IntEntry<K>(key, value);
    }

    @Override
    public NodeImmutableObject2IntEntry<K> getNext() {
        return next;
    }

    @Override
    public void setNext(final NodeImmutableObject2IntEntry<K> next) {
        this.next = next;
    }

    @Override
    public NodeImmutableObject2IntEntry<K> getPrev() {
        return prev;
    }

    @Override
    public void setPrev(final NodeImmutableObject2IntEntry<K> prev) {
        this.prev = prev;
    }

}
