package com.encore.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// default avatars from the design, drawn in a 100 x 100 space
internal enum class Pattern(val bg: Long, val line: Long, val path: String) {
    Shippo(0xFFC6D5E8, 0xFF4B2E9E,
        "M25,25 a25,25 0 1,0 50,0 a25,25 0 1,0 -50,0 M0,50 a25,25 0 1,0 50,0 a25,25 0 1,0 -50,0 M50,50 a25,25 0 1,0 50,0 a25,25 0 1,0 -50,0 M25,75 a25,25 0 1,0 50,0 a25,25 0 1,0 -50,0 M0,0 a25,25 0 1,0 50,0 a25,25 0 1,0 -50,0 M50,0 a25,25 0 1,0 50,0 a25,25 0 1,0 -50,0 M0,100 a25,25 0 1,0 50,0 a25,25 0 1,0 -50,0 M50,100 a25,25 0 1,0 50,0 a25,25 0 1,0 -50,0"),
    Knot(0xFF0C0529, 0xFF5FD9A8,
        "M33,2 V27 C33,36 45,39 50,40 C55,39 66,36 66,27 V2 M33,3 Q50,22 66,3 M33,98 V73 C33,64 45,60 50,59 C55,60 66,64 66,73 V98 M33,97 Q50,73 66,97 M4,31 L96,66 M4,66 L96,31 M4,31 Q29,49 4,66 M96,31 Q71,49 96,66 M42,49 a8,8 0 1,0 16,0 a8,8 0 1,0 -16,0"),
    Hex(0xFFFFE3AA, 0xFF1B1448,
        "M24,48 L36,23 H60 L72,48 L60,72 H36 Z M36,0 L60,48 L36,100 M60,0 L36,48 L60,100 M0,28 L12,48 L0,68 M12,48 H36 M60,48 H84 L96,28 M84,48 L96,68"),
    Lattice(0xFF1C201F, 0xFFB7DCC4,
        "M15,15 L85,85 M85,15 L15,85 M40,2 L98,60 M2,40 L60,98 M60,2 L2,60 M98,40 L40,98 M35.5,50 a14.5,14.5 0 1,0 29.0,0 a14.5,14.5 0 1,0 -29.0,0"),
    Grid(0xFF191919, 0xFF9B7BE8,
        "M40,0 V100 M60,0 V100 M0,40 H100 M0,59 H100 M60,9 H76 M60,91 H76 M24,9 H40 M24,91 H40 M60,3 Q62,20 76,31 M60,97 Q62,80 76,69 M40,3 Q38,20 24,31 M40,97 Q38,80 24,69 M20,50 a30,30 0 1,0 60,0 a30,30 0 1,0 -60,0"),
    Star(0xFFD9361E, 0xFF3A0610,
        "M0,80 L100,20 M0,20 L100,80 M50,0 V100 M50,0 L68,32 L100,35 M50,0 L32,32 L0,35 M0,70 L32,68 L50,100 L68,68 L100,70"),
    Target(0xFF5A0526, 0xFFE8B0C4,
        "M50,0 V100 M0,50 H100 M50,28 L72,50 L50,72 L28,50 Z M39,39 L61,61 M61,39 L39,61 M0,82 H16 V100 M0,100 L16,82 M100,82 H84 V100 M100,100 L84,82 M0,18 H16 V0 M100,18 H84 V0 M15,50 a35,35 0 1,0 70,0 a35,35 0 1,0 -70,0 M24,50 a26,26 0 1,0 52,0 a26,26 0 1,0 -52,0"),
    Coral(0xFFE54D4D, 0xFFF9C4C4,
        "M50,0 V100 M0,48 H100 M0,18 C20,12 40,28 40,48 C40,68 20,84 0,78 M100,18 C80,12 60,28 60,48 C60,68 80,84 100,78 M12,100 C20,76 35,70 50,70 C65,70 80,76 88,100 M28,48 a22,22 0 1,0 44,0 a22,22 0 1,0 -44,0"),
    Plum(0xFF221229, 0xFFB9875F,
        "M50,8 L92,50 L50,92 L8,50 Z M25,0 L100,75 M0,25 L75,100 M75,0 L0,75 M100,25 L25,100 M36,42 C30,36 36,30 42,36 L64,58 C70,64 64,70 58,64 Z M58,36 C64,30 70,36 64,42 L42,64 C36,70 30,64 36,58 Z")
}

