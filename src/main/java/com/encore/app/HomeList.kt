package com.encore.app

import androidx.compose.animation.core.animate
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

internal val ListRed = Color(0xFFFF3742)
internal val ListBlue = Color(0xFF005FFF)
internal val ListOnline = Color(0xFF20E070)

// an icon from the design: its paths are placed inside a square frame of the given size
@Composable
internal fun DesignIcon(parts: List<MenuPart>, color: Color, box: Dp = 24.dp) {
    val paths = remember(parts) {
        parts.map { p ->
            p to PathParser().parsePathString(p.path).toPath().apply {
                fillType = if (p.evenOdd) PathFillType.EvenOdd else PathFillType.NonZero
            }
        }
    }
    Canvas(Modifier.size(box)) {
        val s = size.width / box.value
        scale(s, s, Offset.Zero) {
            paths.forEach { (p, path) -> translate(p.x, p.y) { drawPath(path, color) } }
        }
    }
}

// swipe a row to the left to get "more" and "delete" (96 dp wide, as in the design)
@Composable
internal fun SwipeRow(
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    onMore: () -> Unit,
    onDelete: () -> Unit,
    content: @Composable () -> Unit
) {
    val max = with(LocalDensity.current) { 96.dp.toPx() }
    var x by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(open) {
        animate(x, if (open) -max else 0f) { v, _ -> x = v }
    }
    val drag = rememberDraggableState { d -> x = (x + d).coerceIn(-max, 0f) }
    Box(Modifier.fillMaxWidth()) {
        if (x < 0f) Row(
            Modifier.align(Alignment.TopEnd).width(96.dp).height(64.dp)
                .background(LocalPalette.current.replyCard).padding(start = 8.dp)
        ) {
            Box(Modifier.width(40.dp).fillMaxHeight().clickable(onClick = onMore), contentAlignment = Alignment.Center) {
                DesignIcon(HomeMorePath, Ui.ink)
            }
            Box(Modifier.width(40.dp).fillMaxHeight().clickable(onClick = onDelete), contentAlignment = Alignment.Center) {
                DesignIcon(HomeDeletePath, ListRed)
            }
        }
        Box(
            Modifier.offset { IntOffset(x.roundToInt(), 0) }.draggable(
                state = drag,
                orientation = Orientation.Horizontal,
                onDragStopped = {
                    val stayOpen = x < -max / 2
                    onOpenChange(stayOpen)
                    animate(x, if (stayOpen) -max else 0f) { v, _ -> x = v }
                }
            )
        ) { content() }
    }
}

// no chats yet: the bubble and title sit high, "Start a chat" sits low
@Composable
internal fun EmptyChats(modifier: Modifier, onStart: () -> Unit) {
    val bubble = if (LocalPalette.current.dark) Color(0xFF2D2F2F) else Color(0xFFDBDBDB)
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        DesignIcon(HomeEmptyPath, bubble, 136.dp)
        Spacer(Modifier.height(16.dp))
        Text(
            "Let’s start chatting!", color = Ui.ink, fontSize = fs(16f), lineHeight = fs(19.1f),
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(113.3.dp))
        Text(
            "Start a chat", color = ListBlue, fontSize = fs(14f), lineHeight = fs(16.7f),
            fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onStart)
        )
    }
}

// the bottom sheet behind the "more" button of a swiped row
@Composable
internal fun ChatActionsSheet(
    me: User,
    conv: Conv,
    title: String,
    online: Boolean,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onLeft: () -> Unit
) {
    val group = conv.type == "group"
    var members by remember(conv.id) { mutableStateOf<List<Member>?>(null) }
    var onlineCount by remember(conv.id) { mutableStateOf<Int?>(null) }
    var confirmLeave by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }

    if (group) LaunchedEffect(conv.id) {
        runIo({ Api.members(conv.id) }) { r ->
            r.onSuccess { list ->
                members = list
                // presence is asked for one person at a time, so only the first 20 are counted
                runIo({
                    list.take(20).count { it.id == me.id || runCatching { Api.presence(it.id).first }.getOrDefault(false) }
                }) { n -> n.onSuccess { onlineCount = it } }
            }.onFailure { problem = it.message }
        }
    }

    val people: List<Pair<String, String>> = if (group) {
        members.orEmpty().filter { it.id != me.id }.map { it.id to ContactsStore.nameFor(it.id, it.displayName) }
    } else {
        listOfNotNull(conv.peer?.let { it.id to title })
    }
    val subtitle = problem ?: if (group) {
        val total = members?.size ?: conv.memberCount
        "$total Members" + (onlineCount?.let { ", $it Online" } ?: "")
    } else {
        if (online) "Online" else "Offline"
    }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.2f))
                .clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss)
        )
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                .background(Ui.soft)
                .clickable(remember { MutableInteractionSource() }, null) {}
                .navigationBarsPadding()
        ) {
            Spacer(Modifier.height(27.dp))
            Text(
                title, color = Ui.ink, fontSize = fs(16f), lineHeight = fs(19.1f), fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 30.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                subtitle, color = Ui.muted, fontSize = fs(12f), lineHeight = fs(14.3f),
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(18.dp))
            LazyRow(
                Modifier.fillMaxWidth().height(94.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(people, key = { it.first }) { (id, name) ->
                    Column(Modifier.width(64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (Avatars.url(id) != null) Avatar(id, name, 60.dp)
                        else PatternAvatar(patternsFor(id, false, 0), 60.dp)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            name, color = Ui.ink, fontSize = fs(12f), lineHeight = fs(14f),
                            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.height(28.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(13.dp))
            if (group) ActionLink(HomeLeavePath, "Leave Group", Ui.muted, Ui.ink) { confirmLeave = true }
            ActionLink(HomeDeletePath, "Delete", ListRed, ListRed, onDelete)
        }
    }

    if (confirmLeave) AlertDialog(
        onDismissRequest = { confirmLeave = false },
        containerColor = glassDialogColor(),
        title = { Text("Leave group?") },
        text = { Text("You will stop receiving messages from $title.") },
        confirmButton = {
            TextButton(onClick = {
                confirmLeave = false
                runIo({ Api.removeMember(conv.id, me.id) }) { r ->
                    r.onSuccess { onLeft() }.onFailure { problem = it.message }
                }
            }) { Text("Leave", color = ListRed) }
        },
        dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text("Cancel") } }
    )
}

@Composable
private fun ActionLink(icon: List<MenuPart>, label: String, iconColor: Color, textColor: Color, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick)) {
        HorizontalDivider(thickness = 1.dp, color = Ui.line)
        Row(
            Modifier.fillMaxWidth().height(55.dp).padding(start = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DesignIcon(icon, iconColor)
            Spacer(Modifier.width(16.dp))
            Text(label, color = textColor, fontSize = fs(14f), fontWeight = FontWeight.Medium)
        }
    }
}
