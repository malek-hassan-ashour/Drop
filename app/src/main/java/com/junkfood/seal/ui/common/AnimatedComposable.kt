package com.junkfood.seal.ui.common

import android.os.Build
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDeepLink
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.junkfood.seal.ui.common.motion.EmphasizeEasing
import com.junkfood.seal.ui.common.motion.EmphasizedAccelerate
import com.junkfood.seal.ui.common.motion.EmphasizedDecelerate
import com.junkfood.seal.ui.common.motion.materialSharedAxisXIn
import com.junkfood.seal.ui.common.motion.materialSharedAxisXOut

const val DURATION_ENTER = 340
const val DURATION_EXIT = 220
const val initialOffset = 0.14f

private fun <T> enterTween() = tween<T>(durationMillis = DURATION_ENTER, easing = EmphasizedDecelerate)

private fun <T> exitTween() = tween<T>(durationMillis = DURATION_EXIT, easing = EmphasizedAccelerate)

private val fadeSpec = tween<Float>(durationMillis = DURATION_EXIT, easing = FastOutSlowInEasing)

fun NavGraphBuilder.tabComposable(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    deepLinks: List<NavDeepLink> = emptyList(),
    content: @Composable AnimatedVisibilityScope.(NavBackStackEntry) -> Unit,
) =
    composable(
        route = route,
        arguments = arguments,
        deepLinks = deepLinks,
        enterTransition = {
            fadeIn(animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)) +
                scaleIn(
                    initialScale = 0.968f,
                    animationSpec = tween(durationMillis = 240, easing = EmphasizedDecelerate),
                )
        },
        exitTransition = {
            fadeOut(animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing)) +
                scaleOut(
                    targetScale = 0.985f,
                    animationSpec = tween(durationMillis = 150, easing = EmphasizedAccelerate),
                )
        },
        popEnterTransition = {
            fadeIn(animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)) +
                scaleIn(
                    initialScale = 0.968f,
                    animationSpec = tween(durationMillis = 240, easing = EmphasizedDecelerate),
                )
        },
        popExitTransition = {
            fadeOut(animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing)) +
                scaleOut(
                    targetScale = 0.985f,
                    animationSpec = tween(durationMillis = 150, easing = EmphasizedAccelerate),
                )
        },
        content = content,
    )

fun NavGraphBuilder.animatedComposable(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    deepLinks: List<NavDeepLink> = emptyList(),
    usePredictiveBack: Boolean = Build.VERSION.SDK_INT >= 34,
    content: @Composable AnimatedVisibilityScope.(NavBackStackEntry) -> Unit,
) {
    if (usePredictiveBack) {
        animatedComposablePredictiveBack(route, arguments, deepLinks, content)
    } else {
        animatedComposableLegacy(route, arguments, deepLinks, content)
    }
}

fun NavGraphBuilder.animatedComposablePredictiveBack(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    deepLinks: List<NavDeepLink> = emptyList(),
    content: @Composable AnimatedVisibilityScope.(NavBackStackEntry) -> Unit,
) =
    composable(
        route = route,
        arguments = arguments,
        deepLinks = deepLinks,
        enterTransition = {
            materialSharedAxisXIn(
                initialOffsetX = { (it * 0.16f).toInt() },
                durationMillis = DURATION_ENTER,
            )
        },
        exitTransition = {
            materialSharedAxisXOut(
                targetOffsetX = { -(it * initialOffset).toInt() },
                durationMillis = DURATION_EXIT,
            ) + scaleOut(targetScale = 0.96f, animationSpec = exitTween())
        },
        popEnterTransition = {
            scaleIn(
                animationSpec = tween(durationMillis = 300, easing = EmphasizedDecelerate),
                initialScale = 0.94f,
            ) +
                materialSharedAxisXIn(
                    initialOffsetX = { -(it * initialOffset).toInt() },
                    durationMillis = 300,
                )
        },
        popExitTransition = {
            materialSharedAxisXOut(
                targetOffsetX = { (it * initialOffset).toInt() },
                durationMillis = 280,
            ) +
                scaleOut(
                    targetScale = 0.92f,
                    animationSpec = tween(durationMillis = 280, easing = EmphasizedAccelerate),
                )
        },
        content = content,
    )

