package com.healthdiary.app.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.healthdiary.app.data.AppContainer

/** Block edits in read-only mode and explain how to restore access when tapped. */
@Composable
fun guardedWrite(container: AppContainer, action: () -> Unit): () -> Unit {
    val readOnly by container.readOnly.collectAsStateWithLifecycle()
    return { if (!readOnly) action() else showCannotEdit() }
}

/**
 * 只读态下的 FAB 配色对 `(containerColor, contentColor)`。
 *
 * Material3 的 `FloatingActionButton` **没有 `enabled` 参数**，要让它「看起来不可用」
 * 只能自己给颜色。取主题里的 `surfaceVariant` 而不是写死的灰，换主题时不会突兀。
 */
@Composable
fun fabColors(container: AppContainer): Pair<Color, Color> {
    val readOnly by container.readOnly.collectAsStateWithLifecycle()
    return if (readOnly) {
        MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
    }
}

/** Uses the same short-lived feedback host as record success and failure. */
fun showCannotEdit() {
    EaseToast.showError("暂时无法编辑 · 请重新打开页面")
}
