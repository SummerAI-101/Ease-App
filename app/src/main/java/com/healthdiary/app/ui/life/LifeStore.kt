package com.healthdiary.app.ui.life

import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import com.healthdiary.app.data.AppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.DayOfWeek
import java.time.temporal.TemporalAdjusters
import java.util.UUID

data class LifeMoment(val id: String = UUID.randomUUID().toString(), val date: String,
    val state: String = "", val text: String = "", val photos: List<String> = emptyList(),
    val included: Boolean = false, val created: Long = System.currentTimeMillis(), val updated: Long = System.currentTimeMillis(), val time: String = "") {
    fun json() = JSONObject().put("id", id).put("date", date).put("state", state).put("text", text)
        .put("photos", JSONArray(photos)).put("included", included).put("created", created).put("updated", updated).put("time", time)
    companion object {
        fun from(o: JSONObject) = LifeMoment(o.getString("id"), o.getString("date"), o.optString("state"),
            o.optString("text"), strings(o.optJSONArray("photos")), o.optBoolean("included"), o.optLong("created"), o.optLong("updated", o.optLong("created")), o.optString("time"))
    }
}
data class LifeWork(val id: String = UUID.randomUUID().toString(), val title: String, val date: String,
    val end: String = date, val period: String = "day", val document: String, val collected: Boolean = false,
    val updated: Long = System.currentTimeMillis()) {
    fun json() = JSONObject().put("id", id).put("title", title).put("date", date).put("end", end)
        .put("period", period).put("document", document).put("collected", collected).put("updated", updated)
    companion object {
        fun from(o: JSONObject) = LifeWork(o.getString("id"), o.getString("title"), o.getString("date"),
            o.optString("end", o.getString("date")), o.optString("period", "day"), o.getString("document"),
            o.optBoolean("collected"), o.optLong("updated"))
    }
}
internal fun strings(a: JSONArray?): List<String> = if (a == null) emptyList() else (0 until a.length()).map { a.getString(it) }
internal fun objects(a: JSONArray?): List<JSONObject> = if (a == null) emptyList() else (0 until a.length()).map { a.getJSONObject(it) }

