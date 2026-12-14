package com.encore.app

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.ui.draw.blur
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private fun Context.findActivity(): Activity? {
    var c: Context = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationHeader(
    peer: Peer?,
    convId: String,
    isGroup: Boolean,
    members: Int,
    subtitle: String,
    typing: Boolean,
    online: Boolean,
    onBack: () -> Unit,
    onInfo: () -> Unit,
    onCall: () -> Unit
) {
    // Chat header, numbers taken from design.json (360 x 640 frame): 56dp bar with its 1dp line inside at the bottom.
    // Title SF Pro 16 bold in a 19dp box at y=11, "Seen ..." 12 regular in a 14dp box at y=33, both between x=48 and x=312.
    // Back chevron 8 x 14 at x=15 y=21, unread badge 18 x 16 at x=25 y=8 (11 bold),
    // avatar 40dp at x=312 y=8 with a 10dp green dot on its top right corner inside a 14dp cut-out ring.
    val flow = remember { Sync.convFlow() }
    val chats by flow.collectAsState(initial = emptyList<Conv>())
    val others = chats.filter { it.id != convId }.sumOf { it.unread }
    val id = peer?.id ?: convId
    val name = peer?.displayName ?: "Unknown"
    val lineColor = Ui.line
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(Ui.soft)
            .drawBehind {
                val t = 1.dp.toPx()
                drawLine(lineColor, Offset(0f, size.height - t / 2f), Offset(size.width, size.height - t / 2f), t)
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onInfo() }
    ) {
        Column(
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 11.dp, start = 48.dp, end = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.height(19.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    name,
                    fontSize = fs(16f),
                    lineHeight = fs(19f),
                    fontWeight = FontWeight.Bold,
                    color = Ui.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Box(Modifier.padding(start = 4.dp)) { Badge(peer?.id, name = peer?.displayName) }
            }
            if (subtitle.isNotEmpty()) {
                Box(Modifier.padding(top = 3.dp).height(14.dp), contentAlignment = Alignment.Center) {
                    Text(
                        subtitle,
                        fontSize = fs(12f),
                        lineHeight = fs(14f),
                        color = if (typing) Ui.ink else Ui.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(60.dp, 56.dp)
                .tap(onClick = onBack)
        ) {
            Box(Modifier.offset(x = 12.5.dp, y = 21.1.dp)) { BackChevron(Ui.ink) }
            if (others > 0) {
                Box(
                    modifier = Modifier
                        .offset(x = 25.dp, y = 8.dp)
                        .height(16.dp)
                        .widthIn(min = 18.dp)
                        .background(ChatRed, CircleShape)
                        .padding(horizontal = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (others > 99) "99+" else others.toString(),
                        fontSize = fs(11f),
                        lineHeight = fs(13f),
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }
        }
        // a tap opens the profile; holding the avatar starts a voice call
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 8.dp)
                .size(40.dp)
                .tap(onLongClick = onCall, onClick = onInfo)
        ) {
            ChatAvatar(id, name, 40.dp, isGroup, members)
            if (online) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 1.dp, y = (-2).dp)
                        .size(14.dp)
                        .background(Ui.soft, CircleShape)
                )
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-1).dp, y = 0.dp)
                        .size(10.dp)
                        .background(ChatOnline, CircleShape)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Composer(
    st: ConversationState,
    voice: VoiceController,
    panelOpen: Boolean,
    focus: FocusRequester,
    onSticker: () -> Unit,
    onFieldTap: () -> Unit,
    onAttach: () -> Unit
) {
    val src = remember { MutableInteractionSource() }
    LaunchedEffect(src) {
        src.interactions.collect { if (it is PressInteraction.Release) onFieldTap() }
    }
    if (voice.recording) {
        RecordingBar(voice)
        return
    }
    val has = st.text.isNotBlank()
    // Input bar, numbers taken from design.json: 56dp tall with a 1dp line at its top, 8dp above and below the field.
    // Paper clip centred at x=20, bolt centred at x=52, field x=72..320 (40dp tall, 1dp border, fully round, text 14 medium,
    // 16dp inside), send circle 20dp centred at x=340.
    val lineColor = Ui.line
    Column(
        Modifier
            .fillMaxWidth()
            .background(Ui.soft)
            .drawBehind {
                val t = 1.dp.toPx()
                drawLine(lineColor, Offset(0f, t / 2f), Offset(size.width, t / 2f), t)
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Box(
                modifier = Modifier.size(40.dp, 40.dp).tap(onClick = onAttach),
                contentAlignment = Alignment.Center
            ) { ClipIcon(Ui.muted) }
            // the bolt opens the sticker panel; while it is open it turns into a keyboard button
            Box(
                modifier = Modifier.size(24.dp, 40.dp).tap(onClick = onSticker),
                contentAlignment = Alignment.Center
            ) {
                Crossfade(panelOpen, animationSpec = tween(150), label = "stk") { open ->
                    if (open) KeyboardGlyph(Ui.muted) else BoltIcon(Ui.muted)
                }
            }
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = st.text,
                onValueChange = { st.onTextChange(it) },
                textStyle = androidx.compose.ui.text.TextStyle(
                    fontSize = fs(14f),
                    lineHeight = fs(17f),
                    fontWeight = FontWeight.Medium,
                    color = Ui.ink,
                    fontFamily = appFont()
                ),
                cursorBrush = SolidColor(Ui.ink),
                visualTransformation = rememberEmojiTransformation(),
                interactionSource = src,
                maxLines = 4,
                modifier = Modifier.weight(1f).focusRequester(focus),
                decorationBox = { inner ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 40.dp)
                            .border(1.dp, ChatBorder, RoundedCornerShape(20.dp))
                            .padding(start = 16.dp, end = 16.dp, top = 11.5.dp, bottom = 11.5.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (st.text.isEmpty()) {
                            Text("Send a message", color = Ui.muted, fontSize = fs(14f), lineHeight = fs(17f), fontWeight = FontWeight.Medium)
                        }
                        inner()
                    }
                }
            )
            // send: grey with a right arrow while empty, blue with an up arrow once there is text;
            // holding it while empty records a voice message
            Box(
                modifier = Modifier
                    .size(40.dp, 40.dp)
                    .tap(
                        onLongClick = { if (!has) voice.onMicClick() },
                        onClick = { if (has) st.send() }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .background(if (has) ChatBlue else Ui.muted, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    // the empty arrow is cut out of the grey circle in the design, so it shows the bar colour
                    if (has) ArrowUpIcon(Color.White) else ArrowRightIcon(Ui.soft)
                }
            }
        }
    }
}

// the screen uses the design colours (light or dark, like the phone theme) and the design font
@Composable
fun ConversationScreen(
    me: User,
    conv: Conv,
    startJump: String?,
    onBack: () -> Unit,
    onLogout: () -> Unit,
    onInfo: () -> Unit
) {
    val view = LocalView.current
    val themeDark = LocalPalette.current.dark
    val bars = WindowCompat.getInsetsController((view.context as Activity).window, view)
    SideEffect {
        bars.isAppearanceLightStatusBars = !themeDark
        bars.isAppearanceLightNavigationBars = !themeDark
    }
    DisposableEffect(themeDark) {
        onDispose {
            bars.isAppearanceLightStatusBars = !themeDark
            bars.isAppearanceLightNavigationBars = !themeDark
        }
    }
    val chatPal = chatPalette(themeDark)
    CompositionLocalProvider(LocalPalette provides chatPal) {
        MaterialTheme(colorScheme = chatColorScheme(themeDark), typography = appTypography()) {
            CompositionLocalProvider(LocalContentColor provides chatPal.ink) {
                ProvideTextStyle(LocalTextStyle.current.copy(fontFamily = appFont())) {
                    ConversationScreenInner(me, conv, startJump, onBack, onLogout, onInfo)
                }
            }
        }
    }
}

@Composable
private fun ConversationScreenInner(
    me: User,
    conv: Conv,
    startJump: String?,
    onBack: () -> Unit,
    onLogout: () -> Unit,
    onInfo: () -> Unit
) {
    val ctx = LocalContext.current

    // Keyboard fix: make the window resize (not pan) while this chat is open, so the
    // content never gets pushed up above the keyboard. Restored when leaving the chat.
    val activity = remember(ctx) { ctx.findActivity() }
    DisposableEffect(activity) {
        val w = activity?.window
        val old = w?.attributes?.softInputMode
        w?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        onDispose {
            if (w != null && old != null) w.setSoftInputMode(old)
        }
    }

    val st = remember(conv.id) { ConversationState(me, conv, ctx.applicationContext, onLogout) }
    DisposableEffect(st) {
        onDispose { st.close() }
    }
    val voice = rememberVoice(st)
    val peer = conv.peer
    val isGroup = conv.type == "group"
    var members by remember { mutableStateOf<Map<String, Member>>(emptyMap()) }
    var selected by remember { mutableStateOf<MsgItem?>(null) }
    var confirmDelete by remember { mutableStateOf<MsgItem?>(null) }
    var forwarding by remember { mutableStateOf<MsgItem?>(null) }
    var viewer by remember { mutableStateOf<MsgItem?>(null) }
    var player by remember { mutableStateOf<MsgItem?>(null) }
    var once by remember { mutableStateOf<OnceSession?>(null) }
    var attach by remember { mutableStateOf(false) }
    var jumpTo by remember { mutableStateOf(startJump) }
    val soon = remember { SoonState() }
    val micGate = rememberMicGate()
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var gallery by remember { mutableStateOf(false) }
    var packFor by remember { mutableStateOf<String?>(null) }
    var toEdit by remember { mutableStateOf<List<GalleryItem>?>(null) }

    // ---- sticker panel: takes the keyboard's place at the same height, no jump ----
    // 0 = keyboard / closed, 1 = panel open, 2 = going back to the keyboard
    var stickerMode by remember { mutableIntStateOf(0) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val imeNet = with(density) {
        (WindowInsets.ime.getBottom(density) - WindowInsets.navigationBars.getBottom(density))
            .coerceAtLeast(0).toDp()
    }
    var kbH by remember { mutableStateOf(StickerPrefs.keyboardDp(ctx).dp) }
    LaunchedEffect(imeNet) {
        if (imeNet > 150.dp && imeNet >= kbH) kbH = imeNet
        if (stickerMode == 2 && imeNet >= kbH - 8.dp) stickerMode = 0
    }
    LaunchedEffect(stickerMode) {
        if (stickerMode == 1) StickerPrefs.setKeyboardDp(ctx, kbH.value)
        if (stickerMode == 2) {
            kotlinx.coroutines.delay(700)
            if (stickerMode == 2) stickerMode = 0
        }
    }
    val reveal by animateFloatAsState(
        if (stickerMode == 0) 0f else 1f,
        tween(240, easing = FastOutSlowInEasing),
        label = "stickerReveal"
    )
    // while the keyboard slides, the panel gives up exactly as much height as the keyboard takes
    val panelH = (kbH * reveal - imeNet).coerceAtLeast(0.dp)
    if (stickerMode != 0) BackHandler { stickerMode = 0 }

    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val isVideo = ctx.contentResolver.getType(uri)?.startsWith("video/") == true
            st.sendMedia(uri, if (isVideo) "video" else "image")
        }
    }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) st.sendMedia(uri, "file")
    }

    Ticker(20000L, "poll-" + conv.id) { st.load() }
    Ticker(20000L, "presence-" + conv.id) { if (!isGroup) st.refreshPresence() }
    OnRealtime { st.onEvent(it) }

    val lastId = st.items.lastOrNull()?.msg?.id
    LaunchedEffect(lastId) { st.markReadIfNeeded() }

    val systemCount = st.items.count { it.msg.kind == "system" }
    LaunchedEffect(conv.id, systemCount) {
        if (isGroup) {
            runIo({ Api.members(conv.id) }) { r -> r.onSuccess { l -> members = l.associateBy { it.id } } }
        }
    }

    val byId = remember(st.items) { st.items.associateBy { it.msg.id } }
    val rows = remember(st.items, st.pending) { buildRows(st.items + st.pending) }

    // Newest message is index 0 (reverseLayout), so the chat always opens at the bottom
    // with no jump, and stays pinned to the bottom when the keyboard opens.
    val rev = remember(rows) { rows.reversed() }

    var wasNear by remember { mutableStateOf(true) }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress to listState.firstVisibleItemIndex }
            .collect { (scrolling, idx) -> if (scrolling) wasNear = idx <= 1 }
    }

    val newest = rows.lastOrNull()
    val newestKey: Any? = if (newest is MsgItem) newest.msg.id else newest
    LaunchedEffect(newestKey) {
        if (newest != null && jumpTo == null) {
            val mineNew = newest is MsgItem && newest.msg.senderId == me.id
            if (wasNear || mineNew) listState.animateScrollToItem(0)
        }
    }

    LaunchedEffect(jumpTo, rows.size) {
        val id = jumpTo
        if (id != null && rows.isNotEmpty()) {
            val idx = rev.indexOfFirst { it is MsgItem && it.msg.id == id }
            if (idx >= 0) {
                listState.animateScrollToItem(idx, -(listState.layoutInfo.viewportSize.height / 3))
            } else {
                Toast.makeText(ctx, "That message is older. Scroll up to find it.", Toast.LENGTH_SHORT).show()
                listState.scrollToItem(0)
            }
            jumpTo = null
        }
    }

    // group header: how many members are online now (me included), asked every 30 seconds
    var onlineCount by remember { mutableStateOf<Int?>(null) }
    val memberIds = if (isGroup) members.keys.filter { it != me.id }.take(30) else emptyList()
    LaunchedEffect(memberIds) {
        while (isGroup && members.isNotEmpty()) {
            runIo({ memberIds.count { runCatching { Api.presence(it).first }.getOrDefault(false) } + 1 }) { r ->
                r.onSuccess { onlineCount = it }
            }
            kotlinx.coroutines.delay(30000L)
        }
    }

    val typing = st.typingAt > 0L
    val lastSeen = st.lastSeen
    val subtitle = when {
        typing -> "typing…"
        isGroup -> {
            val n = if (members.isNotEmpty()) members.size else conv.memberCount
            "$n Members" + (onlineCount?.let { ", $it Online" } ?: "")
        }
        st.online == true -> "Online"
        lastSeen != null -> seenText(lastSeen)
        else -> ""
    }

    // outer box: the long-press menu lies over the chat, which is blurred behind it (blur needs Android 12+)
    Box(Modifier.fillMaxSize()) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(if (selected != null) Modifier.blur(10.dp) else Modifier)
            .background(Ui.bg)
    ) {
        // the bar behind the phone's navigation buttons has the colour of the input bar
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
                .background(Ui.soft)
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // the header colour also fills the area behind the status bar, like the home screen
            Column(Modifier.background(Ui.soft).statusBarsPadding()) {
                ConversationHeader(
                    peer, conv.id, isGroup,
                    if (members.isNotEmpty()) members.size else conv.memberCount,
                    subtitle, typing, !isGroup && st.online == true, onBack, onInfo
                ) {
                    if (isGroup) soon.show("Group calls")
                    else micGate { CallManager.start(conv.id, peer?.id ?: "", peer?.displayName ?: "") }
                }
            }

            LazyColumn(
                state = listState,
                reverseLayout = true,
                contentPadding = PaddingValues(vertical = 8.dp), // each message row keeps its own 8.5dp side margin
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                // an empty chat (design "New Group Chat - use it")
                if (rev.isEmpty()) item {
                    Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Awfully quiet in here...", color = Ui.muted, fontSize = fs(12f))
                    }
                }
                itemsIndexed(rev, key = { _, it -> if (it is MsgItem) it.msg.id else it }) { index, row ->
                    if (row is String) {
                        DateChip(row)
                    } else if (row is MsgItem) {
                        val m = row.msg
                        if (m.kind == "system") {
                            DateChip(m.body ?: "")
                        } else if (inAlbum(row, rev.getOrNull(index - 1))) {
                            // an older photo of an album: the album is drawn once, at its newest photo
                            Spacer(Modifier.height(0.dp))
                        } else {
                            val mine = m.senderId == me.id
                            // photos sent together (same sender, within a minute) are one grid, oldest first
                            val album = albumMembers(rev, index)
                            val span = if (album.size >= 2) album.size else 1
                            // groups a run: same sender, within 5 minutes. rev is newest-first.
                            val pinnedBottom = sameRun(row, rev.getOrNull(index - 1))
                            val pinnedTop = sameRun(if (album.size >= 2) album.first() else row, rev.getOrNull(index + span))
                            val local = m.id.startsWith("local-")
                            val seen = mine && !isGroup && !local && st.peerRead.isNotEmpty() && m.id <= st.peerRead
                            val tick = if (!mine) "" else if (local) "…" else if (seen) "✓✓" else "✓"
                            val rid = row.replyTo
                            val reply = row.reply ?: rid?.let { id ->
                                byId[id]?.let { t -> ReplyInfo(id, t.msg.senderId, t.msg.body, t.msg.deleted, t.msg.kind) }
                            }
                            val replyName = if (reply?.senderId == me.id) "You"
                            else if (isGroup) (members[reply?.senderId]?.displayName ?: "Member")
                            else (peer?.displayName ?: "Unknown")
                            val senderName = if (isGroup && !mine && !pinnedTop) (members[m.senderId]?.displayName ?: "…") else null
                            Bubble(
                                cid = conv.id,
                                item = row,
                                mine = mine,
                                tick = tick,
                                senderName = senderName,
                                reply = reply,
                                replyName = replyName,
                                reactions = st.reacts[m.id] ?: emptyList(),
                                myId = me.id,
                                progress = st.progress[m.id],
                                onLongPress = { selected = row },
                                onReact = { e -> st.react(m.id, e) },
                                onQuote = { if (rid != null) jumpTo = rid },
                                onImage = { viewer = row },
                                onFile = { row.media?.let { Uploads.download(ctx, conv.id, m.id, it.name) } },
                                onVideo = { player = row },
                                onOnce = { st.openOnce(row) { once = it } },
                                pinnedTop = pinnedTop,
                                pinnedBottom = pinnedBottom,
                                showAvatar = !mine && !pinnedBottom,
                                avatarId = m.senderId,
                                avatarName = if (isGroup) (members[m.senderId]?.displayName ?: "?") else (peer?.displayName ?: "?"),
                                album = album,
                                albumProgress = st.progress,
                                onAlbumImage = { viewer = it },
                                onAlbumLong = { selected = it }
                            )
                        }
                    }
                }
            }

            st.problem?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            val ed = st.editing
            val rp = st.replyTo
            if (ed != null) {
                ComposerBanner("Editing message", ed.msg.body ?: "") { st.cancelEdit() }
            } else if (rp != null) {
                ComposerBanner(
                    "Reply to " + (if (rp.msg.senderId == me.id) "yourself" else (peer?.displayName ?: "message")),
                    msgPreview(rp.msg.kind, rp.msg.body)
                ) { st.replyTo = null }
            }

            Composer(
                st = st,
                voice = voice,
                panelOpen = stickerMode == 1,
                focus = focus,
                onSticker = {
                    if (stickerMode == 1) {
                        stickerMode = 2
                        focus.requestFocus()
                        keyboard?.show()
                    } else {
                        stickerMode = 1
                        keyboard?.hide()
                    }
                },
                onFieldTap = {
                    if (stickerMode == 1) {
                        stickerMode = 2
                        keyboard?.show()
                    }
                },
                onAttach = { attach = true }
            )

            if (panelH > 0.dp) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(panelH)
                        .clipToBounds(),
                    contentAlignment = Alignment.TopStart
                ) {
                    StickerPanel(Modifier.fillMaxWidth().requiredHeight(kbH)) { s -> st.sendSticker(s) }
                }
            }
        }

        SoonToast(soon, 80.dp)

        if (gallery) {
            MediaPicker(
                onClose = { gallery = false },
                onDenied = {
                    // No gallery permission: fall back to the system photo picker (needs none)
                    gallery = false
                    pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                },
                onEdit = { picked ->
                    gallery = false
                    toEdit = picked
                },
                onSend = { picked ->
                    gallery = false
                    scope.launch { quickExport(ctx, picked).forEach { st.sendEdited(it) } }
                }
            )
        }
        toEdit?.let { list ->
            MediaEditor(
                items = list,
                onClose = { toEdit = null },
                onSend = { out ->
                    toEdit = null
                    out.forEach { st.sendEdited(it) }
                }
            )
        }
    }

    selected?.let { x ->
        MessageSheet(
            item = x,
            mine = x.msg.senderId == me.id,
            myEmoji = st.reacts[x.msg.id]?.firstOrNull { it.first == me.id }?.second,
            onReact = { e ->
                selected = null
                st.react(x.msg.id, e)
            },
            onCopy = {
                clipboard.setText(AnnotatedString(x.msg.body ?: ""))
                Toast.makeText(ctx, "Copied", Toast.LENGTH_SHORT).show()
                selected = null
            },
            onReply = {
                selected = null
                st.startReply(x)
            },
            onForward = {
                selected = null
                forwarding = x
            },
            onEdit = {
                selected = null
                st.startEdit(x)
            },
            onDelete = {
                selected = null
                confirmDelete = x
            },
            onDismiss = { selected = null }
        )
    }
    }

    if (attach) {
        AttachSheet(
            onPhoto = {
                attach = false
                gallery = true
            },
            onFile = {
                attach = false
                pickFile.launch(arrayOf("*/*"))
            },
            onSoon = {
                attach = false
                soon.show(it)
            },
            onDismiss = { attach = false }
        )
    }

    packFor?.let { sid ->
        StickerPackSheet(sid, onClose = { packFor = null }, onChanged = { StickerCache.refresh(ctx) })
    }

    viewer?.let { v ->
        ImageViewer(conv.id, v, onClose = { viewer = null })
    }

    player?.let { v ->
        VideoPlayerDialog(conv.id, v, onClose = { player = null })
    }

    once?.let { s ->
        OnceViewer(conv.id, s, onClose = { once = null })
    }

    confirmDelete?.let { x ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            containerColor = glassDialogColor(),
            title = { Text("Delete message?") },
            text = { Text("This removes it for everyone in the chat.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = null
                    st.delete(x)
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } }
        )
    }

    forwarding?.let { x ->
        ForwardDialog(
            onPick = { c ->
                forwarding = null
                st.forward(x, c)
            },
            onDismiss = { forwarding = null }
        )
    }
}


