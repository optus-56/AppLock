package com.lockly.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lockly.app.data.model.InstalledApp
import com.lockly.app.ui.theme.AccentLavender
import com.lockly.app.ui.theme.LocklySurfaceElevated
import com.lockly.app.ui.theme.TextSecondary

@Composable
fun AppIcon(
    app: InstalledApp,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(size * 0.22f)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(LocklySurfaceElevated),
        contentAlignment = Alignment.Center,
    ) {
        if (app.icon != null) {
            Image(
                bitmap = app.icon,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = app.initial,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Medium,
                color = TextSecondary,
            )
        }
    }
}

@Composable
fun ProtectedAppIcon(
    app: InstalledApp,
    size: Dp,
    protected: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.size(size + 5.dp)) {
        AppIcon(
            app = app,
            size = size,
            modifier = Modifier.align(Alignment.TopStart),
        )
        if (protected) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(18.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(AccentLavender),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = Color(0xFF12121A),
                    modifier = Modifier.size(10.dp),
                )
            }
        }
    }
}
