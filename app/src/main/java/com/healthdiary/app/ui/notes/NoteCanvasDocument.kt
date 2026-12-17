package com.healthdiary.app.ui.notes

import org.json.JSONArray
import org.json.JSONObject

internal fun photoLayout(entry: NotePhotoEntry) = runCatching { JSONObject(entry.layout) }.getOrElse { JSONObject() }

data class NoteTextObject(val id: String, val text: String, val x: Float=.06f, val y: Float=.06f,
    val width: Float=.85f, val scale: Float=1f, val rotation: Float=0f, val fontId: String="", val color: Long=0L) {
    fun json()=JSONObject().put("id",id).put("text",text).put("x",x).put("y",y).put("width",width).put("scale",scale).put("rotation",rotation).put("font",fontId).put("color",color)
}

/** A page owns all objects. Photos are never turned into one page per attachment. */
data class NoteCanvasDocument(val texts: List<NoteTextObject>) {
    fun content()=texts.map { it.text }.filter(String::isNotBlank).joinToString("\n")
    fun json()=JSONObject().put("kind","canvas-v1").put("texts",JSONArray().apply { texts.forEach { put(it.json()) } })
    companion object {
        const val ASPECT=.78f
        fun read(json: String): NoteCanvasDocument? = runCatching {
            val array=JSONArray(json)
            val meta=(0 until array.length()).mapNotNull { array.optJSONObject(it) }.firstOrNull { it.optString("kind")=="canvas-v1" } ?: return null
            val nodes=meta.optJSONArray("texts") ?: JSONArray()
            NoteCanvasDocument((0 until nodes.length()).mapNotNull { i -> nodes.optJSONObject(i)?.let {
                NoteTextObject(it.optString("id","text-$i"),it.optString("text"),
                    it.optDouble("x",.06).toFloat().coerceIn(0f,1f),it.optDouble("y",.06).toFloat().coerceIn(0f,40f),
                    it.optDouble("width",.85).toFloat().coerceIn(.12f,.95f),it.optDouble("scale",1.0).toFloat().coerceIn(.4f,4f),it.optDouble("rotation",0.0).toFloat(),it.optString("font"),it.optLong("color",0L))
            } })
        }.getOrNull()
        fun fromLegacy(content: String,entries: List<NotePhotoEntry>): NoteCanvasDocument {
            val nodes=mutableListOf<NoteTextObject>()
            if(content.isNotBlank()) nodes+=NoteTextObject("body",content)
            entries.forEachIndexed { i,e ->
                listOf(e.top,e.left,e.right,e.bottom).filter(String::isNotBlank).forEachIndexed { j,value ->
                    nodes+=NoteTextObject("legacy-$i-$j",value,.08f+(.08f*(j%2)),(.12f+i*.07f+j*.14f).coerceAtMost(.85f),.65f)
                }
            }
            return NoteCanvasDocument(nodes)
        }
        fun encode(entries: List<NotePhotoEntry>,document: NoteCanvasDocument): String {
            val array=JSONArray(NotePhotos.encodeEntries(entries));array.put(document.json());return array.toString()
        }
        fun photo(entry: NotePhotoEntry,index: Int): NotePhotoEntry {
            val o=photoLayout(entry)
            if(!o.optBoolean("canvas")) {
                o.put("canvas",true)
                if (!o.has("px")) o.put("px",.04+(index%2)*.48)
                if (!o.has("py")) o.put("py",.24+(index/2)*.98)
                if (!o.has("w")) o.put("w",.42)
            }
            return entry.copy(top="",left="",right="",bottom="",layout=o.toString())
        }
    }
}
