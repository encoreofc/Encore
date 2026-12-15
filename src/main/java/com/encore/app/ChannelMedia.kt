package com.encore.app

import android.graphics.BitmapFactory
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** a photo shows in the page; a video downloads and plays only when the person taps it */
@Composable
internal fun PostMedia(cid: String, mid: String, kind: String, media: Media) {
    val ctx = LocalContext.current.applicationContext
    var wanted by remember(mid) { mutableStateOf(kind == "image") }
    var playing by remember(mid) { mutableStateOf(false) }
    var failed by remember(mid) { mutableStateOf(false) }
    val file by produceState<File?>(null, mid, wanted, failed) {
        if (wanted && !failed) {
            value = withContext(Dispatchers.IO) {
                runCatching { MediaFiles.download(ctx, cid, mid, media.type, media.name) }.getOrNull()
            }
            if (value == null) failed = true
        }
    }
    val ratio = if (media.w > 0 && media.h > 0) (media.w.toFloat() / media.h).coerceIn(0.6f, 2f) else 1.6f
    val shape = RoundedCornerShape(14.dp)

    Box(
        Modifier.fillMaxWidth().aspectRatio(ratio).clip(shape).background(Ui.line)
            .clickable {
                if (failed) failed = false
                else if (kind == "video") {
                    wanted = true
                    playing = true
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (kind == "image") {
            val bitmap by produceState<android.graphics.Bitmap?>(null, file) {
                val f = file ?: return@produceState
                value = withContext(Dispatchers.IO) {
                    // large photos are read smaller, to save memory
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(f.path, bounds)
                    var sample = 1
                    while (bounds.outWidth / (sample * 2) >= 1080) sample *= 2
                    BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
                }
            }
            bitmap?.let {
                Image(it.asImageBitmap(), "Photo", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } ?: Text(if (failed) "Photo didn’t load. Tap to try again." else "Loading photo…", color = Ui.muted)
        } else {
            if (failed) Text("Video didn’t load. Tap to try again.", color = Ui.muted)
            else if (playing && file == null) Text("Loading video…", color = Ui.muted)
            else Icon(Icons.Default.PlayArrow, "Play video", tint = Ui.ink)
        }
    }

    val video = file
    if (kind == "video" && playing && video != null) {
        Dialog(onDismissRequest = { playing = false }) {
            AndroidView(
                factory = { c ->
                    VideoView(c).apply {
                        setVideoPath(video.path)
                        setMediaController(MediaController(c).also { it.setAnchorView(this) })
                        start()
                    }
                },
                modifier = Modifier.fillMaxWidth().aspectRatio(ratio).background(Color.Black)
            )
        }
    }
}
