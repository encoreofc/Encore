package com.encore.app

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.delay

// chat list colours, straight from the design; the screen follows the app theme
private val ListDark = Palette(
    dark = true,
    bg = Color(0xFF070A0D), ink = Color.White, onInk = Color(0xFF000000),
    muted = Color(0xFF7A7A7A), line = Color.White.copy(alpha = 0.08f), soft = Color(0xFF101418),
    mine = Color(0xFF101418), onMine = Color.White, theirs = Color(0xFF101418),
    border = Color(0xFF1C1E22), replyCard = Color(0xFF13151B)
)
private val ListLight = Palette(
    dark = false,
    bg = Color(0xFFFCFCFC), ink = Color.Black, onInk = Color.White,
    muted = Color(0xFF7A7A7A), line = Color.Black.copy(alpha = 0.08f), soft = Color.White,
    mine = Color.White, onMine = Color.Black, theirs = Color.White,
    border = Color(0xFFECEBEB), replyCard = Color(0xFFF2F2F2)
)

// the new group screen is always dark
internal val HomePalette = Palette(
    dark = true,
    bg = Color(0xFF060A0D), ink = Color.White, onInk = Color(0xFF111111),
    muted = Color(0xFF7A7A7B), line = Color(0xFF191D20), soft = Color(0xFF101318),
    mine = Color(0xFF101318), onMine = Color.White, theirs = Color(0xFF101318)
)
internal val SearchBorder = Color(0xFF1D1E22)

// text size is fixed in dp, so the phone font size setting does not change it
@Composable
internal fun fs(v: Float) = with(LocalDensity.current) { v.dp.toSp() }

