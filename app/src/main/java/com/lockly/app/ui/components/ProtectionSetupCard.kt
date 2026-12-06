package com.lockly.app.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.lockly.app.R
import com.lockly.app.system.AccessSnapshot
import com.lockly.app.system.ProtectionAccess
import com.lockly.app.ui.theme.AccentLavender
import com.lockly.app.ui.theme.DangerRose
import com.lockly.app.ui.theme.SuccessMint
import com.lockly.app.ui.theme.TextPrimary
import com.lockly.app.ui.theme.TextSecondary
import com.lockly.app.ui.theme.TextTertiary
import com.lockly.app.ui.theme.WarningAmber

private enum class AccessPrompt {
    USAGE,
    OVERLAY,
    SECURITY,
    BIOMETRIC,
    NOTIFICATIONS,
    BATTERY,
}

@Composable
fun ProtectionSetupCard(
    access: AccessSnapshot,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    showRecommended: Boolean = false,
    title: String? = null,
    subtitle: String? = null,
) {
    val context = LocalContext.current
    var prompt by remember { mutableStateOf<AccessPrompt?>(null) }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        onRefresh()
    }

    fun openPrompt(target: AccessPrompt) {
        prompt = target
    }

    LocklyCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(AccentLavender.copy(alpha = 0.10f))
                    .border(1.dp, AccentLavender.copy(alpha = 0.15f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Security,
                    contentDescription = null,
                    tint = AccentLavender,
                    modifier = Modifier.size(17.dp),
                )
            }
            Column(Modifier.padding(start = 12.dp)) {
                Text(
                    text = title ?: stringResource(R.string.section_setup),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Text(
                    text = subtitle ?: stringResource(R.string.setup_footnote),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(Modifier.padding(top = 8.dp))

        AccessRow(
            icon = Icons.Rounded.Visibility,
            title = stringResource(R.string.access_usage_title),
            description = stringResource(R.string.access_usage_desc),
            satisfied = access.usageAccess,
            required = true,
            actionLabel = if (access.usageAccess) null else stringResource(R.string.action_allow),
            onClick = if (access.usageAccess) null else ({ openPrompt(AccessPrompt.USAGE) }),
        )

        AccessRow(
            icon = Icons.Rounded.Layers,
            title = stringResource(R.string.access_overlay_title),
            description = stringResource(R.string.access_overlay_desc),
            satisfied = access.overlayAccess,
            required = true,
            actionLabel = if (access.overlayAccess) null else stringResource(R.string.action_allow),
            onClick = if (access.overlayAccess) null else ({ openPrompt(AccessPrompt.OVERLAY) }),
        )

        AccessRow(
            icon = Icons.Rounded.Fingerprint,
            title = stringResource(R.string.access_lock_title),
            description = stringResource(R.string.access_lock_desc),
            satisfied = access.deviceSecure,
            required = true,
            statusText = when {
                !access.deviceSecure -> stringResource(R.string.access_screen_lock_missing)
                !access.biometricEnrolled -> stringResource(R.string.access_device_secure)
                else -> stringResource(R.string.access_biometric_enrolled)
            },
            actionLabel = when {
                !access.deviceSecure -> stringResource(R.string.action_open)
                !access.biometricEnrolled -> stringResource(R.string.lock_add_fingerprint)
                else -> null
            },
            onClick = when {
                !access.deviceSecure -> ({ openPrompt(AccessPrompt.SECURITY) })
                !access.biometricEnrolled -> ({ openPrompt(AccessPrompt.BIOMETRIC) })
                else -> null
            },
        )

        if (showRecommended) {
            AccessRow(
                icon = Icons.Rounded.NotificationsActive,
                title = stringResource(R.string.access_notifications_title),
                description = stringResource(R.string.access_notifications_desc),
                satisfied = access.notificationsEnabled,
                required = false,
                actionLabel = if (access.notificationsEnabled) {
                    null
                } else {
                    stringResource(R.string.action_allow)
                },
                onClick = if (access.notificationsEnabled) {
                    null
                } else {
                    ({ openPrompt(AccessPrompt.NOTIFICATIONS) })
                },
            )

            AccessRow(
                icon = Icons.Rounded.BatterySaver,
                title = stringResource(R.string.access_battery_title),
                description = stringResource(R.string.access_battery_desc),
                satisfied = access.batteryUnrestricted,
                required = false,
                statusText = if (access.batteryUnrestricted) {
                    stringResource(R.string.access_battery_unrestricted)
                } else {
                    stringResource(R.string.access_battery_optimized)
                },
                actionLabel = if (access.batteryUnrestricted) {
                    null
                } else {
                    stringResource(R.string.action_open)
                },
                onClick = if (access.batteryUnrestricted) {
                    null
                } else {
                    ({ openPrompt(AccessPrompt.BATTERY) })
                },
            )
        }
    }

    val activePrompt = prompt
    if (activePrompt != null) {
        val dialog = accessPromptContent(activePrompt)
        LocklyDialog(
            title = dialog.title,
            body = dialog.body,
            confirmLabel = dialog.confirmLabel,
            dismissLabel = stringResource(R.string.action_not_now),
            icon = dialog.icon,
            onDismiss = { prompt = null },
            onConfirm = {
                prompt = null
                when (activePrompt) {
                    AccessPrompt.USAGE -> ProtectionAccess.openUsageAccessSettings(context)
                    AccessPrompt.OVERLAY -> ProtectionAccess.openOverlaySettings(context)
                    AccessPrompt.SECURITY -> ProtectionAccess.openSecuritySettings(context)
                    AccessPrompt.BIOMETRIC -> ProtectionAccess.openBiometricEnrollment(context)
                    AccessPrompt.BATTERY -> ProtectionAccess.requestBatteryExemption(context)
                    AccessPrompt.NOTIFICATIONS -> {
                        val needsRuntimePermission = Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS,
                            ) != PackageManager.PERMISSION_GRANTED
                        if (needsRuntimePermission) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            ProtectionAccess.openNotificationSettings(context)
                        }
                    }
                }
                onRefresh()
            },
        )
    }
}

