package com.healthdiary.app.ui.navigation

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
internal fun MainTabPage(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().consumeWindowInsets(WindowInsets.navigationBars)) { content() }
}
