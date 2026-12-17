package com.healthdiary.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.rememberGraphicsLayer
import com.healthdiary.app.ui.components.BackdropLayerSource
import com.healthdiary.app.ui.components.LocalRootBackdropLayer
import com.healthdiary.app.ui.components.recordBackdropLayer
import com.healthdiary.app.data.BootSnapshot
import com.healthdiary.app.data.SettingsStore
import com.healthdiary.app.ui.HealthDiaryRoot
import com.healthdiary.app.ui.theme.AppTheme
import com.healthdiary.app.ui.theme.BgTexture
import com.healthdiary.app.ui.theme.HealthDiaryTheme
import com.healthdiary.app.ui.theme.LocalAppTheme
import com.healthdiary.app.ui.theme.LocalGlassBlur
import com.healthdiary.app.ui.theme.LocalHazeState
import com.healthdiary.app.ui.components.GlassBackground
import dev.chrisbanes.haze.HazeState
import android.os.Build
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.HazeStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import com.healthdiary.app.ui.components.EaseBackground
import com.healthdiary.app.util.AppLanguage

class MainActivity : ComponentActivity() {
    override fun onStart() {
        super.onStart()
        val app = application as HealthDiaryApp
        if (!app.packageTrusted) return
        val container = app.container
        lifecycleScope.launch(Dispatchers.IO) {
            if (container.dailyActivityCapture.state.value.enabled) {
                com.healthdiary.app.ui.notify.PaymentNotificationListener.refreshDailyActivity(container.appContext)
            }
            if (androidx.core.app.NotificationManagerCompat.from(this@MainActivity).areNotificationsEnabled()) {
                com.healthdiary.app.ui.notify.XiaoyiCare.changed(applicationContext)
            }
        }
    }

