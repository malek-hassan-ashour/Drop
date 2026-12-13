package com.junkfood.seal.ui.page.drop

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * Physical spring press compression for cards, pills, and action buttons.
 */
fun Modifier.dropPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.97f,
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by
        animateFloatAsState(
            targetValue = if (isPressed) pressedScale else 1f,
            animationSpec =
                spring(
                    dampingRatio = 0.72f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            label = "drop_press_scale",
        )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Crisp staggered entrance animation for initial dashboard cards.
 * Uses clamped index delay so lists always stay snappy.
 */
@Composable
fun DropStaggeredReveal(
    index: Int,
    modifier: Modifier = Modifier,
    delayStepMs: Int = 38,
    content: @Composable () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        val clampedDelay = (index.coerceIn(0, 6) * delayStepMs).toLong()
        if (clampedDelay > 0L) delay(clampedDelay)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        )
    }
    val value = progress.value
    Box(
        modifier =
            modifier.graphicsLayer {
                alpha = value
                translationY = (1f - value) * 20f
                val s = 0.975f + (value * 0.025f)
                scaleX = s
                scaleY = s
            }
    ) {
        content()
    }
}

/**
 * Subtle infinite breathing status beacon for live downloads and ready engine status.
 */
@Composable
fun DropLivePulseDot(
    color: Color,
    size: Dp = 7.dp,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "live_pulse")
    val haloScale by
        transition.animateFloat(
            initialValue = 1f,
            targetValue = 2.0f,
            animationSpec =
                infiniteRepeatable(
                    animation = tween(durationMillis = 1300, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Restart,
                ),
            label = "pulse_halo_scale",
        )
    val haloAlpha by
        transition.animateFloat(
            initialValue = 0.55f,
            targetValue = 0f,
            animationSpec =
                infiniteRepeatable(
                    animation = tween(durationMillis = 1300, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
            label = "pulse_halo_alpha",
        )

    Box(
        modifier = modifier.size(size * 2.1f),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier.size(size)
                    .graphicsLayer {
                        scaleX = haloScale
                        scaleY = haloScale
                    }
                    .alpha(haloAlpha)
                    .clip(CircleShape)
                    .background(color)
        )
        Box(
            modifier =
                Modifier.size(size)
                    .clip(CircleShape)
                    .background(color)
        )
    }
}

/**
 * Enterprise pill badge for task state, format metadata, or live indicators.
 */
@Composable
fun DropStatusChip(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    showPulse: Boolean = false,
    pulseColor: Color = contentColor,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        border = borderColor?.let { BorderStroke(0.8.dp, it) },
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (showPulse) {
                DropLivePulseDot(color = pulseColor, size = 5.5.dp)
            }
            Text(
                text = text,
                style =
                    MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Rolling animated number counter for KPI stats.
 */
@Composable
fun DropAnimatedCounter(
    count: Int,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = count,
        transitionSpec = {
            (slideInVertically(tween(200)) { if (targetState > initialState) it / 2 else -it / 2 } +
                fadeIn(tween(180))) togetherWith
                (slideOutVertically(tween(160)) { if (targetState > initialState) -it / 2 else it / 2 } +
                    fadeOut(tween(140)))
        },
        label = "animated_counter",
        modifier = modifier,
    ) { value ->
        Text(
            text = value.toString(),
            style = style.copy(fontFeatureSettings = "tnum"),
            color = color,
        )
    }
}
