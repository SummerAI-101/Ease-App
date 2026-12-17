package com.healthdiary.app.ui.diet

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Share-only edits, saved by date without changing the original food records. */
internal data class DietPosterDraft(
    val excluded: List<Long> = emptyList(), val foodOrder: List<Long> = emptyList(),
    val foodEdits: String = "{}", val title: String = "", val caption: String = "",
    val style: PosterStyle = PosterStyle.NOTEBOOK,
    val dates: Boolean = true, val calories: Boolean = true,
    val grams: Boolean = false, val prices: Boolean = false,
    val journalVariant: PosterLayout.JournalVariant = PosterLayout.JournalVariant.S_SHAPE,
    val names: PosterLayout.NameStyle = PosterLayout.NameStyle.PLAIN,
    val arcAbove: Boolean = true, val curve: Float = .55f,
    val arrangement: Int = 0, val decorations: Boolean = true,
    val notebookMeals: Boolean = false
) {
    fun json(): String = JSONObject().put("version", 1)
        .put("excluded", JSONArray(excluded)).put("order", JSONArray(foodOrder)).put("edits", foodEdits)
        .put("title", title).put("caption", caption).put("style", style.name)
        .put("dates", dates).put("notebookMeals", notebookMeals)
        .put("calories", calories).put("grams", grams).put("prices", prices)
        .put("journal", journalVariant.name).put("names", names.name).put("above", arcAbove)
        .put("curve", curve.toDouble()).put("arrangement", arrangement).put("decorations", decorations).toString()

    companion object {
        fun parse(json: String?): DietPosterDraft = runCatching {
            val o = JSONObject(json ?: "{}")
            fun ids(key: String): List<Long> = o.optJSONArray(key)?.let { a ->
                (0 until a.length()).map { a.optLong(it) }.filter { it > 0 }.distinct()
            }.orEmpty()
            DietPosterDraft(ids("excluded"), ids("order"), o.optString("edits", "{}"),
                o.optString("title").take(40), o.optString("caption").take(240),
                runCatching { PosterStyle.valueOf(o.optString("style")) }.getOrDefault(PosterStyle.NOTEBOOK),
                o.optBoolean("dates", true), o.optBoolean("calories", true), o.optBoolean("grams"), o.optBoolean("prices"),
                runCatching { PosterLayout.JournalVariant.valueOf(o.optString("journal")) }.getOrDefault(PosterLayout.JournalVariant.S_SHAPE),
                runCatching { PosterLayout.NameStyle.valueOf(o.optString("names")) }.getOrDefault(PosterLayout.NameStyle.PLAIN),
                o.optBoolean("above", true), o.optDouble("curve", .55).toFloat().let { if (it.isFinite()) it.coerceIn(.15f, 1f) else .55f },
                o.optInt("arrangement").coerceIn(0, 3), o.optBoolean("decorations", true),
                o.optBoolean("notebookMeals", o.has("dates") && o.optBoolean("dates")))
        }.getOrDefault(DietPosterDraft())
    }
}

internal class DietPosterDraftStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("diet_poster_drafts", Context.MODE_PRIVATE)
    fun load(date: String): DietPosterDraft = DietPosterDraft.parse(preferences.getString(date, null))
    fun save(date: String, draft: DietPosterDraft) {
        val json = draft.json()
        if (preferences.getString(date, null) != json) preferences.edit().putString(date, json).apply()
    }
}
