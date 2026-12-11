package minivcs.core;

import minivcs.ds.Stack;

/**
 * Undo and redo with two stacks.
 *
 * <p>Before an operation changes the repository, the state it changes (branches, HEAD and
 * marked files) is pushed on the undo stack. Undo pops it, pushes the current state on the redo
 * stack and restores it; redo does the reverse. A new operation clears the redo stack, so undone
 * operations can no longer be redone. Recorded versions are never removed: they are immutable,
 * and restoring the branch pointers is enough to make them unreachable or reachable again.
 * Every step is O(b + m) for b branches and m marked files.
 */
final class UndoHistory {

    /** What an undo or redo restores. The working files are rebuilt from HEAD when needed. */
    static final class State {
        final Refs refs;
        final StagingArea index;
        /** True for checkout and merge, whose undo must also rewrite the working files. */
        final boolean rewritesWorkingArea;

        State(Refs refs, StagingArea index, boolean rewritesWorkingArea) {
            this.refs = refs;
            this.index = index;
            this.rewritesWorkingArea = rewritesWorkingArea;
        }
    }

    private final Stack<State> undoStack = new Stack<>();
    private final Stack<State> redoStack = new Stack<>();

    void record(State before) {
        undoStack.push(before);
        redoStack.clear();
    }

    boolean canUndo() {
        return !undoStack.isEmpty();
    }

    boolean canRedo() {
        return !redoStack.isEmpty();
    }

    State nextUndo() {
        return undoStack.peek();
    }

    State nextRedo() {
        return redoStack.peek();
    }

    /** Call after {@link #nextUndo()} was restored; {@code current} is the state it replaced. */
    void undone(State current) {
        undoStack.pop();
        redoStack.push(current);
    }

    /** Call after {@link #nextRedo()} was restored; {@code current} is the state it replaced. */
    void redone(State current) {
        redoStack.pop();
        undoStack.push(current);
    }

    /** For {@link RepositoryStore}: the stacks themselves, bottom first. */
    Stack<State> undoStack() {
        return undoStack;
    }

    Stack<State> redoStack() {
        return redoStack;
    }
}
