package app.flameproject.gallery.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp

private object HorizontalNestedScrollBlocker : NestedScrollConnection {
    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource
    ): Offset = Offset(x = available.x, y = 0f)

    override suspend fun onPostFling(
        consumed: Velocity,
        available: Velocity
    ): Velocity = Velocity(x = available.x, y = 0f)
}

/**
 * Prevents leftover horizontal scroll and fling gestures from bubbling up to an
 * outer HorizontalPager while preserving vertical scrolling.
 */
fun Modifier.consumeHorizontalNestedScroll(): Modifier =
    this.nestedScroll(HorizontalNestedScrollBlocker)

/**
 * Applies a soft alpha fade on the left and/or right edges whenever additional
 * horizontal scroll content exists in that direction.
 */
fun Modifier.horizontalFadingEdge(
    scrollState: ScrollState,
    edgeWidth: Dp = 24.dp
): Modifier = composed {
    val showLeft by remember(scrollState) {
        derivedStateOf { scrollState.canScrollBackward }
    }
    val showRight by remember(scrollState) {
        derivedStateOf { scrollState.canScrollForward }
    }
    horizontalFadingEdgeMask(
        showLeft = showLeft,
        showRight = showRight,
        edgeWidth = edgeWidth
    )
}

/**
 * Applies a soft alpha fade on the left and/or right edges of a horizontal LazyList
 * whenever additional scrollable content exists in that direction.
 */
fun Modifier.horizontalFadingEdge(
    lazyListState: LazyListState,
    edgeWidth: Dp = 24.dp
): Modifier = composed {
    val showLeft by remember(lazyListState) {
        derivedStateOf { lazyListState.canScrollBackward }
    }
    val showRight by remember(lazyListState) {
        derivedStateOf { lazyListState.canScrollForward }
    }
    horizontalFadingEdgeMask(
        showLeft = showLeft,
        showRight = showRight,
        edgeWidth = edgeWidth
    )
}

@Composable
private fun Modifier.horizontalFadingEdgeMask(
    showLeft: Boolean,
    showRight: Boolean,
    edgeWidth: Dp
): Modifier {
    val leftStrength by animateFloatAsState(
        targetValue = if (showLeft) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "LeftFadeStrength"
    )
    val rightStrength by animateFloatAsState(
        targetValue = if (showRight) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "RightFadeStrength"
    )
    if (leftStrength <= 0.01f && rightStrength <= 0.01f) {
        return this
    }
    return this
        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        .drawWithContent {
            drawContent()
            val edgePx = edgeWidth.toPx().coerceAtMost(size.width / 3f)
            if (edgePx <= 0f) return@drawWithContent

            if (leftStrength > 0.01f) {
                val startAlpha = (1f - leftStrength).coerceIn(0f, 1f)
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Black.copy(alpha = startAlpha), Color.Black),
                        startX = 0f,
                        endX = edgePx
                    ),
                    topLeft = Offset.Zero,
                    size = Size(edgePx, size.height),
                    blendMode = BlendMode.DstIn
                )
            }
            if (rightStrength > 0.01f) {
                val endAlpha = (1f - rightStrength).coerceIn(0f, 1f)
                val startX = (size.width - edgePx).coerceAtLeast(0f)
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Black, Color.Black.copy(alpha = endAlpha)),
                        startX = startX,
                        endX = size.width
                    ),
                    topLeft = Offset(startX, 0f),
                    size = Size(edgePx, size.height),
                    blendMode = BlendMode.DstIn
                )
            }
        }
}