/** A separate, atomically replaced namespace: never migrates or deletes the v42 health database. */
class LifeStore(private val context: Context) {
    private val folder = File(context.filesDir, "life").apply { mkdirs() }
    private val atomic = AtomicFile(File(folder, "state.json"))
    companion object {
        private val lock = Any()
        val changes = MutableStateFlow(0L)
        private val idPattern = Regex("[a-zA-Z0-9_-]{1,80}")
        private val retained = java.util.concurrent.ConcurrentHashMap<String, String>()
    }
    fun snapshot(): JSONObject = synchronized(lock) {
        if (!atomic.baseFile.exists() && !File(atomic.baseFile.path + ".bak").exists()) JSONObject().put("version", 1)
        else JSONObject(atomic.openRead().bufferedReader().use { it.readText() }).also { require(it.optInt("version") == 1) { "生活数据版本暂不支持 原文件已保留" } }
    }
    private fun update(change: (JSONObject) -> Unit) = synchronized(lock) {
        val data = snapshot()
        change(data)
        val stream = atomic.startWrite()
        try { stream.write(data.toString().toByteArray(Charsets.UTF_8)); atomic.finishWrite(stream) }
        catch (t: Throwable) { atomic.failWrite(stream); throw t }
        changes.value++
    }
    fun moments(): List<LifeMoment> = objects(snapshot().optJSONArray("moments")).map(LifeMoment::from).sortedByDescending { it.created }
    fun works(): List<LifeWork> = objects(snapshot().optJSONArray("works")).map(LifeWork::from).sortedByDescending { it.updated }
    fun save(moment: LifeMoment) {
        require(idPattern.matches(moment.id))
        LocalDate.parse(moment.date)
        if (moment.time.isNotBlank()) java.time.LocalTime.parse(moment.time)
        require(moment.text.isNotBlank() || moment.state.isNotBlank() || moment.photos.isNotEmpty()) { "请留下一点内容" }
        update { o -> o.put("moments", JSONArray(objects(o.optJSONArray("moments")).filter { it.optString("id") != moment.id } + moment.json())) }
    }
    fun save(work: LifeWork) {
        require(idPattern.matches(work.id)); LocalDate.parse(work.date); LocalDate.parse(work.end)
        JSONObject(work.document)
        update { o -> o.put("works", JSONArray(objects(o.optJSONArray("works")).filter { it.optString("id") != work.id } + work.json())) }
    }
    fun delete(id: String, kind: String) = update { o ->
        require(kind in listOf("works", "moments", "days"))
        o.put(kind, JSONArray(objects(o.optJSONArray(kind)).filter { it.optString("id") != id }))
    }
    fun preferences(): JSONObject = snapshot().optJSONObject("preferences") ?: JSONObject()
    fun days(): List<ImportantDay> = objects(snapshot().optJSONArray("days")).map(ImportantDay::from).sortedWith(compareByDescending<ImportantDay> { it.pinned }.thenBy { it.date })
    fun save(day: ImportantDay) {
        require(idPattern.matches(day.id) && day.title.isNotBlank())
        LocalDate.parse(day.date)
        require(day.mode in listOf("until", "since"))
        update { o -> o.put("days", JSONArray(objects(o.optJSONArray("days")).filter { it.optString("id") != day.id } + day.json())) }
    }
    fun preference(key: String, value: Any) = update { o ->
        o.put("preferences", (o.optJSONObject("preferences") ?: JSONObject()).put(key, value))
    }
    fun hidden(): Set<String> = strings(snapshot().optJSONArray("hidden")).toSet()
    fun hide(id: String, hide: Boolean) = update { o ->
        val ids = strings(o.optJSONArray("hidden")).toMutableSet()
        if (hide) ids.add(id) else ids.remove(id)
        o.put("hidden", JSONArray(ids.toList()))
    }
    fun markShown(id: String) = update { o -> o.put("shown", (o.optJSONObject("shown") ?: JSONObject()).put(id, System.currentTimeMillis())) }
    fun eligible(id: String, now: Long = System.currentTimeMillis()): Boolean {
        val o = snapshot()
        return id !in strings(o.optJSONArray("hidden")) && now - (o.optJSONObject("shown")?.optLong(id) ?: 0L) >= 30L * 86400000
    }
    fun learn(template: String) = update { o ->
        if (o.optJSONObject("preferences")?.optBoolean("learning") != true) return@update
        val counts = o.optJSONObject("learned") ?: JSONObject()
        counts.put(template, counts.optInt(template) + 1)
        counts.put("hour_" + java.time.LocalTime.now().hour, counts.optInt("hour_" + java.time.LocalTime.now().hour) + 1)
        o.put("learned", counts)
    }
    fun resetLearning() = update { root ->
        root.remove("learned"); root.remove("shown")
        root.optJSONObject("preferences")?.let { prefs ->
            listOf("food", "exercise", "agenda", "review").forEach { prefs.remove(it + "_ignored") }
            prefs.remove("discovery_date"); prefs.remove("discovery_text")
        }
    }
    fun importAsset(uri: Uri): String {
        val dir = File(folder, "assets").apply { mkdirs() }
        val file = File(dir, UUID.randomUUID().toString() + ".img")
        try {
            context.contentResolver.openInputStream(uri).use { input ->
                requireNotNull(input) { "照片暂不可用" }
                file.outputStream().use { output ->
                    val buffer = ByteArray(8192); var total = 0L
                    while (true) { val n = input.read(buffer); if (n < 0) break; total += n
                        require(total <= 40L * 1024 * 1024) { "单张照片请小于 40MB" }; output.write(buffer, 0, n) }
                }
            }
            require(file.length() > 0) { "照片内容为空" }
            return "life/assets/" + file.name
        } catch (t: Throwable) { file.delete(); throw t }
    }
    fun resolve(path: String): String {
        val relative = when {
            path.startsWith("life/") -> path
            path.replace('\\', '/').contains("/life/") -> "life/" + path.replace('\\', '/').substringAfterLast("/life/")
            else -> return path
        }
        val file = File(context.filesDir, relative)
        require(file.canonicalPath.startsWith(folder.canonicalPath + File.separator)) { "素材路径无效" }
        return file.absolutePath
    }
    /** Make an independent asset at the first edit so deleting original health records cannot break a saved work. */
    fun retain(path: String): String {
        if (path.startsWith("life/")) return path
        val normalized = path.replace('\\', '/')
        if (normalized.contains("/life/")) return "life/" + normalized.substringAfterLast("/life/")
        val file = File(path)
        if (!file.isFile) {
            retained[file.canonicalPath]?.let { if (File(context.filesDir, it).isFile) return it }
            return importAsset(Uri.parse(path))
        }
        val cacheKey = file.canonicalPath + ":" + file.length() + ":" + file.lastModified()
        retained[cacheKey]?.let { if (File(context.filesDir, it).isFile) return it }
        val hash = java.security.MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input -> val buffer = ByteArray(8192); while (true) { val n = input.read(buffer); if (n < 0) break; hash.update(buffer, 0, n) } }
        val name = hash.digest().joinToString("") { "%02x".format(it) } + ".img"
        val target = File(folder, "assets/$name")
        synchronized(lock) {
            if (!target.exists()) { target.parentFile?.mkdirs(); val temp = File(target.path + ".tmp"); file.copyTo(temp, overwrite = true); check(temp.renameTo(target)) { "素材保存失败" } }
        }
        return "life/assets/$name".also { retained[cacheKey] = it; retained[file.canonicalPath] = it }
    }
    fun restore(incoming: JSONObject) {
        require(incoming.getInt("version") == 1) { "生活备份版本不支持" }
        val newMoments = objects(incoming.optJSONArray("moments")).map(LifeMoment::from)
        val newWorks = objects(incoming.optJSONArray("works")).map(LifeWork::from)
        val newDays = objects(incoming.optJSONArray("days")).map(ImportantDay::from)
        newDays.forEach { require(idPattern.matches(it.id) && it.title.isNotBlank() && it.mode in listOf("until", "since")); LocalDate.parse(it.date) }
        (newMoments.map { it.id } + newWorks.map { it.id }).forEach { require(idPattern.matches(it)) }
        newMoments.forEach { LocalDate.parse(it.date) }; newWorks.forEach { LocalDate.parse(it.date); JSONObject(it.document) }
        update { o ->
            o.put("days", JSONArray((objects(o.optJSONArray("days")).map(ImportantDay::from) + newDays).groupBy { it.id }.values.map { list -> list.maxBy { it.updated }.json() }))
            o.put("moments", JSONArray((objects(o.optJSONArray("moments")).map(LifeMoment::from) + newMoments).groupBy { it.id }.values.map { list -> list.maxBy { it.updated }.json() }))
            o.put("works", JSONArray((objects(o.optJSONArray("works")).map(LifeWork::from) + newWorks).groupBy { it.id }.values.map { list -> list.maxBy { it.updated }.json() }))
            o.put("hidden", JSONArray((strings(o.optJSONArray("hidden")) + strings(incoming.optJSONArray("hidden"))).distinct()))
            val prefs = incoming.optJSONObject("preferences") ?: JSONObject()
            listOf("food", "exercise", "agenda", "review").forEach { prefs.put(it + "_enabled", false) }
            o.put("preferences", prefs)
            incoming.optJSONObject("learned")?.let { o.put("learned", it) }
            val shown = o.optJSONObject("shown") ?: JSONObject()
            incoming.optJSONObject("shown")?.let { previous -> previous.keys().forEach { key -> shown.put(key, maxOf(shown.optLong(key), previous.optLong(key))) } }
            o.put("shown", shown)
        }
    }
}

