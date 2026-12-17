package com.healthdiary.app.ui.collage

import org.json.JSONObject

data class EditorDocumentInfo(val id: String, val name: String, val width: Int, val density: Float,
    val zoom: Float = 1f, val panX: Float = 0f, val panY: Float = 0f, val selectedId: String? = null) {
    fun json() = JSONObject().put("id", id).put("name", name).put("width", width).put("density", density.toDouble())
        .put("zoom", zoom.toDouble()).put("panX", panX.toDouble()).put("panY", panY.toDouble()).put("selected", selectedId ?: "")
    companion object {
        fun read(json: String): EditorDocumentInfo? = runCatching {
            val document = JSONObject(json).optJSONObject("document") ?: return null
            EditorDocumentInfo(document.getString("id"), document.optString("name", "我的作品"),
                document.optInt("width", 0).coerceIn(0, 12000), document.optDouble("density", 1.0).toFloat().coerceIn(.5f, 8f),
                document.optDouble("zoom", 1.0).toFloat().coerceIn(.5f, 6f),
                document.optDouble("panX", 0.0).toFloat(), document.optDouble("panY", 0.0).toFloat(),
                document.optString("selected").takeIf { it.isNotBlank() })
        }.getOrNull()
    }
}

internal data class EditorSave(val items: List<CollageItem>, val background: CollageBg,
    val aspect: Float, val template: String, val info: EditorDocumentInfo, val revision: Int, val original: EditablePoster?,
    val undo: List<CanvasHistory> = emptyList(), val redo: List<CanvasHistory> = emptyList())

/** Keeps the last in-memory document through activity recreation while disk writes finish. */
internal object EditorSession {
    var latest: EditorSave? = null
    val saveMutex = kotlinx.coroutines.sync.Mutex()
}
