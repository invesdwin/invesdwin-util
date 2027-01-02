package de.invesdwin.util.collections.primitive.objkey.entry;

import javax.annotation.concurrent.NotThreadSafe;

import de.invesdwin.util.collections.iterable.buffer.NodeBufferingIterator.INode;

@NotThreadSafe
public class NodeImmutableObject2BooleanEntry<K> extends ImmutableObject2BooleanEntry<K>
        implements INode<NodeImmutableObject2BooleanEntry<K>> {

    private NodeImmutableObject2BooleanEntry<K> next;
    private NodeImmutableObject2BooleanEntry<K> prev;

    protected NodeImmutableObject2BooleanEntry(final K key, final boolean value) {
        super(key, value);
    }

    public static <K> NodeImmutableObject2BooleanEntry<K> of(final K key, final boolean value) {
        return new NodeImmutableObject2BooleanEntry<K>(key, value);
    }

    @Override
    public NodeImmutableObject2BooleanEntry<K> getNext() {
        return next;
    }

    @Override
    public void setNext(final NodeImmutableObject2BooleanEntry<K> next) {
        this.next = next;
    }

    @Override
    public NodeImmutableObject2BooleanEntry<K> getPrev() {
        return prev;
    }

    @Override
    public void setPrev(final NodeImmutableObject2BooleanEntry<K> prev) {
        this.prev = prev;
    }

}
