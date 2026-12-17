package com.healthdiary.app.ui.profile

import com.healthdiary.app.ui.components.EaseText as Text

import com.healthdiary.app.ui.icons.EaseIcons

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.healthdiary.app.ui.components.EaseLazyColumn as LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import com.healthdiary.app.ui.components.DesignSection
import com.healthdiary.app.ui.components.DesignRow
import com.healthdiary.app.ui.privacy.PrivacyLockSheet
import com.healthdiary.app.ui.privacy.PrivacyScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import com.healthdiary.app.ui.icons.EaseGlyph
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.healthdiary.app.BuildConfig
import com.healthdiary.app.R
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.EaseAlertDialog
import com.healthdiary.app.ui.components.MessageDialog
import com.healthdiary.app.ui.components.Stepper
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.ui.notify.AgendaReminder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch

/**
 * 设置首页。
 *
 * ## 结构
 *
 * 六张 [com.healthdiary.app.ui.components.EaseCard]，每张一个语义分组：
 * 外观 / 常用 / 数据 / AI 与识别 / 隐私与私密记录 / 帮助与关于。
 * **每行只留「标题 + 右侧当前值或箭头」**——原来那种「图标 + 标题 + 两行灰说明」
 * 的行，说明全部下沉到二级页（见 [SettingsAppearanceScreen] 等四个页面）。
 *
 * ## 为什么把设置项拆去二级页
 *
 * 设置页是**扫**的页面，不是读的页面。原来 20 多行挤在一屏里，每行还带说明，
 * 找「AI 服务」要滑两屏。现在首页只有 12 行，一屏看完；真要改细节再点进去。
 * **功能一个不少**，只是重新归类、折叠。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(container: AppContainer, navController: NavController) {
    val vm: SettingsViewModel = viewModel { SettingsViewModel(container) }
    val themeMode by vm.themeMode.collectAsStateWithLifecycle()
    val scenePresetCode by container.settingsStore.scenePreset.collectAsStateWithLifecycle(initialValue = "all")
    val scenePreset = ScenePreset.of(scenePresetCode)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showAbout by remember { mutableStateOf(false) }
    var showPresetSheet by remember { mutableStateOf(false) }



    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val navBottom = com.healthdiary.app.ui.components.navigationBarBottomInset()
    com.healthdiary.app.ui.components.SubPageGlassScroll(
        title = stringResource(R.string.set_title),
        onBack = { navController.popBackStack() },
        listState = listState
    ) { topInset ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topInset, bottom = 28.dp + navBottom)
        ) {
            item { DesignSection("外观与体验") }
            item { com.healthdiary.app.ui.theme.WallpaperGroup {
DesignRow(EaseIcons.Palette, stringResource(R.string.set_appearance), "配色、字体、语言与动效", themeModeLabel(themeMode), iconTint = Color(0xFF8E67E6)) { navController.navigate(Routes.SETTINGS_APPEARANCE) }
if (com.healthdiary.app.ui.theme.LocalOpenWallpaper.current) CardDivider()
DesignRow(EaseIcons.Tune, "使用模式预设", "按目标精简工具排布 · 减少界面干扰", scenePreset.title, iconTint = Color(0xFF379FF0)) { showPresetSheet = true }
            } }
            item { DesignSection("记录偏好") }
            item { com.healthdiary.app.ui.theme.WallpaperGroup {
DesignRow(EaseIcons.MenuBook, stringResource(R.string.set_nutrition_sources), "薄荷健康、本地成分表、USDA 与 AI 估算", iconTint = Color(0xFF28B978)) { navController.navigate(Routes.NUTRITION_SOURCES) }
if (com.healthdiary.app.ui.theme.LocalOpenWallpaper.current) CardDivider()
DesignRow(EaseIcons.AutoAwesome, stringResource(R.string.set_ai_and_scan), "模型设置、AI 建议与照片使用", iconTint = Color(0xFFF06F50)) { navController.navigate(Routes.SETTINGS_AI) }
            } }
            item { DesignSection("本地数据") }
            item { com.healthdiary.app.ui.theme.WallpaperGroup {
DesignRow(EaseIcons.SaveAlt, "备份与恢复", "完整备份、导入与本机数据管理", iconTint = Color(0xFFE79824)) { navController.navigate(Routes.SETTINGS_DATA) }
            } }
            item { DesignSection("提醒与隐私") }
            item { com.healthdiary.app.ui.theme.WallpaperGroup {
                DesignRow(EaseIcons.NotificationsActive, "提醒与通知", "今日行程、学习提醒与通知权限", iconTint = Color(0xFFF36B42)) { navController.navigate(Routes.SETTINGS_REMINDERS) }
            } }
            item { DesignRow(EaseIcons.Lock, "私密记录", "性生活与生理期", iconTint = Color(0xFFE5678E)) { navController.navigate(Routes.SETTINGS_PRIVACY) } }
            item { DesignSection("帮助与应用信息") }
            item { DesignRow(EaseIcons.MenuBook, "使用指南", "操作说明", iconTint = Color(0xFF2CB685)) { navController.navigate(Routes.GUIDE) } }
            item { DesignRow(EaseIcons.Lock, "隐私与条款", "本机、联网与服务规则", iconTint = Color(0xFF7C72EC)) { navController.navigate(Routes.LEGAL) } }
            item { DesignRow(EaseIcons.Info, stringResource(R.string.set_about), value = "v" + BuildConfig.VERSION_NAME, iconTint = Color(0xFF64748B)) { showAbout = true } }
        }

    }



    if (showPresetSheet) {
        com.healthdiary.app.ui.components.AppBottomSheet(onDismiss = { showPresetSheet = false }) {
            com.healthdiary.app.ui.components.SheetHeader("选择使用模式", { showPresetSheet = false })
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
                Text(
                    "按你的主要目标自动整理「我的」页入口，无关模块收进底部工具墙，随时可切回全功能或手动微调。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                com.healthdiary.app.ui.components.SheetRowGroup {
                    ScenePreset.entries.forEachIndexed { idx, preset ->
                        val active = preset == scenePreset
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    scope.launch {
                                        ScenePreset.apply(preset, container.settingsStore)
                                        showPresetSheet = false
                                        com.healthdiary.app.ui.components.EaseToast.showSuccess("已切换为「${preset.title}」")
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    preset.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    preset.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (active) {
                                Icon(EaseIcons.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (idx < ScenePreset.entries.lastIndex) {
                            com.healthdiary.app.ui.components.SheetRowDivider()
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
            }
        }
    }

    if (showAbout) {
        AboutEaseSheet(
            onPrivacy = {
                showAbout = false
                navController.navigate(Routes.LEGAL)
            },
            onDismiss = { showAbout = false }
        )
    }


}

/**
 * 隐私模块的入口文案。
 *
 * 名字只从 [ToolCatalog] 取，不在这里另写一份：同一条功能在两个地方叫不同的名字，
 * 是最难查的一类不一致。
 */