// createdAt's type lives outside the files I was given, so this accepts a number
// (seconds or milliseconds) or a string (digits or ISO-8601). If it can't be read, nothing is grouped.
private val isoRe = Regex("""(\d{4})-(\d{2})-(\d{2})[T ](\d{2}):(\d{2}):(\d{2})(?:\.(\d+))?(Z|[+-]\d{2}:?\d{2})?""")

private fun parseIso(s: String): Long? {
    val g = isoRe.find(s)?.groupValues ?: return null
    val cal = java.util.GregorianCalendar(java.util.TimeZone.getTimeZone("UTC"))
    cal.clear()
    cal.set(g[1].toInt(), g[2].toInt() - 1, g[3].toInt(), g[4].toInt(), g[5].toInt(), g[6].toInt())
    var ms = cal.timeInMillis
    if (g[7].isNotEmpty()) ms += (("0." + g[7]).toDouble() * 1000).toLong()
    val tz = g[8]
    if (tz.isNotEmpty() && tz != "Z") {
        val sign = if (tz[0] == '-') -1 else 1
        val d = tz.substring(1).replace(":", "")
        ms -= sign * (d.substring(0, 2).toInt() * 60 + d.substring(2, 4).toInt()) * 60_000L
    }
    return ms
}

private fun msgMillis(item: MsgItem): Long? {
    val v: Any? = item.msg.createdAt
    fun norm(n: Long) = if (n < 100_000_000_000L) n * 1000 else n
    return when (v) {
        is Number -> norm(v.toLong())
        is String -> v.toLongOrNull()?.let { norm(it) } ?: parseIso(v)
        else -> null
    }
}

