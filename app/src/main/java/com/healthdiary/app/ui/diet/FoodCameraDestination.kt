package com.healthdiary.app.ui.diet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.healthdiary.app.ui.components.CameraPaper
import com.healthdiary.app.ui.components.InAppCameraScreen
import com.healthdiary.app.ui.components.EaseText as Text
import com.healthdiary.app.ui.navigation.Routes
import com.healthdiary.app.util.DateUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * 同窗口全屏拍照路由（`composable` 而非独立 OS `dialog` 窗口）：
 * 彻底消除系统新建 Dialog 窗口时的 FLAG_DIM_BEHIND 黑闪/白闪与状态栏重排闪烁；
 * 取景框内部使用深灰柔雾遮罩在相机首帧稳定后平滑淡出，进出场零闪烁。
 */
@android.annotation.SuppressLint("ProduceStateDoesNotAssignValue")
internal fun NavGraphBuilder.foodCameraDestination(navController: NavHostController, photoScanEnabled: Flow<Boolean>) {
    composable(
        route = "${Routes.DIET_CAMERA}?mealType={mealType}&date={date}",
        arguments = listOf(navArgument("mealType") { defaultValue = "auto" }, navArgument("date") { defaultValue = "" })
    ) { entry ->
        val date = entry.arguments?.getString("date")?.takeIf { it.isNotBlank() } ?: DateUtils.today()
        val initialEnabled = remember(photoScanEnabled) { (photoScanEnabled as? StateFlow<Boolean>)?.value ?: true }
        val enabled by produceState(initialEnabled, photoScanEnabled) { photoScanEnabled.collect { value = it } }
        var mode by rememberSaveable { mutableStateOf("食物") }
        if (enabled) {
            InAppCameraScreen(
                title = "拍照",
                guide = "把美味装进框里",
                onDismiss = { navController.popBackStack() },
                selectedMode = mode,
                onModeChange = { mode = it },
                contentInsets = null,
                gateRevealOnStream = false,
                onPhoto = { uri ->
                    val capturedAt = uri.getQueryParameter("easeCapturedAt")?.toLongOrNull() ?: System.currentTimeMillis()
                    val meal = entry.arguments?.getString("mealType")?.takeIf { it in com.healthdiary.app.util.MealType.all }
                        ?: com.healthdiary.app.util.MealTime.at(capturedAt)
                    val destination = if (mode == "日常") Routes.dailySticker(uri.toString())
                        else Routes.dietScan(meal, date, uri.toString())
                    navController.navigate(destination) {
                        popUpTo(entry.destination.id) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        } else {
            Column(Modifier.fillMaxSize().background(CameraPaper).safeDrawingPadding().padding(24.dp)) {
                Text("拍照识别已关闭")
                TextButton(onClick = { navController.navigate(Routes.SETTINGS_AI) }) { Text("去开启") }
                TextButton(onClick = { navController.popBackStack() }) { Text("返回") }
            }
        }
    }
}
