package com.encore.app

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
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        CompositionLocalProvider(LocalPalette provides ChatPalette) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.78f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
                    .padding(horizontal = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .align(if (mine) Alignment.CenterEnd else Alignment.CenterStart)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {}),
                    horizontalAlignment = if (mine) Alignment.End else Alignment.Start
                ) {
                    // reactions
                    Row(
                        modifier = Modifier
                            .widthIn(max = 290.dp)
                            .height(38.dp)
                            .clip(RoundedCornerShape(19.dp))
                            .background(ChatBorder)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EMOJIS.forEach { e ->
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (e == myEmoji) ChatBlue.copy(alpha = 0.35f) else Color.Transparent)
                                    .clickable { onReact(e) },
                                contentAlignment = Alignment.Center
                            ) { Text(e, fontSize = fs(21f)) }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    // the message itself
                    val bubbleShape = if (mine) RoundedCornerShape(16.dp, 16.dp, 2.dp, 16.dp) else RoundedCornerShape(16.dp, 16.dp, 16.dp, 2.dp)
                    Box(
                        modifier = Modifier
                            .widthIn(max = 284.dp)
                            .clip(bubbleShape)
                            .background(if (mine) Ui.mine else Ui.theirs)
                            .border(1.dp, if (mine) Ui.mine else ChatBorder, bubbleShape)
                            .padding(horizontal = 16.dp, vertical = 6.2.dp)
                    ) {
                        Text(
                            item.msg.body ?: kindLabel(item.msg.kind),
                            fontSize = fs(16.25f),
                            fontWeight = FontWeight.Medium,
                            lineHeight = fs(19.3f),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            color = Color.White
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    // actions
                    val cardShape = RoundedCornerShape(16.dp)
                    Column(
                        modifier = Modifier
                            .width(274.dp)
                            .clip(cardShape)
                            .background(Color(0xFF080B0E))
                            .border(1.dp, ChatBorder, cardShape)
                    ) {
                        ChatMenuRow("Reply", Color.White, onReply) { MenuReplyIcon(Ui.muted) }
                        HorizontalDivider(color = Ui.line)
                        ChatMenuRow("Forward Message", Color.White, onForward) { MenuForwardIcon(Ui.muted) }
                        if (!item.msg.body.isNullOrBlank()) {
                            HorizontalDivider(color = Ui.line)
                            ChatMenuRow("Copy Message", Color.White, onCopy) { MenuCopyIcon(Ui.muted) }
                        }
                        if (mine && item.msg.kind == "text") {
                            HorizontalDivider(color = Ui.line)
                            ChatMenuRow("Edit Message", Color.White, onEdit) { MenuEditIcon(Ui.muted) }
                        }
                        if (mine) {
                            HorizontalDivider(color = Ui.line)
                            ChatMenuRow("Delete Message", ChatRed, onDelete) { MenuDeleteIcon(ChatRed) }
                        }
                    }
                }
            }
        }
    }
}

// one row of the card: icon 24dp at 20dp from the left, label from 58dp, 41dp tall
@Composable
private fun ChatMenuRow(label: String, color: Color, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(41.dp)
            .clickable(onClick = onClick)
            .padding(start = 20.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { icon() }
        Spacer(Modifier.width(14.dp))
        Text(label, color = color, fontSize = fs(16f), fontWeight = FontWeight.Medium)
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
