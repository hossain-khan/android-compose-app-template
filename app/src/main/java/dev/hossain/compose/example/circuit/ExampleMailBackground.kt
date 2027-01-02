package dev.hossain.compose.example.circuit

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.compositeOver

internal fun ColorScheme.mailBackground(
    tintAlpha: Float = 0.14f,
    fadeEnd: Float = 0.3f,
): Brush =
    Brush.verticalGradient(
        0f to primaryContainer.copy(alpha = tintAlpha).compositeOver(surface),
        fadeEnd to surface,
    )
