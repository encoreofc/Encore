package com.encore.app

import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

// ---------------------------------------------------------------------------------------
// Sizes from the design (360dp frame): a photo bubble is 256 wide with a 2dp frame, so the
// photo area is 252 x 191. A file bubble is 256 wide with a 4dp frame around a 248 x 56 card.
// A link bubble is 290 wide.
// ---------------------------------------------------------------------------------------

@Composable
internal fun photoBubbleWidth(): Dp = minOf(256, LocalConfiguration.current.screenWidthDp - 104).dp

@Composable
internal fun linkBubbleWidth(): Dp = minOf(290, LocalConfiguration.current.screenWidthDp - 70).dp

// the area of one photo: 252 wide, as high as the picture needs (between 126 and 340)
@Composable
internal fun photoBox(m: Media?): Pair<Dp, Dp> {
    val w = photoBubbleWidth() - 4.dp
    val iw = m?.w ?: 0
    val ih = m?.h ?: 0
    if (iw <= 0 || ih <= 0) return w to (w * 191 / 252)
    return w to (w * ih / iw).coerceIn(126.dp, 340.dp)
}

@Composable
private fun rememberPhotoRequest(cid: String, item: MsgItem): ImageRequest {
    val ctx = LocalContext.current
    val local = item.media?.localUri
    val data: Any = local?.let { Uri.parse(it) } ?: Uploads.url(cid, item.msg.id)
    return remember(data) {
        ImageRequest.Builder(ctx)
            .data(data)
            .apply { if (local == null) addHeader("Authorization", "Bearer ${Session.token}") }
            .crossfade(true)
            .build()
    }
}

// one photo: the picture, a dark veil with a spinner while it uploads, "+N" on the last tile of a big album
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PhotoTile(
    cid: String,
    item: MsgItem,
    progress: Float?,
    modifier: Modifier,
    label: String? = null,
    onTap: () -> Unit,
    onLong: () -> Unit
) {
    val req = rememberPhotoRequest(cid, item)
    Box(modifier.combinedClickable(onClick = { if (progress == null) onTap() }, onLongClick = onLong)) {
        AsyncImage(
            model = req,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (progress != null) {
            Box(Modifier.fillMaxSize().background(Color(0x66000000)), contentAlignment = Alignment.Center) {
                if (progress > 0f) CircularProgressIndicator(progress = progress, color = Color.White, modifier = Modifier.size(36.dp))
                else CircularProgressIndicator(color = Color.White, modifier = Modifier.size(36.dp))
            }
        }
        if (label != null) {
            // design: black veil and "+6", 26 medium white
            Box(Modifier.fillMaxSize().background(Color(0x66000000)), contentAlignment = Alignment.Center) {
                Text(label, color = Color.White, fontSize = fs(26f), fontWeight = FontWeight.Medium)
            }
        }
    }
}

// a single photo in a bubble
@Composable
internal fun SinglePhoto(
    cid: String,
    item: MsgItem,
    progress: Float?,
    shape: Shape,
    onTap: () -> Unit,
    onLong: () -> Unit
) {
    val (w, h) = photoBox(item.media)
    PhotoTile(cid, item, progress, Modifier.width(w).height(h).clip(shape), null, onTap, onLong)
}

// 2, 3, 4+ photos sent together: 252 x 191, 2dp between the tiles
// 2 = side by side, 3 = one tall + two small, 4+ = a 2 x 2 grid with "+N" on the last tile
@Composable
internal fun AlbumGrid(
    cid: String,
    items: List<MsgItem>,
    progress: Map<String, Float>,
    shape: Shape,
    onTap: (MsgItem) -> Unit,
    onLong: (MsgItem) -> Unit
) {
    val w = photoBubbleWidth() - 4.dp
    val h = w * 191 / 252
    val n = items.size
    val gap = 2.dp
    @Composable
    fun tile(i: Int, mod: Modifier) {
        val x = items[i]
        PhotoTile(
            cid, x, progress[x.msg.id], mod,
            if (i == 3 && n > 4) "+" + (n - 4) else null,
            { onTap(x) }, { onLong(x) }
        )
    }
    Box(Modifier.width(w).height(h).clip(shape)) {
        when {
            n == 2 -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                tile(0, Modifier.weight(1f).fillMaxHeight())
                tile(1, Modifier.weight(1f).fillMaxHeight())
            }
            n == 3 -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                tile(0, Modifier.weight(1f).fillMaxHeight())
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                    tile(1, Modifier.weight(1f).fillMaxWidth())
                    tile(2, Modifier.weight(1f).fillMaxWidth())
                }
            }
            else -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                    tile(0, Modifier.weight(1f).fillMaxWidth())
                    tile(1, Modifier.weight(1f).fillMaxWidth())
                }
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                    tile(2, Modifier.weight(1f).fillMaxWidth())
                    tile(3, Modifier.weight(1f).fillMaxWidth())
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------
// File card: white card (radius 12, 1dp border) 248 x 56, type icon 34 x 40, name 14 bold,
// size 12 regular grey, download icon 24 on the right
// ---------------------------------------------------------------------------------------

