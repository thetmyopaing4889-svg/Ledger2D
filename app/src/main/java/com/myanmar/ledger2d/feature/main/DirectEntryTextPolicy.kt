package com.myanmar.ledger2d.feature.main

import java.util.Locale

/** Shared final text-only guard for supported import sources. */
object DirectEntryTextPolicy {
    private val link = Regex(
        """(?i)(?:https?://|ftp://|\bwww\.|(?<![\p{L}\p{N}_])(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+(?:[a-z]{2,24})(?::\d+)?(?:[/\?#][^\s]*)?)"""
    )
    private val attachment = Regex(
        """(?iu)^(?:(?:sent|shared|forwarded)(?: you)?\s+(?:a |an )?(?:voice message|audio message|audio file|video|photo|image|sticker|gif|file|link|reel|post|attachment)[.!]?|(?:voice message|audio message|audio file|video message|photo attachment|video attachment|shared post|forwarded post|forward post|shared link|link preview|facebook post|facebook reel)(?:[ :]+[0-9]{1,2}:[0-9]{2})?)$"""
    )
    private val mediaIdTokens = setOf(
        "image", "photo", "video", "audio", "voice", "sticker", "gif",
        "attachment", "preview", "thumbnail", "reel", "document", "file"
    )
    private val mediaClasses = setOf("ImageView", "ImageButton", "VideoView", "SurfaceView", "WebView")

    @JvmStatic
    fun exclude(sender: String?, body: String?): Boolean {
        val from = sender.orEmpty().trim().lowercase(Locale.ROOT)
        val value = body.orEmpty().trim()
        if (from == "forward post" || from.startsWith("forward post ") ||
            from == "voice message" || from.startsWith("voice message ") ||
            from == "shared post" || from == "video attachment") return true
        return link.containsMatchIn(value) || attachment.matches(value)
    }

    @JvmStatic
    fun isMediaNode(viewId: String?, className: String?, text: String?, description: String?): Boolean {
        val id = viewId.orEmpty().substringAfterLast('/').substringAfterLast(':').lowercase(Locale.ROOT)
        val tokens = id.split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }
        if (tokens.any { it in mediaIdTokens }) return true
        val classLeaf = className.orEmpty().substringAfterLast('.')
        if (classLeaf in mediaClasses) return true
        return attachment.matches(description.orEmpty().trim())
    }
}
