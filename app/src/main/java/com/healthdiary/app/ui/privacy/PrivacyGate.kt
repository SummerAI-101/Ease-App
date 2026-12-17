package com.healthdiary.app.ui.privacy

import com.healthdiary.app.ui.icons.EaseIcons

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import com.healthdiary.app.ui.components.EaseIcon as Icon
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.healthdiary.app.R
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.ConfirmDialog
import com.healthdiary.app.ui.profile.toolById
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.healthdiary.app.ui.components.MessageDialog
import kotlinx.coroutines.launch

/**
 * 拉起**系统自己的锁屏验证界面**。
 *
 * 为什么不用 `androidx.biometric`：`BiometricPrompt` 需要宿主是 `FragmentActivity`，
 * 而本 App 是纯 Compose 的单 `ComponentActivity`——要接它就得引入 `androidx.fragment`
 * 并换掉 Activity 基类，代价与「一个进入验证」不成比例。
 * `createConfirmDeviceCredentialIntent` 拉起的是系统 keyguard Activity，
 * **零依赖、不改基类**，而且指纹 / 密码 / 图案全都由系统界面处理，
 * 我们既不接触凭证也不知道用户用的是哪一种。
 *
 * @return null 表示本机没有可用的凭证（没设锁屏密码/指纹）
 */
@Suppress("DEPRECATION")
fun deviceUnlockIntent(context: Context, title: String, subtitle: String): Intent? {
    val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return null
    // 没有设置锁屏时 createConfirmDeviceCredentialIntent 会返回一个必然失败的 Intent，
    // 这里提前判掉，好给用户一句能照做的提示
    if (!km.isDeviceSecure) return null
    return km.createConfirmDeviceCredentialIntent(title, subtitle)
}

private enum class GateState {
    LOCKED,
    UNLOCKED,
    DENIED,

    /**
     * 本机**没有任何可用凭证**（没设锁屏密码 / 指纹 / 图案）——系统验证界面根本拉不起来。
     *
     * 单独一态而不是并进 [DENIED]：这两种情况的出路不一样。
     * DENIED 的出路是「重新验证」；NO_CREDENTIAL 下再点多少次都验证不了，
     * 只能去系统设置设一个锁屏，或者把这个模块的进入验证关掉。
     *
     * ⚠️ 它**不是 fail-open**：内容一样不渲染，只是把话说清楚并给一条能走通的路。
     */
    NO_CREDENTIAL
}

/**
 * 按作用域写对应的「进入验证」开关。
 *
 * 两处共用：本文件里的应急关闭（本机没凭证时）、以及模块页齿轮弹层里的开关
 * （见 [PrivacyLockSheet]）。分散写的话，以后加第三个隐私模块必然漏掉一处。
 */
internal suspend fun setPrivacyLock(
    container: AppContainer,
    scope: PrivacyScope,
    enabled: Boolean
) {
    container.privacyUnlock.clear(scope.key)
    when (scope) {
        PrivacyScope.INTIMACY -> container.settingsStore.setLockIntimacy(enabled)
        PrivacyScope.PERIOD -> container.settingsStore.setLockPeriod(enabled)
    }
}

/**
 * 模块名只从 `ToolCatalog` 取，不另写一份：
 * 同一条功能在两个地方叫不同的名字，是最难查的一类不一致。
 */
internal val PrivacyScope.moduleLabel: String
    @Composable get() = toolById(key)?.let { stringResource(it.labelRes) }
        ?: when (this) {
            PrivacyScope.INTIMACY -> stringResource(R.string.tool_intimacy)
            PrivacyScope.PERIOD -> stringResource(R.string.tool_period)
        }

/**
 * 受保护的隐私模块。
 *
 * 把「解锁作用域的 key」与「系统验证弹窗的副标题」**绑在同一个枚举里**，
 * 是为了让新增模块时不可能漏掉其中任何一个：
 * 漏了 key 会让两个模块共享宽限期（安全洞），漏了副标题会让用户看到别的模块的名字。
 */
enum class PrivacyScope(val key: String, val subtitle: String) {
    INTIMACY("intimacy", "验证后查看性生活记录"),
    PERIOD("period", "验证后查看生理期")
}

/**
 * 隐私模块的进入验证门。
 *
 * **fail-closed**：拿不到凭证、用户取消、验证被系统判失败——三种情况都**不渲染内容**，
 * 只显示一个占位卡。宁可多按一次，也不能出现「验证没过但内容已经露出来」。
 *
 * 解锁状态记在 `AppContainer.privacyUnlock`（**只在进程内存里**）：
 * 进程被系统回收后再进来必须重新验证；而在 120s 宽限期内从主页跳到统计页不会连弹两次。
 *
 * ⚠️ 宽限期**按 [scope] 分开算**：在亲密记录里验证过，不会让周期记录在 120 秒内
 * 也免验证（见 `PrivacyUnlockState` 的注释）。
 *
 * @param enabled 设置里的「进入隐私模块需要验证」开关。**三态**：
 *   - `false` 明确关闭 → 直接渲染内容
 *   - `true` 明确开启 → 走验证
 *   - `null` 还**没读到**（DataStore 是异步的，首帧拿不到值）
 *
 * ⚠️ `null` 这一态是必须的：若把首帧当成 `false`，用户冷启动直接进来时会**先渲染一帧
 * 真实内容**、等 DataStore 到了才把门关上——那一帧里统计数字已经露出来了。
 * 隐私模块宁可空一瞬，也不能先亮后遮。
 *
 * @param scope 是哪个隐私模块。决定解锁作用域与验证弹窗的副标题，见 [PrivacyScope]
 */
