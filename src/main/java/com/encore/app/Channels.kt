package com.encore.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import org.json.JSONObject
import java.text.DateFormat
import java.util.Date
import java.util.UUID

data class ChannelInfo(
    val id: String,
    val title: String,
    val username: String?,
    val about: String,
    val subscribers: Int,
    val verified: Boolean,
    val canPost: Boolean,
    val joined: Boolean,
    val postsThisWeek: Int = 0,
    val notify: String = "all",
    val isPrivate: Boolean = false,
    val canInvite: Boolean = false,
    val reactionsOn: Boolean = true
)

data class ChannelPost(
    val id: String, val kind: String, val body: String?, val at: Long, val views: Int, val edited: Boolean,
    val media: Media? = null,
    /** emoji to (count, is one of them mine) */
    val reactions: List<Triple<String, Int, Boolean>> = emptyList()
)

private val CHOICES = listOf("👍", "❤️", "🔥", "😂", "🙏", "👏")
private val INVITE_CODE = Regex("[a-f0-9]{24}")

private fun JSONObject.text(key: String): String? = if (isNull(key)) null else optString(key)

object ChannelApi {
    private fun info(o: JSONObject): ChannelInfo {
        val id = o.getString("id")
        Avatars.put(id, "g", o.text("avatar_key"))
        return ChannelInfo(
            id, o.optString("title"), o.text("username"), o.text("about") ?: "",
            o.optInt("subscribers"), o.optBoolean("verified"), o.optBoolean("can_post"), o.text("my_role") != null
        )
    }

    fun parseInfo(raw: String): ChannelInfo {
        val j = JSONObject(raw)
        val c = j.getJSONObject("channel")
        val perms = c.optJSONArray("my_permissions")
        return info(c).copy(
            postsThisWeek = j.optJSONObject("trust")?.optInt("posts_last_7_days") ?: 0,
            notify = j.optString("notify", "all"),
            isPrivate = c.optString("visibility") == "private",
            canInvite = perms != null && (0 until perms.length()).any { perms.optString(it) == "invite" },
            reactionsOn = c.optBoolean("reactions_on", true)
        )
    }

    fun infoRaw(cid: String): String = Api.call("GET", "/v1/channels/$cid").toString()

    fun get(cid: String): ChannelInfo = parseInfo(infoRaw(cid))

    fun postsRaw(cid: String): String = Api.call("GET", "/v1/conversations/$cid/sync?limit=100").toString()

    fun parsePosts(raw: String): List<ChannelPost> {
        val j = JSONObject(raw)
        val arr = j.getJSONArray("messages")
        val rx = j.optJSONObject("reactions")
        val me = Session.user?.id
        return (0 until arr.length()).map { arr.getJSONObject(it) }
            .filter { !it.optBoolean("deleted") && it.optString("kind") != "system" }
            .map { o ->
                val post = o.optJSONObject("post")
                // an expired post keeps its place but its content is not shown
                val until = post?.optLong("expires_at") ?: 0L
                val expired = post?.optBoolean("expired") == true || (until > 0 && until < System.currentTimeMillis())
                val id = o.getString("id")
                val list = rx?.optJSONArray(id)
                val reactions = (0 until (list?.length() ?: 0)).map { list!!.getJSONObject(it) }
                    .groupBy { it.optString("e") }
                    .map { (e, all) -> Triple(e, all.size, all.any { it.optString("u") == me }) }
                ChannelPost(
                    id, if (expired) "text" else o.optString("kind"),
                    if (expired) "This post has expired" else o.text("body"),
                    o.getLong("created_at"), post?.optInt("views") ?: 0, o.optLong("edited_at") > 0,
                    if (expired) null else parseItem(o).media, reactions
                )
            }
            .sortedBy { it.at }
    }

    /** a link that works for 7 days */
    fun invite(cid: String): String =
        Api.call("POST", "/v1/channels/$cid/invites", JSONObject().put("expires_in", 7 * 24 * 3600)).getString("code")

    fun invited(code: String): ChannelInfo =
        info(Api.call("GET", "/v1/channels/invite/$code").getJSONObject("channel"))

    fun useInvite(code: String): Boolean = Api.call("POST", "/v1/channels/invite/$code").optBoolean("joined")

