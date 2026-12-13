package com.junkfood.seal.ui.page.drop

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.R
import com.junkfood.seal.ui.theme.DropTheme

@Composable
fun DropOnboardingPage(
    onFinished: () -> Unit,
) {
    val colors = DropTheme.colors
    var currentStep by remember { mutableIntStateOf(0) }

    val titles =
        listOf(
            stringResource(R.string.drop_app_full_name),
            stringResource(R.string.drop_onboarding_title_2),
            stringResource(R.string.drop_onboarding_title_3),
        )
    val subtitles =
        listOf(
            stringResource(R.string.drop_onboarding_subtitle),
            stringResource(R.string.drop_onboarding_subtitle_2),
            stringResource(R.string.drop_onboarding_subtitle_3),
        )

    Box(
        modifier =
            Modifier.fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors =
                            listOf(
                                colors.heroGradientTop,
                                colors.heroGradientMid,
                                colors.heroGradientBottom,
                            )
                    )
                )
    ) {
        // Organic curved wave bands matching Screen 1 bottom half
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            val backWave =
                Path().apply {
                    moveTo(0f, h * 0.68f)
                    cubicTo(
                        w * 0.30f,
                        h * 0.54f,
                        w * 0.68f,
                        h * 0.72f,
                        w,
                        h * 0.56f,
                    )
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
            drawPath(
                path = backWave,
                brush =
                    Brush.verticalGradient(
                        colors = listOf(colors.onboardingWaveBackStart, colors.onboardingWaveBackEnd),
                        startY = h * 0.54f,
                        endY = h,
                    ),
            )

            val frontWave =
                Path().apply {
                    moveTo(0f, h * 0.80f)
                    cubicTo(
                        w * 0.28f,
                        h * 0.74f,
                        w * 0.65f,
                        h * 0.90f,
                        w,
                        h * 0.78f,
                    )
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
            drawPath(
                path = frontWave,
                brush =
                    Brush.verticalGradient(
                        colors = listOf(colors.onboardingWaveFrontStart, colors.onboardingWaveFrontEnd),
                        startY = h * 0.74f,
                        endY = h,
                    ),
            )
        }

        Column(
            modifier =
                Modifier.fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .widthIn(max = 560.dp)
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Subtle top-right Skip action so user can jump straight in anytime
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.onboardingSkipBg,
                    modifier =
                        Modifier.clip(RoundedCornerShape(20.dp))
                            .clickable(onClick = onFinished)
                            .testTag("onboarding_skip_btn"),
                ) {
                    Text(
                        text = stringResource(R.string.drop_onboarding_skip),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onboardingSkipText,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.weight(0.55f))

            // Glossy Hero Rounded-Square App Icon with Orbit Ring
            Box(
                modifier = Modifier.size(164.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    rotate(degrees = -14f) {
                        drawOval(
                            color =
                                if (colors.isBlackLime) colors.primary.copy(alpha = 0.85f)
                                else Color.White.copy(alpha = 0.85f),
                            topLeft = Offset(size.width * 0.04f, size.height * 0.25f),
                            size = Size(size.width * 0.92f, size.height * 0.50f),
                            style = Stroke(width = 1.8.dp.toPx()),
                        )
                    }
                }

                Box(
                    modifier =
                        Modifier.size(116.dp)
                            .shadow(
                                elevation = 16.dp,
                                shape = RoundedCornerShape(30.dp),
                                ambientColor = colors.onboardingIconShadow,
                                spotColor = colors.onboardingIconShadow,
                            )
                            .clip(RoundedCornerShape(30.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(colors.onboardingIconStart, colors.onboardingIconEnd)
                                )
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.size(66.dp)) {
                        val w = size.width
                        val h = size.height
                        val strokePx = 6.dp.toPx()

                        // Thick white download arrow
                        val arrowPath =
                            Path().apply {
                                moveTo(w * 0.5f, h * 0.14f)
                                lineTo(w * 0.5f, h * 0.62f)
                                moveTo(w * 0.26f, h * 0.42f)
                                lineTo(w * 0.5f, h * 0.66f)
                                lineTo(w * 0.74f, h * 0.42f)
                            }
                        drawPath(
                            path = arrowPath,
                            color = Color.White,
                            style =
                                Stroke(
                                    width = strokePx,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                ),
                        )
                        // Bottom tray bar
                        drawRoundRect(
                            color = if (colors.isBlackLime) colors.primary else Color.White,
                            topLeft = Offset(w * 0.16f, h * 0.77f),
                            size = Size(w * 0.68f, strokePx * 1.05f),
                            cornerRadius = CornerRadius(strokePx, strokePx),
                        )
                        // Small lime play pill badge at bottom-right
                        val badgeSize = w * 0.30f
                        val bx = w * 0.66f
                        val by = h * 0.52f
                        drawRoundRect(
                            color = colors.primary,
                            topLeft = Offset(bx, by),
                            size = Size(badgeSize, badgeSize * 0.85f),
                            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                        )
                        val tri =
                            Path().apply {
                                moveTo(bx + badgeSize * 0.36f, by + badgeSize * 0.20f)
                                lineTo(bx + badgeSize * 0.72f, by + badgeSize * 0.425f)
                                lineTo(bx + badgeSize * 0.36f, by + badgeSize * 0.65f)
                                close()
                            }
                        drawPath(
                            path = tri,
                            color = if (colors.isBlackLime) colors.onPrimary else Color.White,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            AnimatedContent(
                targetState = currentStep,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "onboarding_copy",
            ) { step ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = titles[step],
                        style =
                            MaterialTheme.typography.displayMedium.copy(
                                fontSize = 31.sp,
                                lineHeight = 36.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        color = colors.text,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = subtitles[step],
                        style =
                            MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 15.sp,
                                lineHeight = 22.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                        color = colors.text,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 18.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.weight(0.55f))

            // 3D-styled tilted white Play Squircle Illustration matching Screen 1
            Box(
                modifier = Modifier.size(88.dp),
                contentAlignment = Alignment.Center,
            ) {
                // Depth base shadow layer
                Box(
                    modifier =
                        Modifier.size(72.dp)
                            .rotate(-12f)
                            .padding(top = 6.dp, start = 4.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.onboardingPlayShadow)
                )
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.surface,
                    shadowElevation = 14.dp,
                    modifier =
                        Modifier.size(72.dp)
                            .rotate(-12f)
                            .clickable {
                                if (currentStep < 2) currentStep++ else onFinished()
                            },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = colors.text,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(0.45f))

            // Bottom Row: Centered 3-dot indicator + Dark Circular Arrow Button
            Box(
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(3) { index ->
                        val active = index == currentStep
                        val dotWidth by
                            animateDpAsState(
                                targetValue = if (active) 22.dp else 8.dp,
                                animationSpec = tween(220),
                                label = "onboarding_dot_width",
                            )
                        Box(
                            modifier =
                                Modifier.size(width = dotWidth, height = 8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (active) colors.accentLimeDeep
                                        else colors.accentLimeDeep.copy(alpha = 0.28f)
                                    )
                                    .clickable { currentStep = index }
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = colors.darkSurface,
                    shadowElevation = 8.dp,
                    modifier =
                        Modifier.align(Alignment.CenterEnd)
                            .size(56.dp)
                            .testTag("onboarding_next_btn"),
                ) {
                    IconButton(
                        onClick = {
                            if (currentStep < 2) {
                                currentStep++
                            } else {
                                onFinished()
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = stringResource(R.string.confirm),
                            tint = if (colors.isBlackLime) colors.primary else Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }
    }
}
