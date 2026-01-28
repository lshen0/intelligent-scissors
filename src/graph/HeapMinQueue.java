package graph;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * A min priority queue of distinct elements of type `KeyType` associated with (extrinsic) integer
 * priorities, implemented using a binary heap paired with a hash table.
 */
public class HeapMinQueue<KeyType> implements MinQueue<KeyType> {

    /**
     * Pairs an element `key` with its associated priority `priority`.
     */
    private record Entry<KeyType>(KeyType key, int priority) {
        // Note: This is equivalent to declaring a static nested class with fields `key` and
        //  `priority` and a corresponding constructor and observers, overriding `equals()` and
        //  `hashCode()` to depend on the fields, and overriding `toString()` to print their values.
        // https://docs.oracle.com/en/java/javase/17/language/records.html
    }

    /**
     * Associates each element in the queue with its index in `heap`.  Satisfies
     * `heap.get(index.get(e)).key().equals(e)` if `e` is an element in the queue. Only maps
     * elements that are in the queue (`index.size() == heap.size()`).
     */
    private final Map<KeyType, Integer> index;

    /**
     * Sequence representing a min-heap of element-priority pairs.  Satisfies
     * `heap.get(i).priority() >= heap.get((i-1)/2).priority()` for all `i` in `[1..heap.size()]`.
     */
    private final ArrayList<Entry<KeyType>> heap;

    /**
     * Assert that our class invariant is satisfied.  Returns true if it is (or if assertions are
     * disabled).
     */
    private boolean checkInvariant() {
        for (int i = 1; i < heap.size(); ++i) {
            int p = (i - 1) / 2;
            assert heap.get(i).priority() >= heap.get(p).priority();
            assert index.get(heap.get(i).key()) == i;
        }
        assert index.size() == heap.size();
        return true;
    }

    /**
     * Create an empty queue.
     */
    public HeapMinQueue() {
        index = new HashMap<>();
        heap = new ArrayList<>();
        assert checkInvariant();
    }

    /**
     * Return whether this queue contains no elements.
     */
    @Override
    public boolean isEmpty() {
        return heap.isEmpty();
    }

    /**
     * Return the number of elements contained in this queue.
     */
    @Override
    public int size() {
        return heap.size();
    }

    /**
     * Return an element associated with the smallest priority in this queue.  This is the same
     * element that would be removed by a call to `remove()` (assuming no mutations in between).
     * Throws NoSuchElementException if this queue is empty.
     */
    @Override
    public KeyType get() {
        // Propagate exception from `List::getFirst()` if empty.
        return heap.getFirst().key();
    }

    /**
     * Return the minimum priority associated with an element in this queue.  Throws
     * NoSuchElementException if this queue is empty.
     */
    @Override
    public int minPriority() {
        return heap.getFirst().priority();
    }

    /**
     * If `key` is already contained in this queue, change its associated priority to `priority`.
     * Otherwise, add it to this queue with that priority.
     */
    @Override
    public void addOrUpdate(KeyType key, int priority) {
        if (!index.containsKey(key)) {
            add(key, priority);
        } else {
            update(key, priority);
        }

    }

    /**
     * Remove and return the element associated with the smallest priority in this queue.  If
     * multiple elements are tied for the smallest priority, an arbitrary one will be removed.
     * Throws NoSuchElementException if this queue is empty.
     */
    @Override
    public KeyType remove() {
        if (heap.size() == 0) {
            throw new NoSuchElementException();
        }

        KeyType min = heap.getFirst().key();

        if (heap.size() == 1) {
            heap.removeFirst();
        } else {
            swap(0, heap.size()-1);
            heap.removeLast();
            bubbleDown(0);
            index.put(heap.getFirst().key(), 0);
        }
        index.remove(min);

        return min;
    }

    /**
     * Remove all elements from this queue (making it empty).
     */
    @Override
    public void clear() {
        index.clear();
        heap.clear();
        assert checkInvariant();
    }

