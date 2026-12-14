package com.encore.app

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.delay

private class Pick(val id: String, val username: String, val name: String)

private val LetterBg = Color(0xFF13151B)

// New group (design "New Group Chat"): 1) Add Group Members, 2) Name of Group Chat. Dark like the home screen.
@Composable
fun CreateGroupScreen(onBack: () -> Unit, onCreated: (Conv) -> Unit) {
    var naming by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<List<Pick>>(emptyList()) }
    var q by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var found by remember { mutableStateOf<List<Peer>>(emptyList()) }
    var online by remember { mutableStateOf(emptySet<String>()) }
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val chatsFlow = remember { Sync.convFlow() }
    val chatsState by chatsFlow.collectAsState(initial = null as List<Conv>?)
    val needle = q.trim().lowercase().removePrefix("@")

    BackHandler(enabled = naming) { naming = false }

    LaunchedEffect(needle) {
        problem = null
        if (needle.length < 2) {
            found = emptyList()
            return@LaunchedEffect
        }
        delay(300L)
        runIo({ searchPeople(needle) }) { r ->
            if (q.trim().lowercase().removePrefix("@") == needle) {
                r.onSuccess { found = it }.onFailure { problem = it.message }
            }
        }
    }

    // without a search: my contacts and the people I already chat with
    val me = Session.user?.id
    val known = ContactsStore.sorted().map { Pick(it.id, it.username, it.name) } +
        (chatsState ?: emptyList()).filter { it.type != "group" }.mapNotNull { it.peer }
            .map { Pick(it.id, it.username, ContactsStore.nameFor(it.id, it.displayName)) }
    val people = (
        known.filter { needle.isEmpty() || it.name.lowercase().contains(needle) || it.username.lowercase().contains(needle) } +
            found.map { Pick(it.id, it.username, ContactsStore.nameFor(it.id, it.displayName)) }
        )
        .filter { it.id != me && it.username.isNotBlank() }
        .distinctBy { it.id }
        .sortedBy { it.name.lowercase() }

    val asked = people.map { it.id }.take(30)
    LaunchedEffect(asked) {
        if (asked.isNotEmpty()) {
            runIo({ asked.filter { runCatching { Api.presence(it).first }.getOrDefault(false) }.toSet() }) { r ->
                r.onSuccess { online = it }
            }
        }
    }

    fun toggle(p: Pick) {
        selected = if (selected.any { it.id == p.id }) selected.filter { it.id != p.id } else selected + p
    }

    fun create() {
        if (busy || title.isBlank() || selected.isEmpty()) return
        busy = true
        problem = null
        val t = title.trim()
        val names = selected.map { it.username }
        runIo({ Api.createGroup(t, names) }) { r ->
            busy = false
            r.onSuccess { onCreated(it) }.onFailure { problem = it.message }
        }
    }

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
                if (!naming) {
                    TopBar("Add Group Members", onBack) {
                        if (selected.isNotEmpty()) Box(
                            Modifier.align(Alignment.CenterEnd).padding(end = 8.dp).size(40.dp).clip(CircleShape)
                                .clickable { naming = true; problem = null },
                            contentAlignment = Alignment.Center
                        ) { MenuPathIcon(NavNextPath, ChatBlue) }
                    }
                    HorizontalDivider(thickness = 1.dp, color = Ui.line)
                    SearchBox(q) { q = it }

                    if (selected.isNotEmpty()) {
                        LazyRow(
                            contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            items(selected, key = { it.id }) { p -> Chip(p, p.id in online) { toggle(p) } }
                        }
                    }

                    Heading("On the platform")
                    problem?.let { Problem(it) }
                    val sections = people.groupBy { letterOf(it.name) }
                    LazyColumn(Modifier.weight(1f)) {
                        sections.forEach { (letter, list) ->
                            item(key = "h$letter") {
                                Box(
                                    Modifier.fillMaxWidth().height(24.dp).background(LetterBg).padding(start = 8.5.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) { Text(letter, color = Ui.muted, fontSize = fs(14f), fontWeight = FontWeight.Bold) }
                            }
                            items(list, key = { it.id }) { p ->
                                PersonRow(p, "@" + p.username, { toggle(p) }) {
                                    if (selected.any { it.id == p.id }) MenuPathIcon(NavCheckCirclePath, ChatBlue)
                                }
                            }
                        }
                        if (people.isEmpty()) item {
                            Text(
                                if (needle.length >= 2) "No results" else "Search by name or username",
                                color = Ui.muted, fontSize = fs(12f), textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(24.dp)
                            )
                        }
                    }
                } else {
                    val focus = remember { FocusRequester() }
                    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
                    TopBar("Name of Group Chat", { naming = false }) {
                        Box(
                            Modifier.align(Alignment.CenterEnd).padding(end = 8.dp).size(40.dp).shadow(4.dp, CircleShape)
                                .background(Color.White, CircleShape).clickable { create() },
                            contentAlignment = Alignment.Center
                        ) {
                            if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = ChatBlue, strokeWidth = 2.dp)
                            else MenuPathIcon(NavDonePath, if (title.isBlank() || selected.isEmpty()) Ui.muted else ChatBlue)
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("NAME", color = Ui.muted, fontSize = fs(12f), modifier = Modifier.width(52.dp))
                        BasicTextField(
                            value = title,
                            onValueChange = { title = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = Ui.ink, fontSize = fs(14f), fontWeight = FontWeight.Medium, fontFamily = appFont()
                            ),
                            cursorBrush = SolidColor(ChatBlue),
                            modifier = Modifier.weight(1f).focusRequester(focus),
                            decorationBox = { field ->
                                if (title.isEmpty()) Text("Choose a group chat name", color = Ui.muted, fontSize = fs(14f))
                                field()
                            }
                        )
                    }
                    Heading(selected.size.toString() + if (selected.size == 1) " Member" else " Members")
                    problem?.let { Problem(it) }
                    LazyColumn(Modifier.weight(1f)) {
                        items(selected, key = { it.id }) { p ->
                            PersonRow(p, null, null) {
                                Box(Modifier.size(24.dp).clip(CircleShape).clickable { toggle(p) }) {
                                    MenuPathIcon(NavClosePath, Ui.ink)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun letterOf(name: String): String =
    if (name.isEmpty()) "#" else String(Character.toChars(name.codePointAt(0))).uppercase()

@Composable
private fun TopBar(title: String, onBack: () -> Unit, action: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxWidth().background(Ui.soft).statusBarsPadding().height(56.dp)) {
        Box(
            Modifier.align(Alignment.CenterStart).padding(start = 8.dp).size(24.dp).clickable(onClick = onBack)
        ) { MenuPathIcon(NavBackPath, Ui.ink) }
        Text(
            title, color = Ui.ink, fontSize = fs(16f), fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.Center)
        )
        action()
    }
}

@Composable
private fun SearchBox(q: String, onChange: (String) -> Unit) {
    Row(
        Modifier.padding(8.dp).fillMaxWidth().height(36.dp).background(Ui.soft, CircleShape)
            .border(1.dp, SearchBorder, CircleShape).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MenuPathIcon(MenuSearchPath, Ui.ink)
        Spacer(Modifier.width(16.dp))
        BasicTextField(
            value = q,
            onValueChange = onChange,
            singleLine = true,
            textStyle = TextStyle(color = Ui.ink, fontSize = fs(14f), fontWeight = FontWeight.Medium, fontFamily = appFont()),
            cursorBrush = SolidColor(Ui.ink),
            modifier = Modifier.weight(1f),
            decorationBox = { field ->
                if (q.isEmpty()) Text("Search", color = Ui.muted, fontSize = fs(14f))
                field()
            }
        )
        if (q.isNotEmpty()) Box(Modifier.size(24.dp).clip(CircleShape).clickable { onChange("") }) {
            MenuPathIcon(MenuClearPath, Ui.muted)
        }
    }
}

@Composable
private fun Heading(text: String) {
    Box(
        Modifier.fillMaxWidth().height(24.dp)
            .background(Brush.verticalGradient(listOf(Color(0xFF0A0C0F), Color(0xFF070A0D))))
            .padding(start = 8.dp),
        contentAlignment = Alignment.CenterStart
    ) { Text(text, color = Ui.muted, fontSize = fs(12f), fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun Problem(text: String) =
    Text(text, color = ChatRed, fontSize = fs(12f), modifier = Modifier.padding(8.dp))

@Composable
private fun Face(p: Pick, size: Int) {
    if (Avatars.url(p.id) != null) Avatar(p.id, p.name, size.dp)
    else PatternAvatar(patternsFor(p.id, false, 0), size.dp)
}

// a picked person above the list: 64 wide, 60 avatar, round X on its top right, name in two lines
@Composable
private fun Chip(p: Pick, online: Boolean, onRemove: () -> Unit) {
    Column(Modifier.width(64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(60.dp)) {
            Box(Modifier.offset(x = 2.dp)) { Face(p, 60) }
            Box(
                Modifier.offset(x = 38.dp).size(24.dp).background(Ui.bg, CircleShape)
                    .clip(CircleShape).clickable(onClick = onRemove)
            ) { MenuPathIcon(NavClosePath, Ui.ink) }
            if (online) Box(Modifier.offset(x = 44.dp, y = 50.dp).size(10.dp).background(ChatOnline, CircleShape))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            p.name, color = Ui.ink, fontSize = fs(12f), lineHeight = fs(12f), fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis
        )
    }
}

// 64dp row with a 1dp line: avatar 40 at 8, name at 56, the accessory 20 from the right
@Composable
private fun PersonRow(p: Pick, sub: String?, onClick: (() -> Unit)?, end: @Composable () -> Unit) {
    Column(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier) {
        Row(
            Modifier.fillMaxWidth().height(64.dp).padding(start = 8.dp, end = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Face(p, 40)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    p.name, color = Ui.ink, fontSize = fs(14f), fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                if (sub != null) Text(sub, color = Ui.muted, fontSize = fs(12f), maxLines = 1)
            }
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(24.dp)) { end() }
        }
        HorizontalDivider(thickness = 1.dp, color = Ui.line)
    }
}
