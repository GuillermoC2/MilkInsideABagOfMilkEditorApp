package com.example.milkinsideabagofmilkphotoeditor.filters.model

/**
 * Bounded undo/redo stack of [EditState] snapshots. Snapshots are tiny (a few maps of floats),
 * so storing whole states is simpler and safer than storing diffs.
 */
class EditHistory(initial: EditState, private val capacity: Int = 100) {
    private val undoStack = ArrayDeque<EditState>()
    private val redoStack = ArrayDeque<EditState>()

    var current: EditState = initial
        private set

    val canUndo get() = undoStack.isNotEmpty()
    val canRedo get() = redoStack.isNotEmpty()

    /** Records [state] as a new step. Ignored if equal to the current one. */
    fun push(state: EditState) {
        if (state == current) return
        undoStack.addLast(current)
        if (undoStack.size > capacity) undoStack.removeFirst()
        redoStack.clear()
        current = state
    }

    fun undo(): EditState {
        if (undoStack.isEmpty()) return current
        redoStack.addLast(current)
        current = undoStack.removeLast()
        return current
    }

    fun redo(): EditState {
        if (redoStack.isEmpty()) return current
        undoStack.addLast(current)
        current = redoStack.removeLast()
        return current
    }
}