    /**
     * Swap the Entries at indices `i` and `j` in `heap`, updating `index` accordingly.  Requires `0
     * <= i,j < heap.size()`.
     */
    private void swap(int i, int j) {
        assert i >= 0 && i < heap.size();
        assert j >= 0 && j < heap.size();

        Entry<KeyType> temp = heap.get(i);
        heap.set(i, heap.get(j));
        heap.set(j, temp);

        index.put(heap.get(i).key(), i);
        index.put(heap.get(j).key(), j);
    }

    /**
     * Add element `key` to this queue, associated with priority `priority`.  Requires `key` is not
     * contained in this queue.
     */
    private void add(KeyType key, int priority) {
        assert !index.containsKey(key);

        heap.add(new Entry<>(key, priority));
        index.put(key, heap.size()-1);
        bubbleUp(heap.size()-1);

        assert checkInvariant();
    }

    /**
     * Change the priority associated with element `key` to `priority`.  Requires that `key` is
     * contained in this queue.
     */
    private void update(KeyType key, int priority) {
        assert index.containsKey(key);

        // Store current index of `heap` corresponding to `key`
        int i = index.get(key);
        // Store current priority to later determine if you should bubble up or down
        int oldPriority = heap.get(i).priority();

        heap.set(i, new Entry<>(key, priority));
        index.put(key, i);

        if (priority < oldPriority) {
            bubbleUp(i);
        } else if (priority > oldPriority){
            bubbleDown(i);
        }

        assert checkInvariant();
    }


    /**
     * Bubble the element at index `k` of the heap up to its appropriate location. Requires that
     * the priority of every other element `heap.get(i)` is >= the priority of its parent, except
     * possibly for `heap.get(k)`. Requires 0 <= `k` < heap.size().
     */
    private void bubbleUp(int k) {
        // Class invariant should hold, except that the priority of `k` may be > the priority of k's parent.
        // `heap.get(i).priority() >= heap.get((i-1)/2).priority()` for all `i` in `[1..heap.size()]`.

        assert 0 <= k;
        assert k < heap.size();

        int parentIndex = (k-1)/2;

        while (k > 0 && heap.get(k).priority() < heap.get(parentIndex).priority()) {
            swap(k, parentIndex);
            k = parentIndex;
            parentIndex = (k-1)/2;
        }
//        assert checkInvariant();
    }

    /**
     * Bubble the element at index `k` of the heap down to its appropriate location. If two of its
     * children have the same priority, swap with the smaller-priority child. Requires that the
     * priority of every other element `heap.get(i)` is <= the priorities of its children,
     * except possibly for `heap.get(k)`. Requires 0 <= `k` < heap.size().
     */
    private void bubbleDown(int k) {
        // Class invariant should hold, except that the priority of `k` may be > the priority of k's
        // children.
        // `heap.get(i).priority() <= heap.get(2k+1).priority()`
        // AND `heap.get(i).priority() <= heap.get(2k+2).priority()`
        // for all `i` in `[1..heap.size()]`.

        assert k >= 0;
        assert k < heap.size();

        int c = 2*k+1; // index of `k`'s left child

        while (c < heap.size()) {
            // If a right child of `k` exists and its priority is smaller than the left child's,
            // set `c` to be the index of the right child. Otherwise, maintain `c` as the index
            // of the left (smaller) child.
            if (c+1 < heap.size() && heap.get(c+1).priority() < heap.get(c).priority()) {
                c++;
            }

            // If the invariant is locally satisfied, return (no need to bubble down further)
            if (heap.get(k).priority() <= heap.get(c).priority()) {
                return;
            }

            // Swap the element at `k` with the element at `c`, its smaller-priority child.
            swap(k, c);

            // Update `k` and `c` appropriately
            k = c;
            c = 2*k+1;
        }
//        assert checkInvariant();
    }

}