private data class AccessPromptContent(
    val title: String,
    val body: String,
    val confirmLabel: String,
    val icon: ImageVector,
)

@Composable
private fun accessPromptContent(prompt: AccessPrompt): AccessPromptContent = when (prompt) {
    AccessPrompt.USAGE -> AccessPromptContent(
        title = stringResource(R.string.usage_dialog_title),
        body = stringResource(R.string.usage_dialog_body),
        confirmLabel = stringResource(R.string.action_open_settings),
        icon = Icons.Rounded.Visibility,
    )

    AccessPrompt.OVERLAY -> AccessPromptContent(
        title = stringResource(R.string.overlay_dialog_title),
        body = stringResource(R.string.overlay_dialog_body),
        confirmLabel = stringResource(R.string.action_open_settings),
        icon = Icons.Rounded.Layers,
    )

    AccessPrompt.SECURITY -> AccessPromptContent(
        title = stringResource(R.string.security_dialog_title),
        body = stringResource(R.string.security_dialog_body),
        confirmLabel = stringResource(R.string.action_open_settings),
        icon = Icons.Rounded.Fingerprint,
    )

    AccessPrompt.BIOMETRIC -> AccessPromptContent(
        title = stringResource(R.string.lock_biometric_enroll_title),
        body = stringResource(R.string.lock_biometric_enroll_body),
        confirmLabel = stringResource(R.string.action_open_settings),
        icon = Icons.Rounded.Fingerprint,
    )

    AccessPrompt.NOTIFICATIONS -> AccessPromptContent(
        title = stringResource(R.string.notifications_dialog_title),
        body = stringResource(R.string.notifications_dialog_body),
        confirmLabel = stringResource(R.string.action_allow),
        icon = Icons.Rounded.NotificationsActive,
    )

    AccessPrompt.BATTERY -> AccessPromptContent(
        title = stringResource(R.string.battery_dialog_title),
        body = stringResource(R.string.battery_dialog_body),
        confirmLabel = stringResource(R.string.action_open_settings),
        icon = Icons.Rounded.BatterySaver,
    )
}

@Composable
private fun AccessRow(
    icon: ImageVector,
    title: String,
    description: String,
    satisfied: Boolean,
    required: Boolean,
    actionLabel: String?,
    onClick: (() -> Unit)?,
    statusText: String? = null,
) {
    val tint = when {
        satisfied -> SuccessMint
        required -> WarningAmber
        else -> AccentLavender
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 4.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(39.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(tint.copy(alpha = 0.095f))
                .border(1.dp, tint.copy(alpha = 0.16f), RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(19.dp),
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp, end = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                )
                if (!satisfied) {
                    Text(
                        text = stringResource(
                            if (required) {
                                R.string.setup_required_badge
                            } else {
                                R.string.setup_recommended_badge
                            },
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (required) WarningAmber.copy(alpha = 0.85f) else TextTertiary,
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .clip(CircleShape)
                            .background(tint.copy(alpha = 0.08f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Text(
                text = when {
                    statusText != null && satisfied -> statusText
                    statusText != null -> "$statusText · $description"
                    else -> description
                },
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        when {
            actionLabel != null -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = AccentLavender,
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = AccentLavender.copy(alpha = 0.8f),
                    modifier = Modifier.size(16.dp),
                )
            }

            satisfied -> Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(SuccessMint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = SuccessMint,
                    modifier = Modifier.size(13.dp),
                )
            }

            required -> Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = DangerRose.copy(alpha = 0.7f),
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(Modifier.width(2.dp))
    }
}
