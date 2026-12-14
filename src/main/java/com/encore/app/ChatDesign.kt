package com.encore.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// colors of the chat screen, taken from the design (the chat is always dark, like the home screen)
internal val ChatPalette = Palette(
    dark = true,
    bg = Color(0xFF060A0D), ink = Color.White, onInk = Color(0xFF101318),
    muted = Color(0xFF7A7B7F), line = Color(0xFF191D20), soft = Color(0xFF101318),
    mine = Color(0xFF1D1E22), onMine = Color.White, theirs = Color(0xFF101318)
)
internal val ChatBorder = Color(0xFF1D1E22)
internal val ChatRed = Color(0xFFFF3742)
internal val ChatBlue = Color(0xFF005FFF)
internal val ChatOnline = Color(0xFF20E070)
internal val ChatReplyCard = Color(0xFF01193D)

internal fun chatColorScheme() = darkColorScheme(
    primary = Color.White, onPrimary = Color(0xFF101318),
    background = Color(0xFF060A0D), onBackground = Color.White,
    surface = Color(0xFF060A0D), onSurface = Color.White,
    surfaceVariant = Color(0xFF101318), onSurfaceVariant = Color(0xFF7A7B7F),
    surfaceContainer = Color(0xFF101318), surfaceContainerHigh = Color(0xFF101318),
    surfaceContainerLow = Color(0xFF060A0D),
    outline = Color(0xFF2A2C31), error = Color(0xFFFF3742)
)

// the time under a message, like the design: 3:00PM
internal fun chatClock(ms: Long): String =
    java.text.SimpleDateFormat("h:mma", java.util.Locale.US).format(java.util.Date(ms))

// the line under the name in the header: Seen 1 hour ago
internal fun seenText(ms: Long): String {
    val mins = (System.currentTimeMillis() - ms) / 60000L
    return when {
        mins < 1L -> "Seen just now"
        mins < 60L -> "Seen $mins minute" + (if (mins == 1L) "" else "s") + " ago"
        mins < 1440L -> {
            val h = mins / 60L
            "Seen $h hour" + (if (h == 1L) "" else "s") + " ago"
        }
        else -> "Seen " + java.text.SimpleDateFormat("MMM d", java.util.Locale.US).format(java.util.Date(ms))
    }
}

// profile picture when there is one, the design's pattern avatar when there is not
@Composable
internal fun ChatAvatar(id: String, name: String, size: Dp, group: Boolean = false, members: Int = 0) {
    if (Avatars.url(id) != null) Avatar(id, name, size)
    else PatternAvatar(patternsFor(id, group, members), size)
}

// day chip: almost black pill, 12 medium, dark grey text
@Composable
internal fun DateChip(text: String) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            fontSize = fs(12f),
            fontWeight = FontWeight.Medium,
            color = Color(0xFF2A2B30),
            modifier = Modifier
                .clip(RoundedCornerShape(11.dp))
                .background(Color(0xFF010204))
                .padding(horizontal = 14.dp, vertical = 2.dp)
        )
    }
}

// ---- icons drawn from the design ----

// thin back arrow, 8 x 14
@Composable
internal fun BackChevron(color: Color) =
    TracedIcon("M72,6 L22,50 L72,94", color, 16f, 16f, 100f, 13.75f, round = true)

// paper clip, leaning to the right
@Composable
internal fun ClipIcon(color: Color) =
    TracedIcon(
        "M21.44,11.05 L12.25,20.24 A6,6 0 0 1 3.76,11.75 L12.95,2.56 A4,4 0 0 1 18.61,8.22 L9.41,17.41 A2,2 0 0 1 6.58,14.58 L15.07,6.1",
        color, 20f, 20f, 24f, 2.5f, round = true
    )

// filled lightning bolt, 8.4 x 16.5
@Composable
internal fun BoltIcon(color: Color) {
    Canvas(Modifier.size(8.4.dp, 16.5.dp)) {
        val w = size.width
        val h = size.height
        val p = Path().apply {
            moveTo(w * 0.45f, h * 0.01f)
            lineTo(w * 0.95f, h * 0.01f)
            lineTo(w * 0.68f, h * 0.31f)
            lineTo(w * 0.97f, h * 0.43f)
            lineTo(w * 0.29f, h * 0.99f)
            lineTo(w * 0.48f, h * 0.54f)
            lineTo(0f, h * 0.51f)
            close()
        }
        drawPath(p, color)
    }
}

@Composable
internal fun ArrowRightIcon(color: Color) =
    TracedIcon("M12,50 H86 M54,18 L86,50 L54,82", color, 10f, 10f, 100f, 15f, round = true)

@Composable
internal fun ArrowUpIcon(color: Color) =
    TracedIcon("M50,88 V14 M18,46 L50,14 L82,46", color, 10f, 10f, 100f, 15f, round = true)

// ---- icons of the message menu (24 x 24 grid) ----

@Composable
internal fun MenuReplyIcon(color: Color) =
    TracedIcon("M9,14 L4,9 L9,4 M4,9 H14 C18.4,9 21,11.6 21,16 V20", color, 24f, 24f, 24f, 1.7f, round = true)

@Composable
internal fun MenuForwardIcon(color: Color) =
    TracedIcon("M15,14 L20,9 L15,4 M20,9 H10 C5.6,9 3,11.6 3,16 V20", color, 24f, 24f, 24f, 1.7f, round = true)

@Composable
internal fun MenuCopyIcon(color: Color) =
    TracedIcon("M8,8 H20 V21 H8 Z M16,8 V3 H4 V16 H8", color, 24f, 24f, 24f, 1.7f, round = true)

@Composable
internal fun MenuEditIcon(color: Color) =
    TracedIcon("M4,20 V16 L16,4 L20,8 L8,20 Z M13,7 L17,11", color, 24f, 24f, 24f, 1.7f, round = true)

@Composable
internal fun MenuDeleteIcon(color: Color) =
    TracedIcon("M4,7 H20 M10,11 V17 M14,11 V17 M6,7 L7,21 H17 L18,7 M9,7 V3 H15 V7", color, 24f, 24f, 24f, 1.9f, round = true)

// a tap with no square ripple: while it is pressed the button just gets a little paler
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Modifier.tap(onLongClick: (() -> Unit)? = null, onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    return this
        .alpha(if (pressed) 0.55f else 1f)
        .combinedClickable(interactionSource = src, indication = null, onLongClick = onLongClick, onClick = onClick)
}
