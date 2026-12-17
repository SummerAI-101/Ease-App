package com.healthdiary.app.data.fonts

import android.content.Context
import android.graphics.Typeface
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.core.content.res.ResourcesCompat
import com.healthdiary.app.R
import java.util.concurrent.ConcurrentHashMap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/** One resource per face, shared by Compose, bitmap exporters and editable artwork. */
object BundledFonts {
    const val NEOXIHEI = "lxgw_neoxihei"
    const val WENKAI = "lxgw_wenkai"
    const val SMILEY = "smiley_sans"
    const val HAND = "dymon_hand"
    const val MILK = "lemi_milk"

    // Legacy compatibility aliases for retired bundled fonts
    const val TITLE = NEOXIHEI
    const val ROUND = NEOXIHEI
    const val GUFENG = NEOXIHEI
    const val FEIYANG = NEOXIHEI
    const val MARKER = NEOXIHEI
    const val BODY = NEOXIHEI

    var shareTitleId by androidx.compose.runtime.mutableStateOf(NEOXIHEI)
    var shareBodyId by androidx.compose.runtime.mutableStateOf(NEOXIHEI)

    private fun normalizeShareId(id: String?, fallback: String): String {
        if (id.isNullOrBlank()) return fallback
        if (id == "system" || id.startsWith("local_")) return id
        return if (choices.any { it.id == id }) id else fallback
    }

    fun restoreShareFonts(context: Context) {
        val prefs = context.getSharedPreferences("share_fonts", Context.MODE_PRIVATE)
        shareTitleId = normalizeShareId(prefs.getString("title", NEOXIHEI), NEOXIHEI)
        shareBodyId = normalizeShareId(prefs.getString("body", NEOXIHEI), NEOXIHEI)
    }

    fun saveShareFont(context: Context, titleRole: Boolean, id: String) {
        val normalized = normalizeShareId(id, NEOXIHEI)
        if (titleRole) shareTitleId = normalized else shareBodyId = normalized
        context.getSharedPreferences("share_fonts", Context.MODE_PRIVATE)
            .edit()
            .putString(if (titleRole) "title" else "body", normalized)
            .apply()
    }

    val neoxihei = FontFamily(Font(R.font.lxgw_neoxihei))

    // Legacy compatibility FontFamily aliases
    val hand = neoxihei
    val milk = neoxihei
    val wenkai = neoxihei
    val smiley = neoxihei
    val title = neoxihei
    val round = neoxihei
    val gufeng = neoxihei
    val feiyang = neoxihei
    val marker = neoxihei
    val body = neoxihei

    data class Choice(
        val id: String,
        val label: String,
        val reading: Boolean,
        val subtitle: String = ""
    )

    val choices = listOf(
        Choice(NEOXIHEI, "霞鹜新晰黑", true, "现代清晰 · 正文首选")
    )

    fun resource(id: String): Int? = when (id) {
        NEOXIHEI -> R.font.lxgw_neoxihei
        else -> null
    }

    fun family(id: String): FontFamily? = when (id) {
        NEOXIHEI -> neoxihei
        else -> null
    }

    fun id(family: FontFamily): String? = when (family) {
        neoxihei -> NEOXIHEI
        else -> null
    }

    private val native = ConcurrentHashMap<Int, Typeface>()

    /** Loads ONLY built-in res/font resources; never calls back into FontRepository. */
    fun bundledTypeface(context: Context, id: String): Typeface? {
        if (id == "system") return null
        val resource = resource(id) ?: return null
        return native[resource] ?: runCatching {
            ResourcesCompat.getFont(context, resource)
        }.getOrNull()?.also { native[resource] = it }
    }

    fun typeface(context: Context, id: String): Typeface? {
        if (id == "system") return null
        bundledTypeface(context, id)?.let { return it }
        if (id.startsWith("local_")) {
            return FontRepository.get(context).loadLocalCached(id)
        }
        return null
    }

    fun isNumeric(text: String): Boolean {
        val digits = text.count(Char::isDigit)
        return digits > 0 && digits >= text.count(Char::isLetter)
    }

    fun shareFamily(titleRole: Boolean): FontFamily {
        val id = if (titleRole) shareTitleId else shareBodyId
        if (id == "system") return FontFamily.Default
        return family(id)
            ?: FontRepository.getExportTypeface(id)?.let { FontFamily(it) }
            ?: neoxihei
    }
}
