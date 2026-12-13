package com.encore.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// default avatars from the design, drawn in a 100 x 100 space
internal enum class Pattern(val bg: Long, val line: Long, val path: String) {
    Shippo(0xFFC6D5E8, 0xFF4B2E9E, listOf(50 to 25, 25 to 50, 75 to 50, 50 to 75, 25 to 0, 75 to 0, 25 to 100, 75 to 100)
        .joinToString(" ") { (x, y) -> "M${x - 25},$y a25,25 0 1,0 50,0 a25,25 0 1,0 -50,0" }),
    Knot(0xFF0C0529, 0xFF5FD9A8, "M33,2 V27 C33,36 45,39 50,40 C55,39 66,36 66,27 V2 M33,3 Q50,22 66,3 " +
        "M33,98 V73 C33,64 45,60 50,59 C55,60 66,64 66,73 V98 M33,97 Q50,73 66,97 " +
        "M4,31 L96,66 M4,66 L96,31 M4,31 Q29,49 4,66 M96,31 Q71,49 96,66 M42,49 a8,8 0 1,0 16,0 a8,8 0 1,0 -16,0"),
    Hex(0xFFFFE3AA, 0xFF1B1448, "M24,48 L36,23 H60 L72,48 L60,72 H36 Z M36,0 L60,48 L36,100 M60,0 L36,48 L60,100 " +
        "M0,28 L12,48 L0,68 M12,48 H36 M60,48 H84 L96,28 M84,48 L96,68"),
    Lattice(0xFF1C201F, 0xFFB7DCC4, "M15,15 L85,85 M85,15 L15,85 M40,2 L98,60 M2,40 L60,98 M60,2 L2,60 M98,40 L40,98 " +
        "M35.5,50 a14.5,14.5 0 1,0 29,0 a14.5,14.5 0 1,0 -29,0"),
    Grid(0xFF191919, 0xFF9B7BE8, "M15,0 V100 M34,0 V100 M0,40 H100 M0,59 H100 M34,9 H60 M34,91 H60 " +
        "M5,50 a30,30 0 1,0 60,0 a30,30 0 1,0 -60,0 M34,2 Q40,25 60,36 M34,98 Q40,75 60,64"),
    Star(0xFFD9361E, 0xFF3A0610, "M0,25 L100,75 M0,75 L100,25 M50,0 V50 L20,100 M50,50 L80,100 M10,0 L90,100 M90,0 L10,100"),
    Target(0xFF66062A, 0xFFF0A8C0, "M50,0 V100 M0,50 H100 M50,28 L72,50 L50,72 L28,50 Z " +
        "M18,50 a32,32 0 1,0 64,0 a32,32 0 1,0 -64,0 M34,50 a16,16 0 1,0 32,0 a16,16 0 1,0 -32,0")
}

internal fun patternsFor(id: String, group: Boolean, members: Int): List<Pattern> {
    val all = Pattern.values()
    val start = Math.floorMod(id.hashCode(), all.size)
    val parts = if (group) (members - 1).coerceIn(2, 4) else 1
    return List(parts) { all[(start + it) % all.size] }
}

@Composable
internal fun PatternAvatar(patterns: List<Pattern>, size: Dp) {
    Canvas(Modifier.size(size).clip(CircleShape)) {
        val w = this.size.width
        val half = w / 2
        val areas = when (patterns.size) {
            1 -> listOf(Offset.Zero to Size(w, w))
            2 -> listOf(Offset.Zero to Size(half, w), Offset(half, 0f) to Size(half, w))
            3 -> listOf(Offset.Zero to Size(half, w), Offset(half, 0f) to Size(half, half), Offset(half, half) to Size(half, half))
            else -> listOf(0f to 0f, half to 0f, 0f to half, half to half).map { (x, y) -> Offset(x, y) to Size(half, half) }
        }
        patterns.zip(areas).forEach { (p, area) ->
            val (o, s) = area
            clipRect(o.x, o.y, o.x + s.width, o.y + s.height) {
                drawRect(Color(p.bg))
                scale(w / 100f, Offset.Zero) {
                    drawPath(PathParser().parsePathString(p.path).toPath(), Color(p.line), style = Stroke(1.7f))
                }
            }
        }
    }
}

// icons on a 24 x 24 grid
@Composable
private fun LineIcon(path: String, color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        scale(this.size.width / 24f, Offset.Zero) {
            drawPath(PathParser().parsePathString(path).toPath(), color, style = Stroke(2.2f, cap = StrokeCap.Round))
        }
    }
}

@Composable
internal fun PencilIcon(color: Color) =
    LineIcon("M4,15 L15,3.5 L19,7.5 L8,19 L3,20 Z M13,21 H21", color, 22.dp)

@Composable
internal fun SearchIcon(color: Color) =
    LineIcon("M3,11 a8,8 0 1,0 16,0 a8,8 0 1,0 -16,0 M17,17 L22,22", color, 20.dp)

@Composable
internal fun ChatIcon(color: Color) =
    LineIcon("M7,19.8 C9,21 11,21 12,21 C17,21 21,17 21,12 C21,7 17,3 12,3 C7,3 3,7 3,12 C3,14 3.5,15.5 4.3,16.8 L3,21.5 Z", color, 24.dp)

@Composable
internal fun Ticks(double: Boolean, color: Color) {
    val path = if (double) "M1,7 L4.5,10.5 L12,3 M8,10 L8.5,10.5 L16,3" else "M4,7 L7.5,10.5 L15,3"
    Canvas(Modifier.size(15.dp, 12.dp)) {
        scale(this.size.width / 17f, Offset.Zero) {
            drawPath(PathParser().parsePathString(path).toPath(), color, style = Stroke(1.8f, cap = StrokeCap.Round))
        }
    }
}
