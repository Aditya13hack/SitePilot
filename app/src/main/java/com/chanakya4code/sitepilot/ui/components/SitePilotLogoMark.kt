package com.chanakya4code.sitepilot.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Custom architectural SitePilot brand mark:
 * Precision compass/elevation chevron ("pilot" + structural frame) joined to
 * three relay nodes representing offline peer-to-peer mesh propagation.
 */
@Composable
fun SitePilotLogoMark(
    size: Dp = 38.dp,
    modifier: Modifier = Modifier
) {
    val corner = (size.value * 0.27f).dp
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = modifier
            .size(size)
            .shadow(elevation = 2.dp, shape = shape, clip = false)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFD9531E), // Warm sunlit terracotta
                        Color(0xFFA83507)  // Deep kiln terracotta
                    ),
                    start = Offset.Zero,
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                )
            )
            .border(0.85.dp, Color.White.copy(alpha = 0.24f), shape)
            .padding((size.value * 0.17f).dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val sw = (w * 0.115f).coerceAtLeast(1.8f)

            val apex = Offset(w * 0.50f, h * 0.12f)
            val leftBase = Offset(w * 0.14f, h * 0.80f)
            val rightBase = Offset(w * 0.86f, h * 0.80f)
            val innerPeak = Offset(w * 0.50f, h * 0.54f)
            val barLeft = Offset(w * 0.30f, h * 0.67f)
            val barRight = Offset(w * 0.70f, h * 0.67f)

            // Crisp hairline elevation compass ring behind the chevron
            drawCircle(
                color = Color.White.copy(alpha = 0.20f),
                radius = w * 0.44f,
                center = Offset(w * 0.50f, h * 0.53f),
                style = Stroke(width = sw * 0.42f)
            )

            // Primary precision pilot chevron (structural A-frame / navigation arrow)
            val chevron = Path().apply {
                moveTo(leftBase.x, leftBase.y)
                lineTo(apex.x, apex.y)
                lineTo(rightBase.x, rightBase.y)
                lineTo(innerPeak.x, innerPeak.y)
                close()
            }
            drawPath(
                path = chevron,
                color = Color(0xFFFFFBF5),
                style = Stroke(
                    width = sw,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            // Subtle cross-beam bridge connecting left & right mesh legs
            drawLine(
                color = Color(0xFFFFFBF5).copy(alpha = 0.88f),
                start = barLeft,
                end = barRight,
                strokeWidth = sw * 0.72f,
                cap = StrokeCap.Round
            )

            // Three precision P2P relay vertex nodes
            val nodeRadius = sw * 0.78f
            val baseNodes = listOf(leftBase, rightBase)
            baseNodes.forEach { pt ->
                drawCircle(color = Color(0xFFFFFBF5), radius = nodeRadius, center = pt)
            }
            // Warm sandstone-gold apex beacon node
            drawCircle(color = Color(0xFFFEF0C7), radius = nodeRadius * 1.15f, center = apex)
        }
    }
}
