package com.lockly.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.lockly.app.R
import com.lockly.app.ui.theme.AccentLavender
import com.lockly.app.ui.theme.LocklyOutline
import com.lockly.app.ui.theme.TextPrimary
import com.lockly.app.ui.theme.TextSecondary

private data class BarDestination(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector,
)

private val destinations = listOf(
    BarDestination("dashboard", R.string.nav_home, Icons.Rounded.Home),
    BarDestination("apps", R.string.nav_apps, Icons.Rounded.Apps),
)

@Composable
fun LocklyBottomBar(
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(27.dp))
            .background(Color(0xF20B0C11))
            .border(1.dp, Color.White.copy(alpha = 0.075f), RoundedCornerShape(27.dp)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            destinations.forEach { destination ->
                val selected = currentRoute == destination.route
                val background by animateColorAsState(
                    targetValue = if (selected) AccentLavender.copy(alpha = 0.105f) else Color.Transparent,
                    animationSpec = spring(stiffness = 500f, dampingRatio = 0.85f),
                    label = "barItemBackground",
                )
                val contentColor by animateColorAsState(
                    targetValue = if (selected) TextPrimary else TextSecondary,
                    label = "barItemContent",
                )
                val iconColor by animateColorAsState(
                    targetValue = if (selected) AccentLavender else TextSecondary,
                    label = "barItemIcon",
                )

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(21.dp))
                        .background(background)
                        .then(
                            if (selected) {
                                Modifier.border(
                                    1.dp,
                                    AccentLavender.copy(alpha = 0.14f),
                                    RoundedCornerShape(21.dp),
                                )
                            } else {
                                Modifier
                            },
                        )
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            onClick = { onNavigate(destination.route) },
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = destination.icon,
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.size(19.dp),
                    )
                    Text(
                        text = stringResource(destination.labelRes),
                        style = MaterialTheme.typography.labelLarge,
                        color = contentColor,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }
}
