package com.encore.app

import android.app.Activity
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.delay

internal fun searchPeople(q: String): List<Peer> {
    val arr = Api.call("GET", "/v1/users/search?q=" + Uri.encode(q)).getJSONArray("users")
    return List(arr.length()) {
        val o = arr.getJSONObject(it)
        val key = if (o.isNull("avatar_key")) null else o.getString("avatar_key")
        Avatars.put(o.getString("id"), "u", key)
        Peer(
            o.getString("id"),
            o.getString("username"),
            o.optString("display_name", o.getString("username")),
            null,
            key
        )
    }
}

// one line of the result list
private class Hit(
    val key: String, val id: String, val name: String, val text: String, val time: Long?,
    val group: Boolean, val members: Int, val open: () -> Unit
)

// Search screen (design "Search", 360 x 640): the home header, the search bar, "N Results", then 64dp rows.
// Dark like the home screen it is opened from.
@Composable
fun SearchScreen(me: User, onBack: () -> Unit, onOpen: (Conv, String?) -> Unit) {
    val ctx = LocalContext.current.applicationContext
    var q by remember { mutableStateOf("") }
    val chatsFlow = remember { Sync.convFlow() }
    val chatsState by chatsFlow.collectAsState(initial = null as List<Conv>?)
    val chats: List<Conv> = chatsState ?: emptyList()
    var messages by remember { mutableStateOf<List<MessageEntity>>(emptyList()) }
    var people by remember { mutableStateOf<List<Peer>>(emptyList()) }
    var online by remember { mutableStateOf(emptySet<String>()) }
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    var startDialog by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val needle = q.trim().lowercase()

    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    LaunchedEffect(needle) {
        problem = null
        if (needle.length < 2) {
            messages = emptyList()
            people = emptyList()
            busy = false
            return@LaunchedEffect
        }
        busy = true
        delay(300L)
        messages = Db.dao(ctx).searchText(needle)
        runIo({ searchPeople(needle) }) { r ->
            if (q.trim().lowercase() == needle) {
                busy = false
                r.onSuccess { people = it }.onFailure { problem = it.message }
            }
        }
    }

    val hits = buildList {
        if (needle.isNotEmpty()) {
            fun nameOf(c: Conv) = ContactsStore.nameFor(c.peer?.id, c.peer?.displayName ?: "Unknown")
            fun hit(key: String, c: Conv, text: String, time: Long, jump: String?) = Hit(
                key, c.peer?.id ?: c.id, nameOf(c), text, time, c.type == "group", c.memberCount
            ) { onOpen(c, jump) }
            val named = chats.filter {
                nameOf(it).lowercase().contains(needle) || it.peer?.username?.lowercase()?.contains(needle) == true
            }
            named.forEach { c ->
                val last = c.last
                val text = when {
                    last == null -> "Say hello"
                    last.deleted -> "Message deleted"
                    else -> last.preview ?: kindLabel(last.kind)
                }
                add(hit("c" + c.id, c, text, last?.createdAt ?: c.updatedAt, null))
            }
            val byId = chats.associateBy { it.id }
            messages.forEach { m ->
                val c = byId[m.conversationId] ?: return@forEach
                val file = m.mediaName
                val text = if (m.kind == "file" && file != null) "File: $file" else m.body ?: kindLabel(m.kind)
                add(hit("m" + m.id, c, text, m.createdAt, m.id))
            }
            val known = named.mapNotNull { it.peer?.id }.toSet()
            people.filter { it.id != me.id && it.id !in known }.forEach { p ->
                add(Hit("p" + p.id, p.id, p.displayName, "@" + p.username, null, false, 0) {
                    runIo({ Api.startDm(p.username) }) { r ->
                        r.onSuccess { onOpen(it, null) }.onFailure { problem = it.message }
                    }
                })
            }
        }
    }

    // green dots for the people in the results
    val peers = hits.filter { !it.group }.map { it.id }.distinct().take(20)
    LaunchedEffect(peers) {
        if (peers.isNotEmpty()) {
            runIo({ peers.filter { runCatching { Api.presence(it).first }.getOrDefault(false) }.toSet() }) { r ->
                r.onSuccess { online = it }
            }
        }
    }

    // light status / navigation icons over the dark screen
    val view = LocalView.current
    val themeDark = LocalPalette.current.dark
    val bars = WindowCompat.getInsetsController((view.context as Activity).window, view)
    SideEffect {
        bars.isAppearanceLightStatusBars = false
        bars.isAppearanceLightNavigationBars = false
    }
    DisposableEffect(themeDark) {
        onDispose {
            bars.isAppearanceLightStatusBars = !themeDark
            bars.isAppearanceLightNavigationBars = !themeDark
        }
    }

    CompositionLocalProvider(LocalPalette provides HomePalette) {
        ProvideTextStyle(LocalTextStyle.current.copy(fontFamily = appFont())) {
            Column(Modifier.fillMaxSize().background(Ui.bg).navigationBarsPadding().imePadding()) {
                // header: my avatar (back to the chats), title, compose button
                Column(Modifier.background(Ui.soft).statusBarsPadding()) {
                    Box(Modifier.fillMaxWidth().height(56.dp).padding(start = 8.dp, end = 9.2.dp)) {
                        Box(Modifier.align(Alignment.CenterStart).size(40.dp).clip(CircleShape).clickable { onBack() }) {
                            if (Avatars.url(me.id) != null) Avatar(me.id, me.displayName.ifBlank { me.username }, 40.dp)
                            else PatternAvatar(listOf(Pattern.Shippo), 40.dp)
                        }
                        Text(
                            "Stream Chat", fontSize = fs(16.5f), fontWeight = FontWeight.Bold, color = Ui.ink,
                            modifier = Modifier.align(Alignment.TopCenter).paddingFromBaseline(top = 33.5.dp)
                        )
                        Box(
                            Modifier.align(Alignment.CenterEnd).size(37.7.dp).shadow(4.dp, CircleShape)
                                .background(Color.White, CircleShape).clickable { startDialog = true },
                            contentAlignment = Alignment.Center
                        ) { MenuPathIcon(MenuEditPath, ChatBlue) }
                    }
                    HorizontalDivider(thickness = 1.dp, color = Ui.line)
                }

                // search bar 36dp: icon at 8, text at 48, clear button 8 from the right
                Row(
                    Modifier.padding(8.dp).fillMaxWidth().height(36.dp).background(Ui.soft, CircleShape)
                        .border(1.dp, SearchBorder, CircleShape).padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MenuPathIcon(MenuSearchPath, Ui.ink)
                    Spacer(Modifier.width(16.dp))
                    BasicTextField(
                        value = q,
                        onValueChange = { q = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = Ui.ink, fontSize = fs(14f), fontWeight = FontWeight.Medium, fontFamily = appFont()
                        ),
                        cursorBrush = SolidColor(Ui.ink),
                        modifier = Modifier.weight(1f).focusRequester(focus),
                        decorationBox = { field ->
                            if (q.isEmpty()) Text("Search", color = Ui.muted, fontSize = fs(14f))
                            field()
                        }
                    )
                    // clears the text; with nothing typed it closes the search
                    Box(Modifier.size(24.dp).clip(CircleShape).clickable { if (q.isEmpty()) onBack() else q = "" }) {
                        MenuPathIcon(MenuClearPath, Ui.muted)
                    }
                }

                if (needle.isNotEmpty()) {
                    Box(
                        Modifier.fillMaxWidth().height(24.dp)
                            .background(Brush.verticalGradient(listOf(Color(0xFF0A0C0F), Color(0xFF070A0D))))
                            .padding(start = 8.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            if (busy && hits.isEmpty()) "Searching…"
                            else hits.size.toString() + if (hits.size == 1) " Result" else " Results",
                            color = Ui.muted, fontSize = fs(12f), fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                problem?.let {
                    Text(it, color = ChatRed, fontSize = fs(12f), modifier = Modifier.padding(8.dp))
                }

                LazyColumn(Modifier.weight(1f)) {
                    items(hits, key = { it.key }) { h -> HitRow(h, h.id in online) }
                }
            }
        }
    }

    if (startDialog) {
        StartChatDialog(
            onDismiss = { startDialog = false },
            onStarted = {
                startDialog = false
                onOpen(it, null)
            }
        )
    }
}

// same geometry as a chat row of the home screen: 64dp + 1dp line, name baseline 29.5, second line 44.7
@Composable
private fun HitRow(h: Hit, online: Boolean) {
    Column(Modifier.clickable(onClick = h.open)) {
        Box(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 8.dp)) {
            Box(Modifier.align(Alignment.CenterStart)) {
                if (Avatars.url(h.id) != null) Avatar(h.id, h.name, 40.dp)
                else PatternAvatar(patternsFor(h.id, h.group, h.members), 40.dp)
                if (online) Box(
                    Modifier.align(Alignment.TopEnd).offset(x = (-1.1).dp).size(10.dp)
                        .background(ChatOnline, CircleShape)
                )
            }
            Text(
                h.name, color = Ui.ink, fontSize = fs(14.5f), fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 48.dp).paddingFromBaseline(top = 29.5.dp)
            )
            Row(Modifier.fillMaxWidth().padding(start = 48.dp)) {
                val mention = Regex("^@\\w+:?").find(h.text)?.value ?: ""
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(mention) }
                        append(h.text.removePrefix(mention).replace('\n', ' '))
                    },
                    color = Ui.muted, fontSize = fs(12f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).paddingFromBaseline(top = 44.7.dp)
                )
                h.time?.let {
                    Spacer(Modifier.width(12.dp))
                    Text(
                        homeTime(it), color = Ui.muted, fontSize = fs(11.8f), maxLines = 1,
                        modifier = Modifier.paddingFromBaseline(top = 44.7.dp)
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = Ui.line)
    }
}
