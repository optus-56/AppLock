package com.lockly.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lockly.app.R
import com.lockly.app.domain.model.LockSettings
import com.lockly.app.monitoring.ProtectionNotification
import com.lockly.app.system.ProtectionAccess
import com.lockly.app.ui.components.LocklyCard
import com.lockly.app.ui.components.LocklyDialog
import com.lockly.app.ui.components.LocklyToggle
import com.lockly.app.ui.components.ProtectionSetupCard
import com.lockly.app.ui.components.ScreenHeader
import com.lockly.app.ui.components.SectionHeader
import com.lockly.app.ui.components.SoftButton
import com.lockly.app.ui.components.StatusPill
import com.lockly.app.ui.components.StatusTone
import com.lockly.app.ui.theme.AccentLavender
import com.lockly.app.ui.theme.AccentViolet
import com.lockly.app.ui.theme.LocklyOutline
import com.lockly.app.ui.theme.LocklyOutlineSoft
import com.lockly.app.ui.theme.LocklySurfaceHigh
import com.lockly.app.ui.theme.TextPrimary
import com.lockly.app.ui.theme.TextSecondary
import com.lockly.app.ui.theme.TextTertiary

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onManageApps: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showTurnOffDialog by rememberSaveable { mutableStateOf(false) }
    var showNotificationDialog by rememberSaveable { mutableStateOf(false) }

    val startedMessage = stringResource(R.string.settings_protection_started)
    val stoppedMessage = stringResource(R.string.settings_protection_stopped)
    val missingAccessMessage = stringResource(R.string.settings_complete_steps)

    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is SettingsEvent.ProtectionStarted -> snackbarHostState.showSnackbar(startedMessage)
                is SettingsEvent.ProtectionStopped -> snackbarHostState.showSnackbar(stoppedMessage)
                is SettingsEvent.MissingRequiredAccess ->
                    snackbarHostState.showSnackbar(missingAccessMessage)
            }
        }
    }

    val versionName = remember(context) {
        runCatching {
            @Suppress("DEPRECATION")
            context.packageManager
                .getPackageInfo(context.packageName, 0)
                .versionName
        }.getOrNull() ?: "1.0.0"
    }

    val protectionTone = when {
        state.startError != null && state.settings.protectionEnabled -> StatusTone.ERROR
        state.settings.protectionEnabled && !state.access.canActivate -> StatusTone.WARNING
        state.settings.protectionEnabled && !state.serviceRunning -> StatusTone.ACCENT
        state.settings.protectionEnabled -> StatusTone.ACTIVE
        else -> StatusTone.OFF
    }
    val protectionLabel = when (protectionTone) {
        StatusTone.ACTIVE -> stringResource(R.string.status_active)
        StatusTone.WARNING -> stringResource(R.string.status_degraded)
        StatusTone.ERROR -> stringResource(R.string.status_service_error)
        StatusTone.ACCENT -> stringResource(R.string.status_starting)
        else -> stringResource(R.string.status_off)
    }
    val protectionDescription = when {
        state.settings.protectionEnabled && state.access.canActivate ->
            stringResource(R.string.settings_protection_on)

        state.settings.protectionEnabled ->
            stringResource(R.string.hero_degraded_body)

        state.access.canActivate -> stringResource(R.string.settings_protection_off)
        else -> stringResource(R.string.settings_protection_needs_setup)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(top = 10.dp, bottom = 28.dp),
        ) {
            ScreenHeader(
                title = stringResource(R.string.settings_title),
                subtitle = stringResource(R.string.settings_subtitle),
                onBack = onBack,
            )

            Spacer(Modifier.height(22.dp))

            LocklyCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(18.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        StatusPill(text = protectionLabel, tone = protectionTone)
                        Text(
                            text = stringResource(R.string.settings_protection_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            modifier = Modifier.padding(top = 13.dp),
                        )
                        Text(
                            text = protectionDescription,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            modifier = Modifier.padding(top = 3.dp),
                        )
                    }
                    Spacer(Modifier.size(14.dp))
                    LocklyToggle(
                        checked = state.settings.protectionEnabled,
                        enabled = state.switchEnabled,
                        onCheckedChange = { checked ->
                            if (checked) {
                                viewModel.setProtectionEnabled(true)
                            } else {
                                showTurnOffDialog = true
                            }
                        },
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            SoftButton(
                text = stringResource(R.string.action_manage_apps),
                icon = Icons.Rounded.Apps,
                onClick = onManageApps,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(26.dp))

            SectionHeader(title = stringResource(R.string.settings_relock_section))
            Text(
                text = stringResource(R.string.settings_relock_desc),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                modifier = Modifier.padding(top = 5.dp, bottom = 12.dp),
            )

            LocklyCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 4.dp),
            ) {
                LockSettings.RelockOptions.forEachIndexed { index, seconds ->
                    RelockOptionRow(
                        seconds = seconds,
                        selected = state.settings.relockTimeoutSeconds == seconds,
                        onClick = { viewModel.setRelockTimeout(seconds) },
                    )
                    if (index != LockSettings.RelockOptions.lastIndex) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp)
                                .height(1.dp)
                                .background(LocklyOutlineSoft),
                        )
                    }
                }
            }

            Spacer(Modifier.height(26.dp))

            SectionHeader(title = stringResource(R.string.settings_notifications_section))

            Spacer(Modifier.height(12.dp))

            LocklyCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showNotificationDialog = true }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(AccentLavender.copy(alpha = 0.10f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = AccentLavender,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 12.dp, end = 10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_notifications_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                        )
                        Text(
                            text = stringResource(
                                if (state.access.protectionNotificationVisible) {
                                    R.string.settings_notifications_desc_shown
                                } else {
                                    R.string.settings_notifications_desc_hidden
                                },
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Text(
                        text = stringResource(
                            if (state.access.protectionNotificationVisible) {
                                R.string.settings_notifications_state_shown
                            } else {
                                R.string.settings_notifications_state_hidden
                            },
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (state.access.protectionNotificationVisible) {
                            AccentLavender
                        } else {
                            TextTertiary
                        },
                    )
                    Icon(
                        imageVector = Icons.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = TextTertiary,
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .size(16.dp),
                    )
                }
            }

            Spacer(Modifier.height(26.dp))

            ProtectionSetupCard(
                access = state.access,
                onRefresh = viewModel::refresh,
                showRecommended = true,
                title = stringResource(R.string.settings_access_section),
                subtitle = stringResource(R.string.setup_footnote),
            )

            Spacer(Modifier.height(26.dp))

            SectionHeader(title = stringResource(R.string.settings_about_section))

            Spacer(Modifier.height(12.dp))

            LocklyCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
            ) {
                InfoBlock(
                    icon = Icons.Rounded.Security,
                    title = stringResource(R.string.settings_limitations_title),
                    body = stringResource(R.string.settings_limitations_body),
                )
                SettingsDivider()
                InfoBlock(
                    icon = Icons.Rounded.Lock,
                    title = stringResource(R.string.settings_privacy_title),
                    body = stringResource(R.string.settings_privacy_body),
                )
                SettingsDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { ProtectionAccess.openAppDetails(context) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = TextTertiary,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_open_app_settings),
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                        )
                        Text(
                            text = stringResource(R.string.settings_version, versionName),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextTertiary,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = TextTertiary,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = TextTertiary.copy(alpha = 0.7f),
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = stringResource(R.string.privacy_footer),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(start = 7.dp),
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 18.dp),
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = LocklySurfaceHigh,
                contentColor = TextPrimary,
                shape = RoundedCornerShape(16.dp),
            )
        }
    }

    if (showNotificationDialog) {
        LocklyDialog(
            title = stringResource(R.string.notification_settings_dialog_title),
            body = stringResource(R.string.notification_settings_dialog_body),
            confirmLabel = stringResource(R.string.action_open_settings),
            dismissLabel = stringResource(R.string.action_not_now),
            icon = Icons.Rounded.NotificationsActive,
            onDismiss = { showNotificationDialog = false },
            onConfirm = {
                showNotificationDialog = false
                if (state.access.notificationsEnabled) {
                    ProtectionAccess.openNotificationChannelSettings(
                        context,
                        ProtectionNotification.CHANNEL_ID,
                    )
                } else {
                    ProtectionAccess.openNotificationSettings(context)
                }
            },
        )
    }

    if (showTurnOffDialog) {
        LocklyDialog(
            title = stringResource(R.string.settings_turn_off_title),
            body = stringResource(R.string.settings_turn_off_body),
            confirmLabel = stringResource(R.string.action_turn_off),
            dismissLabel = stringResource(R.string.action_cancel),
            icon = Icons.Rounded.Warning,
            destructive = true,
            onDismiss = { showTurnOffDialog = false },
            onConfirm = {
                showTurnOffDialog = false
                viewModel.setProtectionEnabled(false)
            },
        )
    }
}

