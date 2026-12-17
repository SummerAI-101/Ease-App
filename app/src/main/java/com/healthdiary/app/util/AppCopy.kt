package com.healthdiary.app.util

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import org.json.JSONObject

/** Presentation-only translations. Database values, user input, and protocol keys stay canonical. */
object AppCopy {
    private val han = Regex("[\\u3400-\\u9fff]")
    private val slot = Regex("\\{\\{(\\d+)\\}\\}")

    private class Template(val source: String, val translated: String) {
        val specificity = slot.replace(source, "").length
        val anchor = han.find(source)!!.value.first()
        private val regex by lazy {
            val pieces = slot.split(source)
            Regex(pieces.joinToString("(.*?)", prefix = "^", postfix = "$") { Regex.escape(it) },
                RegexOption.DOT_MATCHES_ALL)
        }
        fun render(text: String, exact: Map<String, String>): String? {
            val match = regex.matchEntire(text) ?: return null
            return slot.replace(translated) {
                val piece = match.groupValues.getOrNull(it.groupValues[1].toInt() + 1).orEmpty()
                exact[piece] ?: piece
            }
        }
    }

    private class Catalog(source: JSONObject) {
        val exact = HashMap<String, String>()
        val patterns: Map<Char, List<Template>>
        init {
            val templates = ArrayList<Template>()
            for (key in source.keys()) {
                val value = source.optString(key)
                if (slot.containsMatchIn(key)) templates += Template(key, value)
                else {
                    exact[key] = value
                    if ('，' in key || '。' in key) exact.putIfAbsent(concise(key), value)
                }
            }
            patterns = templates.sortedByDescending { it.specificity }.groupBy { it.anchor }
        }
    }

    @Volatile private var context: Context? = null
    private val catalog by lazy {
        context?.let { ctx ->
            runCatching {
                ctx.assets.open("ui_english.json").bufferedReader().use { Catalog(JSONObject(it.readText())) }
            }.getOrNull()
        }
    }

    fun initialize(context: Context) {
        this.context = context.applicationContext
    }

    fun isEnglish(): Boolean = context?.let(AppLanguage::isEnglish) == true

    fun proseSystemPrompt(): String = if (isEnglish()) {
        "Write user-visible prose in natural English. Keep the requested output structure and all numbers unchanged."
    } else ""

    // Only for app prose. Never normalize notes, user messages or numeric punctuation.
    private val breaks = Regex("[，。]+[ \t]*")
    fun concise(text: String): String {
        if ('，' !in text && '。' !in text) return text
        return breaks.replace(text) { match ->
            val next = text.getOrNull(match.range.last + 1)
            if (next == null || next == '\n' || next in "」』）”！？") "" else " "
        }
    }

    fun notice(text: String): String = if (isEnglish()) english(text) else concise(text)
    fun forApp(text: String): String = concise(if (isEnglish()) english(text) else text)

    fun exactEnglish(text: String): String = if (han.containsMatchIn(text)) catalog?.exact?.get(text) ?: text else text

    fun english(text: String): String {
        if (!han.containsMatchIn(text)) return text
        val content = catalog ?: return text
        content.exact[text]?.let { return it }
        content.exact[text.trim()]?.let { return it }
        var best: String? = null
        var specificity = 0
        for (char in text.toSet()) for (template in content.patterns[char].orEmpty()) {
            if (template.specificity <= specificity) break
            val rendered = template.render(text, content.exact) ?: continue
            best = rendered
            specificity = template.specificity
        }
        if (best != null) return best
        // Some recommendations join independently authored sentences at runtime.
        val sentences = text.split(Regex("(?<=。|！|？)")).map(String::trim).filter(String::isNotBlank)
        if (sentences.size <= 1) return text
        val rendered = sentences.map { part ->
            if (han.containsMatchIn(part)) {
                val translated = english(part)
                if (translated == part) return text
                translated
            } else part
        }
        return rendered.joinToString(" ")
    }
}

@Composable
internal fun localizedCopy(text: String): String {
    val english = LocalConfiguration.current.locales[0]?.language == AppLanguage.EN
    return remember(text, english) { AppCopy.concise(if (english) AppCopy.english(text) else text) }
}
