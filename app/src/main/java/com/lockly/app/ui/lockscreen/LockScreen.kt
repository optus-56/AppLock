package com.lockly.app.ui.lockscreen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockly.app.R
import com.lockly.app.ui.components.GradientButton
import com.lockly.app.ui.components.LocklyBackground
import com.lockly.app.ui.components.SoftButton
import com.lockly.app.ui.components.TextAction
import com.lockly.app.ui.theme.AccentBlue
import com.lockly.app.ui.theme.AccentLavender
import com.lockly.app.ui.theme.AccentViolet
import com.lockly.app.ui.theme.DangerRose
import com.lockly.app.ui.theme.LocklySurfaceElevated
import com.lockly.app.ui.theme.SuccessMint
import com.lockly.app.ui.theme.TextPrimary
import com.lockly.app.ui.theme.TextSecondary
import com.lockly.app.ui.theme.TextTertiary

@Composable
fun LockScreen(
    state: LockScreenUiState,
    onAuthenticate: () -> Unit,
    onUseDeviceCredential: () -> Unit,
    onClose: () -> Unit,
    onOpenSecuritySettings: () -> Unit,
) {
    LocklyBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 26.dp)
                .padding(top = 22.dp, bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Security,
                    contentDescription = null,
                    tint = AccentLavender.copy(alpha = 0.75f),
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = stringResource(R.string.lock_protected_by),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (state.phase == LockPhase.BLOCKED) {
                    BlockedContent(
                        deviceSecure = state.deviceSecure,
                    )
                } else {
                    AppIdentity(state = state)

                    Spacer(Modifier.height(22.dp))

                    AnimatedContent(
                        targetState = state.phase == LockPhase.SUCCESS,
                        transitionSpec = {
                            (fadeIn(tween(220)) + scaleIn(initialScale = 0.86f))
                                .togetherWith(fadeOut(tween(120)))
                        },
                        label = "lockHeadline",
                    ) { success ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = stringResource(
                                    if (success) R.string.lock_unlocked else R.string.lock_title,
                                ),
                                style = MaterialTheme.typography.displaySmall,
                                color = if (success) SuccessMint else TextPrimary,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = stringResource(R.string.lock_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 7.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(20.dp))

                    AppChip(label = state.appLabel)

                    Spacer(Modifier.height(24.dp))

                    if (state.phase == LockPhase.SUCCESS) {
                        SuccessMark()
                    } else {
                        FingerprintScanner(
                            active = state.phase == LockPhase.AUTHENTICATING,
                            onClick = onAuthenticate,
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    StatusLine(state = state)
                }
            }

            BottomActions(
                state = state,
                onAuthenticate = onAuthenticate,
                onUseDeviceCredential = onUseDeviceCredential,
                onClose = onClose,
                onOpenSecuritySettings = onOpenSecuritySettings,
            )

            Spacer(Modifier.height(12.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = TextTertiary.copy(alpha = 0.65f),
                    modifier = Modifier.size(11.dp),
                )
                Text(
                    text = stringResource(R.string.lock_privacy_footer),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary.copy(alpha = 0.75f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun AppIdentity(state: LockScreenUiState) {
    val glowPulse by rememberInfiniteTransition(label = "iconGlow").animateFloat(
        initialValue = 0.85f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "iconGlowPulse",
    )

    Box(
        modifier = Modifier.size(104.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        AccentViolet.copy(alpha = 0.22f * glowPulse),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = size.minDimension * 0.52f,
                ),
                radius = size.minDimension * 0.52f,
            )
        }
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(23.dp))
                .background(
                    Brush.linearGradient(
                        listOf(LocklySurfaceElevated, Color(0xFF202231)),
                    ),
                )
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(23.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (state.appIcon != null) {
                Image(
                    bitmap = state.appIcon,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = state.appLabel.trim().firstOrNull()?.uppercase() ?: "?",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun AppChip(label: String) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.035f))
            .border(1.dp, Color.White.copy(alpha = 0.07f), CircleShape)
            .padding(horizontal = 13.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Lock,
            contentDescription = null,
            tint = AccentLavender.copy(alpha = 0.9f),
            modifier = Modifier.size(11.dp),
        )
        Text(
            text = stringResource(R.string.lock_app_is_protected, label),
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun FingerprintScanner(
    active: Boolean,
    onClick: () -> Unit,
) {
    val transition = rememberInfiniteTransition(label = "fingerprintPulse")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "fingerprintPulseValue",
    )
    val iconAlpha by transition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "fingerprintAlpha",
    )

    Box(
        modifier = Modifier.size(176.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val baseRadius = size.minDimension * 0.29f
            val spread = size.minDimension * 0.20f
            repeat(2) { ring ->
                val progress = ((pulse + ring * 0.5f) % 1f)
                drawCircle(
                    color = AccentLavender.copy(alpha = (1f - progress) * 0.16f),
                    radius = baseRadius + spread * progress,
                    style = Stroke(
                        width = 1.4.dp.toPx(),
                        cap = StrokeCap.Round,
                    ),
                )
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        AccentViolet.copy(alpha = 0.20f),
                        AccentBlue.copy(alpha = 0.06f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = baseRadius * 1.15f,
                ),
                radius = baseRadius * 1.15f,
            )
        }

        Box(
            modifier = Modifier
                .size(118.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            AccentViolet.copy(alpha = 0.24f),
                            Color(0xFF121220),
                        ),
                    ),
                )
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            AccentLavender.copy(alpha = 0.48f),
                            AccentBlue.copy(alpha = 0.20f),
                        ),
                    ),
                    shape = CircleShape,
                )
                .clickable(role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Fingerprint,
                contentDescription = stringResource(R.string.cd_fingerprint),
                tint = AccentLavender.copy(alpha = if (active) iconAlpha else 0.9f),
                modifier = Modifier.size(52.dp),
            )
        }
    }
}

