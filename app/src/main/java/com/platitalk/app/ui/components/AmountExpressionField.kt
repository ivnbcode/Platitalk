package com.platitalk.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.platitalk.app.domain.nlp.MathExpressionEvaluator
import com.platitalk.app.ui.theme.Formatters
import com.platitalk.app.ui.theme.LocalPlatitalkHaptics
import com.platitalk.app.ui.theme.PlatitalkTheme
import com.platitalk.app.ui.theme.liquidPressScale
import com.platitalk.app.ui.theme.tabularNumbers

private val ALLOWED_EXPR_CHARS = setOf(
    '0', '1', '2', '3', '4', '5', '6', '7', '8', '9',
    '+', '-', '−', '*', '×', '/', '÷', '%', '.', ',', '(', ')', ' '
)
private val TRAILING_BINARY_OPS = setOf('+', '-', '−', '*', '×', '/', '÷')

/**
 * Inline calculator-enabled monetary input field (Level 2).
 * Keeps the fast numeric keypad open while providing a compact monochrome Liquid Glass
 * operator bar (+, −, ×, ÷, %, =) and live evaluated result badge.
 */
@Composable
internal fun AmountExpressionField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    allowNegativeResult: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = PlatitalkTheme.colors
    val haptics = LocalPlatitalkHaptics.current

    val hasOp = remember(value) { MathExpressionEvaluator.hasMathOperator(value) }
    val evaluated = remember(value) {
        if (hasOp) MathExpressionEvaluator.evaluateExpression(value) else null
    }
    val validEvaluated = evaluated?.takeIf { allowNegativeResult || it >= 0L }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.inkSecondary
            )
            if (validEvaluated != null) {
                Text(
                    text = "= ${Formatters.formatAmount(validEvaluated)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold).tabularNumbers(),
                    color = colors.inkPrimary
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.glassBgStrong)
                .border(0.75.dp, colors.hairline, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            BasicTextField(
                value = value,
                onValueChange = { raw ->
                    val filtered = raw.filter { it in ALLOWED_EXPR_CHARS }.take(32)
                    onValueChange(filtered)
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.tabularNumbers().copy(color = colors.inkPrimary),
                cursorBrush = SolidColor(colors.inkPrimary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Compact monochrome operator pill bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val operators = listOf("+", "−", "×", "÷", "%")
            operators.forEach { op ->
                val interaction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .liquidPressScale(interaction, pressedScale = 0.92f)
                        .clip(CircleShape)
                        .background(colors.glassBgStrong)
                        .border(0.75.dp, colors.hairline, CircleShape)
                        .clickable(
                            interactionSource = interaction,
                            indication = null
                        ) {
                            haptics.tick()
                            val trimmed = value.trimEnd()
                            if (trimmed.isEmpty()) {
                                if (op == "−" && allowNegativeResult) onValueChange("-")
                                return@clickable
                            }
                            if (op == "%") {
                                if (trimmed.last().isDigit()) {
                                    onValueChange("$trimmed%")
                                }
                                return@clickable
                            }
                            val next = if (trimmed.last() in TRAILING_BINARY_OPS) {
                                trimmed.dropLast(1) + op
                            } else {
                                trimmed + op
                            }
                            onValueChange(next)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = op,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = colors.inkPrimary
                    )
                }
            }

            // Evaluate (=) pill
            val eqEnabled = validEvaluated != null
            val eqInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .weight(1.15f)
                    .height(32.dp)
                    .liquidPressScale(eqInteraction, pressedScale = 0.92f)
                    .clip(CircleShape)
                    .background(if (eqEnabled) colors.primaryBg else colors.glassBgStrong)
                    .border(0.75.dp, colors.hairline, CircleShape)
                    .clickable(
                        enabled = eqEnabled,
                        interactionSource = eqInteraction,
                        indication = null
                    ) {
                        val resolved = validEvaluated ?: return@clickable
                        haptics.navClick()
                        onValueChange(resolved.toString())
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "=",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (eqEnabled) colors.primaryInk else colors.inkSecondary.copy(alpha = 0.45f)
                )
            }
        }
    }
}
