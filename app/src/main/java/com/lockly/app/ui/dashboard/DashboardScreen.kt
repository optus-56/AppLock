package com.lockly.app.ui.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lockly.app.R
import com.lockly.app.ui.components.AccentBorderedCard
import com.lockly.app.ui.components.AppIcon
import com.lockly.app.ui.components.GradientButton
import com.lockly.app.ui.components.LocklyCard
import com.lockly.app.ui.components.ProtectionRing
import com.lockly.app.ui.components.ProtectionSetupCard
import com.lockly.app.ui.components.SectionHeader
import com.lockly.app.ui.components.SoftButton
import com.lockly.app.ui.components.StatusPill
import com.lockly.app.ui.components.StatusTone
import com.lockly.app.ui.theme.AccentLavender
import com.lockly.app.ui.theme.AccentViolet
import com.lockly.app.ui.theme.LocklySurfaceElevated
import com.lockly.app.ui.theme.LocklySurfaceHigh
import com.lockly.app.ui.theme.TextPrimary
import com.lockly.app.ui.theme.TextSecondary
import com.lockly.app.ui.theme.TextTertiary
import com.lockly.app.ui.theme.WarningAmber

@Composable
fun DashboardScreen(
    onManageApps: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: DashboardViewModel = viewModel(factory = DashboardViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val missingAccessMessage = stringResource(R.string.settings_complete_steps)
    val startedMessage = stringResource(R.string.settings_protection_started)

    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is DashboardEvent.MissingRequiredAccess ->
                    snackbarHostState.showSnackbar(missingAccessMessage)

                is DashboardEvent.ProtectionStarted ->
                    snackbarHostState.showSnackbar(startedMessage)
            }
        }
    }

    val status = state.status
    val pillText = when (status) {
        ProtectionStatus.ACTIVE -> stringResource(R.string.status_active)
        ProtectionStatus.SETUP_REQUIRED -> stringResource(R.string.status_setup)
        ProtectionStatus.OFF -> stringResource(R.string.status_off)
        ProtectionStatus.DEGRADED -> stringResource(R.string.status_degraded)
        ProtectionStatus.STARTING -> stringResource(R.string.status_starting)
        ProtectionStatus.SERVICE_ERROR -> stringResource(R.string.status_service_error)
    }
    val pillTone = when (status) {
        ProtectionStatus.ACTIVE -> StatusTone.ACTIVE
        ProtectionStatus.SETUP_REQUIRED,
        ProtectionStatus.DEGRADED,
        -> StatusTone.WARNING

        ProtectionStatus.OFF -> StatusTone.OFF
        ProtectionStatus.STARTING -> StatusTone.ACCENT
        ProtectionStatus.SERVICE_ERROR -> StatusTone.ERROR
    }

    val heroTitle = when (status) {
        ProtectionStatus.ACTIVE -> stringResource(R.string.hero_active_title)
        ProtectionStatus.SETUP_REQUIRED -> stringResource(R.string.hero_setup_title)
        ProtectionStatus.OFF -> stringResource(R.string.hero_off_title)
        ProtectionStatus.DEGRADED -> stringResource(R.string.hero_degraded_title)
        ProtectionStatus.STARTING -> stringResource(R.string.status_starting)
        ProtectionStatus.SERVICE_ERROR -> stringResource(R.string.status_service_error)
    }
    val heroBody = when (status) {
        ProtectionStatus.ACTIVE -> stringResource(R.string.hero_active_body)
        ProtectionStatus.SETUP_REQUIRED -> stringResource(R.string.hero_setup_body)
        ProtectionStatus.OFF -> stringResource(R.string.hero_off_body)
        ProtectionStatus.DEGRADED -> stringResource(R.string.hero_degraded_body)
        ProtectionStatus.STARTING -> stringResource(R.string.hero_active_body)
        ProtectionStatus.SERVICE_ERROR -> stringResource(R.string.hero_service_error_body)
    }

    val readiness = listOf(
        state.access.usageAccess,
        state.access.overlayAccess,
        state.access.deviceSecure,
    ).count { it } / 3f
    val ringProgress = when (status) {
        ProtectionStatus.ACTIVE -> 1f
        ProtectionStatus.OFF -> if (state.protectedCount > 0) 0.65f else 0.2f
        ProtectionStatus.STARTING -> 0.9f
        else -> readiness.coerceIn(0.12f, 1f)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(top = 10.dp, bottom = 26.dp),
        ) {
            DashboardTopBar(onOpenSettings = onOpenSettings)

            Spacer(Modifier.height(22.dp))

            AccentBorderedCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 22.dp, vertical = 22.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusPill(text = pillText, tone = pillTone)
                    Text(
                        text = stringResource(R.string.app_name).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                    )
                }

                Spacer(Modifier.height(20.dp))

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    ProtectionRing(
                        progress = ringProgress,
                        size = 128.dp,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(84.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            AccentViolet.copy(alpha = 0.30f),
                                            AccentLavender.copy(alpha = 0.10f),
                                        ),
                                    ),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (state.isActive) {
                                    Icons.Rounded.Lock
                                } else {
                                    Icons.Rounded.Security
                                },
                                contentDescription = stringResource(R.string.cd_security_status),
                                tint = if (state.isActive) AccentLavender else TextSecondary,
                                modifier = Modifier.size(36.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                Text(
                    text = heroTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(7.dp))
                Text(
                    text = heroBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp),
                )

                Spacer(Modifier.height(22.dp))

                when (status) {
                    ProtectionStatus.ACTIVE -> {
                        GradientButton(
                            text = stringResource(R.string.hero_btn_manage),
                            icon = Icons.Rounded.ArrowForward,
                            onClick = onManageApps,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(9.dp))
                        SoftButton(
                            text = stringResource(R.string.action_review_setup),
                            icon = Icons.Rounded.Security,
                            onClick = onOpenSettings,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    ProtectionStatus.SETUP_REQUIRED,
                    ProtectionStatus.DEGRADED,
                    -> {
                        GradientButton(
                            text = stringResource(
                                if (status == ProtectionStatus.SETUP_REQUIRED) {
                                    R.string.hero_btn_setup
                                } else {
                                    R.string.hero_btn_fix
                                },
                            ),
                            icon = Icons.Rounded.Security,
                            onClick = onOpenSettings,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(9.dp))
                        SoftButton(
                            text = stringResource(R.string.action_choose_apps),
                            icon = Icons.Rounded.ArrowForward,
                            onClick = onManageApps,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    ProtectionStatus.OFF -> {
                        GradientButton(
                            text = stringResource(R.string.hero_btn_activate),
                            icon = Icons.Rounded.Lock,
                            onClick = viewModel::activateProtection,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(9.dp))
                        SoftButton(
                            text = stringResource(R.string.action_choose_apps),
                            icon = Icons.Rounded.ArrowForward,
                            onClick = onManageApps,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    ProtectionStatus.STARTING -> {
                        GradientButton(
                            text = stringResource(R.string.status_starting),
                            icon = Icons.Rounded.Lock,
                            onClick = {},
                            enabled = false,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    ProtectionStatus.SERVICE_ERROR -> {
                        GradientButton(
                            text = stringResource(R.string.action_retry),
                            icon = Icons.Rounded.ArrowForward,
                            onClick = viewModel::activateProtection,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StatCard(
                    icon = Icons.Rounded.Lock,
                    label = stringResource(R.string.dashboard_stat_apps),
                    value = state.protectedCount.toString(),
                    accent = AccentLavender,
                    modifier = Modifier.weight(1f),
                )
                StatCard(
                    icon = Icons.Rounded.Fingerprint,
                    label = stringResource(R.string.dashboard_stat_auth),
                    value = if (state.access.deviceSecure) {
                        stringResource(R.string.dashboard_stat_auth_value)
                    } else {
                        stringResource(R.string.setup_missing)
                    },
                    accent = if (state.access.deviceSecure) {
                        AccentLavender
                    } else {
                        WarningAmber
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            AnimatedVisibility(
                visible = !state.access.canActivate,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Column {
                    Spacer(Modifier.height(22.dp))
                    ProtectionSetupCard(
                        access = state.access,
                        onRefresh = viewModel::refresh,
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            SectionHeader(
                title = stringResource(R.string.section_protected_apps),
                actionLabel = stringResource(R.string.action_manage),
                onAction = onManageApps,
            )

            Spacer(Modifier.height(12.dp))

            if (state.protectedApps.isEmpty()) {
                LocklyCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onManageApps),
                    contentPadding = PaddingValues(18.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .background(AccentLavender.copy(alpha = 0.09f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = AccentLavender,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 14.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.no_apps_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                            )
                            Text(
                                text = stringResource(R.string.no_apps_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                modifier = Modifier.padding(top = 3.dp),
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = TextTertiary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(end = 8.dp),
                ) {
                    items(
                        items = state.protectedApps,
                        key = { it.packageName },
                    ) { app ->
                        Column(
                            modifier = Modifier
                                .width(72.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(onClick = onManageApps)
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(contentAlignment = Alignment.BottomEnd) {
                                AppIcon(app = app, size = 58.dp)
                                Box(
                                    modifier = Modifier
                                        .size(19.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(
                                            Brush.linearGradient(
                                                listOf(AccentLavender, AccentViolet),
                                            ),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = stringResource(
                                            R.string.cd_app_badge,
                                            app.label,
                                        ),
                                        tint = Color(0xFF171125),
                                        modifier = Modifier.size(10.dp),
                                    )
                                }
                            }
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            SettingsRow(onClick = onOpenSettings)

            Spacer(Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Security,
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
}

@Composable
private fun DashboardTopBar(onOpenSettings: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(
                    Brush.linearGradient(
                        listOf(AccentLavender.copy(alpha = 0.24f), AccentViolet.copy(alpha = 0.13f)),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Security,
                contentDescription = stringResource(R.string.cd_app_logo),
                tint = AccentLavender,
                modifier = Modifier.size(22.dp),
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
            )
            Text(
                text = stringResource(R.string.app_tagline),
                style = MaterialTheme.typography.bodySmall,
                color = TextTertiary,
            )
        }
        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(LocklySurfaceElevated),
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = stringResource(R.string.cd_open_settings),
                tint = TextSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun StatCard(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    LocklyCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 15.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.11f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 9.dp),
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}

@Composable
private fun SettingsRow(onClick: () -> Unit) {
    LocklyCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(AccentLavender.copy(alpha = 0.09f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null,
                    tint = AccentLavender,
                    modifier = Modifier.size(19.dp),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 13.dp),
            ) {
                Text(
                    text = stringResource(R.string.action_settings),
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                )
                Text(
                    text = stringResource(R.string.settings_row_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ArrowForward,
                contentDescription = null,
                tint = TextTertiary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