@Composable
private fun RelockOptionRow(
    seconds: Long,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val label = when (seconds) {
        0L -> stringResource(R.string.settings_relock_immediately)
        15L -> stringResource(R.string.settings_relock_15)
        30L -> stringResource(R.string.settings_relock_30)
        60L -> stringResource(R.string.settings_relock_60)
        300L -> stringResource(R.string.settings_relock_300)
        else -> stringResource(R.string.settings_relock_30)
    }
    val hint = if (seconds == 0L) {
        stringResource(R.string.settings_relock_immediately_hint)
    } else {
        stringResource(R.string.settings_relock_timed_hint)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(21.dp)
                .clip(CircleShape)
                .border(
                    width = if (selected) 6.dp else 1.5.dp,
                    color = if (selected) AccentLavender else LocklyOutline,
                    shape = CircleShape,
                ),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 13.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) TextPrimary else TextSecondary,
            )
            if (selected) {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        if (seconds == LockSettings.DEFAULT_RELOCK_SECONDS) {
            Text(
                text = stringResource(R.string.setup_recommended_badge),
                style = MaterialTheme.typography.labelSmall,
                color = AccentLavender.copy(alpha = 0.85f),
                modifier = Modifier
                    .clip(CircleShape)
                    .background(AccentLavender.copy(alpha = 0.08f))
                    .padding(horizontal = 7.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun InfoBlock(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String,
) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            AccentViolet.copy(alpha = 0.16f),
                            AccentLavender.copy(alpha = 0.07f),
                        ),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = AccentLavender,
                modifier = Modifier.size(17.dp),
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun SettingsDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 15.dp)
            .height(1.dp)
            .background(LocklyOutlineSoft),
    )
}
