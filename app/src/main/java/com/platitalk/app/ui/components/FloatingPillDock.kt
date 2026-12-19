package com.platitalk.app.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.platitalk.app.ui.theme.GlassSurfaceRole
import com.platitalk.app.ui.theme.LocalPlatitalkHaptics
import com.platitalk.app.ui.theme.PlatitalkIcons
import com.platitalk.app.ui.theme.PlatitalkTheme
import com.platitalk.app.ui.theme.liquidGlass
import com.platitalk.app.ui.theme.liquidPressScale

enum class PlatitalkTab(val label: String, val icon: ImageVector) {
    HOME("Inicio", PlatitalkIcons.Home),
    BUDGET("Meta", PlatitalkIcons.Target),
    CHARTS("Gráficos", PlatitalkIcons.Charts),
    SEARCH("Buscar", PlatitalkIcons.Search)
}

@Composable
fun FloatingPillDock(
    selectedTab: PlatitalkTab,
    onTabSelected: (PlatitalkTab) -> Unit,
    onVoiceClick: () -> Unit,
    showBudgetTab: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = PlatitalkTheme.colors
    val reduceTransparency = PlatitalkTheme.reduceTransparency
    val haptics = LocalPlatitalkHaptics.current
    val density = LocalDensity.current
    val tabs = remember(showBudgetTab) {
        if (showBudgetTab) {
            listOf(PlatitalkTab.HOME, PlatitalkTab.BUDGET, PlatitalkTab.CHARTS, PlatitalkTab.SEARCH)
        } else {
            listOf(PlatitalkTab.HOME, PlatitalkTab.CHARTS, PlatitalkTab.SEARCH)
        }
    }
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)

    Row(
        modifier = modifier
            .widthIn(max = 720.dp)
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Real-time Liquid Glass floating pill dock:
        // Refracts live scrolling transactions & charts along its curved SDF rim at 120 Hz.
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .height(62.dp)
                .liquidGlass(
                    shape = CircleShape,
                    liveContentBlur = true,
                    elevation = 16.dp,
                    role = GlassSurfaceRole.CONTROL
                )
                .padding(4.dp)
        ) {
            val tabWidth = maxWidth / tabs.size
            val tabWidthPx = with(density) { tabWidth.toPx() }
            val animatedPos by animateFloatAsState(
                targetValue = selectedIndex.toFloat(),
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = 380f
                ),
                label = "dock_indicator_pos"
            )

            // Concentric zero-frost optical magnifying lens gliding over the active tab at 120 Hz
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        val travel = kotlin.math.abs(animatedPos - selectedIndex.toFloat()).coerceIn(0f, 1f)
                        translationX = animatedPos * tabWidthPx
                        scaleX = 1f + (travel * 0.085f)
                        scaleY = 1f - (travel * 0.04f)
                    }
                    .width(tabWidth)
                    .fillMaxHeight()
                    .liquidGlass(
                        shape = CircleShape,
                        liveContentBlur = true,
                        elevation = 4.dp,
                        role = GlassSurfaceRole.LENS
                    )
            )

            Row(modifier = Modifier.fillMaxSize()) {
                tabs.forEach { tab ->
                    val isSelected = tab == selectedTab
                    val interactionSource = remember { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .liquidPressScale(interactionSource, pressedScale = 0.94f)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.Tab
                            ) {
                                if (!isSelected) haptics.navClick()
                                onTabSelected(tab)
                            },
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = if (isSelected) colors.inkPrimary else colors.inkSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (isSelected) colors.inkPrimary else colors.inkSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Prominent primary action orb (Apple HIG: reserve tinted prominent treatment for primary action)
        // Features directional specular rim, darkened separation edge, and inner illumination on press.
        val orbInteraction = remember { MutableInteractionSource() }
        val orbPressed by orbInteraction.collectIsPressedAsState()
        val orbPressGlow by animateFloatAsState(
            targetValue = if (orbPressed) 1f else 0f,
            animationSpec = spring(
                dampingRatio = 0.72f,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "voice_orb_inner_glow"
        )
        val orbRimBrush = remember(colors.glassSpecularBright, colors.glassSpecularBottom, reduceTransparency) {
            if (reduceTransparency) {
                Brush.verticalGradient(listOf(colors.glassBorder, colors.glassBorder))
            } else {
                Brush.linearGradient(
                    0.0f to colors.glassSpecularBright,
                    0.35f to colors.glassSpecularMid,
                    1.0f to colors.glassSpecularBottom
                )
            }
        }
        val orbSheenBrush = remember(colors.isDark) {
            Brush.verticalGradient(
                0.0f to Color.White.copy(alpha = if (colors.isDark) 0.30f else 0.24f),
                0.42f to Color.Transparent
            )
        }
        Box(
            modifier = Modifier
                .size(62.dp)
                .liquidPressScale(orbInteraction, pressedScale = 0.91f)
                .shadow(
                    elevation = if (reduceTransparency) 4.dp else 16.dp,
                    shape = CircleShape,
                    clip = false,
                    ambientColor = colors.glassShadow,
                    spotColor = colors.glassShadow
                )
                .clip(CircleShape)
                .background(colors.primaryBg.copy(alpha = if (reduceTransparency) 1f else 0.90f))
                .then(if (!reduceTransparency) Modifier.background(orbSheenBrush) else Modifier)
                .then(
                    if (orbPressGlow > 0.01f) {
                        Modifier.background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.28f * orbPressGlow),
                                    Color.Transparent
                                )
                            )
                        )
                    } else {
                        Modifier
                    }
                )
                .border(0.8.dp, colors.glassDarkRim, CircleShape)
                .border(1.15.dp, orbRimBrush, CircleShape)
                .semantics { contentDescription = "Dictar movimiento por voz" }
                .clickable(
                    interactionSource = orbInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = {
                        haptics.voiceStart()
                        onVoiceClick()
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = PlatitalkIcons.Mic,
                contentDescription = "Dictar",
                tint = colors.primaryInk,
                modifier = Modifier.size(23.dp)
            )
        }
    }
}