    val incomingReminderIntent = kotlinx.coroutines.flow.MutableStateFlow<android.content.Intent?>(null)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingReminderIntent.value = intent
    }


    /** Debug builds can override the theme for UI verification. */
    private fun debugOverride(key: String): Int {
        if (!BuildConfig.DEBUG) return -1
        return runCatching {
            android.provider.Settings.Global.getInt(contentResolver, key, -1)
        }.getOrDefault(-1)
    }
    private var activeLanguageTag: String? = null
    private var cachedLanguageTag: String? = null
    private var cachedBaseConfig: android.content.res.Configuration? = null
    private var cachedLocalizedResources: android.content.res.Resources? = null
    private var resolvingLocalizedResources: Boolean = false

    override fun getResources(): android.content.res.Resources {
        val baseRes = super.getResources()
        val tag = activeLanguageTag ?: return baseRes
        val base = baseContext ?: return baseRes
        if (resolvingLocalizedResources) return baseRes
        val baseConfig = baseRes.configuration
        val cached = cachedLocalizedResources
        if (cached != null && cachedLanguageTag == tag && cachedBaseConfig == baseConfig) {
            return cached
        }
        resolvingLocalizedResources = true
        return try {
            val localizedConfig = AppLanguage.localizedConfiguration(baseConfig, tag)
            val localizedRes = base.createConfigurationContext(localizedConfig).resources
            cachedLanguageTag = tag
            cachedBaseConfig = android.content.res.Configuration(baseConfig)
            cachedLocalizedResources = localizedRes
            localizedRes
        } finally {
            resolvingLocalizedResources = false
        }
    }

    /**
     * 在 Activity 建起来之前把语言塞进去，保证冷启动首帧即目标语言。
     * 运行期切换语言由 [AppLanguage.changes] + `LocalConfiguration` + [getResources] 原地完成，不触发 `recreate()`。
     */
    override fun attachBaseContext(newBase: android.content.Context) {
        val tag = AppLanguage.current(newBase)
        activeLanguageTag = tag
        super.attachBaseContext(AppLanguage.wrap(newBase, tag))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        if (!(application as HealthDiaryApp).packageTrusted) {
            super.onCreate(savedInstanceState)
            setContentView(android.widget.TextView(this).apply {
                text = "安装包校验未通过\n请使用开发者提供的原版安装包更新。\n现有记录不会被删除。"
                textSize = 18f
                gravity = android.view.Gravity.CENTER
                setPadding(32, 32, 32, 32)
            })
            return
        }
        // Activity 窗口和 Compose 首帧先采用上次保存的外观，DataStore 加载后继续同步。
        val boot = (application as HealthDiaryApp).container.boot
        val bootDark = boot.dark(this)
        setTheme(if (bootDark) R.style.Theme_HealthDiary_Dark else R.style.Theme_HealthDiary_Light)
        super.onCreate(savedInstanceState)
        incomingReminderIntent.value = intent
        enableEdgeToEdge()
        setContent {
            val app = application as HealthDiaryApp
            val observedLanguage by AppLanguage.changes.collectAsState()
            val currentLanguage = observedLanguage ?: remember { AppLanguage.current(this@MainActivity) }
            val hostConfiguration = androidx.compose.ui.platform.LocalConfiguration.current
            val localizedConfiguration = remember(currentLanguage, hostConfiguration) {
                activeLanguageTag = currentLanguage
                AppLanguage.localizedConfiguration(hostConfiguration, currentLanguage)
            }
            // initial 用**快照**（同步读到的上次真值），不是缺省值：
            // 首帧即真值，DataStore 吐出来之后这一条链路照旧响应式更新
            val themeMode by app.container.settingsStore.themeMode
                .collectAsState(initial = boot.themeMode)
            val themeId by app.container.settingsStore.themeId
                .collectAsState(initial = boot.themeId)
            val memberSkin by app.container.activeMemberSkin.collectAsState()
            val bgTextureId by app.container.settingsStore.bgTexture
                .collectAsState(initial = boot.bgTexture)
            // ⚠️ **只在 debug 包里生效**：release 上这两个值恒为 -1，直接短路，不读系统设置。
            //    这两个键必须在 `themeMode` / `themeId` 之前求值（下面要优先用它们）。
            val dbgDark = debugOverride("ease_dbg_dark")
            val dbgTheme = debugOverride("ease_dbg_theme")
            val darkTheme = when {
                dbgDark == 1 -> true
                dbgDark == 0 -> false
                themeMode == SettingsStore.ThemeMode.DARK -> true
                themeMode == SettingsStore.ThemeMode.LIGHT -> false
                else -> isSystemInDarkTheme()
            }
            val appTheme = if (memberSkin != com.healthdiary.app.ui.theme.MemberSkin.XIAOYI) AppTheme.WARM else when (dbgTheme) {
                0 -> AppTheme.WARM
                1 -> AppTheme.PURE
                2 -> AppTheme.GLASS
                // 2026-10-11 补的第 4 档：纸感原来没有调试值，只能在设置里手点，
                // 「三套主题截图自查」就缺了一只角。加在这里之后四套都能钉死复现。
                3 -> AppTheme.PAPER
                else -> AppTheme.fromId(themeId)
            }
            val glassTheme = appTheme == AppTheme.GLASS
            // 先使用启动快照中的模糊偏好，再与 DataStore 同步。
            val glassBlurPref by app.container.settingsStore.glassBlur
                .collectAsState(initial = boot.glassBlur)
            // 实时模糊走 RenderEffect，**API < 31 没有**。低版本自动降级成
            // 「半透明叠加」——观感上只是少了那层磨砂，排版和可读性都不变
            val glassBlur = glassBlurPref && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            // 首帧起来之后把当前值回写快照 —— **升级上来的老用户快照是空的**，
            // 只靠 setter 的话要等到他下次改设置才补上，在那之前每次冷启动还是会闪。
            LaunchedEffect(themeMode, themeId, glassBlurPref, bgTextureId) {
                BootSnapshot.write(this@MainActivity, themeMode, themeId, glassBlurPref, bgTextureId)
            }
            val hazeState = remember(appTheme.id, memberSkin) { HazeState() }
            val paperStrength by app.container.settingsStore.paperStrength.collectAsState(initial = "standard")
            androidx.compose.runtime.DisposableEffect(Unit) {
                val originalNavigationColor = window.navigationBarColor
                val originalContrast = if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced else false
                window.navigationBarColor = android.graphics.Color.TRANSPARENT
                if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
                onDispose {
                    window.navigationBarColor = originalNavigationColor
                    if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = originalContrast
                }
            }
            androidx.compose.runtime.SideEffect {
                androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
            CompositionLocalProvider(
                androidx.compose.ui.platform.LocalConfiguration provides localizedConfiguration,
                com.healthdiary.app.ui.theme.LocalPaperStrength provides com.healthdiary.app.ui.theme.PaperStrength.fromId(paperStrength),
                LocalAppTheme provides appTheme,
                LocalHazeState provides hazeState,
                LocalGlassBlur provides glassBlur
            ) {
                HealthDiaryTheme(appTheme = appTheme, darkTheme = darkTheme, memberSkin = memberSkin) {
                    val paperGrain = if (appTheme == AppTheme.PAPER) BgTexture.forTheme(bgTextureId) else null
                    val captureRootBg = glassBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    val rootBgGraphicsLayer = rememberGraphicsLayer()
                    val rootBackdropSource = remember(rootBgGraphicsLayer) { BackdropLayerSource(rootBgGraphicsLayer) }
                    CompositionLocalProvider(
                        LocalRootBackdropLayer provides rootBackdropSource.takeIf { captureRootBg }
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .recordBackdropLayer(rootBackdropSource, captureRootBg)
                            ) {
                                if (glassTheme) {
                                    GlassBackground(dark = darkTheme, hazeState = hazeState)
                                } else {
                                    EaseBackground(grainOverride = paperGrain,
                                        modifier = Modifier.haze(hazeState, HazeStyle(tint = Color.Transparent, blurRadius = 0.dp, noiseFactor = 0f)))
                                }
                            }
                            Surface(Modifier.fillMaxSize(), color = Color.Transparent) {
                                HealthDiaryRoot(app.container)
                            }
                        }
                    }
                }
            }
        }
    }
}
