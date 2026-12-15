package com.encore.app

import android.content.Context
import java.io.File

/** the last posts and details of each opened channel, so they can be read without a network */
internal object ChannelStore {
    private fun file(ctx: Context, cid: String, what: String): File {
        val dir = File(ctx.filesDir, "channels").apply { mkdirs() }
        return File(dir, "${Session.user?.id}-$cid-$what.json")
    }

    fun read(ctx: Context, cid: String, what: String): String? =
        runCatching { file(ctx, cid, what).takeIf { it.exists() }?.readText() }.getOrNull()

    fun write(ctx: Context, cid: String, what: String, json: String) {
        runCatching { file(ctx, cid, what).writeText(json) }
    }

    /** the person lost access, so the saved copy goes too */
    fun forget(ctx: Context, cid: String) {
        runCatching {
            file(ctx, cid, "info").delete()
            file(ctx, cid, "posts").delete()
        }
    }
}
