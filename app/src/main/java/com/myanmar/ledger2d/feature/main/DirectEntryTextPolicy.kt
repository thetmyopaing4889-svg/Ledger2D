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
        """(?iu)^(?:photo|photo attachment|image|video|video message|video attachment|audio|audio message|audio file|voice message|sticker|gif|file|link|reel|post|attachment|shared post|forward post|link preview|facebook post|facebook reel|ဓာတ်ပုံ|ပုံ|ဗီဒီယို|အသံဖိုင်|အသံမက်ဆေ့ချ်|စတစ်ကာ|ပူးတွဲဖိုင်)(?:[ :]+[0-9]{1,2}:[0-9]{2})?$"""
    )
    private val imageClasses = setOf("ImageView", "ImageButton")
    private val mediaClasses = setOf("VideoView", "SurfaceView", "WebView", "AudioView", "MediaView")
    private val avatarTokens = setOf("avatar", "profile", "contact", "user")
    private val hardMediaTokens = setOf("video", "audio", "voice", "sticker", "gif", "attachment", "reel", "document", "file", "link")
    private val parentMediaTokens = setOf("media", "attachment", "image", "photo", "preview", "video", "audio", "voice")
    private val textNodeClasses = setOf("EditText", "Button")
    private val camelBoundary = Regex("([a-z])([A-Z])")
    private val tokenSeparator = Regex("[^a-z0-9]+")

    private fun tokens(value: String): List<String> = value.substringAfterLast('/').substringAfterLast(':')
        .replace(camelBoundary, "$1_$2").lowercase(Locale.ROOT)
        .split(tokenSeparator).filter { it.isNotEmpty() }

    @JvmStatic
    fun exclude(sender: String?, body: String?): Boolean {
        val from = sender.orEmpty().trim().lowercase(Locale.ROOT)
        val value = body.orEmpty().trim()
        val normalizedBody = value.lowercase(Locale.ROOT)
        if (from == "forward post" || from.startsWith("forward post ") ||
            from == "voice message" || from.startsWith("voice message ") ||
            from == "shared post" || from == "video attachment" ||
            normalizedBody.startsWith("forward post") ||
            normalizedBody.startsWith("forwarded post") ||
            normalizedBody.startsWith("shared post")) return true
        return link.containsMatchIn(value) || attachment.matches(value)
    }

    @JvmStatic
    fun isMediaNode(viewId: String?, className: String?, text: String?, description: String?): Boolean =
        isMediaNode(viewId, className, text, description, null, null)

    @JvmStatic
    fun isMediaNode(viewId: String?, className: String?, text: String?, description: String?, parentId: String?, parentClass: String?): Boolean {
        val ids = tokens(viewId.orEmpty())
        val parent = tokens(parentId.orEmpty())
        val classLeaf = className.orEmpty().substringAfterLast('.')
        val parentClassLeaf = parentClass.orEmpty().substringAfterLast('.')
        val accessible = description.orEmpty().trim()
        val parentHasMedia = parent.any { it in parentMediaTokens } ||
            parentClassLeaf in mediaClasses || parentClassLeaf in imageClasses
        val avatarNode = ids.any { it in avatarTokens } ||
            parent.any { it in avatarTokens }
        val hardMedia = ids.any { it in hardMediaTokens }
        if (avatarNode && !hardMedia) return false
        if (ids.any { it in mediaIdTokens }) return true
        if (ids.any { it in imageIdTokens } &&
            (ids.any { it in messageContextTokens } ||
                classLeaf in imageClasses && (attachmentDescriptor.matches(accessible) || ids.size == 1))) return true
        val isTextNode = classLeaf.endsWith("TextView") || classLeaf in textNodeClasses
        val describedAttachment = attachmentDescriptor.matches(accessible) || attachment.matches(accessible)
        // A TextView with the same text and description is ordinary message text;
        // an otherwise empty TextView carrying only a media accessibility label is not.
        if (describedAttachment && (!isTextNode || text.orEmpty().isBlank() || accessible != text.orEmpty().trim())) return true
        if (classLeaf in mediaClasses) return true
        if (classLeaf in imageClasses && parentHasMedia) return true
        // A short media label is only structural evidence when it sits inside a known media container.
        if (parentHasMedia && attachmentDescriptor.matches(text.orEmpty().trim())) return true
        return false
    }
}
