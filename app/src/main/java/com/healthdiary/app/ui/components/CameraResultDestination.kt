package com.healthdiary.app.ui.components

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.healthdiary.app.ui.navigation.Routes

/**
 * 通用拍照路由：改为同窗口全屏 `composable`，避免系统 Dialog 窗口创建时的变暗/闪烁；
 * 取景画框在首帧稳定前保持深色柔雾底板，首帧到位后 200ms 丝滑显影。
 */
internal fun NavGraphBuilder.cameraResultDestination(navController: NavHostController) {
    composable(
        route = "${Routes.CAMERA_RESULT}?kind={kind}",
        arguments = listOf(navArgument("kind") { defaultValue = "food" })
    ) { entry ->
        val kind = entry.arguments?.getString("kind").orEmpty()
        var mode by rememberSaveable { mutableStateOf("食物") }
        val (title, guide) = when (kind) {
            "label" -> "拍下营养成分表" to "把成分表放进框里，文字尽量拍清"
            "sticker" -> "拍一张，变成贴纸" to "把整份食物放进框里"
            "daily_sticker" -> "日常贴纸" to "把想留下的主体放进框里"
            "exam" -> "拍下体检报告 / 化验单" to "尽量铺平拍清文字与数值"
            else -> "拍下这一餐" to "把整份食物放进框里"
        }
        InAppCameraScreen(
            title = title,
            guide = guide,
            selectedMode = when (kind) { "food" -> mode; "daily_sticker" -> "日常"; "exam" -> "化验单"; else -> null },
            onModeChange = if (kind == "food") ({ mode = it }) else null,
            contentInsets = null,
            gateRevealOnStream = false,
            onDismiss = { navController.popBackStack() },
            onPhoto = { uri ->
                if (kind == "food" && mode == "日常") {
                    navController.navigate(Routes.dailySticker(uri.toString())) {
                        popUpTo(entry.destination.id) { inclusive = true }
                        launchSingleTop = true
                    }
                } else {
                    navController.previousBackStackEntry?.savedStateHandle?.set(Routes.CAMERA_RESULT_URI, uri.toString())
                    navController.popBackStack()
                }
            }
        )
    }
}

/** 在发起拍照的页面里接收结果；取到后立即清掉，避免重组时重复触发。 */
@Composable
fun CameraResultEffect(navController: NavController, onPhoto: (Uri) -> Unit) {
    val entry = navController.currentBackStackEntry ?: return
    val handle = entry.savedStateHandle
    val raw by handle.getStateFlow<String?>(Routes.CAMERA_RESULT_URI, null).collectAsStateWithLifecycle()
    LaunchedEffect(raw) {
        val value = raw ?: return@LaunchedEffect
        handle.remove<String>(Routes.CAMERA_RESULT_URI)
        onPhoto(Uri.parse(value))
    }
}
