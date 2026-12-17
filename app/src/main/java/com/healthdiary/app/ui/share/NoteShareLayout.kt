package com.healthdiary.app.ui.share

import com.healthdiary.app.data.entity.NoteEntity
import com.healthdiary.app.ui.notes.NotePhotos

/** All month entries are represented; photos use extra room and continue on another card. */
internal object NoteShareLayout {
    fun pages(notes: List<NoteEntity>): List<List<NoteEntity>> {
        val pages=mutableListOf<List<NoteEntity>>()
        var page=mutableListOf<NoteEntity>()
        var used=0
        notes.sortedWith(compareBy<NoteEntity> { it.date }.thenBy { it.id }).forEach { note ->
            val units=if(NotePhotos.hasPhotos(note.photosJson)) 3 else 1
            if(used+units>6 && page.isNotEmpty()) { pages+=page.toList(); page=mutableListOf(); used=0 }
            page+=note; used+=units
        }
        if(page.isNotEmpty()) pages+=page.toList()
        return pages.ifEmpty { listOf(emptyList()) }
    }

    fun excerpt(content: String): String {
        val text=content.trim()
        return if(text.length>320) text.take(320).trimEnd()+"…" else text
    }
}