internal fun homeTime(ms: Long): String {
    val day = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US)
    val now = System.currentTimeMillis()
    val pattern = when {
        day.format(java.util.Date(ms)) == day.format(java.util.Date(now)) -> "h:mm a"
        day.format(java.util.Date(ms)) == day.format(java.util.Date(now - 24L * 60 * 60 * 1000)) -> "'Yesterday'"
        now - ms < 6L * 24 * 60 * 60 * 1000 -> "EEEE"
        else -> "MM/dd/yy"
    }
    return java.text.SimpleDateFormat(pattern, java.util.Locale.US).format(java.util.Date(ms))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatListScreen(
    me: User,
    onOpen: (Conv) -> Unit,
    onLogout: () -> Unit,
    onProfile: () -> Unit,
    onNewGroup: () -> Unit,
    onNewChannel: () -> Unit,
    onFindChannels: () -> Unit,
    onSearch: () -> Unit,
    onBots: () -> Unit,
    onSettings: () -> Unit,
    onStories: (List<StoryGroup>, Int, Int) -> Unit,
    onAddStory: () -> Unit
) {
    // the chat list comes from the local database (kept up to date by Sync), so it shows instantly and works offline
    var tab by remember { mutableStateOf(0) } // 0 Chats, 1 Mentions
    val chatsFlow = remember { Sync.convFlow() }
    val chatsState by chatsFlow.collectAsState(initial = null as List<Conv>?)
    val chats: List<Conv> = chatsState ?: emptyList()
    val loaded = chatsState != null
    val mentions = chats.filter { it.unread > 0 && it.last?.preview?.contains("@${me.username}", true) == true }
    val shown = if (tab == 1) mentions else chats
    var sheet by remember { mutableStateOf(false) }
    var startDialog by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val soon = remember { SoonState() }
    // contacts: the full list opens over the chat list, "New Contact" opens the add sheet
    var contactsOpen by remember { mutableStateOf(false) }
    var addContact by remember { mutableStateOf(false) }
    val appCtx = LocalContext.current.applicationContext

    // a contact opens its chat; with no chat yet, the server makes sure it exists and then it opens
    fun openContact(id: String) {
        contactsOpen = false
        val conv = chats.firstOrNull { it.peer?.id == id }
        if (conv != null) {
            onOpen(conv)
        } else {
            runIo({
                val cid = ContactsApi.chatId(id)
                Api.conversations().firstOrNull { it.id == cid }
            }) { r ->
                r.onSuccess { found -> if (found != null) onOpen(found) }
                    .onFailure {
                        android.widget.Toast.makeText(appCtx, it.message ?: "Couldn't open the chat", android.widget.Toast.LENGTH_SHORT).show()
                    }
            }
        }
    }

    fun refresh() {
        Sync.kick()
    }

    // keeps the old behaviour: an expired login sends the user back to the login screen
    fun checkAuth() {
        runIo({ Api.conversations() }) { r ->
            r.onFailure {
                if ((it as? ApiException)?.code == "unauthorized") onLogout()
            }
        }
    }

    // story rings: who has stories right now
    LaunchedEffect(Unit) { StoryStore.refresh() }
    Ticker(60000L, "story-store") { StoryStore.refresh() }

    // contacts: what was saved on the phone shows at once, then the server list replaces it
    LaunchedEffect(me.id) {
        ContactsStore.attach(appCtx)
        ContactsStore.refresh()
    }

    Ticker(30000L, me.id) {
        refresh()
        checkAuth()
        ContactsStore.refresh()
    }

    OnRealtime { e ->
        when (e.optString("type")) {
            "message", "read", "hello" -> refresh()
            // the contact list changed on another device of yours
            "contacts" -> ContactsStore.refresh()
            "badge" -> BadgeStore.apply(e)
            else -> {}
        }
    }

    val readFlow = remember { Db.dao(appCtx).observeReadChats() }
    val readChats by readFlow.collectAsState(initial = emptyList())

    // green dot: ask presence for the newest 20 direct chats every 30 seconds
    var online by remember { mutableStateOf(emptySet<String>()) }
    val peers = chats.filter { it.type == "dm" }.mapNotNull { it.peer?.id }.take(20)
    LaunchedEffect(peers) {
        while (true) {
            runIo({ peers.filter { runCatching { Api.presence(it).first }.getOrDefault(false) }.toSet() }) { r ->
                r.onSuccess { online = it }
            }
            delay(30000L)
        }
    }

    // status/navigation icons match the theme
    val view = LocalView.current
    val themeDark = LocalPalette.current.dark
    val bars = WindowCompat.getInsetsController((view.context as Activity).window, view)
    SideEffect {
        bars.isAppearanceLightStatusBars = !themeDark
        bars.isAppearanceLightNavigationBars = !themeDark
    }

    // one row can be swiped open at a time; "more" opens the actions sheet
    var swiped by remember { mutableStateOf<String?>(null) }
    var actionsFor by remember { mutableStateOf<String?>(null) }
    val empty = tab == 0 && loaded && chats.isEmpty()
    fun nameOf(c: Conv) = ContactsStore.nameFor(c.peer?.id, c.peer?.displayName ?: "Unknown")
    BackHandler(enabled = actionsFor != null || swiped != null) {
        actionsFor = null
        swiped = null
    }

    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalPalette provides if (themeDark) ListDark else ListLight) {
          ProvideTextStyle(LocalTextStyle.current.copy(fontFamily = appFont())) {
            Column(Modifier.fillMaxSize().background(Ui.bg)) {
                // header: my avatar (menu), title, compose button
                Column(Modifier.background(Ui.soft).statusBarsPadding()) {
                    Box(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp)) {
                        Box(Modifier.align(Alignment.CenterStart)) {
                            Box(Modifier.size(40.dp).clip(CircleShape).clickable { menu = true }) {
                                if (Avatars.url(me.id) != null) Avatar(me.id, me.displayName.ifBlank { me.username }, 40.dp)
                                else PatternAvatar(listOf(Pattern.Shippo), 40.dp)
                            }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                @Composable
                                fun item(title: String, action: () -> Unit) = DropdownMenuItem(
                                    text = { Text(title, fontSize = fs(16f)) },
                                    onClick = { menu = false; action() }
                                )
                                item("Profile", onProfile)
                                item("Add story", onAddStory)
                                if (StoryStore.mine() != null) item("My story") {
                                    val i = StoryStore.groups.indexOf(StoryStore.mine())
                                    if (i >= 0) onStories(StoryStore.groups, i, -1)
                                }
                                item("Contacts") { contactsOpen = true }
                                item("Settings", onSettings)
                                item("Log out", onLogout)
                            }
                        }
                        // the baseline sits 33.5 dp below the top of the header, as in the design
                        Text(
                            "Stream Chat", fontSize = fs(16f), fontWeight = FontWeight.Bold,
                            color = Ui.ink,
                            modifier = Modifier.align(Alignment.TopCenter).paddingFromBaseline(top = 33.5.dp)
                        )
                        Box(
                            Modifier.align(Alignment.CenterEnd).size(40.dp).shadow(2.dp, CircleShape)
                                .background(Color.White).border(1.dp, LocalPalette.current.border, CircleShape)
                                .clickable { sheet = true },
                            contentAlignment = Alignment.Center
                        ) { MenuPathIcon(MenuEditPath, ListBlue) }
                    }
                    HorizontalDivider(thickness = 1.dp, color = Ui.line)
                }

                if (empty) {
                    EmptyChats(Modifier.weight(1f)) { startDialog = true }
                } else {
                    // the search bar belongs to the Chats tab only
                    if (tab == 0) Row(
                        Modifier.padding(start = 8.dp, end = 8.dp, top = 7.dp, bottom = 9.dp)
                            .fillMaxWidth().height(36.dp).clip(CircleShape).background(Ui.soft)
                            .border(1.dp, LocalPalette.current.border, CircleShape)
                            .clickable { onSearch() }.padding(start = 8.dp)
                    ) {
                        Box(Modifier.align(Alignment.CenterVertically)) { MenuPathIcon(MenuSearchPath, Ui.ink) }
                        Spacer(Modifier.width(17.dp))
                        Text(
                            "Search", color = Ui.muted, fontSize = fs(14f), fontWeight = FontWeight.Medium,
                            modifier = Modifier.paddingFromBaseline(top = 22.5.dp)
                        )
                    }

                    LazyColumn(Modifier.weight(1f)) {
                        if (loaded && shown.isEmpty()) item {
                            Text("No mentions", color = Ui.muted, fontSize = fs(14f), modifier = Modifier.padding(20.dp))
                        }
                        items(shown, key = { it.id }) { c ->
                            val p = c.peer
                            val name = nameOf(c)
                            val last = c.last
                            val mine = last != null && !last.deleted && last.kind != "system" && last.senderId == me.id
                            val text = when {
                                last == null -> "Say hello"
                                last.deleted -> "Message deleted"
                                last.kind == "system" -> last.preview ?: ""
                                else -> last.preview ?: kindLabel(last.kind)
                            }
                            val time = homeTime(last?.createdAt ?: c.updatedAt)
                            if (tab == 1) {
                                // a mention in a group reads "Sender in Group"
                                val sender = if (c.type == "group") ContactsStore.nameFor(last?.senderId, "") else ""
                                val title = buildAnnotatedString {
                                    if (sender.isNotEmpty()) {
                                        append(sender)
                                        withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append(" in ") }
                                    }
                                    append(name)
                                }
                                ChatRow(c, title, name, text, time, null, p?.id in online, false, onStories) { onOpen(c) }
                            } else if (c.type == "channel") {
                                ChatRow(c, AnnotatedString(name), name, text, time, null, false, true, onStories) { swiped = null; onOpen(c) }
                            } else {
                                // as in the design: unread or read by them = blue double tick, otherwise grey single
                                val blue = if (mine) c.id in readChats else c.unread > 0
                                SwipeRow(
                                    open = swiped == c.id,
                                    onOpenChange = { open ->
                                        if (open) { swiped = c.id } else if (swiped == c.id) { swiped = null }
                                    },
                                    onMore = { swiped = null; actionsFor = c.id },
                                    onDelete = { swiped = null; soon.show("Delete chat") }
                                ) {
                                    ChatRow(
                                        c, AnnotatedString(name), name, if (mine) "You: $text" else text, time,
                                        if (last == null) null else blue, p?.id in online, true, onStories
                                    ) { if (swiped != null) { swiped = null } else { onOpen(c) } }
                                }
                            }
                        }
                    }
                }

                Column(Modifier.background(Ui.soft).navigationBarsPadding()) {
                    HorizontalDivider(thickness = 1.dp, color = Ui.line)
                    Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp)) {
                        HomeTab("Chats", chats.sumOf { it.unread }, tab == 0, Modifier.weight(1f), { tab = 0 }, HomeChatPath)
                        HomeTab("Mentions", mentions.size, tab == 1, Modifier.weight(1f), { swiped = null; tab = 1 }, HomeMentionPath)
                    }
                }
            }
            chats.firstOrNull { it.id == actionsFor }?.let { c ->
                ChatActionsSheet(
                    me, c, nameOf(c), c.peer?.id in online,
                    onDismiss = { actionsFor = null },
                    onDelete = { actionsFor = null; soon.show("Delete chat") },
                    onLeft = { actionsFor = null; refresh() }
                )
            }
          }
        }

        SoonToast(soon, 70.dp)

        if (contactsOpen) {
            ContactsScreen(
                onBack = { contactsOpen = false },
                onOpen = { openContact(it.id) },
                onAdd = { addContact = true }
            )
        }
    }

    if (sheet) {
        ModalBottomSheet(onDismissRequest = { sheet = false }, containerColor = glassSheetColor()) {
            SheetRow(Icons.Default.Email, "New Chat", "Send a message to your contact") {
                sheet = false
                startDialog = true
            }
            SheetRow(Icons.Default.Face, "New Group", "Chat with several people at once") {
                sheet = false
                onNewGroup()
            }
            SheetRow(Icons.Default.Build, "Bots", "Find bots and make stickers") {
                sheet = false
                onBots()
            }
            SheetRow(Icons.Default.AccountCircle, "New Contact", "Add a contact to be able to send messages") {
                sheet = false
                addContact = true
            }
            SheetRow(Icons.Default.Star, "New Channel", "Share posts with people who follow you") {
                sheet = false
                onNewChannel()
            }
            SheetRow(Icons.Default.Search, "Find Channels", "Follow a public channel") {
                sheet = false
                onFindChannels()
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { sheet = false },
                colors = ButtonDefaults.buttonColors(containerColor = Ui.soft, contentColor = Ui.ink),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) { Text("Cancel") }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (addContact) {
        AddContactSheet(onDismiss = { addContact = false })
    }

    if (startDialog) {
        StartChatDialog(
            onDismiss = { startDialog = false },
            onStarted = {
                startDialog = false
                onOpen(it)
            }
        )
    }
}


// A row is 64 dp plus a 1 dp divider. Text is placed by its baseline, measured from the top
// of the row in the design: name 29.5, preview and time 44.7. Text starts 56 dp from the left edge.
@Composable
private fun ChatRow(
    c: Conv, title: AnnotatedString, name: String, preview: String, time: String, blueTick: Boolean?,
    online: Boolean, showUnread: Boolean,
    onStories: (List<StoryGroup>, Int, Int) -> Unit, onClick: () -> Unit
) {
    val id = c.peer?.id ?: c.id
    // the row needs its own background so the swipe buttons stay hidden behind it
    Column(Modifier.background(Ui.bg).clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 8.dp)) {
            Box(Modifier.align(Alignment.CenterStart)) {
                if (Avatars.url(id) != null || StoryStore.of(id) != null) {
                    StoryAvatar(id, name, 40.dp, onOpenStory = onStories)
                } else {
                    PatternAvatar(patternsFor(id, c.type == "group", c.memberCount), 40.dp)
                }
                // 10 dp green dot with a 2 dp ring of the row colour around it
                if (online) Box(
                    Modifier.align(Alignment.TopStart).offset(x = 27.dp, y = (-2).dp).size(14.dp)
                        .background(Ui.bg, CircleShape).padding(2.dp).background(ListOnline, CircleShape)
                )
            }
            // name
            Row(Modifier.fillMaxWidth().padding(start = 48.dp, end = 34.dp)) {
                Text(
                    title, color = Ui.ink, fontSize = fs(14f), fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false).paddingFromBaseline(top = 29.5.dp)
                )
                Box(Modifier.padding(start = 4.dp, top = 17.dp)) { Badge(c.peer?.id, name = name) }
            }
            // preview, ticks and time
            Row(Modifier.fillMaxWidth().padding(start = 48.dp)) {
                val mention = Regex("^@\\w+:?").find(preview)?.value ?: ""
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                            append(mention)
                        }
                        append(preview.removePrefix(mention))
                    },
                    color = Ui.muted, fontSize = fs(12f), maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).paddingFromBaseline(top = 44.7.dp)
                )
                Spacer(Modifier.width(3.dp))
                if (blueTick != null) Box(Modifier.padding(top = 33.dp)) {
                    DesignIcon(
                        if (blueTick) HomeCheckAllPath else HomeCheckPath,
                        if (blueTick) ListBlue else Ui.muted, 16.dp
                    )
                }
                Text(
                    time, color = Ui.muted, fontSize = fs(12f), maxLines = 1,
                    modifier = Modifier.paddingFromBaseline(top = 44.7.dp)
                )
            }
            if (showUnread && c.unread > 0) {
                CountPill(c.unread, if (c.muted) Ui.muted else ListRed, Modifier.align(Alignment.TopEnd).padding(top = 15.dp))
            }
        }
        HorizontalDivider(thickness = 1.dp, color = Ui.line)
    }
}

