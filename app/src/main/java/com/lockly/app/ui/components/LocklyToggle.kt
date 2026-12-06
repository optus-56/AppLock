package com.lockly.app.ui.components

import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.lockly.app.ui.theme.AccentLavender
import com.lockly.app.ui.theme.LocklyBlack
import com.lockly.app.ui.theme.LocklyOutline
import com.lockly.app.ui.theme.LocklySurfaceHigh
import com.lockly.app.ui.theme.TextSecondary

@Composable
fun LocklyToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        modifier = modifier,
        colors = SwitchDefaults.colors(
            checkedThumbColor = LocklyBlack,
            checkedTrackColor = AccentLavender,
            checkedBorderColor = AccentLavender,
            uncheckedThumbColor = TextSecondary,
            uncheckedTrackColor = LocklySurfaceHigh,
            uncheckedBorderColor = LocklyOutline,
        ),
    )
}
