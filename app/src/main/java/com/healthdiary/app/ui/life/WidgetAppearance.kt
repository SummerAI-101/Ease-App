@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.healthdiary.app.ui.life

import android.content.Context
import android.graphics.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.healthdiary.app.R
import com.healthdiary.app.ui.components.EaseText as Text
import kotlinx.coroutines.*
import org.json.JSONObject

internal fun appearanceKey(kind: String, day: ImportantDay? = null) = "widget_appearance_${kind}_${day?.id.orEmpty()}"
internal fun widgetAppearance(store: LifeStore, kind: String, day: ImportantDay? = null): JSONObject =
    store.preferences().optJSONObject(appearanceKey(kind, day)) ?: JSONObject()

internal val widgetFonts = listOf("杂志衬线", "手写数字", "纤细长体")
internal object WidgetNumberFonts {
    private var handwritten: Typeface? = null
    fun get(context: Context, choice: Int): Typeface = when (choice) {
        1 -> handwritten ?: (ResourcesCompat.getFont(context, R.font.lxgw_neoxihei) ?: Typeface.DEFAULT).also { handwritten = it }
        2 -> Typeface.create("sans-serif-condensed-light", Typeface.NORMAL)
        else -> Typeface.create("serif", Typeface.NORMAL)
    }
}

/** Full photographic surface; no white plate or white veil. */
internal fun widgetBackdrop(context: Context, canvas: Canvas, store: LifeStore, kind: String, day: ImportantDay?, w: Float, h: Float, style: Int = widgetDesign(store)): Boolean {
    val appearance = widgetAppearance(store, kind, day)
    val mode = appearance.optString("background", "default")
    val photo = if (mode == "photo") appearance.optString("photo") else day?.photo.orEmpty()
    val image = photo.takeIf { it.isNotBlank() }?.let {
        runCatching { com.healthdiary.app.ui.collage.decodeFile(store.resolve(it), 1200, context) }.getOrNull()
    }
    if (image == null) {
        PortraitWidgetArtwork.base(context, canvas, style, w, h, kind)
        return false
    }
    try {
        PortraitWidgetArtwork.photo(canvas, image, w, h,
            appearance.optDouble("focus", .5).toFloat().coerceIn(0f, 1f),
            appearance.optString("framing", "fill") == "entire")
    } finally { image.recycle() }
    return true
}

@Composable
internal fun WidgetAppearanceControls(kind: String, store: LifeStore, day: ImportantDay?) {
    val changes by LifeStore.changes.collectAsState()
    val prefs = remember(changes, kind, day?.id) { widgetAppearance(store, kind, day) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var crop by remember { mutableStateOf("") }
    fun change(key: String, value: Any) {
        scope.lifeJob { withContext(Dispatchers.IO) {
            val updated = widgetAppearance(store, kind, day)
            updated.put(key, value)
            store.preference(appearanceKey(kind, day), updated)
            LifeCompanion.refresh(context)
        } }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.lifeJob {
            busy = true
            try { withContext(Dispatchers.IO) {
                val path = store.importAsset(uri)
                val decoded = com.healthdiary.app.ui.collage.decodeFile(store.resolve(path), 1200, context)
                requireNotNull(decoded) { "这张图片暂无法作为背景，请换一张" }
                decoded.recycle()
                withContext(Dispatchers.Main) { crop=path }
            } } finally { busy = false }
        }
    }
    if(crop.isNotBlank()) LifePhotoCrop(crop,store,{ crop="" }) { path -> scope.lifeJob { withContext(Dispatchers.IO) {
        store.preference(appearanceKey(kind,day),widgetAppearance(store,kind,day).put("photo",path).put("background","photo"))
        LifeCompanion.refresh(context)
    };crop="" } }
    Text("组件画面", style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("default" to "经典卡片").forEach { (key, name) ->
            FilterChip(selected = prefs.optString("background", "default") == key, onClick = { change("background", key) }, label = { Text(name) }, enabled = !busy)
        }
        if (prefs.optString("photo").isNotBlank()) FilterChip(selected = prefs.optString("background") == "photo", onClick = { change("background", "photo") }, label = { Text("我的图片") }, enabled = !busy)
    }
    OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.fillMaxWidth(), enabled = !busy) {
        Text(if (busy) "正在导入" else "从相册选择背景")
    }
    if (prefs.optString("background") == "photo") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("entire" to "完整显示", "fill" to "铺满画面").forEach { (value, label) ->
                FilterChip(selected = prefs.optString("framing", "fill") == value,
                    onClick = { change("framing", value) }, label = { Text(label) })
            }
        }
        var focus by remember(changes) { mutableFloatStateOf(prefs.optDouble("focus", .5).toFloat()) }
        Text("图片上下位置", style = MaterialTheme.typography.labelMedium)
        Slider(value = focus, onValueChange = { focus = it }, onValueChangeFinished = { change("focus", focus.toDouble()) })
    }
    if (kind in contentWidgetNames && kind != "ai") Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text("显示少量记录摘要", Modifier.weight(1f))
        Switch(checked = prefs.optBoolean("details", false), onCheckedChange = { change("details", it) })
    }
    LifeHint("组件背景独立设置，预览与桌面同步")
}
