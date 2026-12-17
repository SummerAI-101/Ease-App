package com.healthdiary.app.ui.notes

/** Clearing an existing note is a saved deletion; an empty new editor creates no record. */
internal object NoteEditorPolicy {
    enum class Action { CLOSE_EMPTY, DELETE_EXISTING, SAVE_CONTENT }
    fun hasContent(text: String, photoCount: Int) = text.isNotBlank() || photoCount > 0
    fun action(existing: Boolean, text: String, photoCount: Int): Action = when {
        hasContent(text,photoCount) -> Action.SAVE_CONTENT
        existing -> Action.DELETE_EXISTING
        else -> Action.CLOSE_EMPTY
    }
}
