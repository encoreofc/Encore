package com.encore.app

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val EMOJIS = listOf("🔥", "🙌", "😭", "🙈", "🙏", "😖", "❤️", "👍", "😂", "😮")

@Composable
internal fun MenuRow(label: String, color: Color, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = color, fontSize = 16.sp, modifier = Modifier.weight(1f))
        icon()
    }
}

// Long-press menu (design): the screen goes dark, a round bar of reactions sits over the message,
// and the actions are in a dark card under it, each with a grey icon.
// Long-press menu (design frames "Edit: Long Press Menu", 360 x 640): the chat behind is blurred (Conversation.kt)
// under a black overlay (20% light, 60% dark); then the reaction pill 216x40, 7dp gap, the message, 8dp gap and the
// menu 264 wide with 40dp rows. Drawn inside the screen (not a Dialog) so the chat behind can be blurred.
@Composable
internal fun MessageSheet(
    item: MsgItem,
    mine: Boolean,
    myEmoji: String?,
    onReact: (String) -> Unit,
    onCopy: () -> Unit,
    onReply: () -> Unit,
    onForward: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    // Thread Reply and Block User are in the design, but the app and server cannot do them yet
    val soon = {
        Toast.makeText(ctx, "Coming soon", Toast.LENGTH_SHORT).show()
        onDismiss()
    }
    BackHandler(onBack = onDismiss)
    CompositionLocalProvider(LocalPalette provides chatPalette(LocalPalette.current.dark)) {
        val none = remember { MutableInteractionSource() }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (LocalPalette.current.dark) 0.6f else 0.2f))
                .clickable(interactionSource = none, indication = null, onClick = onDismiss)
                .statusBarsPadding()
                .navigationBarsPadding(),
            // the design's group sits a little above the middle (pill top at 113 of 640)
            contentAlignment = BiasAlignment(0f, -0.33f)
        ) {
            val screenW = maxWidth
            val density = LocalDensity.current
            var bubbleW by remember { mutableStateOf(0.dp) }
            // my messages end 8dp from the right edge, the others start at 48dp (after the avatar)
            val side = if (mine) 8.dp else 48.dp
            val tailAt = if (mine) screenW - 8.dp - bubbleW - 10.dp else 48.dp + bubbleW + 10.dp
            val pillX = (tailAt - if (mine) 98.dp else 118.dp).coerceIn(8.dp, (screenW - 224.dp).coerceAtLeast(8.dp))
            val tailX = (tailAt - pillX).coerceIn(20.dp, 196.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 24.dp)
            ) {
                // reaction pill with its two dots pointing at the message
                Box(Modifier.offset(x = pillX).size(216.dp, 47.dp)) {
                    val fill = Ui.soft
                    Row(
                        modifier = Modifier
                            .size(216.dp, 40.dp)
                            .background(fill, RoundedCornerShape(24.dp))
                            .clip(RoundedCornerShape(24.dp))
                            .clickable(interactionSource = none, indication = null, onClick = {})
                            // the design's five fill the pill; swipe it for the other emoji
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val given = myEmoji?.let { reactKind(it) }
                        ReactKind.values().forEach { k ->
                            Box(Modifier.size(24.dp).clickable { onReact(reactEmoji(k)) }) {
                                ReactionIcon(k, if (k == given) ChatBlue else Ui.muted, 24.dp)
                            }
                        }
                        // every other emoji of the app (the ones without a design icon)
                        EMOJIS.filter { reactKind(it) == null }.forEach { e ->
                            Box(
                                Modifier
                                    .size(24.dp)
                                    .background(if (e == myEmoji) ChatBlue.copy(alpha = 0.35f) else Color.Transparent, CircleShape)
                                    .clickable { onReact(e) },
                                contentAlignment = Alignment.Center
                            ) { Text(e, fontSize = fs(19f)) }
                        }
                    }
                    val small = if (mine) tailX + 3.33.dp else tailX - 10.dp
                    Box(Modifier.offset(tailX - 6.67.dp, 30.dp).size(13.33.dp).background(fill, CircleShape))
                    Box(Modifier.offset(small, 40.33.dp).size(6.67.dp).background(fill, CircleShape))
                }

                // the message itself
                Box(
                    Modifier.fillMaxWidth().padding(horizontal = side),
                    contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart
                ) {
                    val shape = if (mine) RoundedCornerShape(16.dp, 16.dp, 0.dp, 16.dp)
                    else RoundedCornerShape(16.dp, 16.dp, 16.dp, 0.dp)
                    Box(
                        modifier = Modifier
                            .widthIn(max = screenW - 88.dp)
                            .onSizeChanged { bubbleW = with(density) { it.width.toDp() } }
                            .clip(shape)
                            .background(if (mine) Ui.mine else Ui.theirs)
                            .border(1.dp, if (mine) Ui.mine else ChatBorder, shape)
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            item.msg.body?.takeIf { it.isNotBlank() } ?: kindLabel(item.msg.kind),
                            fontSize = fs(14f),
                            fontWeight = FontWeight.Medium,
                            lineHeight = fs(16.7f),
                            maxLines = 8,
                            overflow = TextOverflow.Ellipsis,
                            color = Ui.ink
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))

                // actions
                val cardShape = RoundedCornerShape(16.dp)
                Column(
                    modifier = Modifier
                        .align(if (mine) Alignment.End else Alignment.Start)
                        .padding(horizontal = side)
                        .width(264.dp)
                        .clip(cardShape)
                        .background(Ui.bg)
                        .border(1.dp, ChatBorder, cardShape)
                        .clickable(interactionSource = none, indication = null, onClick = {})
                ) {
                    ChatMenuRow("Reply", Ui.ink, onReply) { MenuPathIcon(MenuReplyPath, Ui.muted) }
                    ChatMenuRow("Thread Reply", Ui.ink, soon) { MenuPathIcon(MenuThreadPath, Ui.muted) }
                    // not in the design frame, kept so forwarding still works
                    ChatMenuRow("Forward Message", Ui.ink, onForward) { MenuForwardIcon(Ui.muted) }
                    if (!item.msg.body.isNullOrBlank()) {
                        ChatMenuRow("Copy Message", Ui.ink, onCopy) { MenuPathIcon(MenuCopyPath, Ui.muted) }
                    }
                    if (mine && item.msg.kind == "text") {
                        ChatMenuRow("Edit Message", Ui.ink, onEdit) { MenuPathIcon(MenuEditPath, Ui.muted) }
                    }
                    ChatMenuRow("Block User", Ui.ink, soon, last = !mine) { MenuPathIcon(MenuBanPath, Ui.muted) }
                    if (mine) {
                        ChatMenuRow("Delete Message", ChatRed, onDelete, last = true) { MenuPathIcon(MenuDeletePath, ChatRed) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun MenuPathIcon(parts: List<MenuPart>, color: Color) {
    val paths = remember(parts) {
        parts.map { p ->
            p to PathParser().parsePathString(p.path).toPath().apply {
                fillType = if (p.evenOdd) PathFillType.EvenOdd else PathFillType.NonZero
            }
        }
    }
    Canvas(Modifier.size(24.dp)) {
        val s = size.width / 24f
        paths.forEach { (p, path) ->
            withTransform({
                scale(s, s, Offset.Zero)
                translate(p.x, p.y)
            }) { drawPath(path, color) }
        }
    }
}

// one row of the card, 40dp: icon 24dp at 16dp from the left, label at 56dp, 1dp line under it except the last
@Composable
private fun ChatMenuRow(label: String, color: Color, onClick: () -> Unit, last: Boolean = false, icon: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().height(40.dp).clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { icon() }
            Spacer(Modifier.width(16.dp))
            Text(label, color = color, fontSize = fs(14f), fontWeight = FontWeight.Medium)
        }
        if (!last) HorizontalDivider(Modifier.align(Alignment.BottomCenter), thickness = 1.dp, color = ChatBorder)
    }
}

@Composable
internal fun ForwardDialog(onPick: (Conv) -> Unit, onDismiss: () -> Unit) {
    var list by remember { mutableStateOf<List<Conv>?>(null) }
    LaunchedEffect(Unit) {
        runIo({ Api.conversations() }) { r -> r.onSuccess { list = it } }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Ui.bg,
        title = { Text("Forward to") },
        text = {
            val l = list
            if (l == null) {
                Text("Loading…", color = Ui.muted)
            } else if (l.isEmpty()) {
                Text("No chats yet", color = Ui.muted)
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(l, key = { it.id }) { c ->
                        val p = c.peer
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onPick(c) }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Avatar(p?.id ?: c.id, p?.displayName ?: "?", 40.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(p?.displayName ?: "Unknown")
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
internal fun ComposerBanner(title: String, body: String, onClose: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 4.dp, top = 6.dp)
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(Ui.ink)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(body, fontSize = 13.sp, color = Ui.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onClose) {
            Icon(Icons.Default.Close, contentDescription = "Close", tint = Ui.muted)
        }
    }
}
