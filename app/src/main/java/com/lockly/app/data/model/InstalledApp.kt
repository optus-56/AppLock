package com.lockly.app.data.model

import androidx.compose.ui.graphics.ImageBitmap

data class InstalledApp(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap?,
    val isSystemApp: Boolean,
) {
    val initial: String
        get() = label.trim().firstOrNull()?.uppercase() ?: "?"
}