private class FileKind(val band: Color, val fullPage: Boolean, val label: String)

private fun fileKind(name: String): FileKind {
    val ext = name.substringAfterLast('.', "").lowercase()
    val red = Color(0xFFD93831)
    val purple = Color(0xFF7B61FF)
    return when (ext) {
        "pdf", "odt", "md", "txt", "rtf" -> FileKind(red, false, ext)
        "csv" -> FileKind(Color(0xFF348560), false, ext)
        "xls", "xlsx" -> FileKind(Color(0xFF16613F), true, ext)
        "doc", "docx" -> FileKind(Color(0xFF254A80), true, ext)
        "ppt", "pptx" -> FileKind(Color(0xFFAB381D), true, ext)
        "zip", "rar", "7z" -> FileKind(purple, false, ext)
        "gz", "tgz", "tar" -> FileKind(purple, false, "gz")
        "html", "htm" -> FileKind(Color(0xFFEC7421), false, "html")
        else -> FileKind(Color(0xFFCFCFCF), true, "")
    }
}

@Composable
private fun FileTypeIcon(name: String) {
    val k = fileKind(name)
    Box(Modifier.size(34.dp, 40.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val fold = 10.dp.toPx()
            val rr = CornerRadius(1.dp.toPx())
            // the page: a rectangle with the top right corner cut off
            val page = Path().apply {
                moveTo(0f, 0f)
                lineTo(w - fold, 0f)
                lineTo(w, fold)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            clipPath(page) {
                if (k.fullPage) {
                    drawRect(k.band)
                    val line = Color(0x66FFFFFF)
                    drawRoundRect(line, Offset(7.dp.toPx(), 15.dp.toPx()), Size(w - 14.dp.toPx(), 2.dp.toPx()), rr)
                    drawRoundRect(line, Offset(7.dp.toPx(), 21.dp.toPx()), Size(w - 14.dp.toPx(), 2.dp.toPx()), rr)
                    drawRoundRect(line, Offset(7.dp.toPx(), 27.dp.toPx()), Size((w - 14.dp.toPx()) * 0.6f, 2.dp.toPx()), rr)
                } else {
                    drawRect(Color(0xFFF5F5F5))
                    // grey lines of text, then the coloured band at the bottom
                    val line = Color(0xFFCFCFCF)
                    drawRoundRect(line, Offset(7.dp.toPx(), 16.dp.toPx()), Size(w - 14.dp.toPx(), 2.dp.toPx()), rr)
                    drawRoundRect(line, Offset(7.dp.toPx(), 21.dp.toPx()), Size(w - 14.dp.toPx(), 2.dp.toPx()), rr)
                    drawRect(k.band, Offset(0f, h - 12.dp.toPx()), Size(w, 12.dp.toPx()))
                }
            }
            // the folded corner
            val flap = Path().apply {
                moveTo(w - fold, 0f)
                lineTo(w, fold)
                lineTo(w - fold, fold)
                close()
            }
            drawPath(flap, Color(0xFFDBDBDB))
        }
        if (k.label.isNotEmpty()) {
            Text(
                k.label,
                color = Color.White,
                fontSize = fs(7f),
                lineHeight = fs(8f),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp)
            )
        }
    }
}

