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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.ImageRequest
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
    avatarName: String = "",
    album: List<MsgItem> = emptyList(),
    albumProgress: Map<String, Float> = emptyMap(),
    onAlbumImage: (MsgItem) -> Unit = {},
    onAlbumLong: (MsgItem) -> Unit = {}
) {
    val m = item.msg
    val deleted = m.deleted
    val isVoice = !deleted && item.media != null && m.kind == "voice"
    val isOnce = !deleted && item.media != null && item.ttl != 0 && (m.kind == "image" || m.kind == "video")
    val isVideo = !deleted && item.media != null && m.kind == "video"
    val hasMedia = !deleted && item.media != null && (m.kind == "image" || m.kind == "file")
    val haptic = LocalHapticFeedback.current
    val cfg = LocalConfiguration.current
    val isAlbum = !deleted && album.size >= 2
    val mediaBubble = isAlbum || isVideo || (hasMedia && m.kind == "image")
    val fileBubble = !isAlbum && hasMedia && m.kind == "file"
    val stickerSide = (minOf(cfg.screenWidthDp, cfg.screenHeightDp) * 0.5f).dp
    val isSticker = !deleted && m.kind == "sticker" && !m.body.isNullOrBlank()
    val hasReply = !deleted && item.replyTo != null
    val plainText = !(isAlbum || isVoice || isOnce || isVideo || hasMedia)
    val showReactions = reactions.isNotEmpty() && !deleted

    // a message with a web address gets the blue link card once the page's preview is loaded
    val linkUrl = remember(m.body, deleted, plainText) {
        if (deleted || !plainText || m.kind != "text") null else firstUrl(m.body)
    }
    val preview by produceState<LinkPreview?>(linkUrl?.let { LinkPreviews.peek(it) }, linkUrl) {
        value = if (linkUrl == null) null else LinkPreviews.get(linkUrl)
    }
    val linked = linkUrl != null && preview != null && !hasReply
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current

    // Design (design.json, 360dp frame): corners 16, and the last bubble of a run has a square (0dp) corner on the sender's side.
    // A text bubble is at most 272dp wide (360 - 88); a photo or video bubble reaches the screen margin.
    val tail = !deleted && !pinnedBottom
    val near = if (tail) 0.dp else 16.dp
    val shape = if (mine) RoundedCornerShape(16.dp, 16.dp, near, 16.dp) else RoundedCornerShape(16.dp, 16.dp, 16.dp, near)
    // photo / file bubble: 256 wide, link bubble: 290 wide, text bubble: 272 wide (360 frame)
    val maxW = (if (linked) minOf(290, cfg.screenWidthDp - 70) else if (mediaBubble || fileBubble) minOf(256, cfg.screenWidthDp - 104) else cfg.screenWidthDp - 88).dp
    val plainPhoto = mediaBubble && !hasReply
    val fill = if (deleted) Color.Transparent else if (linked) ChatReplyCard else if (plainPhoto) Ui.mine else if (mine) Ui.mine else Ui.theirs
    val rim = if (deleted) Ui.line else if (linked) ChatReplyCard else if (mine || plainPhoto) Ui.mine else ChatBorder
    val caption = !m.body.isNullOrBlank()
    // the photo inside the 2dp frame: radius 14, and 0 on the sender's side of the last bubble (no tail when a caption follows)
    val squareTail = tail && !caption
    val innerShape = if (mine) RoundedCornerShape(14.dp, 14.dp, if (squareTail) 0.dp else 14.dp, 14.dp)
    else RoundedCornerShape(14.dp, 14.dp, 14.dp, if (squareTail) 0.dp else 14.dp)
    val longPress: () -> Unit = {
        if (!deleted && !m.id.startsWith("local-")) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onLongPress()
        }
    }
    val showMeta = !pinnedBottom && !deleted
    val metaText = (if (item.editedAt != null && !deleted) "edited  " else "") + chatClock(m.createdAt)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 8.dp, top = 0.dp, bottom = if (pinnedBottom) 2.dp else 8.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
    ) {
        if (!mine) {
            // avatar 32dp, its bottom level with the bottom of the time line under the bubble, 8dp before the bubble
            Box(Modifier.size(32.dp)) {
                if (showAvatar) ChatAvatar(avatarId, avatarName, 32.dp)
            }
            Spacer(Modifier.width(8.dp))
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
                            .then(if (linked) Modifier.width(maxW) else Modifier.widthIn(max = maxW))
                            .clip(shape)
                            .combinedClickable(onClick = {}, onLongClick = longPress)
                    ) {
                        Column(
                            modifier = Modifier.padding(
                                horizontal = if (linked) 0.dp else if (hasReply) 8.dp else if (plainText) 16.dp else if (fileBubble) 4.dp else 2.dp,
                                vertical = if (linked) 0.dp else if (hasReply) 8.dp else if (plainText) 8.dp else if (fileBubble) 4.dp else 2.dp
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
                                        ChatAvatar(reply.senderId ?: "", replyName, 24.dp)
                                        Spacer(Modifier.width(8.dp))
                                    }
                                    Row(
                                        modifier = Modifier
                                            .weight(1f, fill = false)
                                            .clip(if (reply != null && !reply.deleted) RoundedCornerShape(12.dp, 12.dp, 12.dp, 0.dp) else RoundedCornerShape(12.dp))
                                            .background(ChatReplyCard)
                                            .padding(8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (reply != null && !reply.deleted && reply.kind == "image") {
                                            // small picture of the photo that is answered, 32 x 32
                                            val rctx = LocalContext.current
                                            val rreq = remember(reply.id) {
                                                ImageRequest.Builder(rctx)
                                                    .data(Uploads.url(cid, reply.id))
                                                    .addHeader("Authorization", "Bearer ${Session.token}")
                                                    .crossfade(true)
                                                    .build()
                                            }
                                            AsyncImage(
                                                model = rreq,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp))
                                            )
                                        }
                                        Text(
                                            if (reply == null || reply.deleted) "Message unavailable"
                                            else msgPreview(reply.kind, reply.body),
                                            fontSize = fs(14f),
                                            fontWeight = FontWeight.Medium,
                                            lineHeight = fs(16.7f),
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                            color = Ui.ink,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                            }
                            if (isAlbum) {
                                AlbumGrid(
                                    cid, album, albumProgress, innerShape,
                                    onTap = onAlbumImage, onLong = onAlbumLong
                                )
                            } else if (isVoice) {
                                Box { VoiceRow(cid, item, progress) }
                            } else if (isOnce) {
                                Box { OnceBlock(item, mine, progress, onOnce) }
                            } else if (isVideo) {
                                Box(Modifier.clip(innerShape)) { VideoBlock(item, progress, onVideo) }
                                if (caption) {
                                    Text(
                                        m.body ?: "",
                                        fontSize = fs(14f),
                                        fontWeight = FontWeight.Medium,
                                        lineHeight = fs(16.7f),
                                        modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 8.dp)
                                    )
                                }
                            } else if (hasMedia && m.kind == "image") {
                                SinglePhoto(
                                    cid, item, progress, innerShape,
                                    onTap = onImage, onLong = longPress
                                )
                                if (caption) {
                                    Text(
                                        m.body ?: "",
                                        fontSize = fs(14f),
                                        fontWeight = FontWeight.Medium,
                                        lineHeight = fs(16.7f),
                                        modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 8.dp)
                                    )
                                }
                            } else if (hasMedia) {
                                item.media?.let { FileCard(it, progress, onFile, longPress) }
                                if (caption) {
                                    Text(
                                        m.body ?: "",
                                        fontSize = fs(14f),
                                        fontWeight = FontWeight.Medium,
                                        lineHeight = fs(16.7f),
                                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)
                                    )
                                }
                            } else if (linked && preview != null) {
                                LinkBubble(
                                    m.body ?: "",
                                    preview!!,
                                    onOpen = { linkUrl?.let { uriHandler.openUri(it) } },
                                    onLong = longPress
                                )
                            } else {
                                Text(
                                    if (deleted) androidx.compose.ui.text.AnnotatedString("This message was deleted")
                                    else if (linkUrl != null) linkedText(m.body ?: "")
                                    else androidx.compose.ui.text.AnnotatedString(m.body ?: kindLabel(m.kind)),
                                    fontSize = fs(14f),
                                    fontWeight = FontWeight.Medium,
                                    lineHeight = fs(16.7f),
                                    fontStyle = if (deleted) FontStyle.Italic else FontStyle.Normal,
                                    modifier = Modifier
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
                // under the bubble: ticks (mine) and the time, 12 regular grey
                Row(
                    modifier = Modifier.padding(top = 2.dp).height(15.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (mine && tick.isNotEmpty()) {
                        when (tick) {
                            "✓✓" -> Ticks(true, ChatBlue)
                            "✓" -> Ticks(false, Ui.muted)
                            else -> Ticks(false, Ui.muted.copy(alpha = 0.5f))
                        }
                        Spacer(Modifier.width(3.dp))
                    }
                    Text(
                        metaText,
                        fontSize = fs(12f),
                        lineHeight = fs(14.3f),
                        color = Ui.muted
                    )
                }
            }
        }
    }
}
