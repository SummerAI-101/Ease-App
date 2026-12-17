package com.healthdiary.app.ui.life

import org.json.JSONObject
import java.time.LocalDate

/** Validate all non-regenerable life data before restoring files or touching the health database. */
fun validateLifeBackup(data: JSONObject, exists: (String) -> Boolean = { true }) {
    require(data.getInt("version") == 1) { "生活备份版本不支持" }
    fun asset(path: String) {
        require(path.matches(Regex("life/assets/[a-zA-Z0-9_.-]+"))) { "生活素材路径无效" }
        require(exists(path)) { "生活备份缺少照片素材" }
    }
    val ids = HashSet<String>()
    objects(data.optJSONArray("moments")).forEach { o ->
        val moment = LifeMoment.from(o)
        require(ids.add(moment.id) && moment.id.matches(Regex("[a-zA-Z0-9_-]{1,80}")))
        LocalDate.parse(moment.date); moment.photos.forEach(::asset)
        if (moment.time.isNotBlank()) java.time.LocalTime.parse(moment.time)
    }
    ids.clear()
    objects(data.optJSONArray("works")).forEach { o ->
        val work = LifeWork.from(o)
        require(ids.add(work.id) && work.id.matches(Regex("[a-zA-Z0-9_-]{1,80}")))
        require(LocalDate.parse(work.end) >= LocalDate.parse(work.date))
        val document = JSONObject(work.document)
        val pages = objects(document.optJSONArray("pages")).ifEmpty { listOf(document) }
        require(pages.size in 1..1000)
        pages.forEach { page ->
            require(page.getDouble("aspect") in .15..4.0)
            objects(page.getJSONArray("items")).forEach { item ->
                val image = item.optString("imageUri")
                if (image.isNotBlank()) asset(image)
                require(item.getString("type") in listOf("TEXT", "STICKER", "SHAPE"))
            }
        }
    }
    ids.clear()
    objects(data.optJSONArray("days")).forEach { o ->
        val day = ImportantDay.from(o)
        require(ids.add(day.id) && day.id.matches(Regex("[a-zA-Z0-9_-]{1,80}")))
        require(day.title.isNotBlank() && day.mode in listOf("until", "since"))
        LocalDate.parse(day.date)
        if (day.photo.isNotBlank()) asset(day.photo)
    }
}