// cloud with a down arrow, 24 x 24
@Composable
internal fun DownloadIcon(color: Color) =
    TracedIcon(
        "M6.5,17.5 C3.8,17.5 2,15.6 2,13.2 C2,10.9 3.7,9.1 6,8.9 C6.9,6.2 9.2,4.5 12,4.5 C15.1,4.5 17.5,6.7 17.9,9.6 C20.3,9.8 22,11.6 22,13.7 C22,16 20.2,17.5 17.8,17.5 M12,10 V19.5 M8.7,16.2 L12,19.5 L15.3,16.2",
        color, 24f, 24f, 24f, 1.8f, round = true
    )

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FileCard(m: Media, progress: Float?, onClick: () -> Unit, onLong: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .width(photoBubbleWidth() - 8.dp)
            .clip(shape)
            .background(Ui.theirs)
            .border(1.dp, ChatBorder, shape)
            .combinedClickable(onClick = { if (progress == null) onClick() }, onLongClick = onLong)
            .padding(8.dp)
    ) {
        FileTypeIcon(m.name)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f).align(Alignment.CenterVertically)) {
            Text(
                m.name,
                fontSize = fs(14f),
                lineHeight = fs(16.7f),
                fontWeight = FontWeight.Bold,
                color = Ui.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                sizeLabel(m.size),
                fontSize = fs(12f),
                lineHeight = fs(14.3f),
                color = Ui.muted
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(Modifier.size(24.dp).align(Alignment.Top), contentAlignment = Alignment.Center) {
            if (progress != null) {
                if (progress > 0f) CircularProgressIndicator(progress = progress, color = Ui.ink, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                else CircularProgressIndicator(color = Ui.ink, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            } else {
                DownloadIcon(Ui.ink)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------
// Link preview: title, description, picture and site name read from the page's meta tags
// ---------------------------------------------------------------------------------------

class LinkPreview(
    val url: String,
    val site: String,
    val title: String,
    val desc: String,
    val image: String?,
    val video: Boolean
)

private val urlRegex = Regex("""(?i)\b(?:https?://|www\.)[^\s<>"]+""")

private fun cleanUrl(raw: String): String = raw.trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '}', '\'', '"')

internal fun firstUrl(text: String?): String? {
    if (text.isNullOrBlank()) return null
    val hit = urlRegex.find(text) ?: return null
    val u = cleanUrl(hit.value)
    return if (u.startsWith("www.", ignoreCase = true)) "https://$u" else u
}

object LinkPreviews {
    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
    private val none = Any()
    private val cache = ConcurrentHashMap<String, Any>()

    fun peek(url: String): LinkPreview? = cache[url] as? LinkPreview

    suspend fun get(url: String): LinkPreview? {
        cache[url]?.let { return it as? LinkPreview }
        val r = withContext(Dispatchers.IO) { load(url) }
        cache[url] = r ?: none
        return r
    }

    private fun decode(s: String): String = s
        .replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&#x27;", "'")
        .replace("&apos;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ")
        .replace(Regex("\\s+"), " ").trim()

    private fun load(url: String): LinkPreview? {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36 EncoreLinkPreview")
                .header("Accept", "text/html,application/xhtml+xml")
                .build()
            http.newCall(req).execute().use { r ->
                if (!r.isSuccessful) return@use null
                val type = r.header("Content-Type") ?: ""
                if (!type.contains("html", ignoreCase = true)) return@use null
                val html = r.peekBody(400_000).string()
                val meta = HashMap<String, String>()
                val tag = Regex("(?i)<meta\\s[^>]*>")
                val key = Regex("(?i)(?:property|name)\\s*=\\s*[\"']([^\"']+)[\"']")
                val content = Regex("(?i)content\\s*=\\s*[\"']([^\"']*)[\"']")
                for (t in tag.findAll(html)) {
                    val k = key.find(t.value)?.groupValues?.get(1)?.lowercase() ?: continue
                    val c = content.find(t.value)?.groupValues?.get(1) ?: continue
                    if (!meta.containsKey(k)) meta[k] = c
                }
                var title = meta["og:title"] ?: meta["twitter:title"]
                if (title.isNullOrBlank()) {
                    title = Regex("(?is)<title[^>]*>(.*?)</title>").find(html)?.groupValues?.get(1)
                }
                val desc = meta["og:description"] ?: meta["twitter:description"] ?: meta["description"]
                var img = meta["og:image"] ?: meta["og:image:url"] ?: meta["twitter:image"]
                if (!img.isNullOrBlank()) {
                    img = try {
                        java.net.URL(java.net.URL(url), decode(img)).toString()
                    } catch (e: Exception) {
                        null
                    }
                }
                val host = try {
                    java.net.URL(url).host.removePrefix("www.")
                } catch (e: Exception) {
                    url
                }
                val site = decode(meta["og:site_name"] ?: host.substringBefore('.').replaceFirstChar { it.uppercase() })
                val t = decode(title ?: "")
                val d = decode(desc ?: "")
                if (t.isEmpty() && d.isEmpty() && img.isNullOrBlank()) return@use null
                val video = (meta["og:type"] ?: "").contains("video", ignoreCase = true) || meta.containsKey("og:video")
                LinkPreview(url, site, t, d, img?.takeIf { it.isNotBlank() }, video)
            }
        } catch (e: Exception) {
            null
        }
    }
}

// the message text with web addresses in blue; a tap opens them
@Composable
internal fun linkedText(text: String): AnnotatedString {
    return remember(text) {
        buildAnnotatedString {
            var last = 0
            for (hit in urlRegex.findAll(text)) {
                val clean = cleanUrl(hit.value)
                if (hit.range.first < last) continue
                append(text.substring(last, hit.range.first))
                val target = if (clean.startsWith("www.", ignoreCase = true)) "https://$clean" else clean
                withLink(LinkAnnotation.Url(target, TextLinkStyles(SpanStyle(color = ChatBlue)))) { append(clean) }
                last = hit.range.first + clean.length
            }
            append(text.substring(last))
        }
    }
}

// white play triangle with a soft shadow, 24 x 28.8 (design: Misc / Play)
@Composable
private fun PlayTriangle() {
    Canvas(Modifier.size(28.dp, 32.dp)) {
        val s = size.width / 24f
        fun tri(dx: Float, dy: Float) = Path().apply {
            moveTo((2f + dx) * s, (1.2f + dy) * s)
            lineTo((22f + dx) * s, (14f + dy) * s)
            lineTo((2f + dx) * s, (26.8f + dy) * s)
            close()
        }
        drawPath(tri(0f, 1.2f), Color(0x55000000), style = Stroke(3.2f * s, join = StrokeJoin.Round))
        drawPath(tri(0f, 0f), Color.White)
        drawPath(tri(0f, 0f), Color.White, style = Stroke(2.5f * s, join = StrokeJoin.Round))
    }
}

// the blue bubble of a message with a web address: text and link, then the picture of the page
// and its title and description (or just title and description when the page has no picture)
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LinkBubble(text: String, p: LinkPreview, onOpen: () -> Unit, onLong: () -> Unit) {
    val card = ChatReplyCard
    val body = linkedText(text)
    val hasImage = !p.image.isNullOrBlank()
    val ctx = LocalContext.current
    Column(
        modifier = Modifier
            .width(linkBubbleWidth())
            .combinedClickable(onClick = onOpen, onLongClick = onLong)
            .padding(horizontal = if (hasImage) 8.dp else 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            body,
            fontSize = fs(14f),
            lineHeight = fs(16.7f),
            fontWeight = FontWeight.Medium,
            color = Ui.ink,
            modifier = Modifier.padding(horizontal = if (hasImage) 8.dp else 0.dp)
        )
        if (hasImage) {
            Box(Modifier.fillMaxWidth()) {
                val req = remember(p.image) { ImageRequest.Builder(ctx).data(p.image).crossfade(true).build() }
                Box(Modifier.fillMaxWidth().height(136.dp).clip(RoundedCornerShape(8.dp))) {
                    AsyncImage(
                        model = req,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (p.video) Box(Modifier.align(Alignment.Center)) { PlayTriangle() }
                }
                // site name: a notch in the card colour on the bottom left corner of the picture
                Text(
                    p.site,
                    fontSize = fs(14f),
                    lineHeight = fs(16.7f),
                    fontWeight = FontWeight.Bold,
                    color = ChatBlue,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(y = 3.dp)
                        .clip(RoundedCornerShape(0.dp, 15.dp, 0.dp, 0.dp))
                        .background(card)
                        .padding(start = 8.dp, end = 8.dp, top = 6.dp)
                )
            }
            Column(Modifier.padding(horizontal = 8.dp)) {
                if (p.title.isNotEmpty()) {
                    Text(
                        p.title,
                        fontSize = fs(12f),
                        lineHeight = fs(12f),
                        fontWeight = FontWeight.SemiBold,
                        color = Ui.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (p.desc.isNotEmpty()) {
                    Text(
                        p.desc,
                        fontSize = fs(12f),
                        lineHeight = fs(14.3f),
                        color = Ui.ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
            // no picture: a 2dp blue edge, then site, title, description
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                Box(Modifier.width(2.dp).fillMaxHeight().background(ChatBlue))
                Column(Modifier.weight(1f).padding(start = 8.dp, end = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        p.site,
                        fontSize = fs(14f),
                        lineHeight = fs(16.7f),
                        fontWeight = FontWeight.Bold,
                        color = ChatBlue,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (p.title.isNotEmpty()) {
                        Text(
                            p.title,
                            fontSize = fs(12f),
                            lineHeight = fs(12f),
                            fontWeight = FontWeight.SemiBold,
                            color = Ui.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (p.desc.isNotEmpty()) {
                        Text(
                            p.desc,
                            fontSize = fs(12f),
                            lineHeight = fs(14.3f),
                            color = Ui.ink,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