// the red number badge: 16 dp high, a circle for one digit, a pill for more
@Composable
private fun CountPill(count: Int, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier.height(16.dp).defaultMinSize(minWidth = 16.dp)
            .background(color, CircleShape).padding(horizontal = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            if (count > 99) "99+" else "$count", color = Color.White,
            fontSize = fs(11f), lineHeight = fs(13f), fontWeight = FontWeight.Bold
        )
    }
}

// The tab bar is 56 dp high with 8 dp at each side. The 24 dp icon starts 8 dp from the top,
// the label baseline is 47.2 dp from the top, the badge starts 11 dp right of the tab centre.
@Composable
private fun HomeTab(
    title: String, count: Int, selected: Boolean, modifier: Modifier,
    onClick: () -> Unit, icon: List<MenuPart>
) {
    val color = if (selected) Ui.ink else Ui.muted
    Box(modifier.fillMaxHeight().clickable(onClick = onClick)) {
        Box(Modifier.align(Alignment.TopCenter).padding(top = 8.dp)) { DesignIcon(icon, color) }
        if (count > 0) Row(Modifier.fillMaxWidth().padding(top = 9.dp)) {
            Spacer(Modifier.weight(1f))
            Box(Modifier.weight(1f)) { CountPill(count, ListRed, Modifier.padding(start = 11.dp)) }
        }
        Text(
            title, color = color, fontSize = fs(12f), fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.TopCenter).paddingFromBaseline(top = 47.2.dp)
        )
    }
}
