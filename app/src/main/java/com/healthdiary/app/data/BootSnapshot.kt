package com.healthdiary.app.data

import android.content.Context
import android.content.res.Configuration
import androidx.core.content.edit

/**
 * **冷启动首帧**要用的那几个设置的一份同步副本。
 *
 * ## 为什么需要它
 *
 * 全部设置都存在 DataStore 里，而 **DataStore 只有异步 API**（没有同步读，
 * `runBlocking` 会阻塞首帧、得不偿失）。所以 `MainActivity` 里那些
 * `collectAsState(initial = 默认值)` 在**第一帧**拿到的永远是默认值：
 *
 * - `themeId` 的默认值是 `AppTheme.DEFAULT_ID` = **液态玻璃**，
 *   于是选了暖白/纯白的用户冷启动时会先看到一帧蓝紫渐变+色斑，再跳成自己的主题；
 * - `themeMode` 的默认值是「跟随系统」，于是「选浅色但系统是深色」的人会先闪一帧深色。
 *
 * 这份快照就是给首帧用的：**SharedPreferences 是同步的**，在 `onCreate` 里、
 * `setContent` 之前读出来，直接当作 `collectAsState` 的 `initial`。首帧即真值，
 * 之后的响应式更新（DataStore → Flow）一行都不用改。
 *
 * ## 为什么另开一个 SharedPreferences，而不是把设置都搬过来
 *
 * DataStore 的好处（类型安全、事务、跨进程一致）是给**运行时**用的；
 * 这里要的只是「上一次的值，开机立刻能读到」。另开一份的好处是
 * **搬错了不影响正主** —— 快照丢了最坏也就是退回原来的「闪一下」。
 *
 * ⚠️ **写的时候必须和 DataStore 一起写**（见 `SettingsStore` 里各 setter）。
 * 只写 DataStore 的话，快照永远停在旧值，冷启动会一直用错的初始值 ——
 * 而且**不会报错**，只是「改了设置，重启后第一帧还是老的」。
 *
 * ## 缺省值必须与 DataStore 的兜底一致
 *
 * 两边对不上就会重新制造它要修的那个问题。所以两边的默认值都取自
 * [SceneDefaults]（唯一出处），**不各抄一份**。
 */
object BootSnapshot {

    private const val PREF = "ease_boot"

