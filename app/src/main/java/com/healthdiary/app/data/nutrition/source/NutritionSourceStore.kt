package com.healthdiary.app.data.nutrition.source

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject

/** 独立的一个 DataStore 文件。**不塞进 SettingsStore**：营养数据源是新功能，出问题不该牵连主设置 */
private val Context.nutritionDataStore by preferencesDataStore(name = "nutrition_sources")

/**
 * [UnifiedNutritionEngine] 真正用到的那几个口子。
 *
 * ## 为什么要单独抽一个接口
 *
 * 引擎的核心行为 ——「本地库没命中时**真的会去问已启用的外部源**」——
 * 是这个功能存在的全部理由，却一直没法单测：实现要 `Context`，JVM 单测里造不出来。
 * 于是「配了 Key、也测通了，但识别时压根没被调用」这种最要命的错，测试**抓不到**。
 * 抽成接口后可以塞一个假的进去，把顺序、开关、缓存这几条钉死在测试里。
 *
 * 只列**引擎用到的**方法。不放 `saveKey` / `setEnabled` 这类配置口子 ——
 * 引擎是「只读 + 写缓存」的角色，不该顺带拿到改配置的能力。
 */
interface NutritionSourceAccess {
    /** 所有源的当前状态（有没有 Key / 开没开） */
    suspend fun snapshot(): Map<NutritionSourceId, NutritionSourceState>

    /** 取明文 Key 去发请求；空串 = 没配 */
    suspend fun plainKey(id: NutritionSourceId): String

    /** 上次查到的结果（断网时的唯一依靠）；没有返回 null */
    suspend fun cachedLookup(key: String): NutritionSourceStore.CachedEntry?

    /** 缓存一条成功结果 */
    suspend fun putCache(key: String, e: NutritionSourceStore.CachedEntry)

    /** 记录一次调用结果 */
    suspend fun setStatus(id: NutritionSourceId, status: SourceStatus, at: Long)

    suspend fun setBooheeStatus(keyCipher: String, status: SourceStatus, at: Long) =
        setStatus(NutritionSourceId.BOOHEE, status, at)
}

/**
 * 营养数据源的配置存储。
 *
 * ## 存的是什么
 *
 * 一张 JSON 表：`sourceId → { on, key, at, st }`。
 * - `key` 是 **[SecureKeyStore.encrypt] 的密文**，不是明文（见那个类的注释）
 * - 结构用 JSON 而不是给每个源开两个 Preferences key，是因为源的数量会变
 *   （以后加日本、欧洲的库），JSON 表加一个枚举值就能用，不用改存储层
 *
 * ## 读的时候会解密
 *
 * [states] 只给出「有没有 Key / 开没开 / 上次什么状态」——
 * **密文本身不给界面**。要真用 Key 时走 [plainKey]，它单独解密、单独返回，
 * 调用方拿到就用、不要往 UI 状态里塞。
 */
class NutritionSourceStore(private val context: Context, private val store: androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences> = context.nutritionDataStore) : NutritionSourceAccess {
    suspend fun exportPortable(): JSONObject {
        val p = store.data.first()
        val states = JSONObject(p[keyStates] ?: "{}")
        states.keys().forEach { states.getJSONObject(it).remove("key") }
        return JSONObject().put("states", states).put("cache", p[keyCache] ?: "{}")
    }
    suspend fun restorePortable(data: JSONObject) {
        val incoming = data.getJSONObject("states")
        store.edit { p ->
            val old = JSONObject(p[keyStates] ?: "{}")
            incoming.keys().forEach { name ->
                incoming.getJSONObject(name).put("key", old.optJSONObject(name)?.optString("key") ?: "")
            }
            p[keyStates] = incoming.toString()
            p[keyCache] = data.getString("cache")
        }
    }


    private val keyStates = stringPreferencesKey("states")
    private val keyCache = stringPreferencesKey("cache")

    private fun readStateMap(raw: String?): MutableMap<String, NutritionSourceState> {
        val out = LinkedHashMap<String, NutritionSourceState>()
        if (raw.isNullOrBlank()) return out
        runCatching {
            val o = JSONObject(raw)
            val keys = o.keys()
            while (keys.hasNext()) {
                val k = keys.next().toString()
                val v = o.optJSONObject(k) ?: continue
                out[k] = NutritionSourceState(
                    enabled = v.optBoolean("on", false),
                    keyCipher = v.optString("key", ""),
                    lastCheckedAt = v.optLong("at", 0L),
                    lastStatus = runCatching { SourceStatus.valueOf(v.optString("st", "UNTESTED")) }
                        .getOrDefault(SourceStatus.UNTESTED)
                )
            }
        }
        return out
    }

    private fun defaultState(id: NutritionSourceId) =
        NutritionSourceState(enabled = id.defaultEnabled && id.configurable)

    /** 所有源的当前状态。表里没有的用默认值补上 —— 新加一个源不需要迁移数据 */
    val states: Flow<Map<NutritionSourceId, NutritionSourceState>> =
        store.data.map { p ->
            val raw = readStateMap(p[keyStates])
            NutritionSourceId.entries.associateWith { id -> raw[id.name] ?: defaultState(id) }
        }

    suspend fun stateOf(id: NutritionSourceId): NutritionSourceState =
        states.first()[id] ?: defaultState(id)

    override suspend fun snapshot(): Map<NutritionSourceId, NutritionSourceState> = states.first()