fun NavGraphBuilder.animatedComposableLegacy(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    deepLinks: List<NavDeepLink> = emptyList(),
    content: @Composable AnimatedVisibilityScope.(NavBackStackEntry) -> Unit,
) =
    composable(
        route = route,
        arguments = arguments,
        deepLinks = deepLinks,
        enterTransition = {
            materialSharedAxisXIn(
                initialOffsetX = { (it * initialOffset).toInt() },
                durationMillis = DURATION_ENTER,
            )
        },
        exitTransition = {
            materialSharedAxisXOut(
                targetOffsetX = { -(it * initialOffset).toInt() },
                durationMillis = DURATION_EXIT,
            ) + scaleOut(targetScale = 0.97f, animationSpec = exitTween())
        },
        popEnterTransition = {
            scaleIn(
                initialScale = 0.96f,
                animationSpec = tween(durationMillis = 300, easing = EmphasizedDecelerate),
            ) +
                materialSharedAxisXIn(
                    initialOffsetX = { -(it * initialOffset).toInt() },
                    durationMillis = 300,
                )
        },
        popExitTransition = {
            materialSharedAxisXOut(
                targetOffsetX = { (it * initialOffset).toInt() },
                durationMillis = 260,
            )
        },
        content = content,
    )

fun NavGraphBuilder.animatedComposableVariant(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    deepLinks: List<NavDeepLink> = emptyList(),
    content: @Composable AnimatedVisibilityScope.(NavBackStackEntry) -> Unit,
) =
    composable(
        route = route,
        arguments = arguments,
        deepLinks = deepLinks,
        enterTransition = {
            slideInHorizontally(enterTween(), initialOffsetX = { (it * initialOffset).toInt() }) +
                fadeIn(fadeSpec)
        },
        exitTransition = { fadeOut(fadeSpec) },
        popEnterTransition = { fadeIn(fadeSpec) },
        popExitTransition = {
            slideOutHorizontally(exitTween(), targetOffsetX = { (it * initialOffset).toInt() }) +
                fadeOut(fadeSpec)
        },
        content = content,
    )

val springSpec =
    spring(stiffness = Spring.StiffnessMedium, visibilityThreshold = IntOffset.VisibilityThreshold)

@OptIn(ExperimentalAnimationApi::class)
fun NavGraphBuilder.slideInVerticallyComposable(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    deepLinks: List<NavDeepLink> = emptyList(),
    content: @Composable AnimatedVisibilityScope.(NavBackStackEntry) -> Unit,
) =
    composable(
        route = route,
        arguments = arguments,
        deepLinks = deepLinks,
        enterTransition = {
            slideInVertically(
                initialOffsetY = { (it * 0.25f).toInt() },
                animationSpec = tween(durationMillis = 340, easing = EmphasizedDecelerate),
            ) + fadeIn(tween(durationMillis = 240, easing = FastOutSlowInEasing))
        },
        exitTransition = {
            fadeOut(tween(durationMillis = 180, easing = FastOutSlowInEasing)) +
                scaleOut(targetScale = 0.96f, animationSpec = exitTween())
        },
        popEnterTransition = {
            fadeIn(tween(durationMillis = 220, easing = FastOutSlowInEasing)) +
                scaleIn(initialScale = 0.96f, animationSpec = enterTween())
        },
        popExitTransition = {
            slideOutVertically(
                targetOffsetY = { (it * 0.25f).toInt() },
                animationSpec = tween(durationMillis = 260, easing = EmphasizedAccelerate),
            ) + fadeOut(tween(durationMillis = 200, easing = FastOutSlowInEasing))
        },
        content = content,
    )