// a plain photo (no caption, reply, forward or view-once) can be part of an album
private fun albumPart(x: Any?): Boolean {
    if (x !is MsgItem) return false
    return !x.msg.deleted && x.msg.kind == "image" && x.media != null && x.ttl == 0 &&
        x.msg.body.isNullOrBlank() && x.replyTo == null && x.fwdFrom == null
}

// true when the older photo `a` and the newer photo `b` belong to the same album
private fun inAlbum(a: Any?, b: Any?): Boolean {
    if (!albumPart(a) || !albumPart(b)) return false
    val x = a as MsgItem
    val y = b as MsgItem
    if (x.msg.senderId != y.msg.senderId) return false
    val tx = msgMillis(x) ?: return false
    val ty = msgMillis(y) ?: return false
    return kotlin.math.abs(tx - ty) <= 60_000L
}

// the photos of the album whose newest photo is rev[index], oldest first; empty when it is a single photo
private fun albumMembers(rev: List<Any>, index: Int): List<MsgItem> {
    val head = rev[index] as? MsgItem ?: return emptyList()
    if (!albumPart(head)) return emptyList()
    val out = ArrayList<MsgItem>()
    out.add(head)
    var j = index + 1
    while (j < rev.size && inAlbum(rev[j], out.last())) {
        out.add(rev[j] as MsgItem)
        j++
    }
    return if (out.size >= 2) out.reversed() else emptyList()
}

private fun sameRun(a: Any?, b: Any?): Boolean {
    if (a !is MsgItem || b !is MsgItem) return false
    if (a.msg.kind == "system" || b.msg.kind == "system") return false
    if (a.msg.senderId != b.msg.senderId) return false
    val ta = msgMillis(a) ?: return false
    val tb = msgMillis(b) ?: return false
    return kotlin.math.abs(ta - tb) <= 5 * 60 * 1000L
}
