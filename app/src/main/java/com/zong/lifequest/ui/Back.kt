package com.zong.lifequest.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable

@Composable
fun PlatformBack(enabled: Boolean, onBack: () -> Unit) {
    BackHandler(enabled = enabled, onBack = onBack)
}
