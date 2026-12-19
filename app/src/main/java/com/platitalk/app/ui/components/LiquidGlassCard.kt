package com.platitalk.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.platitalk.app.ui.theme.GlassSurfaceRole
import com.platitalk.app.ui.theme.PlatitalkTheme
import com.platitalk.app.ui.theme.liquidGlass

/**
 * Content-layer card surface for transaction groups, charts, KPIs, and settings sections.
 * Follows the two-layer Liquid Glass rule: content lives on clean, near-opaque architectural
 * surfaces for maximum tabular-number legibility, reserving refractive optical glass for
 * floating controls and navigation. Pass [role] = [GlassSurfaceRole.CONTROL] or [GlassSurfaceRole.OVERLAY]
 * only for genuinely floating overlay cards.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    strong: Boolean = false,
    liveContentBlur: Boolean = false,
    elevation: Dp = 2.dp,
    role: GlassSurfaceRole = if (liveContentBlur) GlassSurfaceRole.CONTROL else GlassSurfaceRole.CONTENT,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .liquidGlass(
                shape = shape,
                strong = strong,
                liveContentBlur = liveContentBlur,
                elevation = elevation,
                role = role
            )
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun GlassHairlineHorizontal(
    modifier: Modifier = Modifier,
    thickness: Dp = 0.75.dp
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(thickness)
            .background(PlatitalkTheme.colors.hairline)
    )
}

@Composable
fun GlassHairlineVertical(
    modifier: Modifier = Modifier,
    thickness: Dp = 0.75.dp
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(thickness)
            .background(PlatitalkTheme.colors.hairline)
    )
}
