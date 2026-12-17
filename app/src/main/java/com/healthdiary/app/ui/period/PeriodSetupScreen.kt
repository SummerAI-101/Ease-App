package com.healthdiary.app.ui.period

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import com.healthdiary.app.ui.components.EaseText as Text
import androidx.compose.material3.TextButton
import com.healthdiary.app.ui.components.EasePrimaryButton
import com.healthdiary.app.ui.components.EaseSecondaryButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.healthdiary.app.data.AppContainer
import com.healthdiary.app.ui.components.SoftCard
import com.healthdiary.app.ui.components.SubTopBar
import com.healthdiary.app.ui.components.WheelColumn
import com.healthdiary.app.ui.theme.InputFieldShape
import com.healthdiary.app.ui.theme.PeriodCoral
import kotlinx.coroutines.launch

/** 医学上常见的平均值，也是两个滚轮的默认预选值 */
private const val DEFAULT_CYCLE_DAYS = 28
private const val DEFAULT_PERIOD_DAYS = 5

/** 可选范围。下界取 21、上界取 45：再离谱的值就属于「该看医生」而不是「该设个滚轮」 */
private val CYCLE_RANGE = 21..45
private val PERIOD_LENGTH_RANGE = 2..10

/**
 * 「周期记录」的第一步设置：问一下月经周期与经期天数。
 *
 * ## 设计上的三个刻意选择
 *
 * 1. **两个滚轮都预选常见值**（28 / 5），不停在空白或"请选择"上。
 *    用户觉得合适就直接点确定，不合适再拨——这一步的最优路径是「一步都不动」。
 * 2. **确定按钮默认可点、实色**。既然一定有值，就不该出现「灰着的按钮」那种
 *    「我是不是漏填了什么」的暗示。
 * 3. **一定要能跳过**。很多人根本不知道自己准确的周期长度，逼着填只会得到
 *    一个瞎编的数字，比空着更糟。跳过之后靠记录自动算（满 3 个周期出预测）。
 *
 * 自报值只在**记录不足 3 个周期**时充当先验，且界面上会明确标注是「按你设置的」——
 * 它反映的是用户的自我认知，不是我们从数据里推出来的结论。记录够数后自动改用实测值。
 */
@Composable
fun PeriodSetupScreen(container: AppContainer, navController: NavController) {
    PeriodSetupContent(container = container, navController = navController)
}

@Composable
private fun PeriodSetupContent(container: AppContainer, navController: NavController) {
    val savedCycle by container.settingsStore.periodCycleDays.collectAsStateWithLifecycle(initialValue = null)
    val savedPeriod by container.settingsStore.periodPeriodDays.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    var cycle by remember { mutableStateOf("") }
    var period by remember { mutableStateOf("") }
    var loaded by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(savedCycle, savedPeriod) {
        if (!loaded && savedCycle != null && savedPeriod != null) {
            cycle = (savedCycle?.takeIf { it > 0 } ?: DEFAULT_CYCLE_DAYS).toString()
            period = (savedPeriod?.takeIf { it > 0 } ?: DEFAULT_PERIOD_DAYS).toString()
            loaded = true
        }
    }
    fun persist(skip: Boolean) {
        if (!loaded || saving) return
        val cycleDays = cycle.toIntOrNull()
        val periodDays = period.toIntOrNull()
        if (!skip && (cycleDays == null || periodDays == null || cycleDays !in CYCLE_RANGE || periodDays !in PERIOD_LENGTH_RANGE)) {
            error = "周期请输入21至45天 经期请输入2至10天"; return
        }
        saving = true
        scope.launch {
            try {
                if (skip) container.settingsStore.skipPeriodInitial()
                else container.settingsStore.setPeriodInitial(cycleDays!!, periodDays!!)
                navController.popBackStack()
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { error = "保存失败 · 填写内容已保留" }
            finally { saving = false }
        }
    }
    androidx.activity.compose.BackHandler(enabled = saving) { }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        SubTopBar("周期设置", onBack = { if (!saving) navController.popBackStack() })
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("填个大概也可以 这两个数字只在记录不足时用于估算 记录满3个周期后会改用实际数据", fontSize = 11.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            com.healthdiary.app.ui.theme.WallpaperControl {
OutlinedTextField(cycle, { cycle = it.filter(Char::isDigit).take(2); error = null }, label = { Text("月经周期 · 天") }, supportingText = { Text("上次开始到这次开始 · 21至45天") },
                enabled = loaded && !saving, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth(), shape = InputFieldShape)
}
            com.healthdiary.app.ui.theme.WallpaperControl {
OutlinedTextField(period, { period = it.filter(Char::isDigit).take(2); error = null }, label = { Text("经期天数 · 天") }, supportingText = { Text("一次持续几天 · 2至10天") },
                enabled = loaded && !saving, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth(), shape = InputFieldShape)
}
            error?.let { Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.error) }
            EasePrimaryButton(onClick = { persist(false) }, enabled = loaded && !saving, modifier = Modifier.fillMaxWidth()) { Text("保存设置") }
            EaseSecondaryButton(onClick = { persist(true) }, enabled = loaded && !saving, modifier = Modifier.fillMaxWidth()) { Text("不确定 先跳过") }
        }
    }
}

@Composable
private fun WheelField(
    label: String,
    hint: String,
    value: Int,
    suffix: String,
    range: IntRange,
    onSelect: (Int) -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(140.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = PeriodCoral,
            textAlign = TextAlign.Center
        )
        Text(
            hint,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        WheelColumn(
            range = range,
            selected = value,
            accent = PeriodCoral,
            onSelect = onSelect
        )
        Spacer(Modifier.height(2.dp))
        Text(
            suffix,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