internal fun patternsFor(id: String, group: Boolean, members: Int): List<Pattern> {
    if (group) return when (members) {
        in 0..3 -> listOf(Pattern.Grid, Pattern.Lattice)
        4 -> listOf(Pattern.Hex, Pattern.Coral, Pattern.Plum)
        else -> listOf(Pattern.Star, Pattern.Target, Pattern.Knot, Pattern.Shippo)
    }
    val singles = listOf(Pattern.Knot, Pattern.Lattice, Pattern.Hex, Pattern.Shippo)
    return listOf(singles[Math.floorMod(id.hashCode(), singles.size)])
}

@Composable
internal fun PatternAvatar(patterns: List<Pattern>, size: Dp) {
    Canvas(Modifier.size(size).clip(CircleShape)) {
        val w = this.size.width
        val h = w / 2
        val left = Rect(0f, 0f, h, w)
        val topRight = Rect(h, 0f, w, h)
        val bottomRight = Rect(h, h, w, w)
        val areas = when (patterns.size) {
            1 -> listOf(Rect(0f, 0f, w, w))
            2 -> listOf(left, Rect(h, 0f, w, w))
            3 -> listOf(left, topRight, bottomRight)
            else -> listOf(Rect(0f, 0f, h, h), topRight, Rect(0f, h, h, w), bottomRight)
        }
        patterns.zip(areas).forEach { (p, a) ->
            clipRect(a.left, a.top, a.right, a.bottom) {
                drawRect(Color(p.bg))
                // quarters show the pattern at half size, halves at full size, always centred
                val side = a.height
                translate(a.center.x - side / 2, a.center.y - side / 2) {
                    scale(side / 100f, Offset.Zero) {
                        drawPath(PathParser().parsePathString(p.path).toPath(), Color(p.line), style = Stroke(1.2f))
                    }
                }
            }
        }
    }
}

// icons traced from the design; the view box is the enlarged crop of the screenshot
@Composable
internal fun TracedIcon(path: String, color: Color, width: Float, height: Float, view: Float, stroke: Float, round: Boolean = false) {
    Canvas(Modifier.size(width.dp, height.dp)) {
        scale(this.size.width / view, Offset.Zero) {
            drawPath(PathParser().parsePathString(path).toPath(), color, style = Stroke(
                stroke,
                cap = if (round) StrokeCap.Round else StrokeCap.Butt,
                join = if (round) StrokeJoin.Round else StrokeJoin.Miter
            ))
        }
    }
}

@Composable
internal fun PencilIcon(color: Color) =
    TracedIcon(
        "M112,273 V248 L245,113 L272,138 L142,268 M104,273 H284 M221,136 L250,163",
        color, 37.7f, 37.7f, 390f, 22f
    )

@Composable
internal fun SearchIcon(color: Color) =
    TracedIcon(
        "M46,178 a118,118 0 1,0 236,0 a118,118 0 1,0 -236,0 M279,297 L322,338",
        color, 26.8f, 26.8f, 390f, 30f
    )

@Composable
internal fun ChatIcon(color: Color) =
    TracedIcon(
        "M300,312 L278,246 C295,227 304,206 304,182 C304,116 245,64 172,64 C99,64 40,116 40,182 C40,248 99,300 172,300 C187,300 198,298 210,295 Z",
        color, 26.8f, 26.8f, 390f, 28f, round = true
    )

@Composable
internal fun AtIcon(color: Color) =
    TracedIcon(
        "M248,318 C225,332 201,338 172,338 C95,338 35,276 35,198 C35,121 95,61 172,61 C248,61 307,117 307,192 V212 C307,240 291,258 268,258 C244,258 228,240 228,214 V141 M110,198 a58,58 0 1,0 116,0 a58,58 0 1,0 -116,0",
        color, 26.8f, 26.8f, 390f, 25f, round = true
    )

@Composable
internal fun Ticks(double: Boolean, color: Color) {
    if (double) TracedIcon(
        "M45,142 L120,210 L250,80 M170,172 L210,210 L345,80",
        color, 15.9f, 12.8f, 390f, 30f, round = true
    )
    else TracedIcon(
        "M55,185 L140,270 L308,103",
        color, 12.9f, 12.9f, 390f, 34f, round = true
    )
}
