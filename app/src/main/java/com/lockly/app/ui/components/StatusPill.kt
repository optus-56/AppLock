package com.lockly.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.lockly.app.ui.theme.AccentLavender
import com.lockly.app.ui.theme.DangerRose
import com.lockly.app.ui.theme.SuccessMint
import com.lockly.app.ui.theme.TextSecondary
import com.lockly.app.ui.theme.WarningAmber

enum class StatusTone(val color: Color) {
    ACTIVE(SuccessMint),
    WARNING(WarningAmber),
    ERROR(DangerRose),
    OFF(TextSecondary),
    ACCENT(AccentLavender),
}

@Composable
fun StatusPill(
    text: String,
    tone: StatusTone,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(
            Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(tone.color),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = tone.color,
        )
    }
}
