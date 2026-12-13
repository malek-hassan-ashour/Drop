package com.junkfood.seal.ui.page.settings.appearance

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.HapticFeedback.slightHapticFeedback
import com.junkfood.seal.ui.common.LocalDropThemeStyle
import com.junkfood.seal.ui.common.Route
import com.junkfood.seal.ui.component.BackButton
import com.junkfood.seal.ui.component.PreferenceItem
import com.junkfood.seal.ui.page.drop.DropLogoBadge
import com.junkfood.seal.ui.page.drop.dropPressScale
import com.junkfood.seal.ui.theme.DropDimens
import com.junkfood.seal.ui.theme.DropTheme
import com.junkfood.seal.ui.theme.DropThemeStyle
import com.junkfood.seal.ui.theme.palette
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.toDisplayName
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearancePreferences(onNavigateBack: () -> Unit, onNavigateTo: (String) -> Unit) {
    val scrollBehavior =
        TopAppBarDefaults.exitUntilCollapsedScrollBehavior(
            rememberTopAppBarState(),
            canScroll = { true },
        )
    val colors = DropTheme.colors
    val activeStyle = LocalDropThemeStyle.current
    val view = LocalView.current

    val activeTitleRes =
        if (activeStyle == DropThemeStyle.BLACK_LIME) R.string.drop_black_lime_theme_name
        else R.string.drop_lemon_theme_name
    val activeDescRes =
        if (activeStyle == DropThemeStyle.BLACK_LIME) R.string.drop_black_lime_theme_desc
        else R.string.drop_lemon_theme_desc

    val bottomInsetPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = colors.bg,
        topBar = {
            LargeTopAppBar(
                title = { Text(text = stringResource(id = R.string.look_and_feel)) },
                navigationIcon = { BackButton(onNavigateBack) },
                colors =
                    TopAppBarDefaults.largeTopAppBarColors(
                        containerColor = colors.bg,
                        scrolledContainerColor = colors.nav,
                        titleContentColor = colors.text,
                    ),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxSize().padding(paddingValues),
                contentPadding =
                    PaddingValues(
                        start = DropDimens.Space16,
                        end = DropDimens.Space16,
                        top = DropDimens.Space12,
                        bottom = bottomInsetPadding + DropDimens.Space24,
                    ),
                verticalArrangement = Arrangement.spacedBy(DropDimens.Space16),
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(DropDimens.RadiusCard),
                        colors = CardDefaults.cardColors(containerColor = colors.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = DropDimens.CardElevation),
                        border = BorderStroke(DropDimens.CardBorderWidth, colors.softBorderAccent),
                        modifier = Modifier.fillMaxWidth().testTag("theme_live_preview"),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(DropDimens.Space16),
                            verticalArrangement = Arrangement.spacedBy(DropDimens.Space14),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    DropLogoBadge(size = 42.dp, cornerRadius = 14.dp)
                                    Column {
                                        Text(
                                            text = stringResource(activeTitleRes),
                                            style =
                                                MaterialTheme.typography.titleMedium.copy(
                                                    fontWeight = FontWeight.Bold
                                                ),
                                            color = colors.text,
                                        )
                                        Text(
                                            text = stringResource(activeDescRes),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary,
                                        )
                                    }
                                }

                                Spacer(Modifier.width(8.dp))

                                Box(
                                    modifier =
                                        Modifier.size(28.dp)
                                            .clip(CircleShape)
                                            .background(colors.circleActionBg)
                                            .border(1.dp, colors.circleActionBorder, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = stringResource(R.string.drop_theme_preview_active),
                                        tint = colors.circleActionContent,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = colors.surface2,
                                border = BorderStroke(1.dp, colors.border),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.drop_theme_preview_sample_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.text,
                                    )
                                    LinearProgressIndicator(
                                        progress = { 0.68f },
                                        modifier =
                                            Modifier.fillMaxWidth()
                                                .height(7.dp)
                                                .clip(RoundedCornerShape(4.dp)),
                                        color = colors.limeStroke,
                                        trackColor = colors.track,
                                        strokeCap = StrokeCap.Round,
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    PreferenceUtil.setOnboardingCompleted(false)
                                    onNavigateTo(Route.ONBOARDING)
                                },
                                shape = RoundedCornerShape(DropDimens.RadiusButton),
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor = colors.ctaContainer,
                                        contentColor = colors.onCta,
                                    ),
                                border =
                                    if (colors.ctaBorder != Color.Transparent) {
                                        BorderStroke(1.25.dp, colors.ctaBorder)
                                    } else null,
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .height(DropDimens.SecondaryButtonHeight),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PlayCircleOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.drop_replay_welcome))
                            }
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.drop_theme_section),
                            style =
                                MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                            color = colors.text,
                        )
                        Text(
                            text = stringResource(R.string.drop_theme_section_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(DropDimens.Space12),
                        ) {
                            ThemePresetOptionCard(
                                style = DropThemeStyle.LEMON,
                                title = stringResource(R.string.drop_lemon_theme_name),
                                subtitle = stringResource(R.string.drop_lemon_theme_desc),
                                selected = activeStyle != DropThemeStyle.BLACK_LIME,
                                onSelect = {
                                    view.slightHapticFeedback()
                                    PreferenceUtil.modifyThemeStyle(DropThemeStyle.LEMON)
                                },
                                modifier = Modifier.weight(1f).testTag("theme_option_lemon"),
                            )
                            ThemePresetOptionCard(
                                style = DropThemeStyle.BLACK_LIME,
                                title = stringResource(R.string.drop_black_lime_theme_name),
                                subtitle = stringResource(R.string.drop_black_lime_theme_desc),
                                selected = activeStyle == DropThemeStyle.BLACK_LIME,
                                onSelect = {
                                    view.slightHapticFeedback()
                                    PreferenceUtil.modifyThemeStyle(DropThemeStyle.BLACK_LIME)
                                },
                                modifier = Modifier.weight(1f).testTag("theme_option_black_lime"),
                            )
                        }
                    }
                }

                item {
                    PreferenceItem(
                        title = stringResource(R.string.language),
                        icon = Icons.Outlined.Language,
                        description = Locale.getDefault().toDisplayName(),
                    ) {
                        onNavigateTo(Route.LANGUAGES)
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemePresetOptionCard(
    style: DropThemeStyle,
    title: String,
    subtitle: String,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeColors = DropTheme.colors
    val previewColors = remember(style) { style.palette() }
    val interactionSource = remember { MutableInteractionSource() }

    val borderColor by
        animateColorAsState(
            targetValue =
                if (selected) activeColors.limeStroke else activeColors.border,
            animationSpec = tween(180),
            label = "theme_card_border",
        )

    Card(
        shape = RoundedCornerShape(DropDimens.RadiusCard),
        colors = CardDefaults.cardColors(containerColor = activeColors.surface),
        elevation =
            CardDefaults.cardElevation(
                defaultElevation = if (selected) 6.dp else DropDimens.CardElevationSubtle
            ),
        border =
            BorderStroke(
                width = if (selected) 2.dp else DropDimens.CardBorderWidth,
                color = borderColor,
            ),
        modifier =
            modifier
                .minimumInteractiveComponentSize()
                .dropPressScale(interactionSource, pressedScale = 0.97f)
                .clip(RoundedCornerShape(DropDimens.RadiusCard))
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    onClick = onSelect,
                ),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(DropDimens.Space12),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Miniature UI preview matching the theme's exact distribution
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = previewColors.bg,
                border = BorderStroke(1.dp, previewColors.border),
                modifier = Modifier.fillMaxWidth().height(92.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(10.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier =
                                Modifier.size(18.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(previewColors.headerBadgeBgEnd)
                                    .border(
                                        0.8.dp,
                                        previewColors.headerBadgeBorder,
                                        RoundedCornerShape(6.dp),
                                    ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier =
                                    Modifier.size(7.dp)
                                        .clip(CircleShape)
                                        .background(previewColors.headerBadgeTray)
                            )
                        }
                        Box(
                            modifier =
                                Modifier.size(16.dp)
                                    .clip(CircleShape)
                                    .background(previewColors.headerSettingsBg)
                                    .border(
                                        0.8.dp,
                                        previewColors.headerSettingsBorder,
                                        CircleShape,
                                    )
                        )
                    }

                    // Mini CTA pill
                    Box(
                        modifier =
                            Modifier.fillMaxWidth()
                                .height(22.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(previewColors.ctaContainer)
                                .then(
                                    if (previewColors.ctaBorder != Color.Transparent) {
                                        Modifier.border(
                                            1.dp,
                                            previewColors.ctaBorder,
                                            RoundedCornerShape(11.dp),
                                        )
                                    } else Modifier
                                ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier =
                                Modifier.width(34.dp)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(previewColors.onCta)
                        )
                    }

                    // Mini bottom nav bar capsule
                    Row(
                        modifier =
                            Modifier.fillMaxWidth()
                                .height(16.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(previewColors.nav)
                                .border(0.6.dp, previewColors.border, RoundedCornerShape(8.dp))
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier =
                                Modifier.weight(1f)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(previewColors.navIndicatorBottom)
                                    .border(
                                        0.6.dp,
                                        previewColors.navIndicatorBorder,
                                        RoundedCornerShape(5.dp),
                                    )
                        )
                        Box(
                            modifier =
                                Modifier.weight(1f)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(previewColors.track)
                        )
                        Box(
                            modifier =
                                Modifier.weight(1f)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(previewColors.track)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    style =
                        MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold
                        ),
                    color = activeColors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (selected) {
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier =
                            Modifier.size(22.dp)
                                .clip(CircleShape)
                                .background(activeColors.circleActionBg)
                                .border(1.dp, activeColors.circleActionBorder, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = stringResource(R.string.drop_theme_preview_active),
                            tint = activeColors.circleActionContent,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = activeColors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
