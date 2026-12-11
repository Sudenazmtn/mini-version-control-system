package minivcs.ds;

import java.util.Iterator;
import java.util.NoSuchElementException;

/**
 * Growable array backed by a plain Java array.
 *
 * <p>When the array is full its capacity doubles, so n additions copy at most 2n elements in
 * total: {@code add} is amortized O(1). {@code get}, {@code set} and {@code removeLast} are O(1).
 *
 * @param <T> the element type
 */
public final class DynArray<T> implements Iterable<T> {
    private static final int INITIAL_CAPACITY = 8;

    private Object[] items = new Object[INITIAL_CAPACITY];
    private int size;

    public void add(T item) {
        if (size == items.length) {
            Object[] bigger = new Object[items.length * 2];
            System.arraycopy(items, 0, bigger, 0, size);
            items = bigger;
        }
        items[size++] = item;
    }

    @SuppressWarnings("unchecked")
    public T get(int index) {
        checkIndex(index);
        return (T) items[index];
    }

    public void set(int index, T item) {
        checkIndex(index);
        items[index] = item;
    }

    public T removeLast() {
        if (size == 0) throw new IllegalStateException("array is empty");
        T last = get(size - 1);
        items[--size] = null;
        return last;
    }

    public void clear() {
        items = new Object[INITIAL_CAPACITY];
        size = 0;
    }

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    /** Copies the elements, in order, into {@code target}, which must have exactly {@link #size()} slots. */
    public T[] toArray(T[] target) {
        if (target.length != size) throw new IllegalArgumentException("target must have length " + size);
        System.arraycopy(items, 0, target, 0, size);
        return target;
    }

    @Override
    public Iterator<T> iterator() {
        return new Iterator<T>() {
            private int next;

            @Override
            public boolean hasNext() {
                return next < size;
            }

            @Override
            public T next() {
                if (!hasNext()) throw new NoSuchElementException();
                return get(next++);
            }
        };
    }

    private void checkIndex(int index) {
        if (index < 0 || index >= size)
            throw new IndexOutOfBoundsException("index " + index + ", size " + size);
    }
}
