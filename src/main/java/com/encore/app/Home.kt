package com.encore.app

import android.app.Activity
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.delay

// the home screen is always dark, exactly like the design
internal val HomePalette = Palette(
    dark = true,
    bg = Color(0xFF060A0D), ink = Color.White, onInk = Color(0xFF111111),
    muted = Color(0xFF7A7A7B), line = Color(0xFF191D20), soft = Color(0xFF101318),
    mine = Color(0xFF101318), onMine = Color.White, theirs = Color(0xFF101318)
)
private val Red = Color(0xFFFF3742)
private val Blue = Color(0xFF005FFF)
private val Online = Color(0xFF20E070)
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
    val peers = chats.filter { it.type != "group" }.mapNotNull { it.peer?.id }.take(20)
    LaunchedEffect(peers) {
        while (true) {
            runIo({ peers.filter { runCatching { Api.presence(it).first }.getOrDefault(false) }.toSet() }) { r ->
                r.onSuccess { online = it }
            }
            delay(30000L)
        }
    }

    // light status/navigation icons while the dark home is visible
    val view = LocalView.current
    val themeDark = LocalPalette.current.dark
    val bars = WindowCompat.getInsetsController((view.context as Activity).window, view)
    SideEffect {
        bars.isAppearanceLightStatusBars = contactsOpen && !themeDark
        bars.isAppearanceLightNavigationBars = contactsOpen && !themeDark
    }
    DisposableEffect(themeDark) {
        onDispose {
            bars.isAppearanceLightStatusBars = !themeDark
            bars.isAppearanceLightNavigationBars = !themeDark
        }
    }

    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalPalette provides HomePalette) {
          ProvideTextStyle(LocalTextStyle.current.copy(fontFamily = appFont())) {
            Column(Modifier.fillMaxSize().background(Ui.bg)) {
                // header: my avatar (menu), title, compose button
                Column(Modifier.background(Ui.soft).statusBarsPadding()) {
                    Box(Modifier.fillMaxWidth().height(56.dp).padding(start = 8.dp, end = 9.2.dp)) {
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
                            "Stream Chat", fontSize = fs(16.5f), fontWeight = FontWeight.Bold,
                            color = Ui.ink,
                            modifier = Modifier.align(Alignment.TopCenter).paddingFromBaseline(top = 33.5.dp)
                        )
                        Box(
                            Modifier.align(Alignment.CenterEnd).size(37.7.dp).clip(CircleShape)
                                .background(Color.White).clickable { sheet = true },
                            contentAlignment = Alignment.Center
                        ) { MenuPathIcon(MenuEditPath, Blue) }
                    }
                    HorizontalDivider(thickness = 1.dp, color = Ui.line)
                }

                // 7 dp above, 9 dp below; the word "Search" has its baseline 22.5 dp below the top of the bar
                Row(
                    Modifier.padding(start = 8.dp, end = 8.dp, top = 7.dp, bottom = 9.dp)
                        .fillMaxWidth().height(36.dp).clip(CircleShape).background(Ui.soft)
                        .border(1.dp, SearchBorder, CircleShape)
                        .clickable { onSearch() }.padding(start = 8.dp)
                ) {
                    Box(Modifier.align(Alignment.CenterVertically)) { MenuPathIcon(MenuSearchPath, Color.White) }
                    Spacer(Modifier.width(15.5.dp))
                    Text(
                        "Search", color = Ui.muted, fontSize = fs(13.8f),
                        modifier = Modifier.paddingFromBaseline(top = 22.5.dp)
                    )
                }

                LazyColumn(Modifier.weight(1f)) {
                    if (loaded && shown.isEmpty()) item {
                        Text(
                            if (chats.isEmpty()) "No chats yet" else "No mentions",
                            color = Ui.muted, fontSize = fs(14f), modifier = Modifier.padding(20.dp)
                        )
                    }
                    items(shown, key = { it.id }) { c ->
                        val p = c.peer
                        val name = ContactsStore.nameFor(p?.id, p?.displayName ?: "Unknown")
                        val last = c.last
                        val mine = last != null && !last.deleted && last.kind != "system" && last.senderId == me.id
                        val text = when {
                            last == null -> "Say hello"
                            last.deleted -> "Message deleted"
                            last.kind == "system" -> last.preview ?: ""
                            else -> last.preview ?: kindLabel(last.kind)
                        }
                        // as in the design: unread or read by them = blue double tick, otherwise grey single
                        val blue = if (mine) c.id in readChats else c.unread > 0
                        ChatRow(
                            c, name, if (mine) "You: $text" else text, homeTime(last?.createdAt ?: c.updatedAt),
                            if (last == null) null else blue, p?.id in online, onStories
                        ) { onOpen(c) }
                    }
                }

                Column(Modifier.background(Ui.soft).navigationBarsPadding()) {
                    HorizontalDivider(thickness = 1.dp, color = Ui.line)
                    Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp)) {
                        HomeTab("Chats", chats.sumOf { it.unread }, tab == 0, Modifier.weight(1f), { tab = 0 }) { ChatIcon(it) }
                        HomeTab("Mentions", mentions.size, tab == 1, Modifier.weight(1f), { tab = 1 }) {
                            AtIcon(it)
                        }
                    }
                }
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
            SheetRow(Icons.Default.Star, "New Community", "Join the community around you") {
                sheet = false
                soon.show("Communities")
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


// A row is 64 dp plus a 1 dp divider. Every line is placed by its baseline, measured from the top
// of the row in the design: name 29.5, preview and time 44.7. Text starts 56 dp from the left edge.
@Composable
private fun ChatRow(
    c: Conv, name: String, preview: String, time: String, blueTick: Boolean?, online: Boolean,
    onStories: (List<StoryGroup>, Int, Int) -> Unit, onClick: () -> Unit
) {
    val id = c.peer?.id ?: c.id
    Column(Modifier.clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 8.dp)) {
            Box(Modifier.align(Alignment.CenterStart)) {
                if (Avatars.url(id) != null || StoryStore.of(id) != null) {
                    StoryAvatar(id, name, 40.dp, onOpenStory = onStories)
                } else {
                    PatternAvatar(patternsFor(id, c.type == "group", c.memberCount), 40.dp)
                }
                if (online) Box(
                    Modifier.align(Alignment.TopEnd).offset(x = (-1.1).dp).size(10.dp)
                        .background(Online, CircleShape)
                )
            }
            // name
            Row(Modifier.fillMaxWidth().padding(start = 48.dp, end = 34.dp)) {
                Text(
                    name, color = Ui.ink, fontSize = fs(14.5f), fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false).paddingFromBaseline(top = 29.5.dp)
                )
                Box(Modifier.padding(top = 17.dp)) { Badge(c.peer?.id, name = name) }
            }
            // preview, ticks and time
            Row(Modifier.fillMaxWidth().padding(start = 48.dp)) {
                val mention = Regex("^@\\w+:?").find(preview)?.value ?: ""
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(mention) }
                        append(preview.removePrefix(mention))
                    },
                    color = Ui.muted, fontSize = fs(12f), maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).paddingFromBaseline(top = 44.7.dp)
                )
                Spacer(Modifier.width(12.dp))
                if (blueTick != null) {
                    Box(Modifier.padding(top = 35.dp)) { Ticks(blueTick, if (blueTick) Blue else Ui.muted) }
                    Spacer(Modifier.width(1.5.dp))
                }
                Text(
                    time, color = Ui.muted, fontSize = fs(11.8f), maxLines = 1,
                    modifier = Modifier.paddingFromBaseline(top = 44.7.dp)
                )
            }
            if (c.unread > 0) {
                CountPill(c.unread, if (c.muted) Ui.muted else Red, Modifier.align(Alignment.TopEnd).padding(top = 15.dp))
            }
        }
        HorizontalDivider(thickness = 1.dp, color = Ui.line)
    }
}