@Composable
private fun SuccessMark() {
    val scale = remember { Animatable(0.55f) }
    LaunchedEffect(Unit) {
        scale.animateTo(
            targetValue = 1f,
            animationSpec = spring(stiffness = 300f, dampingRatio = 0.62f),
        )
    }
    Box(
        modifier = Modifier.size(176.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size((118 * scale.value).dp)
                .clip(CircleShape)
                .background(SuccessMint.copy(alpha = 0.12f))
                .border(1.dp, SuccessMint.copy(alpha = 0.4f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = stringResource(R.string.lock_unlocked),
                tint = SuccessMint,
                modifier = Modifier.size(54.dp),
            )
        }
    }
}

@Composable
private fun StatusLine(state: LockScreenUiState) {
    val message = state.messageRes?.let { stringResource(it) }

    AnimatedContent(
        targetState = Triple(state.phase, message, state.phase == LockPhase.SUCCESS),
        transitionSpec = {
            fadeIn(tween(200)) togetherWith fadeOut(tween(120))
        },
        label = "lockStatus",
    ) { (phase, text, success) ->
        val isError = phase in setOf(
            LockPhase.FAILED,
            LockPhase.CANCELLED,
            LockPhase.UNAVAILABLE,
        )
        when {
            success -> Text(
                text = stringResource(R.string.lock_unlocked),
                style = MaterialTheme.typography.titleSmall,
                color = SuccessMint,
                textAlign = TextAlign.Center,
            )

            phase == LockPhase.AUTHENTICATING -> Text(
                text = stringResource(R.string.lock_waiting),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center,
            )

            isError && text != null -> Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(DangerRose.copy(alpha = 0.075f))
                    .border(1.dp, DangerRose.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = DangerRose,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = DangerRose,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }

            text != null -> Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center,
            )

            else -> Text(
                text = stringResource(R.string.lock_tap_fingerprint),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun BottomActions(
    state: LockScreenUiState,
    onAuthenticate: () -> Unit,
    onUseDeviceCredential: () -> Unit,
    onClose: () -> Unit,
    onOpenSecuritySettings: () -> Unit,
) {
    if (state.phase == LockPhase.SUCCESS) {
        Text(
            text = stringResource(R.string.lock_unlocked),
            style = MaterialTheme.typography.titleSmall,
            color = SuccessMint,
        )
        return
    }

    if (state.phase == LockPhase.BLOCKED) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            GradientButton(
                text = stringResource(R.string.lock_open_security_settings),
                icon = Icons.Rounded.Security,
                onClick = onOpenSecuritySettings,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            TextAction(
                text = stringResource(R.string.lock_close_app),
                onClick = onClose,
                color = TextTertiary,
            )
        }
        return
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GradientButton(
            text = stringResource(
                when (state.phase) {
                    LockPhase.AUTHENTICATING -> R.string.lock_authenticating
                    LockPhase.FAILED,
                    LockPhase.CANCELLED,
                    LockPhase.UNAVAILABLE,
                    -> R.string.lock_auth_retry

                    else -> R.string.lock_auth_action
                },
            ),
            icon = Icons.Rounded.Fingerprint,
            enabled = state.phase != LockPhase.AUTHENTICATING,
            onClick = onAuthenticate,
            modifier = Modifier.fillMaxWidth(),
        )

        if (state.showCredentialFallback && state.deviceSecure) {
            Spacer(Modifier.height(9.dp))
            SoftButton(
                text = stringResource(R.string.lock_use_device_pin),
                icon = Icons.Rounded.Lock,
                onClick = onUseDeviceCredential,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(3.dp))

        TextAction(
            text = stringResource(R.string.lock_close_app),
            onClick = onClose,
            color = TextTertiary,
        )
    }
}

@Composable
private fun BlockedContent(deviceSecure: Boolean) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(DangerRose.copy(alpha = 0.10f))
                .border(1.dp, DangerRose.copy(alpha = 0.25f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                tint = DangerRose,
                modifier = Modifier.size(42.dp),
            )
        }
        Spacer(Modifier.height(22.dp))
        Text(
            text = stringResource(
                if (deviceSecure) {
                    R.string.lock_error_unavailable
                } else {
                    R.string.lock_no_screen_lock_title
                },
            ),
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(9.dp))
        Text(
            text = stringResource(R.string.lock_no_screen_lock_body),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
    }
}