    fun create(title: String, about: String, username: String, isPrivate: Boolean): String {
        val body = JSONObject().put("title", title).put("about", about)
            .put("visibility", if (isPrivate) "private" else "public").put("username", username)
        return Api.call("POST", "/v1/channels", body).getJSONObject("conversation").getString("id")
    }

    fun search(q: String): List<ChannelInfo> {
        val arr = Api.call("GET", "/v1/channels/search?q=" + android.net.Uri.encode(q)).getJSONArray("channels")
        return (0 until arr.length()).map { info(arr.getJSONObject(it)) }
    }

    /** true when joined, false when the request is waiting for approval */
    fun join(cid: String): Boolean = Api.call("POST", "/v1/channels/$cid/join").optBoolean("joined")

    fun notify(cid: String, mode: String) {
        Api.call("PUT", "/v1/channels/$cid/notify", JSONObject().put("mode", mode))
    }

    fun seen(cid: String, ids: List<String>) {
        Api.call("POST", "/v1/channels/$cid/views", JSONObject().put("ids", org.json.JSONArray(ids)))
    }
}

private fun channelConv(id: String, title: String, subscribers: Int) = Conv(
    id, Peer(id, "", title, null, null), null, 0, "", "", System.currentTimeMillis(), "channel", subscribers
)

private fun followers(n: Int) = if (n == 1) "1 follower" else "%,d followers".format(n)

@Composable
private fun ChannelBar(onBack: () -> Unit, content: @Composable RowScope.() -> Unit) {
    Column(Modifier.background(Ui.soft).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Ui.ink) }
            content()
        }
        HorizontalDivider(color = Ui.line)
    }
}

