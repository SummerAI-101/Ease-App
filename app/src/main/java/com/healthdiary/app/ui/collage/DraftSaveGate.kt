package com.healthdiary.app.ui.collage

/** Prevents delayed autosaves from reviving deleted work or overwriting newer revisions. */
internal class DraftSaveGate {
    private val retired = mutableSetOf<String>()
    private val revisions = mutableMapOf<String,Int>()
    fun permits(id: String, revision: Int) = id !in retired && revision > (revisions[id] ?: -1)
    fun saved(id: String, revision: Int) { revisions[id] = maxOf(revision,revisions[id] ?: -1) }
    fun retire(ids: Set<String>) { retired.addAll(ids) }
    fun restore(ids: Set<String>) { retired.removeAll(ids) }
}