internal val PrivacyModuleLabel: String
    @Composable get() = toolById("intimacy")?.let { stringResource(it.labelRes) }
        ?: stringResource(R.string.tool_intimacy)

/** 周期记录模块的入口文案。同样只从 [ToolCatalog] 取，理由同上 */
internal val PeriodModuleLabel: String
    @Composable get() = toolById("period")?.let { stringResource(it.labelRes) }
        ?: stringResource(R.string.tool_period)

/** 设置首页「外观与主题」那一行右侧显示的当前模式 */
@Composable
internal fun themeModeLabel(mode: String): String = when (mode) {
    "light" -> stringResource(R.string.theme_mode_light)
    "dark" -> stringResource(R.string.theme_mode_dark)
    else -> stringResource(R.string.theme_mode_system)
}

/** 「关于 Ease」底部面板：品牌视觉、核心理念、联系方式与隐私入口。 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun AboutEaseSheet(
    onPrivacy: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val dark = com.healthdiary.app.ui.theme.LocalDarkTheme.current
    val clipboard = LocalClipboardManager.current

    com.healthdiary.app.ui.components.AppBottomSheet(onDismiss = onDismiss, scrollable = true) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Brand Hero
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                colors.primaryContainer.copy(alpha = if (dark) .36f else .52f),
                                colors.surfaceVariant.copy(alpha = if (dark) .28f else .22f)
                            )
                        )
                    )
                    .border(0.75.dp, colors.primary.copy(alpha = if (dark) .24f else .15f), RoundedCornerShape(24.dp))
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(colors.surface.copy(alpha = if (dark) .80f else .94f))
                            .border(1.dp, colors.primary.copy(alpha = .18f), RoundedCornerShape(24.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        com.healthdiary.app.ui.components.EaseAppIcon(size = 64.dp)
                    }
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Ease",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                            translate = false
                        )
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(colors.primary.copy(alpha = if (dark) .24f else .12f))
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                        ) {
                            Text(
                                "v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.primary,
                                translate = false
                            )
                        }
                    }
                    Text(
                        stringResource(R.string.about_tagline),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(2.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AboutPoint(EaseIcons.Lock, stringResource(R.string.about_point_local))
                        AboutPoint(EaseIcons.AutoAwesome, stringResource(R.string.about_point_no_ads))
                        AboutPoint(EaseIcons.FavoriteBorder, "本地记录")
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Info & Action Rows
            com.healthdiary.app.ui.components.SheetRowGroup {


                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onPrivacy)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(colors.primaryContainer.copy(alpha = if (dark) .60f else .80f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(EaseIcons.Lock, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("隐私政策与使用条款", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "了解本机存储、联网与 AI 数据边界",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Icon(EaseIcons.ChevronRight, null, tint = colors.outline, modifier = Modifier.size(18.dp))
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                stringResource(R.string.about_disclaimer),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant.copy(alpha = .80f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

/** 「关于」里的一个卖点胶囊：一个小图标 + 一句短语 */
@Composable
private fun AboutPoint(icon: EaseGlyph, label: String) {
    val colors = MaterialTheme.colorScheme
    val dark = com.healthdiary.app.ui.theme.LocalDarkTheme.current
    Row(
        Modifier
            .clip(CircleShape)
            .background(colors.surface.copy(alpha = if (dark) .75f else .88f))
            .border(0.75.dp, colors.outlineVariant.copy(alpha = .55f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon, null,
            tint = colors.primary,
            modifier = Modifier.size(13.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = colors.onSurfaceVariant
        )
    }
}
