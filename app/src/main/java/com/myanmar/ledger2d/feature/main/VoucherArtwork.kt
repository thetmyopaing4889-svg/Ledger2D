package com.myanmar.ledger2d.feature.main

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.myanmar.ledger2d.R

/** Immutable per-preview artwork. No data or typography is baked into these images. */
internal data class VoucherArtwork(
    val header: Bitmap? = null,
    val background: Bitmap? = null,
    val footer: Bitmap? = null,
    val watermark: Bitmap? = null,
)

/** Load once per renderer, off the UI thread. Missing optional artwork never blocks export. */
internal fun loadVoucherArtwork(context: Context): VoucherArtwork {
    fun asset(name: String): Bitmap? = runCatching {
        context.assets.open("voucher/$name").use { BitmapFactory.decodeStream(it) }
    }.getOrNull()
    val header = asset("header.webp") ?: runCatching {
        BitmapFactory.decodeResource(context.resources, R.drawable.cherry_header_art,
            BitmapFactory.Options().apply { inScaled = false; inSampleSize = 2 })
    }.getOrNull()
    return VoucherArtwork(header, asset("background.webp"), asset("footer.webp"), asset("watermark.png"))
}
