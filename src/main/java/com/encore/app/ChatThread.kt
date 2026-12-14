package com.encore.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

// The thread line of the design (Components > Messages > Thread > "Line"): a 1dp line in the border grey that
// carries on down from the message bubble's own side edge (it starts 15dp above the row, behind the bubble's
// rim), then bends in a 16dp quarter circle towards the "Thread Reply" text. 16 x 16 frame; `right` mirrors it
// for my messages (the line sits at the right edge and bends left).
@Composable
private fun ThreadLine(right: Boolean) {
    val color = ChatBorder
    val path = remember { PathParser().parsePathString("M0.5,-18 L0.3,-7.3 A16,16 0 0 0 16.3,9").toPath() }
    Canvas(Modifier.size(16.dp)) {
        val d = density
        withTransform({
            scale(d, d, Offset.Zero)
            if (right) {
                translate(16f, 0f)
                scale(-1f, 1f, Offset.Zero)
            }
        }) {
            drawPath(path, color, style = Stroke(1f))
        }
    }
}

// Thread link under a message, like the design's "Thread" component (24dp high, 8dp between its parts, 2dp under
// the bubble). count = replies in the thread:
//   0   -> "Thread Reply" with just the line (state "Reply")
//   1   -> "1 Thread Reply", the last replier's 16dp avatar between the line and the text (state "Thread Link")
//   2+  -> "N Thread Replies", same
// Text: 12 semibold, line height 12, blue. The avatar has a 1dp ring in the chat background.
@Composable
internal fun ThreadLink(
    count: Int,
    mine: Boolean,
    avatarId: String,
    avatarName: String,
    onClick: () -> Unit
) {
    val label = when {
        count <= 0 -> "Thread Reply"
        count == 1 -> "1 Thread Reply"
        else -> "$count Thread Replies"
    }
    val avatar = count > 0
    val text: @Composable () -> Unit = {
        Text(
            label,
            fontSize = fs(12f),
            lineHeight = fs(12f),
            fontWeight = FontWeight.SemiBold,
            color = ChatBlue
        )
    }
    val face: @Composable () -> Unit = {
        Box(Modifier.size(16.dp).clip(CircleShape)) {
            ChatAvatar(avatarId, avatarName, 16.dp)
            Box(Modifier.fillMaxSize().border(1.dp, Ui.bg, CircleShape))
        }
    }
    Row(
        modifier = Modifier.padding(top = 2.dp).height(24.dp).tap(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (mine) {
            text()
            if (avatar) face()
            ThreadLine(true)
        } else {
            ThreadLine(false)
            if (avatar) face()
            text()
        }
    }
}