    /** 首帧真正会用到的那几项。**只放这几个键**，别把它扩成第二份 SettingsStore */
    data class Value(
        val themeMode: String,
        val themeId: String,
        val glassBlur: Boolean,
        val bgImagePath: String,
        val bgOpacity: Float,
        val bgOverlay: Float,
        val bgScale: String,
        val bgTexture: String,
        val wallpaperStyle: String = "auto",
        val wallpaperX: Float = .5f,
        val wallpaperY: Float = .5f,
        val wallpaperAlpha: Float = .86f,
        val homeWeightProgressVisible: Boolean = true,
        val homeAgendaVisible: Boolean = true,
        val wallpaperSoft: Boolean = false,
        val lastLoggedIn: Boolean? = null,
        val lastGuestAllowed: Boolean = true
    ) {
        /** 首帧该用深色还是浅色 —— 由保存的外观模式 + 系统当前值算出来 */
        fun dark(context: Context): Boolean = when (themeMode) {
            SettingsStore.ThemeMode.DARK -> true
            SettingsStore.ThemeMode.LIGHT -> false
            else -> (context.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        }
    }

    /** 没写过快照时（首次安装、或升级上来的老用户）给出的值 —— **就是原来的首帧行为** */
    fun defaults() = Value(
        themeMode = SceneDefaults.THEME_MODE,
        themeId = SceneDefaults.THEME_ID,
        glassBlur = SceneDefaults.GLASS_BLUR,
        bgImagePath = "",
        bgOpacity = SceneDefaults.BG_OPACITY,
        bgOverlay = SceneDefaults.BG_OVERLAY,
        bgScale = SceneDefaults.BG_SCALE,
        bgTexture = SceneDefaults.BG_TEXTURE
    )

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    /** 同步读。**在 `setContent` 之前调用**，别放进协程里 */
    fun read(context: Context): Value {
        val p = prefs(context)
        val d = defaults()
        return Value(
            themeMode = p.getString(K_THEME_MODE, null) ?: d.themeMode,
            themeId = p.getString(K_THEME_ID, null) ?: d.themeId,
            glassBlur = p.getBoolean(K_GLASS_BLUR, d.glassBlur),
            bgImagePath = p.getString(K_BG_IMAGE_PATH, null) ?: d.bgImagePath,
            bgOpacity = p.getFloat(K_BG_OPACITY, d.bgOpacity),
            bgOverlay = p.getFloat(K_BG_OVERLAY, d.bgOverlay),
            bgScale = p.getString(K_BG_SCALE, null) ?: d.bgScale,
            bgTexture = p.getString(K_BG_TEXTURE, null) ?: d.bgTexture,
            homeWeightProgressVisible = p.getBoolean("home_weight_progress_visible", true),
            homeAgendaVisible = p.getBoolean("home_agenda_visible", d.homeAgendaVisible),
            wallpaperStyle = p.getString("wallpaper_style_v2", "auto") ?: "auto",
            wallpaperX = p.getFloat("wallpaper_x", .5f), wallpaperY = p.getFloat("wallpaper_y", .5f),
            wallpaperAlpha = p.getFloat("wallpaper_alpha", .86f), wallpaperSoft = p.getBoolean("wallpaper_soft", false),
            lastLoggedIn = when (p.getInt(K_LOGGED_IN, -1)) { 1 -> true; 0 -> false; else -> null },
            lastGuestAllowed = p.getBoolean(K_GUEST_ALLOWED, true)
        )
    }

    /**
     * 把当前值整份写回快照。**逐键写、不做 clear**，未传入的设置会保留。
     *
     * ⚠️ 这个和下面各 setter 的单项写**不是重复**：setter 管「用户改了设置的那一刻」，
     * 这里管的是**升级上来的老用户** —— 他们的快照是空的，只靠 setter 的话
     * 得等到下次改设置才补上，在那之前每次冷启动都会闪一下（正是这次要修的问题）。
     * 首帧起来之后由 `MainActivity` 调一次，快照从此就一直是最新的。
     */
    fun write(
        context: Context,
        themeMode: String,
        themeId: String,
        glassBlur: Boolean,
        bgTexture: String
    ) {
        prefs(context).edit {
            putString(K_THEME_MODE, themeMode)
            putString(K_THEME_ID, themeId)
            putBoolean(K_GLASS_BLUR, glassBlur)
            putString(K_BG_TEXTURE, bgTexture)
        }
    }

    // ---- 写。**每一项都对应 SettingsStore 里的一个 setter**，那边改了这边要跟上 ----

    fun putThemeMode(context: Context, v: String) = prefs(context).edit { putString(K_THEME_MODE, v) }
    fun putThemeId(context: Context, v: String) = prefs(context).edit { putString(K_THEME_ID, v) }
    fun putGlassBlur(context: Context, v: Boolean) = prefs(context).edit { putBoolean(K_GLASS_BLUR, v) }
    fun putBgImagePath(context: Context, v: String) = prefs(context).edit { putString(K_BG_IMAGE_PATH, v) }
    fun putBgOpacity(context: Context, v: Float) = prefs(context).edit { putFloat(K_BG_OPACITY, v) }
    fun putBgOverlay(context: Context, v: Float) = prefs(context).edit { putFloat(K_BG_OVERLAY, v) }
    fun putBgScale(context: Context, v: String) = prefs(context).edit { putString(K_BG_SCALE, v) }
    fun putBgTexture(context: Context, v: String) = prefs(context).edit { putString(K_BG_TEXTURE, v) }

    fun putHomeVisibility(context: Context, key: String, visible: Boolean) = prefs(context).edit { putBoolean(key, visible) }

    fun putWallpaperStyle(context: Context, value: String) = prefs(context).edit { putString("wallpaper_style_v2", value) }
    fun putWallpaperPosition(context: Context, x: Float, y: Float) = prefs(context).edit { putFloat("wallpaper_x", x); putFloat("wallpaper_y", y) }
    fun putWallpaperAlpha(context: Context, value: Float) = prefs(context).edit { putFloat("wallpaper_alpha", value) }
    fun putWallpaperSoft(context: Context, value: Boolean) = prefs(context).edit { putBoolean("wallpaper_soft", value) }
    fun putLoggedIn(context: Context, loggedIn: Boolean) = prefs(context).edit { putInt(K_LOGGED_IN, if (loggedIn) 1 else 0) }
    fun putGuestAllowed(context: Context, allowed: Boolean) = prefs(context).edit { putBoolean(K_GUEST_ALLOWED, allowed) }

    private const val K_THEME_MODE = "theme_mode"
    private const val K_THEME_ID = "theme_id"
    private const val K_GLASS_BLUR = "glass_blur"
    private const val K_BG_IMAGE_PATH = "bg_image_path"
    private const val K_BG_OPACITY = "bg_opacity"
    private const val K_BG_OVERLAY = "bg_overlay"
    private const val K_BG_SCALE = "bg_scale"
    private const val K_BG_TEXTURE = "bg_texture"
    private const val K_LOGGED_IN = "boot_logged_in"
    private const val K_GUEST_ALLOWED = "boot_guest_allowed"
}
