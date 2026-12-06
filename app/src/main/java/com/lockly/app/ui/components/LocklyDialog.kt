package com.lockly.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lockly.app.ui.theme.AccentLavender
import com.lockly.app.ui.theme.CardGradient
import com.lockly.app.ui.theme.DangerRose
import com.lockly.app.ui.theme.TextPrimary
import com.lockly.app.ui.theme.TextSecondary

@Composable
fun LocklyDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissLabel: String,
    icon: ImageVector? = null,
    destructive: Boolean = false,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 26.dp)
                .background(CardGradient, RoundedCornerShape(30.dp))
                .border(
                    1.dp,
                    Color.White.copy(alpha = 0.10f),
                    RoundedCornerShape(30.dp),
                )
                .padding(24.dp),
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            if (destructive) DangerRose.copy(alpha = 0.12f)
                            else AccentLavender.copy(alpha = 0.12f),
                            CircleShape,
                        )
                        .border(
                            1.dp,
                            if (destructive) DangerRose.copy(alpha = 0.24f)
                            else AccentLavender.copy(alpha = 0.22f),
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (destructive) DangerRose else AccentLavender,
                        modifier = Modifier.size(23.dp),
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
                modifier = Modifier.padding(top = if (icon != null) 18.dp else 0.dp),
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                modifier = Modifier.padding(top = 10.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 22.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = dismissLabel,
                        color = TextSecondary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                TextButton(onClick = onConfirm) {
                    Text(
                        text = confirmLabel,
                        color = if (destructive) DangerRose else AccentLavender,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}
