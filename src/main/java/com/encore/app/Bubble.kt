package com.encore.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

// Reactions sit on the top corner of the bubble, like the design: a 28dp round chip
// (centre 8.6dp outside the edge, 4.6dp above the top) and two small dots running back to the bubble.
@Composable
private fun ReactionBadges(
    reactions: List<Pair<String, String>>,
    myId: String,
    onReact: (String) -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        reactions.groupBy { it.second }.forEach { (emoji, list) ->
            val chosen = list.any { it.first == myId }
            Row(
                modifier = Modifier
                    .height(28.dp)
                    .widthIn(min = 28.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (chosen) ChatBlue.copy(alpha = 0.35f) else ChatBorder)
                    .clickable { onReact(emoji) }
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(emoji, fontSize = fs(15f))
                if (list.size > 1) {
                    Spacer(Modifier.width(3.dp))
                    Text("${list.size}", fontSize = fs(11.5f), fontWeight = FontWeight.Bold, color = Ui.muted)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun Bubble(
    cid: String,
    item: MsgItem,
    mine: Boolean,
    tick: String,
    senderName: String?,
    reply: ReplyInfo?,
    replyName: String,
    reactions: List<Pair<String, String>>,
    myId: String,
    progress: Float?,
    onLongPress: () -> Unit,
    onReact: (String) -> Unit,
    onQuote: () -> Unit,
    onImage: () -> Unit,
    onFile: () -> Unit,
    onVideo: () -> Unit,
    onOnce: () -> Unit = {},
    pinnedTop: Boolean = false,
    pinnedBottom: Boolean = false,
    showAvatar: Boolean = false,
    avatarId: String = "",
    avatarName: String = ""
) {
    val m = item.msg
    val deleted = m.deleted
    val isVoice = !deleted && item.media != null && m.kind == "voice"
    val isOnce = !deleted && item.media != null && item.ttl != 0 && (m.kind == "image" || m.kind == "video")
    val isVideo = !deleted && item.media != null && m.kind == "video"
    val hasMedia = !deleted && item.media != null && (m.kind == "image" || m.kind == "file")
    val haptic = LocalHapticFeedback.current
    val cfg = LocalConfiguration.current
    val mediaBubble = isVideo || (hasMedia && m.kind == "image")
    val stickerSide = (minOf(cfg.screenWidthDp, cfg.screenHeightDp) * 0.5f).dp
    val isSticker = !deleted && m.kind == "sticker" && !m.body.isNullOrBlank()
    val hasReply = !deleted && item.replyTo != null
    val plainText = !(isVoice || isOnce || isVideo || hasMedia)
    val showReactions = reactions.isNotEmpty() && !deleted

    // Design: corners 16, and the last bubble of a run has a small 2dp corner on the sender's side.
    // Text bubble is at most 284dp wide (375 - 91), a photo or video bubble reaches the screen margin.
    val tail = !deleted && !pinnedBottom
    val near = if (tail) 2.dp else 16.dp
    val shape = if (mine) RoundedCornerShape(16.dp, 16.dp, near, 16.dp) else RoundedCornerShape(16.dp, 16.dp, 16.dp, near)
    val maxW = (if (mediaBubble) cfg.screenWidthDp - 57 else cfg.screenWidthDp - 91).dp
    val fill = if (deleted) Color.Transparent else if (mine) Ui.mine else Ui.theirs
    val rim = if (deleted) Ui.line else if (mine) Ui.mine else ChatBorder
    val showMeta = !pinnedBottom && !deleted
    val metaText = (if (item.editedAt != null && !deleted) "edited  " else "") + chatClock(m.createdAt)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.5.dp, end = 8.5.dp, top = 2.dp, bottom = if (pinnedBottom) 2.dp else 6.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
    ) {
        if (!mine) {
            // avatar 32dp, its bottom on the baseline of the time under the bubble
            Box(Modifier.padding(bottom = 3.5.dp).size(32.dp)) {
                if (showAvatar) ChatAvatar(avatarId, avatarName, 32.dp)
            }
            Spacer(Modifier.width(8.5.dp))
        }
        Column(horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
            if (isSticker) {
                // a sticker has no bubble: it sits on the chat background
                Box(
                    modifier = Modifier
                        .size(stickerSide)
                        .clip(RoundedCornerShape(20.dp))
                        .combinedClickable(
                            onClick = {},
                            onLongClick = {
                                if (!m.id.startsWith("local-")) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onLongPress()
                                }
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    StickerView(m.body ?: "", item.media?.type ?: "image", Modifier.fillMaxSize())
                }
            } else {
                Box(modifier = Modifier.padding(top = if (showReactions) 19.dp else 0.dp)) {
                    Surface(
                        color = fill,
                        contentColor = if (deleted) Ui.muted else Ui.ink,
                        shape = shape,
                        border = BorderStroke(1.dp, rim),
                        modifier = Modifier
                            .widthIn(max = maxW)
                            .clip(shape)
                            .combinedClickable(
                                onClick = {},
                                onLongClick = {
                                    if (!deleted && !m.id.startsWith("local-")) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onLongPress()
                                    }
                                }
                            )
                    ) {
                        Column(
                            modifier = Modifier.padding(
                                horizontal = if (plainText && !hasReply) 16.dp else if (hasReply) 8.dp else 3.dp,
                                vertical = if (plainText && !hasReply) 6.2.dp else if (hasReply) 8.dp else 3.dp
                            ),
                            horizontalAlignment = Alignment.Start
                        ) {
                            if (senderName != null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        senderName,
                                        fontSize = fs(14f),
                                        fontWeight = FontWeight.Medium,
                                        color = Ui.muted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Badge(m.senderId, fs(14f), name = senderName)
                                }
                            }
                            if (!deleted && item.fwdFrom != null) {
                                Text(
                                    "Forwarded from ${item.fwdFrom}",
                                    fontSize = fs(14f),
                                    fontStyle = FontStyle.Italic,
                                    color = LocalContentColor.current.copy(alpha = 0.7f)
                                )
                            }
                            if (hasReply) {
                                // the message that is answered: its author, then a dark blue card with its text
                                Row(
                                    modifier = Modifier.clickable { onQuote() },
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    if (reply != null && !reply.deleted) {
                                        ChatAvatar(reply.senderId ?: "", replyName, 25.dp)
                                        Spacer(Modifier.width(8.dp))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f, fill = false)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(ChatReplyCard)
                                            .padding(horizontal = 12.dp, vertical = 9.dp)
                                    ) {
                                        Text(
                                            if (reply == null || reply.deleted) "Message unavailable"
                                            else msgPreview(reply.kind, reply.body),
                                            fontSize = fs(16.25f),
                                            fontWeight = FontWeight.Medium,
                                            lineHeight = fs(19.3f),
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                            color = Color.White
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                            }
                            if (isVoice) {
                                Box { VoiceRow(cid, item, progress) }
                            } else if (isOnce) {
                                Box { OnceBlock(item, mine, progress, onOnce) }
                            } else if (isVideo) {
                                Box { VideoBlock(item, progress, onVideo) }
                                if (!m.body.isNullOrBlank()) {
                                    Text(
                                        m.body,
                                        fontSize = fs(16.25f),
                                        fontWeight = FontWeight.Medium,
                                        lineHeight = fs(19.3f),
                                        modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 4.dp)
                                    )
                                }
                            } else if (hasMedia) {
                                Box { MediaBlock(cid, item, progress, onImage, onFile) }
                                if (!m.body.isNullOrBlank()) {
                                    Text(
                                        m.body,
                                        fontSize = fs(16.25f),
                                        fontWeight = FontWeight.Medium,
                                        lineHeight = fs(19.3f),
                                        modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 4.dp)
                                    )
                                }
                            } else {
                                Text(
                                    if (deleted) "This message was deleted" else (m.body ?: kindLabel(m.kind)),
                                    fontSize = fs(16.25f),
                                    fontWeight = FontWeight.Medium,
                                    lineHeight = fs(19.3f),
                                    fontStyle = if (deleted) FontStyle.Italic else FontStyle.Normal,
                                    modifier = if (hasReply) Modifier.padding(start = 2.dp, bottom = 3.dp) else Modifier
                                )
                            }
                        }
                    }
                    if (showReactions) {
                        // two small dots from the bubble corner to the chip, then the chip itself
                        Box(
                            Modifier
                                .align(if (mine) Alignment.TopStart else Alignment.TopEnd)
                                .offset(x = if (mine) (-3.2).dp else 3.2.dp, y = 5.8.dp)
                                .size(6.4.dp)
                                .background(ChatBorder, CircleShape)
                        )
                        Box(
                            Modifier
                                .align(if (mine) Alignment.TopStart else Alignment.TopEnd)
                                .offset(x = if (mine) 2.9.dp else (-2.9).dp, y = 11.dp)
                                .size(4.6.dp)
                                .background(ChatBorder, CircleShape)
                        )
                        Box(
                            Modifier
                                .align(if (mine) Alignment.TopStart else Alignment.TopEnd)
                                .offset(x = if (mine) (-22.6).dp else 22.6.dp, y = (-18.6).dp)
                        ) {
                            ReactionBadges(reactions, myId, onReact)
                        }
                    }
                }
            }
            if (showMeta || (isSticker && !pinnedBottom)) {
                // under the bubble: ticks (mine) and the time, 12.5 regular grey
                Row(
                    modifier = Modifier.padding(top = 4.5.dp, start = 2.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (mine && tick.isNotEmpty()) {
                        when (tick) {
                            "✓✓" -> Ticks(true, ChatBlue)
                            "✓" -> Ticks(false, Ui.muted)
                            else -> Ticks(false, Ui.muted.copy(alpha = 0.5f))
                        }
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        metaText,
                        fontSize = fs(12.5f),
                        lineHeight = fs(14.5f),
                        color = Ui.muted
                    )
                }
            }
        }
    }
}
