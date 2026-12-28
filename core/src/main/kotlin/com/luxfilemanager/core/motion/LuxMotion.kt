package com.luxfilemanager.core.motion

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import com.luxfilemanager.core.theme.LuxTheme

/**
 * Unified, high-refresh-rate (60/90/120 Hz) motion specification.
 * All interactive feedback operates strictly inside graphicsLayer so it never
 * triggers relayout, remeasure, or shadow re-rasterization.
 */
object LuxMotion {
    /** Smooth iOS-like deceleration curve with crisp settle and zero overshoot. */
    val FluidEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

    /** Fast exit curve for snappy push/pop transitions. */
    val ExitEasing = CubicBezierEasing(0.4f, 0f, 1f, 1f)

    const val TAB_FADE_MS = 160
    const val NAV_ENTER_MS = 230
    const val NAV_EXIT_MS = 170
    const val PRESS_MS = 95
    const val CONTENT_SWITCH_MS = 180

    /** Critically damped spring for pill indicator glide — fast, fluid, zero wobble. */
    val PillSpring: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.88f,
        stiffness = 520f,
        visibilityThreshold = 0.001f
    )

    val MicroSpring: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.90f,
        stiffness = Spring.StiffnessMedium
    )

    fun <T> settleTween(reduceMotion: Boolean, durationMs: Int = NAV_ENTER_MS): FiniteAnimationSpec<T> =
        tween(durationMillis = if (reduceMotion) 0 else durationMs, easing = FluidEasing)
}

/**
 * Subtle GPU-only press compression (0.975f scale) that runs on the RenderThread.
 * Eliminates layout thrashing and gives tactile native feel across cards, pills, and buttons.
 */
fun Modifier.luxPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.972f
): Modifier = composed {
    val reduceMotion = LuxTheme.reduceMotion
    if (reduceMotion) return@composed this
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = tween(durationMillis = LuxMotion.PRESS_MS, easing = LuxMotion.FluidEasing),
        label = "pressScale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
