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
        "video", "audio", "voice", "sticker", "gif", "link",
        "attachment", "preview", "thumbnail", "reel", "document", "file"
    )
    private val imageIdTokens = setOf("image", "photo")
    private val messageContextTokens = setOf("message", "media", "attachment", "preview", "shared")
    private val attachmentDescriptor = Regex(
        """(?iu)^(?:photo|image|video|audio|voice message|sticker|gif|file|shared post|forward post|link preview|ဓာတ်ပုံ|ပုံ|ဗီဒီယို|အသံဖိုင်|အသံမက်ဆေ့ချ်|စတစ်ကာ|ပူးတွဲဖိုင်)(?:[ :]+[0-9]{1,2}:[0-9]{2})?$"""
    )
    private val imageClasses = setOf("ImageView", "ImageButton")
    private val mediaClasses = setOf("VideoView", "SurfaceView", "WebView", "AudioView", "MediaView")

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
        val rawId = viewId.orEmpty().substringAfterLast('/').substringAfterLast(':')
        val id = rawId.replace(Regex("([a-z])([A-Z])"), "$1_$2").lowercase(Locale.ROOT)
        val tokens = id.split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }
        val classLeaf = className.orEmpty().substringAfterLast('.')
        val accessible = description.orEmpty().trim()
        if (tokens.any { it in mediaIdTokens }) return true
        if (tokens.any { it in imageIdTokens } &&
            (tokens.any { it in messageContextTokens } ||
                classLeaf in imageClasses && attachmentDescriptor.matches(accessible))) return true
        if (attachmentDescriptor.matches(accessible)) return true
        if (classLeaf in mediaClasses) return true
        return false
    }
}