    private suspend fun mutate(id: NutritionSourceId, block: (NutritionSourceState) -> NutritionSourceState) {
        store.edit { p ->
            val map = readStateMap(p[keyStates])
            val cur = map[id.name] ?: defaultState(id)
            map[id.name] = block(cur)
            val o = JSONObject()
            map.forEach { (k, s) ->
                o.put(
                    k, JSONObject()
                        .put("on", s.enabled)
                        .put("key", s.keyCipher)
                        .put("at", s.lastCheckedAt)
                        .put("st", s.lastStatus.name)
                )
            }
            p[keyStates] = o.toString()
        }
    }

    /**
     * 存 Key。**明文进来、密文出去** —— 这是唯一接受明文的入口。
     *
     * ⚠️ 加密失败时**直接放弃**，不做任何降级（不回退明文、不存空串占位）：
     * 宁可让用户看到「保存失败」，也不能让明文悄悄落盘。
     * @return true = 已加密保存
     */
    suspend fun saveKey(id: NutritionSourceId, plainKey: String): Boolean {
        val trimmed = plainKey.trim()
        if (trimmed.isEmpty()) return false
        val cipher = SecureKeyStore.encrypt(trimmed) ?: return false
        mutate(id) {
            // 换了 Key，上次的测试结果就失效了 —— 不重置的话界面会显示「连接正常」，
            // 而那个结论是拿**旧 Key** 得出来的
            it.copy(enabled = id == NutritionSourceId.BOOHEE || it.enabled,
                keyCipher = cipher, lastStatus = SourceStatus.UNTESTED, lastCheckedAt = 0L)
        }
        return true
    }

    /** 删除 Key。顺带关掉这个源 —— 留着「已启用但没有 Key」的状态只会让它在识别时静默失败 */
    suspend fun deleteKey(id: NutritionSourceId) = mutate(id) {
        it.copy(keyCipher = "", enabled = false, lastStatus = SourceStatus.UNTESTED, lastCheckedAt = 0L)
    }

    /** 启用 / 停用 */
    suspend fun setEnabled(id: NutritionSourceId, on: Boolean) = mutate(id) {
        it.copy(enabled = on && id.configurable)
    }

    /** 记录一次测试结果 */
    override suspend fun setStatus(id: NutritionSourceId, status: SourceStatus, at: Long) = mutate(id) {
        it.copy(lastStatus = status, lastCheckedAt = at)
    }

    override suspend fun setBooheeStatus(keyCipher: String, status: SourceStatus, at: Long) =
        mutate(NutritionSourceId.BOOHEE) { state ->
            when {
                state.keyCipher != keyCipher -> state
                state.booheeDailyLimitReached(at) -> state
                state.lastStatus == status && status !in setOf(SourceStatus.RATE_LIMITED, SourceStatus.DAILY_LIMIT) -> state
                else -> state.copy(lastStatus = status, lastCheckedAt = at)
            }
        }

    /**
     * 取**明文** Key 用于发请求。
     * @return 空串 = 没配 / 解不开（换过设备、Keystore 被清）。调用方按「没配」处理
     */
    override suspend fun plainKey(id: NutritionSourceId): String {
        val cipher = stateOf(id).keyCipher
        if (cipher.isBlank()) return ""
        val plain = SecureKeyStore.decrypt(cipher)
        if (plain.isNullOrBlank()) {
            // 解不开就把状态如实标成「Key 无效」，别让用户对着一个永远失败的开关发呆
            setStatus(id, SourceStatus.BAD_KEY, System.currentTimeMillis())
            return ""
        }
        return plain
    }

    /** 给界面显示的脱敏 Key；没配返回空串 */
    suspend fun maskedKey(id: NutritionSourceId): String {
        val plain = plainKey(id)
        return if (plain.isBlank()) "" else SecureKeyStore.mask(plain)
    }

    // ================= 查询结果缓存 =================

    /**
     * 外部源查到的结果缓存（**无网络时靠它**）。
     *
     * ⚠️ 只缓存**成功**的条目 —— 缓存「查不到」会让一条后来才被 USDA 收录的食物
     * 永远查不到，而用户完全不知道为什么。
     */
    override suspend fun cachedLookup(key: String): CachedEntry? {
        val raw = store.data.first()[keyCache] ?: return null
        return runCatching {
            val o = JSONObject(raw).optJSONObject(key) ?: return null
            CachedEntry(
                name = o.getString("n"),
                kcal = o.getDouble("k").toFloat(),
                protein = o.getDouble("p").toFloat(),
                carb = o.getDouble("c").toFloat(),
                fat = o.getDouble("f").toFloat(),
                category = o.optString("cat", "其他"),
                source = o.optString("src", ""),
                at = o.optLong("at", 0L)
            )
        }.getOrNull()
    }

    override suspend fun putCache(key: String, e: CachedEntry) {
        store.edit { p ->
            val o = runCatching { JSONObject(p[keyCache] ?: "{}") }.getOrElse { JSONObject() }
            o.put(
                key, JSONObject()
                    .put("n", e.name).put("k", e.kcal.toDouble()).put("p", e.protein.toDouble())
                    .put("c", e.carb.toDouble()).put("f", e.fat.toDouble())
                    .put("cat", e.category).put("src", e.source).put("at", e.at)
            )
            // 上限 300 条，超了就丢最早的。不做 LRU —— 这里只需要「别无限长大」
            if (o.length() > 300) {
                val sorted = o.keys().asSequence().toList()
                    .sortedBy { o.getJSONObject(it).optLong("at", 0L) }
                sorted.take(o.length() - 300).forEach { o.remove(it) }
            }
            p[keyCache] = o.toString()
        }
    }

    data class CachedEntry(
        val name: String, val kcal: Float, val protein: Float, val carb: Float, val fat: Float,
        val category: String, val source: String, val at: Long
    )
}