@Composable
private fun NameLine(name: String, verified: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            name, color = Ui.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false)
        )
        if (verified) {
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Default.CheckCircle, "Verified", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.height(15.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelScreen(conv: Conv, onBack: () -> Unit) {
    var info by remember(conv.id) { mutableStateOf<ChannelInfo?>(null) }
    var posts by remember(conv.id) { mutableStateOf<List<ChannelPost>?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf("") }
    var clientId by remember { mutableStateOf(UUID.randomUUID().toString()) }
    var sending by remember { mutableStateOf(false) }
    var choosing by remember { mutableStateOf(false) }
    var placed by remember(conv.id) { mutableStateOf(false) }
    var toEnd by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    // fixed when the screen opens, so the "new" line does not move while reading
    val readUpTo = remember(conv.id) { conv.myRead }

    val ctx = LocalContext.current.applicationContext
    var offline by remember { mutableStateOf(false) }

    fun lost(e: Throwable) {
        val code = (e as? ApiException)?.code
        if (code == "network") offline = true
        else {
            if (code == "not_found" || code == "forbidden") {
                ChannelStore.forget(ctx, conv.id)
                posts = emptyList()
            }
            problem = e.message
        }
    }

    fun load() {
        runIo({
            val raw = ChannelApi.infoRaw(conv.id)
            ChannelStore.write(ctx, conv.id, "info", raw)
            ChannelApi.parseInfo(raw)
        }) { r -> r.onSuccess { info = it; offline = false }.onFailure { lost(it) } }
        runIo({
            val raw = ChannelApi.postsRaw(conv.id)
            ChannelStore.write(ctx, conv.id, "posts", raw)
            val items = ChannelApi.parsePosts(raw)
            items.lastOrNull()?.let { last ->
                runCatching { Api.markRead(conv.id, last.id) }
                runCatching { ChannelApi.seen(conv.id, items.takeLast(30).map { it.id }) }
            }
            items
        }) { r ->
            r.onSuccess { posts = it; problem = null; Sync.kick() }.onFailure { lost(it) }
        }
    }

    LaunchedEffect(conv.id) {
        ChannelStore.read(ctx, conv.id, "info")?.let { runCatching { info = ChannelApi.parseInfo(it) } }
        ChannelStore.read(ctx, conv.id, "posts")?.let { runCatching { posts = ChannelApi.parsePosts(it) } }
        load()
    }
    OnRealtime { e ->
        val mine = e.optString("c") == conv.id || e.optJSONObject("message")?.optString("conversation_id") == conv.id
        if (mine && e.optString("type") in listOf("message", "edit", "delete", "channel")) load()
    }

    var attached by remember { mutableStateOf<Uploads.Picked?>(null) }
    var progress by remember { mutableStateOf(0f) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) runIo({
            val type = ctx.contentResolver.getType(uri) ?: ""
            Uploads.inspect(ctx, uri, if (type.startsWith("video")) "video" else "image")
        }) { r ->
            r.onSuccess { attached = it; clientId = UUID.randomUUID().toString() }.onFailure { problem = it.message }
        }
    }

    fun publish() {
        sending = true
        progress = 0f
        val body = draft.trim()
        val cid = clientId // a retry keeps the same id, so the post is never doubled
        val file = attached
        runIo({
            if (file == null) { Api.send(conv.id, body, cid); Unit }
            else { Uploads.upload(ctx, conv.id, file, cid, null, caption = body.take(1000)) { progress = it }; Unit }
        }) { r ->
            sending = false
            r.onSuccess { draft = ""; attached = null; clientId = UUID.randomUUID().toString(); toEnd = true; load() }
                .onFailure { problem = it.message }
        }
    }

    fun react(post: String, emoji: String) {
        runIo({ Features.react(post, emoji) }) { r -> r.onSuccess { load() }.onFailure { problem = it.message } }
    }

    fun invite() {
        val title = info?.title ?: return
        runIo({ ChannelApi.invite(conv.id) }) { r ->
            r.onSuccess { code ->
                val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, "Join “$title” on Encore. Open Find Channels and paste this code (works for 7 days): $code")
                ctx.startActivity(Intent.createChooser(send, "Invite").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.onFailure { problem = it.message }
        }
    }

    val firstNew = if (readUpTo.isEmpty()) -1 else posts.orEmpty().indexOfFirst { it.id > readUpTo }

    // open where the person stopped reading, not at the bottom
    LaunchedEffect(posts) {
        val p = posts ?: return@LaunchedEffect
        if (toEnd && p.isNotEmpty()) {
            toEnd = false
            list.animateScrollToItem(p.size)
        } else if (!placed && p.isNotEmpty()) {
            placed = true
            list.scrollToItem(if (firstNew >= 0) firstNew else p.size)
        }
    }

    Column(Modifier.fillMaxSize().background(Ui.bg).imePadding()) {
        ChannelBar(onBack) {
            val title = info?.title ?: conv.peer?.displayName ?: "Channel"
            Avatar(conv.id, title, 36.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                NameLine(title, info?.verified == true)
                info?.let {
                    val week = if (it.postsThisWeek == 0) "quiet this week" else "${it.postsThisWeek} this week"
                    Text("${followers(it.subscribers)}, $week", color = Ui.muted, fontSize = 12.sp, maxLines = 1)
                }
            }
            if (info?.canInvite == true) {
                IconButton(onClick = { invite() }) { Icon(Icons.Default.Share, "Invite people", tint = Ui.ink) }
            }
            if (info?.joined == true) {
                IconButton(onClick = { choosing = true }) { Icon(Icons.Default.Notifications, "Notifications", tint = Ui.ink) }
            }
        }

        problem?.let {
            Text(
                "$it  Tap to try again.", color = MaterialTheme.colorScheme.error, fontSize = 13.sp,
                modifier = Modifier.fillMaxWidth().clickable { problem = null; load() }.padding(16.dp)
            )
        }

        if (offline) {
            Text(
                "Offline. Showing saved posts. Tap to refresh.", color = Ui.muted, fontSize = 13.sp,
                modifier = Modifier.fillMaxWidth().clickable { load() }.padding(horizontal = 20.dp, vertical = 8.dp)
            )
        }

        val p = posts
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (p == null) {
                if (problem == null) Text(if (offline) "No saved posts yet." else "Loading posts…", color = Ui.muted, modifier = Modifier.align(Alignment.Center))
            } else if (p.isEmpty()) {
                Text(
                    if (info?.canPost == true) "Write your first post. Say what people will get here." else "No posts yet.",
                    color = Ui.muted, textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.Center).padding(32.dp)
                )
            } else {
                LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(vertical = 8.dp)) {
                    items(p, key = { it.id }) { post ->
                        if (firstNew >= 0 && p[firstNew].id == post.id) {
                            Text(
                                "New since your last visit", color = MaterialTheme.colorScheme.primary,
                                fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                            )
                        }
                        PostRow(conv.id, post, info?.reactionsOn == true && info?.joined == true) { react(post.id, it) }
                    }
                    // a clear end: nothing more to scroll for
                    item {
                        Text(
                            "You’re all caught up", color = Ui.muted, fontSize = 13.sp, textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp)
                        )
                    }
                }
            }
        }

        if (info?.canPost == true) {
            Column(Modifier.background(Ui.soft).navigationBarsPadding().fillMaxWidth().padding(8.dp)) {
                attached?.let { file ->
                    Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        val label = if (sending) "Uploading ${(progress * 100).toInt()}%" else "Attached: ${file.name}"
                        Text(label, color = Ui.muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        if (!sending) TextButton(onClick = { attached = null }) { Text("Remove") }
                    }
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    IconButton(
                        enabled = !sending,
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }
                    ) { Icon(Icons.Default.Add, "Add photo or video", tint = Ui.ink) }
                    OutlinedTextField(
                        draft, { if (it.length <= 1000 || (attached == null && it.length <= 4000)) { draft = it; clientId = UUID.randomUUID().toString() } },
                        placeholder = { Text(if (attached == null) "Write a post" else "Add a caption") },
                        maxLines = 6, enabled = !sending, modifier = Modifier.weight(1f)
                    )
                    val ready = (draft.isNotBlank() || attached != null) && !sending
                    IconButton(enabled = ready, onClick = { publish() }) {
                        Icon(Icons.AutoMirrored.Filled.Send, "Publish", tint = if (ready) MaterialTheme.colorScheme.primary else Ui.muted)
                    }
                }
            }
        }
    }

    if (choosing) {
        ModalBottomSheet(onDismissRequest = { choosing = false }, containerColor = Ui.soft) {
            Text(
                "How should this channel reach you?", color = Ui.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
            listOf(
                Triple("all", "Every post", "A notification for each new post"),
                Triple("digest", "Urgent only", "Only posts the channel marks as urgent"),
                Triple("off", "Nothing", "Read when you choose to open it")
            ).forEach { (mode, name, sub) ->
                val on = info?.notify == mode
                Row(
                    Modifier.fillMaxWidth().clickable {
                        choosing = false
                        runIo({ ChannelApi.notify(conv.id, mode) }) { r ->
                            r.onSuccess { info = info?.copy(notify = mode) }.onFailure { problem = it.message }
                        }
                    }.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(name, color = Ui.ink, fontSize = 16.sp)
                        Text(sub, color = Ui.muted, fontSize = 13.sp)
                    }
                    if (on) Icon(Icons.Default.CheckCircle, "Selected", tint = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun PostRow(cid: String, post: ChannelPost, canReact: Boolean, onReact: (String) -> Unit) {
    var picking by remember(post.id) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(14.dp))
        val shown = post.media != null && (post.kind == "image" || post.kind == "video")
        if (shown) {
            PostMedia(cid, post.id, post.kind, post.media!!)
            Spacer(Modifier.height(10.dp))
        }
        val body = post.body?.takeIf { it.isNotBlank() }
            ?: if (shown || post.kind == "text") null else kindLabel(post.kind)
        if (body != null) Text(body, color = Ui.ink, fontSize = 17.sp, lineHeight = 26.sp)
        Spacer(Modifier.height(8.dp))
        if (post.reactions.isNotEmpty() || canReact) {
            Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                post.reactions.forEach { (emoji, count, mine) ->
                    Text(
                        "$emoji $count", color = if (mine) MaterialTheme.colorScheme.primary else Ui.ink, fontSize = 14.sp,
                        fontWeight = if (mine) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.clickable(enabled = canReact) { onReact(emoji) }.padding(end = 14.dp, top = 6.dp, bottom = 6.dp)
                    )
                }
                if (canReact) {
                    if (picking) CHOICES.forEach { emoji ->
                        Text(emoji, fontSize = 22.sp, modifier = Modifier.clickable { picking = false; onReact(emoji) }.padding(6.dp))
                    } else Text(
                        "React", color = Ui.muted, fontSize = 13.sp,
                        modifier = Modifier.clickable { picking = true }.padding(vertical = 6.dp)
                    )
                }
            }
        }
        val time = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(post.at))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(time, color = Ui.muted, fontSize = 12.sp)
            if (post.edited) Text("Edited", color = Ui.muted, fontSize = 12.sp)
            if (post.views > 0) Text(if (post.views == 1) "1 view" else "%,d views".format(post.views), color = Ui.muted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = Ui.line)
    }
}

@Composable
fun NewChannelScreen(onBack: () -> Unit, onCreated: (Conv) -> Unit) {
    var title by remember { mutableStateOf("") }
    var about by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var isPrivate by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val nameOk = Regex("^[a-z][a-z0-9_]{3,31}$").matches(username)

    Column(Modifier.fillMaxSize().background(Ui.bg).imePadding()) {
        ChannelBar(onBack) { Text("New channel", color = Ui.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            OutlinedTextField(title, { title = it.take(60) }, label = { Text("Channel name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(about, { about = it.take(500) }, label = { Text("What will people get here?") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Private channel", color = Ui.ink, fontSize = 16.sp)
                    Text("Only people with your invite code can join", color = Ui.muted, fontSize = 13.sp)
                }
                Switch(isPrivate, { isPrivate = it })
            }
            if (!isPrivate) OutlinedTextField(
                username, { username = it.lowercase().filter { c -> c in 'a'..'z' || c in '0'..'9' || c == '_' }.take(32) },
                label = { Text("Username") }, prefix = { Text("@") }, singleLine = true,
                supportingText = { Text("At least 4 characters, starting with a letter. Anyone can find this channel.") },
                modifier = Modifier.fillMaxWidth()
            )
            problem?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
            Button(
                enabled = title.isNotBlank() && (isPrivate || nameOk) && !busy,
                onClick = {
                    busy = true
                    problem = null
                    runIo({ ChannelApi.create(title.trim(), about.trim(), username, isPrivate) }) { r ->
                        busy = false
                        r.onSuccess { Sync.kick(); onCreated(channelConv(it, title.trim(), 1)) }
                            .onFailure { problem = it.message }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) { Text(if (busy) "Creating…" else "Create channel") }
        }
    }
}

@Composable
fun FindChannelsScreen(onBack: () -> Unit, onOpen: (Conv) -> Unit) {
    var q by remember { mutableStateOf("") }
    var found by remember { mutableStateOf<List<ChannelInfo>?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }

    val code = INVITE_CODE.find(q)?.value
    var invited by remember { mutableStateOf<ChannelInfo?>(null) }

    LaunchedEffect(q) {
        invited = null
        if (code != null) {
            found = null
            runIo({ ChannelApi.invited(code) }) { r ->
                if (code == INVITE_CODE.find(q)?.value) r.onSuccess { invited = it; problem = null }.onFailure { problem = it.message }
            }
            return@LaunchedEffect
        }
        kotlinx.coroutines.delay(350L) // wait until typing pauses
        val asked = q
        runIo({ ChannelApi.search(asked) }) { r ->
            if (asked == q) r.onSuccess { found = it; problem = null }.onFailure { problem = it.message }
        }
    }

    fun open(c: ChannelInfo) {
        val used = code
        runIo({
            // the preview of an invite already says if the person is a member
            val joined = if (used != null) c.joined || ChannelApi.useInvite(used) else ChannelApi.get(c.id).joined || ChannelApi.join(c.id)
            joined to Api.conversations().firstOrNull { it.id == c.id }
        }) { r ->
            r.onSuccess { (joined, conv) ->
                if (joined) {
                    Sync.kick()
                    onOpen(conv ?: channelConv(c.id, c.title, c.subscribers))
                } else problem = "Your request was sent. You can read after it is approved."
            }.onFailure { problem = it.message }
        }
    }

    Column(Modifier.fillMaxSize().background(Ui.bg).imePadding()) {
        ChannelBar(onBack) {
            OutlinedTextField(q, { q = it.take(300) }, placeholder = { Text("Search or paste an invite code") }, singleLine = true, modifier = Modifier.weight(1f).padding(end = 8.dp))
        }
        problem?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(16.dp)) }
        LazyColumn(Modifier.fillMaxSize()) {
            if (found?.isEmpty() == true) item { Text("No channel matches that name.", color = Ui.muted, modifier = Modifier.padding(20.dp)) }
            items(invited?.let { listOf(it) } ?: found.orEmpty(), key = { it.id }) { c ->
                Row(Modifier.fillMaxWidth().clickable { open(c) }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(c.id, c.title, 44.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        NameLine(c.title, c.verified)
                        Text(c.about.ifBlank { "@${c.username ?: ""}" }, color = Ui.muted, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(followers(c.subscribers), color = Ui.muted, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