// the red number badge: 15.5 dp high, a circle for one digit, a pill for more
@Composable
private fun CountPill(count: Int, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier.height(15.5.dp).defaultMinSize(minWidth = 15.5.dp)
            .background(color, CircleShape).padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            if (count > 99) "99+" else "$count", color = Color.White,
            fontSize = fs(10.4f), lineHeight = fs(13f), fontWeight = FontWeight.Bold
        )
    }
}

// The tab bar is 56 dp high with 8 dp at each side. The icon is centred 20.35 dp from the top,
// the label baseline is 47.2 dp from the top, the badge starts 11.3 dp right of the tab centre.
@Composable
private fun HomeTab(
    title: String, count: Int, selected: Boolean, modifier: Modifier,
    onClick: () -> Unit, icon: @Composable (Color) -> Unit
) {
    val color = if (selected) Color.White else Ui.muted
    Box(modifier.fillMaxHeight().clickable(onClick = onClick)) {
        Box(
            Modifier.align(Alignment.TopCenter).padding(top = 6.95.dp).size(26.8.dp),
            contentAlignment = Alignment.Center
        ) { icon(color) }
        if (count > 0) Row(Modifier.fillMaxWidth().padding(top = 8.5.dp)) {
            Spacer(Modifier.weight(1f))
            Box(Modifier.weight(1f)) { CountPill(count, Red, Modifier.padding(start = 11.3.dp)) }
        }
        Text(
            title, color = color, fontSize = fs(12f), fontWeight = FontWeight.Medium,
            modifier = Modifier.align(Alignment.TopCenter).paddingFromBaseline(top = 47.2.dp)
        )
    }
}
