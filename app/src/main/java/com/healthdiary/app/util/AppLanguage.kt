package com.healthdiary.app.util

import android.content.Context
import android.content.res.Configuration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * App 语言（跟随系统 / 简体中文 / English）。
 *
 * 启动期在 `attachBaseContext` 里按保存的语言包一层 Context（保证冷启动首帧即目标语言），
 * 运行期切换语言时通过 [changes] 驱动 Compose `LocalConfiguration` 与 `MainActivity.getResources()`
 * 原地切换，避免 `Activity.recreate()` 导致的整屏闪烁。
 */
object AppLanguage {

    const val SYSTEM = "system"
    const val ZH = "zh"
    const val EN = "en"

    private const val PREF = "ease_locale"
    private const val KEY = "app_language"

    /** 所有可选值，顺序即界面上的顺序 */
    val OPTIONS = listOf(SYSTEM, ZH, EN)

    private val _changes = MutableStateFlow<String?>(null)
    val changes: StateFlow<String?> = _changes.asStateFlow()

    fun current(context: Context): String {
        val stored = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getString(KEY, SYSTEM)
            ?.takeIf { it in OPTIONS }
            ?: SYSTEM
        if (_changes.value == null) {
            _changes.value = stored
        }
        return stored
    }

    fun set(context: Context, tag: String) {
        val valid = tag.takeIf { it in OPTIONS } ?: SYSTEM
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY, valid).apply()
        Locale.setDefault(resolveLocale(valid))
        _changes.value = valid
    }

    private fun localeOf(tag: String): Locale? = when (tag) {
        ZH -> Locale.SIMPLIFIED_CHINESE
        EN -> Locale.ENGLISH
        else -> null
    }

    fun resolveLocale(tag: String): Locale =
        localeOf(tag) ?: android.content.res.Resources.getSystem().configuration.locales[0]

    fun localizedConfiguration(base: Configuration, tag: String): Configuration {
        val locale = resolveLocale(tag)
        return Configuration(base).apply {
            setLocale(locale)
            setLocales(android.os.LocaleList(locale))
        }
    }

    fun isEnglish(context: Context): Boolean =
        resolveLocale(current(context)).language == EN

    /**
     * 按目标语言包一层 Context。跟随系统时保留原 Context，并恢复供日期格式化使用的系统区域。
     */
    fun wrap(base: Context, tag: String): Context {
        val locale = resolveLocale(tag)
        Locale.setDefault(locale)
        if (tag == SYSTEM) return base
        return base.createConfigurationContext(localizedConfiguration(base.resources.configuration, tag))
    }
}
