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
    // Chat header (design): 58dp bar. Back arrow 8 x 14 at 16dp with the red unread count of the other chats on it,
    // name centred (bold, baseline 27.1dp from the top), "Seen ..." under it (baseline 44.5dp),
    // 40dp avatar 9dp from the right edge with the green dot on its top right corner.
    val flow = remember { Sync.convFlow() }
    val chats by flow.collectAsState(initial = emptyList<Conv>())
    val others = chats.filter { it.id != convId }.sumOf { it.unread }
    val id = peer?.id ?: convId
    val name = peer?.displayName ?: "Unknown"
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .background(Ui.soft)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onInfo() }
    ) {
        Row(
            modifier = Modifier.align(Alignment.TopCenter).padding(horizontal = 64.dp),
            verticalAlignment = Alignment.Top
        ) {
            Text(
                name,
                fontSize = fs(18f),
                fontWeight = FontWeight.Bold,
                color = Ui.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).paddingFromBaseline(top = 27.1.dp)
            )
            Box(Modifier.padding(start = 4.dp, top = 10.dp)) { Badge(peer?.id, name = peer?.displayName) }
        }
        if (subtitle.isNotEmpty()) {
            Text(
                subtitle,
                fontSize = fs(14f),
                color = if (typing) Ui.ink else Ui.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 64.dp)
                    .paddingFromBaseline(top = 44.5.dp)
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(60.dp, 58.dp)
                .tap(onClick = onBack)
        ) {
            Box(Modifier.offset(x = 12.5.dp, y = 21.5.dp)) { BackChevron(Ui.ink) }
            if (others > 0) {
                Box(
                    modifier = Modifier
                        .offset(x = 26.dp, y = 8.1.dp)
                        .height(16.3.dp)
                        .widthIn(min = 18.4.dp)
                        .background(ChatRed, CircleShape)
                        .padding(horizontal = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (others > 99) "99+" else others.toString(),
                        fontSize = fs(11.5f),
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
                .padding(end = 9.dp)
                .size(40.dp)
                .tap(onLongClick = onCall, onClick = onInfo)
        ) {
            ChatAvatar(id, name, 40.dp, isGroup, members)
            if (online) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-0.5).dp, y = (-0.9).dp)
                        .size(9.8.dp)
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
    // Input bar (design): 58dp tall under a 1dp line. Paper clip centred at 21dp, bolt at 54dp,
    // field from 73.8dp, 44dp tall with a 1dp border and fully round, send button 21dp round at 354dp.
    Column(Modifier.fillMaxWidth().background(Ui.soft)) {
        HorizontalDivider(color = Ui.line)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 1.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Box(
                modifier = Modifier.size(42.dp, 44.dp).tap(onClick = onAttach),
                contentAlignment = Alignment.Center
            ) { ClipIcon(Ui.muted) }
            // the bolt opens the sticker panel; while it is open it turns into a keyboard button
            Box(
                modifier = Modifier.size(24.dp, 44.dp).tap(onClick = onSticker),
                contentAlignment = Alignment.Center
            ) {
                Crossfade(panelOpen, animationSpec = tween(150), label = "stk") { open ->
                    if (open) KeyboardGlyph(Ui.muted) else BoltIcon(Ui.muted)
                }
            }
            Spacer(Modifier.width(7.8.dp))
            BasicTextField(
                value = st.text,
                onValueChange = { st.onTextChange(it) },
                textStyle = androidx.compose.ui.text.TextStyle(
                    fontSize = fs(16f),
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
                            .heightIn(min = 44.dp)
                            .border(1.dp, ChatBorder, RoundedCornerShape(22.dp))
                            .padding(start = 17.4.dp, end = 16.dp, top = 11.dp, bottom = 11.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (st.text.isEmpty()) {
                            Text("Send a message", color = Ui.muted, fontSize = fs(16f), fontWeight = FontWeight.Medium)
                        }
                        inner()
                    }
                }
            )
            // send: grey with a right arrow while empty, blue with an up arrow once there is text;
            // holding it while empty records a voice message
            Box(
                modifier = Modifier
                    .size(40.dp, 44.dp)
                    .tap(
                        onLongClick = { if (!has) voice.onMicClick() },
                        onClick = { if (has) st.send() }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(21.1.dp)
                        .background(if (has) ChatBlue else Ui.muted, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (has) ArrowUpIcon(Color.White) else ArrowRightIcon(Color(0xFF0F1217))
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
        MaterialTheme(colorScheme = chatColorScheme(themeDark)) {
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

    val typing = st.typingAt > 0L
    val lastSeen = st.lastSeen
    val subtitle = when {
        typing -> "typing…"
        isGroup -> (if (members.isNotEmpty()) members.size else conv.memberCount).toString() + " members"
        st.online == true -> "Online"
        lastSeen != null -> seenText(lastSeen)
        else -> ""
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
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
            HorizontalDivider(color = Ui.line)

            LazyColumn(
                state = listState,
                reverseLayout = true,
                contentPadding = PaddingValues(vertical = 8.dp), // each message row keeps its own 8.5dp side margin
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                itemsIndexed(rev, key = { _, it -> if (it is MsgItem) it.msg.id else it }) { index, row ->
                    if (row is String) {
                        DateChip(row)
                    } else if (row is MsgItem) {
                        val m = row.msg
                        if (m.kind == "system") {
                            DateChip(m.body ?: "")
                        } else {
                            val mine = m.senderId == me.id
                            // groups a run: same sender, within 5 minutes. rev is newest-first.
                            val pinnedBottom = sameRun(row, rev.getOrNull(index - 1))
                            val pinnedTop = sameRun(row, rev.getOrNull(index + 1))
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
                                avatarName = if (isGroup) (members[m.senderId]?.displayName ?: "?") else (peer?.displayName ?: "?")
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

private fun sameRun(a: Any?, b: Any?): Boolean {
    if (a !is MsgItem || b !is MsgItem) return false
    if (a.msg.kind == "system" || b.msg.kind == "system") return false
    if (a.msg.senderId != b.msg.senderId) return false
    val ta = msgMillis(a) ?: return false
    val tb = msgMillis(b) ?: return false
    return kotlin.math.abs(ta - tb) <= 5 * 60 * 1000L
}