@Composable
internal fun PrivateRecordPage(container: AppContainer, scope: PrivacyScope, content: @Composable () -> Unit) {
    val setting = if (scope == PrivacyScope.INTIMACY) container.settingsStore.lockIntimacy else container.settingsStore.lockPeriod
    val enabled by setting.collectAsStateWithLifecycle(initialValue = null)
    PrivacyGate(container, enabled, scope) {
        content()
        if (scope == PrivacyScope.INTIMACY) {
            val seen by container.settingsStore.intimacyIntroSeen.collectAsStateWithLifecycle(initialValue = null)
            val writer = rememberCoroutineScope()
            if (seen == false) MessageDialog(
                title = "记录自己的感受",
                message = "可以在备注里写下感受或添加照片 在「设置 → 私密记录」可开启进入验证 文字记录不参与 AI 分析 可随备份保存 备注照片加密保存在本机 不随备份转移"
            ) { writer.launch { container.settingsStore.acknowledgeIntimacyIntro() } }
        }
    }
}

@Composable
fun PrivacyGate(
    container: AppContainer,
    enabled: Boolean?,
    scope: PrivacyScope,
    content: @Composable () -> Unit
) {
    if (enabled == null) return          // 还不知道锁没锁 → 什么都不画
    if (!enabled) {
        content()
        return
    }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var state by remember {
        mutableStateOf(
            when {
                container.privacyUnlock.isFresh(scope.key) -> GateState.UNLOCKED
                // 本机没有凭证时连系统界面都拉不起来，直接进「无法验证」态
                deviceUnlockIntent(context, "验证身份", scope.subtitle) == null ->
                    GateState.NO_CREDENTIAL
                else -> GateState.LOCKED
            }
        )
    }
    var confirmDisable by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            container.privacyUnlock.markUnlocked(scope.key)
            state = GateState.UNLOCKED
        } else {
            // 用户取消，或系统判定验证失败——一律不通过
            state = GateState.DENIED
        }
    }

    fun launch() {
        val intent = deviceUnlockIntent(context, "验证身份", scope.subtitle)
        if (intent == null) {
            state = GateState.NO_CREDENTIAL
        } else {
            launcher.launch(intent)
        }
    }

    androidx.lifecycle.compose.LifecycleResumeEffect(scope) {
        if (state == GateState.UNLOCKED && !container.privacyUnlock.isFresh(scope.key)) state = GateState.LOCKED
        onPauseOrDispose { }
    }

    // Returning to a previously unlocked screen also checks the grace period.
    LaunchedEffect(state) {
        if (state == GateState.LOCKED) launch()
    }

    when (state) {
        GateState.UNLOCKED -> content()
        GateState.LOCKED -> LockedPlaceholder(
            title = "正在验证…",
            hint = "请在弹出的系统界面中完成指纹或密码验证",
            onRetry = { launch() }
        )
        GateState.DENIED -> LockedPlaceholder(
            title = "需要验证才能查看",
            hint = "没有通过验证 · 内容已隐藏",
            onRetry = { launch() }
        )
        GateState.NO_CREDENTIAL -> LockedPlaceholder(
            title = "本机没有可用的锁屏验证",
            hint = "这个模块开着「进入验证」 但手机还没设置锁屏密码、指纹或图案" +
                "所以没法验证身份 · 内容暂时看不到",
            onOpenSecuritySettings = {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_SECURITY_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            },
            onDisableLock = { confirmDisable = true }
        )
    }

    if (confirmDisable) {
        ConfirmDialog(
            title = "关闭进入验证",
            message = "本机没有设置锁屏密码、指纹或图案 没法验证身份" +
                "关闭后，进入「${scope.moduleLabel}」将不再要求验证。" +
                "建议先去系统设置里设好锁屏，再回来重新打开这个开关。",
            confirmText = "关闭验证",
            danger = true,
            onConfirm = {
                confirmDisable = false
                coroutineScope.launch { setPrivacyLock(container, scope, false) }
            },
            onDismiss = { confirmDisable = false }
        )
    }
}

@Composable
private fun LockedPlaceholder(
    title: String,
    hint: String,
    onRetry: (() -> Unit)? = null,
    onOpenSecuritySettings: (() -> Unit)? = null,
    onDisableLock: (() -> Unit)? = null
) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            EaseIcons.Lock,
            null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(44.dp)
        )
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(
            hint,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        // 「本机没有凭证」这一态没有「重新验证」可点——再点也验证不了，
        // 给的是一条走得通的路：去设锁屏，或者干脆关掉这个模块的验证
        if (onRetry != null) {
            TextButton(onClick = onRetry) { Text("重新验证") }
        }
        if (onOpenSecuritySettings != null) {
            TextButton(onClick = onOpenSecuritySettings) { Text("去系统设置") }
        }
        if (onDisableLock != null) {
            TextButton(onClick = onDisableLock) { Text("关闭进入验证") }
        }
    }
}
