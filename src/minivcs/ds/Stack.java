package minivcs.ds;

/**
 * Last-in, first-out stack on top of {@link DynArray}. push, pop and peek are O(1) amortized.
 *
 * @param <T> the element type
 */
public final class Stack<T> {
    private final DynArray<T> items = new DynArray<>();

    public void push(T item) {
        items.add(item);
    }

    public T pop() {
        if (items.isEmpty()) throw new IllegalStateException("stack is empty");
        return items.removeLast();
    }

    public T peek() {
        if (items.isEmpty()) throw new IllegalStateException("stack is empty");
        return items.get(items.size() - 1);
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    public int size() {
        return items.size();
    }

    /** The element at {@code index}, counted from the bottom of the stack (0 = pushed first). */
    public T get(int index) {
        return items.get(index);
    }

    public void clear() {
        items.clear();
    }
}
