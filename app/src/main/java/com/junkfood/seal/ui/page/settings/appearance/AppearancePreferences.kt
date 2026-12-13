package com.junkfood.seal.ui.page.settings.appearance

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.Route
import com.junkfood.seal.ui.component.BackButton
import com.junkfood.seal.ui.component.PreferenceItem
import com.junkfood.seal.ui.page.drop.DropLogoBadge
import com.junkfood.seal.ui.theme.DropDimens
import com.junkfood.seal.ui.theme.DropTheme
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
                contentPadding = PaddingValues(DropDimens.Space16),
                verticalArrangement = Arrangement.spacedBy(DropDimens.Space14),
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(DropDimens.RadiusCard),
                        colors = CardDefaults.cardColors(containerColor = colors.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = DropDimens.CardElevation),
                        border = BorderStroke(DropDimens.CardBorderWidth, Color(0xFFDDF1B5)),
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
                                ) {
                                    DropLogoBadge(size = 42.dp, cornerRadius = 14.dp)
                                    Column {
                                        Text(
                                            text = stringResource(R.string.drop_lemon_theme_name),
                                            style =
                                                MaterialTheme.typography.titleMedium.copy(
                                                    fontWeight = FontWeight.Bold
                                                ),
                                            color = colors.text,
                                        )
                                        Text(
                                            text = stringResource(R.string.drop_lemon_theme_desc),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary,
                                        )
                                    }
                                }

                                Box(
                                    modifier =
                                        Modifier.size(28.dp)
                                            .clip(CircleShape)
                                            .background(colors.primary),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = stringResource(R.string.drop_theme_preview_active),
                                        tint = colors.onPrimary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = colors.surface2,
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
                                        containerColor = colors.primary,
                                        contentColor = colors.onPrimary,
                                    ),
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