data class LifeSource(val id: String, val date: String, val text: String, val photo: String? = null, val kind: String, val time: String = "")
data class LifeRange(val start: LocalDate, val end: LocalDate) {
    fun contains(date: String) = date >= start.toString() && date <= end.toString()
    companion object {
        fun of(date: LocalDate, period: String): LifeRange = when (period) {
            "week" -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).let { LifeRange(it, it.plusDays(6)) }
            "month" -> LifeRange(date.withDayOfMonth(1), date.withDayOfMonth(date.lengthOfMonth()))
            "year" -> LifeRange(date.withDayOfYear(1), date.withDayOfYear(date.lengthOfYear()))
            else -> LifeRange(date, date)
        }
    }
}
suspend fun lifeSources(container: AppContainer, range: LifeRange, timeline: Boolean = false): List<LifeSource> = withContext(Dispatchers.IO) {
    val r = container.repository
    val foods = r.foodRecordDao.getAll().filter { range.contains(it.date) }.map {
        LifeSource("food:" + it.uid.ifBlank { it.id.toString() }, it.date, "${when(it.mealType) { "breakfast" -> "早餐"; "lunch" -> "午餐"; "dinner" -> "晚餐"; else -> "加餐" }} · ${it.foodName}", it.imagePath, "food", recordedLifeTime(it.createdAt, it.date)) }
    val exercise = r.exerciseDao.getAllRecords().filter { range.contains(it.date) }.map {
        LifeSource("exercise:" + it.uid.ifBlank { it.id.toString() }, it.date,
            "${it.exerciseName}" + if (it.steps > 0) " ${it.steps}步" else " ${it.minutes.toInt()}分钟", kind = "exercise", time = recordedLifeTime(it.createdAt, it.date)) }
    // Only custom agenda entries: automatic workout/weight mirrors must never count a second time.
    val agenda = r.agendaItemDao.getAll().filter { range.contains(it.date) && it.source == "custom" && it.hidden == 0 }.map {
        LifeSource("agenda:" + it.uid.ifBlank { it.id.toString() }, it.date,
            (if (it.done == 1) "已完成 · " else "") + it.title, kind = "agenda", time = runCatching { java.time.LocalTime.parse(it.timeHhmm).format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")) }.getOrDefault("")) }
    val moments = LifeStore(container.appContext).moments().filter { range.contains(it.date) && (timeline || it.included) }.flatMap { m ->
        listOf(LifeSource("moment:" + m.id, m.date, listOf(m.state, m.text).filter { it.isNotBlank() }.joinToString(" · "), m.photos.firstOrNull()?.let { LifeStore(container.appContext).resolve(it) }, "moment")) +
            m.photos.drop(1).mapIndexed { i, photo -> LifeSource("moment:${m.id}:photo:$i", m.date, "", LifeStore(container.appContext).resolve(photo), "photo") }
    }
    ((if (timeline) foods else emptyList()) + exercise + agenda + (if (timeline) emptyList() else moments)).distinctBy { it.id }.sortedWith(compareBy({ it.date }, { it.time.ifBlank { "99:99" } }, { it.id }))
}

internal fun recordedLifeTime(timestamp: Long, date: String): String = if (timestamp <= 0) "" else runCatching {
    val local = java.time.Instant.ofEpochMilli(timestamp).atZone(java.time.ZoneId.systemDefault())
    if (local.toLocalDate().toString() == date) local.toLocalTime().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")) else ""
}.getOrDefault("")
