package com.myanmar.ledger2d.feature.main

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader

/**
 * Precompose the approved artwork into one opaque, text-free 1080x1920 image.
 * The central background's baked red bottom wave is deliberately excluded.
 * Alpha feathering affects only the decorative layer, never transaction text.
 */
internal fun buildVoucherMasterBackground(art: VoucherArtwork): Bitmap {
    val result = Bitmap.createBitmap(VoucherRenderer.width, VoucherRenderer.height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(result)
    val w = result.width.toFloat()
    val h = result.height.toFloat()
    val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    fun gradient(y0: Float, y1: Float, vararg colors: Int): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, y0, 0f, y1, colors, null, Shader.TileMode.CLAMP)
        }
    fun available(b: Bitmap?): Boolean = b != null && !b.isRecycled && b.width > 0 && b.height > 0
    fun feather(rect: RectF, start: Float, end: Float, fadeOut: Boolean, draw: () -> Unit) {
        val save = canvas.saveLayer(rect, null)
        draw()
        val mask = gradient(start, end,
            if (fadeOut) Color.WHITE else Color.TRANSPARENT,
            if (fadeOut) Color.TRANSPARENT else Color.WHITE).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        }
        canvas.drawRect(rect, mask)
        canvas.restoreToCount(save)
    }
    fun panorama(bitmap: Bitmap, rect: RectF) {
        val slices = VoucherArtGeometry.panorama(bitmap.width, bitmap.height, rect.width(), rect.height())
        if (slices.isEmpty()) {
            val fit = VoucherArtGeometry.fit(bitmap.width, bitmap.height, rect.width(), rect.height(), cover = true)
            canvas.save()
            canvas.clipRect(rect)
            canvas.drawBitmap(bitmap, null, RectF(rect.left+fit.left, rect.top+fit.top,
                rect.left+fit.right, rect.top+fit.bottom), imagePaint)
            canvas.restore()
        } else for (slice in slices) {
            canvas.drawBitmap(bitmap, Rect(slice.sourceLeft, 0, slice.sourceRight, bitmap.height),
                RectF(rect.left+slice.left, rect.top, rect.left+slice.right, rect.bottom), imagePaint)
        }
    }
    try {
        canvas.drawColor(0xffffedf5.toInt())
        canvas.drawRect(0f, 0f, w, h, gradient(0f,h,0xffffd4e6.toInt(),0xfffff8fb.toInt(),0xfffbe0eb.toInt()))
        art.background?.takeIf { available(it) }?.let { bg ->
            val crop = (bg.height * VoucherArtGeometry.BACKGROUND_CROP_FRACTION).toInt().coerceIn(1,bg.height)
            val body = RectF(0f,0f,w,1810f)
            feather(body, 1470f, 1810f, true) {
                canvas.drawBitmap(bg, Rect(0,0,bg.width,crop), body, imagePaint)
            }
        }
        val header = RectF(0f,0f,w,VoucherArtGeometry.HEADER_BLEND_END)
        feather(header, VoucherArtGeometry.HEADER_BLEND_START, header.bottom, true) {
            canvas.drawRect(header,gradient(0f,header.bottom,0xff69001e.toInt(),0xffb3083a.toInt(),0xff800023.toInt()))
            art.header?.takeIf { available(it) }?.let { panorama(it,header) }
            canvas.drawRect(header,Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f,0f,w,0f,intArrayOf(Color.TRANSPARENT,Color.argb(55,72,0,20),Color.TRANSPARENT),null,Shader.TileMode.CLAMP)
            })
        }
        val footer = RectF(0f,VoucherArtGeometry.FOOTER_BLEND_START,w,h)
        feather(footer,footer.top,VoucherArtGeometry.FOOTER_BLEND_END,false) {
            art.footer?.takeIf { available(it) }?.let {
                // Full-width native aspect, bottom anchored: substantially larger blossoms.
                val nativeHeight = w * it.height / it.width
                val dest = RectF(0f,h-nativeHeight,w,h)
                // Extend the upper artwork colour into the feather area if needed.
                canvas.drawRect(footer,gradient(footer.top,h,0xffffedf5.toInt(),0xfff8cee1.toInt()))
                canvas.drawBitmap(it,null,dest,imagePaint)
            } ?: run {
                val waves = Path().apply {
                    moveTo(0f,1852f); cubicTo(185f,1765f,365f,1930f,578f,1870f)
                    cubicTo(760f,1810f,920f,1860f,w,1808f)
                    lineTo(w,h); lineTo(0f,h); close()
                }
                canvas.drawPath(waves,gradient(1800f,h,0xfff7a5c2.toInt(),0xffbc0c45.toInt(),0xff770121.toInt()))
            }
        }
        return result
    } catch (error: Throwable) {
        result.recycle()
        throw error
    }
}
