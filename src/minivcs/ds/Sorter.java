package minivcs.ds;

import java.util.Comparator;

/**
 * Merge sort: O(n log n) time in the best, average and worst case, O(n) extra space, stable.
 *
 * <p>Chosen over quicksort because its worst case is also O(n log n) and it keeps equal elements
 * in their original order.
 */
public final class Sorter {
    private Sorter() {
    }

    /** Sorts strings alphabetically (by UTF-16 code unit). */
    public static void sort(String[] items) {
        sort(items, (a, b) -> a.compareTo(b));
    }

    public static <T> void sort(T[] items, Comparator<? super T> order) {
        if (items.length < 2) return;
        @SuppressWarnings("unchecked")
        T[] buffer = (T[]) new Object[items.length];
        mergeSort(items, buffer, 0, items.length, order);
    }

    private static <T> void mergeSort(T[] items, T[] buffer, int from, int to, Comparator<? super T> order) {
        if (to - from < 2) return;
        int middle = (from + to) >>> 1;
        mergeSort(items, buffer, from, middle, order);
        mergeSort(items, buffer, middle, to, order);

        int left = from;
        int right = middle;
        int out = from;
        while (left < middle && right < to)
            buffer[out++] = order.compare(items[left], items[right]) <= 0 ? items[left++] : items[right++];
        while (left < middle) buffer[out++] = items[left++];
        while (right < to) buffer[out++] = items[right++];
        System.arraycopy(buffer, from, items, from, to - from);
    }
}
