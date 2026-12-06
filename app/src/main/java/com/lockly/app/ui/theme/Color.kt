package com.lockly.app.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

val LocklyBlack = Color(0xFF08080A)
val LocklyNearBlack = Color(0xFF0B0B0D)
val LocklySurface = Color(0xFF121214)
val LocklySurfaceElevated = Color(0xFF171719)
val LocklySurfaceHigh = Color(0xFF1E1E22)

val AccentLavender = Color(0xFFB3C0FF)
val AccentViolet = Color(0xFFA0AFFF)
val AccentBlue = Color(0xFF8FB4FF)
val AccentIce = Color(0xFFD6DEFF)

val SuccessMint = Color(0xFF7FD8B4)
val WarningAmber = Color(0xFFE7C27D)
val DangerRose = Color(0xFFF0919F)

val TextPrimary = Color(0xFFF3F3F5)
val TextSecondary = Color(0xFFA6A6AE)
val TextTertiary = Color(0xFF73737C)
val LocklyOutline = Color(0xFF2B2B31)
val LocklyOutlineSoft = Color(0xFF202024)

// Flat brushes kept under the original names so every surface renders as a solid colour.
val AccentGradient = Brush.linearGradient(listOf(AccentLavender, AccentLavender))
val AccentGradientVertical = Brush.verticalGradient(listOf(AccentLavender, AccentLavender))
val SuccessGradient = Brush.linearGradient(listOf(SuccessMint, SuccessMint))
val CardGradient = Brush.linearGradient(listOf(LocklySurface, LocklySurface))
val CardGradientSoft = Brush.linearGradient(listOf(LocklySurface, LocklySurface))
