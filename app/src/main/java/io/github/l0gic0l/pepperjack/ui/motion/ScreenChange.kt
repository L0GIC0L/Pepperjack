package io.github.l0gic0l.pepperjack.ui.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.l0gic0l.pepperjack.ui.adaptive.LocalScreenSettled

/**
 * The screen [target], with the change from the last one animated: the old one fades away and the new one comes up from a
 * little further back. Screens for which [still] is true come and go at once.
 */
@Composable
fun <T> ScreenChange(target: T, modifier: Modifier = Modifier, still: (T) -> Boolean = { false }, screen: @Composable AnimatedContentScope.(T) -> Unit) {
    val decorative = decorativeMotion()
    AnimatedContent(
        target, modifier,
        transitionSpec = {
            val fade = fadeIn(tween(220, 60))
            val come = if (decorative) fade + scaleIn(tween(280, 60, LinearOutSlowInEasing), 0.96f) else fade
            (if (still(targetState)) EnterTransition.None else come) togetherWith
                (if (still(initialState) || still(targetState)) ExitTransition.None else fadeOut(tween(90)))
        },
        label = "screen",
    ) {
        // Layouts that follow the hinge wait until the screen has its full size.
        CompositionLocalProvider(LocalScreenSettled provides (transition.currentState == transition.targetState)) { screen(it) }
    }
}

/** The icon of a navigation bar's item: it hops when it is chosen, or with [turn] turns that many degrees. */
@Composable
fun NavigationIcon(icon: ImageVector, chosen: Boolean, turn: Float = 0f) {
    val decorative = decorativeMotion()
    val at by animateFloatAsState(if (chosen) 1f else 0f, MaterialTheme.motionScheme.slowSpatialSpec(), label = "chosen")
    Icon(icon, contentDescription = null, modifier = Modifier.graphicsLayer {
        if (!decorative) return@graphicsLayer
        if (turn != 0f) rotationZ = turn * at else translationY = -8.dp.toPx() * at * (1 - at) * 4
    })
}

/** Comes in from [from] above (or, if negative, below) its place as it first appears, for the bars that float over a sheet. */
@Composable
fun Modifier.dropping(from: Dp = 24.dp): Modifier {
    if (!decorativeMotion()) return this
    val progress = remember { Animatable(0f) }
    val spec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    LaunchedEffect(Unit) { progress.animateTo(1f, spec) }
    return graphicsLayer {
        val p = progress.value
        alpha = p.coerceIn(0f, 1f)
        translationY = (p - 1) * from.toPx()
        scaleX = 0.92f + 0.08f * p
        scaleY = scaleX
    }
}
