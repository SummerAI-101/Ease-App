package com.healthdiary.app.ui.privacy

import com.healthdiary.app.ui.icons.EaseIcons

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.AppBottomSheet
import com.healthdiary.app.ui.components.MessageDialog
import com.healthdiary.app.ui.profile.CardFootnote
import com.healthdiary.app.ui.profile.ToggleSettingRow
import kotlinx.coroutines.launch

/**
 * 隐私模块的**进入验证开关**——放在模块自己的页面里（顶栏齿轮），不再挂设置首页。
 *
 * 为什么不放在设置首页：那是**通用**设置区，两把锁摆在那儿既显眼又容易被随手关掉；
 * 放进模块页之后，「这个模块要不要验证」就成了这个模块自己的事。
 *
 * ## 开关的两个方向不对称（这是本节的全部要点）
 *
 * - **开启**：不需要先验证，直接开。
 * - **关闭**：**必须先过系统验证**（指纹 / 密码 / 图案），验证通过才真的关掉；
 *   用户取消或系统判定失败，开关**保持开启**。
 *
 * 理由：关掉验证之后，任何拿到解锁手机的人都能翻这个模块的记录。
 * 「开」是一个加保护的动作，不需要理由；「关」是一个撤保护的动作，得先证明你是机主。
 *
 * ⚠️ 本机没有设置任何锁屏时**不允许开启**：`PrivacyGate` 拿不到凭证会 fail-closed，
 * 开了之后这个模块就再也进不去了。先把锁屏设好再回来开。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyLockSheet(
    container: AppContainer,
    scope: PrivacyScope,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val enabledFlow = when (scope) {
        PrivacyScope.INTIMACY -> container.settingsStore.lockIntimacy
        PrivacyScope.PERIOD -> container.settingsStore.lockPeriod
    }

    // null = DataStore 还没读出来。这一帧开关显示成关的，但**点了不算数**
    //（照 `false` 取反会得到一个假的值），与设置页那批开关同一套规矩
    val enabled by enabledFlow.collectAsStateWithLifecycle(initialValue = null)
    // ⚠️ 提前取出来：moduleLabel 是 @Composable 取值器，而下面 onToggle 是普通函数
    val moduleLabel = scope.moduleLabel
    var showNoCredential by remember { mutableStateOf(false) }

    // 「关闭」那条路的系统验证。**只有 RESULT_OK 才真的关**
    val verifyLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            coroutineScope.launch { setPrivacyLock(container, scope, false) }
        }
        // 取消 / 验证失败：什么都不做，开关保持开启
    }

    fun onToggle(want: Boolean) {
        if (enabled == null) return
        if (want) {
            // 开启不需要验证；但本机得真的有凭证，否则会把自己锁在门外
            if (deviceUnlockIntent(context, "验证身份", scope.subtitle) == null) {
                showNoCredential = true
            } else {
                coroutineScope.launch { setPrivacyLock(container, scope, true) }
            }
        } else {
            val intent = deviceUnlockIntent(context, "验证身份", "关闭「$moduleLabel」的进入验证")
            if (intent == null) {
                // 锁屏已经被移除（开关是以前开的）：没有凭证可验，也不该把人卡死在这儿
                coroutineScope.launch { setPrivacyLock(container, scope, false) }
            } else {
                verifyLauncher.launch(intent)
            }
        }
    }

    AppBottomSheet(onDismiss = onDismiss, scrollable = true) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                "隐私",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(12.dp))
            ToggleSettingRow(
                EaseIcons.Lock,
                "进入 ${scope.moduleLabel} 需要验证",
                checked = enabled == true,
                onCheckedChange = ::onToggle
            )
            CardFootnote(
                "开启后，进入本模块需要系统锁屏验证。验证后两分钟内可直接返回。" +
                    "关闭验证时需要先验证一次身份"
            )
        }
    }

    if (showNoCredential) {
        MessageDialog(
            title = "无法开启进入验证",
            message = "本机还没有设置锁屏密码、指纹或图案 请先到系统设置里设置一种锁屏方式" +
                "再回到这里开启验证",
            onDismiss = { showNoCredential = false }
        )
    }
}
