package com.myanmar.ledger2d.feature.main

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.BlurMaskFilter
import android.graphics.Color
import android.graphics.Paint
import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.myanmar.ledger2d.core.database.BetEntryWithLines
import com.myanmar.ledger2d.core.model.DrawSession
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

/**
 * The only source for both the on-screen preview and exported JPEGs.
 * Fixed 9:16 portrait page, irrespective of the phone's UI density.
 */
internal data class VoucherRecord(val id: Long, val source: String, val digits: Int, val amount: Long)

internal data class VoucherDocument(
    val customer: String,
    val date: LocalDate,
    val session: DrawSession,
    val records: List<VoucherRecord>,
) {
    val totalDigits: Long = records.sumOf { it.digits.toLong() }
    val totalAmount: Long = records.fold(0L) { sum, row -> Math.addExact(sum, row.amount) }
}

internal fun voucherDocument(
    name: String,
    date: LocalDate,
    session: DrawSession,
    records: List<BetEntryWithLines>,
): VoucherDocument {
    val ordered = betEntriesInSubmissionOrder(records)
    return VoucherDocument(
        customer = name,
        date = date,
        session = session,
        records = ordered.map { record ->
            VoucherRecord(
                id = record.entry.id,
                source = transactionDisplayText(record.entry.inputFormat, record.entry.sourceText),
                digits = record.lines.size,
                amount = betEntryAmount(record),
            )
        },
    )
}

internal class VoucherRenderer(
    val document: VoucherDocument,
    // Optional to keep existing renderer tests and external callers compatible.
    // The preview injects the bundled Noto Sans Myanmar UI typeface.
    private val sourceTypeface: Typeface? = null,
    private val headerPhoto: Bitmap? = null,
    private val artwork: VoucherArtwork = VoucherArtwork(),
) {
    companion object {
        const val width = 1080
        const val height = 1920
        private const val tableLeft = 44f
        private const val tableRight = 1036f
        private const val tableTop = 445f
        private const val tableBottom = VoucherArtGeometry.TABLE_BOTTOM
        private const val dataTop = 568
        private const val dataBottom = 1664
        private const val betTextX = 198f
        private const val betTextWidth = 495
        private const val qtyRight = 813f
        private const val amountRight = 1003f
        private val background = Color.rgb(255, 239, 246)
        private val ink = Color.rgb(29, 27, 29)
        private val muted = Color.rgb(107, 100, 103)
        private val brand = Color.rgb(146, 20, 55)
        private val accent = Color.rgb(213, 59, 65)
        private val border = Color.rgb(244, 204, 221)
        private val rule = Color.rgb(237, 188, 209)
    }

    private val betTextPaint = textPaint(30f, ink).apply {
        if (sourceTypeface != null) typeface = sourceTypeface
    }
    private val rows: List<StaticLayout> = document.records.map { sourceLayout(it.source) }
    val pages: List<VoucherPage> = VoucherPaginator.paginate(
        rows.map { layout ->
            VoucherMeasuredRow((0 until layout.lineCount).map { line ->
                layout.getLineBottom(line) - layout.getLineTop(line)
            })
        },
        capacity = dataBottom - dataTop,
    )

    // One immutable, text-free master is shared across preview and every exported page.
    internal val masterBackground: Bitmap by lazy { buildVoucherMasterBackground(artwork) }

    val pageCount: Int get() = pages.size

    internal fun showsTotals(pageIndex: Int): Boolean {
        require(pageIndex in pages.indices)
        return pageIndex == pages.lastIndex
    }

    fun render(pageIndex: Int): Bitmap {
        require(pageIndex in pages.indices)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            canvas.drawBitmap(masterBackground, 0f, 0f, null)
            drawHeader(canvas)
            drawTable(canvas, pageIndex)
            drawPageIndex(canvas, pageIndex)
            return bitmap
        } catch (error: Throwable) {
            bitmap.recycle()
            throw error
        }
    }

    private fun drawWatermark(canvas: Canvas) {
        // One centered, faint watermark behind the rows, never on top of text.
        val area = RectF(296f, 910f, 784f, 1154f)
        if (drawArtFit(canvas, artwork.watermark, area, alpha = 26)) return
        val style = textPaint(35f, Color.argb(16, 165, 24, 73), bold = true)
        style.textAlign = Paint.Align.CENTER
        canvas.save()
        canvas.rotate(-21f, 540f, 1042f)
        canvas.drawText("Cherry's 2D Ledger", 540f, 1042f, style)
        canvas.restore()
        drawCherryMark(canvas, 540f, 1090f, 30f, Color.argb(16, 165, 24, 73))
    }

    private fun drawHeader(canvas: Canvas) {
        val brandTitle = textPaint(56f, Color.WHITE, bold = true).apply { textAlign = Paint.Align.CENTER }
        fittedText(canvas, "Cherry's 2D Ledger", 540f, 111f, 615f, brandTitle, 36f)
        val label = textPaint(35f, Color.WHITE, bold = true).apply { textAlign = Paint.Align.CENTER }
        fittedText(canvas, "ဘောင်ချာဖြတ်ပိုင်း", 540f, 174f, 560f, label, 26f)
        stroke(canvas, 380f, 201f, 515f, 201f, 0xfff9c1d4.toInt(), 2f)
        stroke(canvas, 565f, 201f, 700f, 201f, 0xfff9c1d4.toInt(), 2f)
        drawCherryMark(canvas, 540f, 204f, 15f, 0xffffd6e3.toInt())

        drawJpegProfileAvatar(canvas, headerPhoto, left = 54f, top = 248f, diameter = 104f)
        stroke(canvas, 174f, 260f, 174f, 342f, brand, 2f)
        val customerLayout = customerHeaderLayout()
        canvas.save()
        canvas.translate(194f, 255f + ((92 - minOf(92, customerLayout.height)) / 2f))
        if (customerLayout.height > 92) canvas.scale(1f, 92f / customerLayout.height)
        customerLayout.draw(canvas)
        canvas.restore()

        val datePill = RectF(191f, 365f, 889f, 429f)
        glossyPill(canvas, datePill, 32f, light = true)
        val calendarBadge = RectF(198f, 370f, 278f, 424f)
        canvas.drawRoundRect(calendarBadge, 27f, 27f, paint(Color.argb(150, 255, 255, 255)))
        drawCalendar(canvas, 238f, 396f)
        val month = document.date.monthValue
        val title = "${document.date.dayOfMonth}.$month.${document.date.year % 100} " +
            if (document.session == DrawSession.MORNING) "မနက်အကြိမ် စာရင်း" else "ညနေအကြိမ် စာရင်း"
        val dateStyle = textPaint(36f, brand, bold = true).apply { textAlign = Paint.Align.CENTER }
        fittedText(canvas, title, 580f, 410f, 580f, dateStyle, 24f)
    }

    private fun drawTable(canvas: Canvas, pageIndex: Int) {
        val card = RectF(tableLeft, tableTop, tableRight, tableBottom)
        softShadow(canvas, card, 46f, 9f, 16f, Color.argb(65, 175, 32, 88))
        canvas.drawRoundRect(card, 46f, 46f,
            gradient(tableLeft, tableTop, tableRight, tableBottom,
                0xfafffcfe.toInt(), 0xf6fff7fb.toInt(), 0xfafffcfe.toInt()))
        canvas.drawRoundRect(card, 46f, 46f,
            gradient(card.left, card.top, card.left, card.bottom,
                Color.WHITE, 0xfff4ccd9.toInt(), Color.WHITE).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3f
            })
        drawWatermark(canvas)
        val headingCard = RectF(tableLeft + 17f, 465f, tableRight - 17f, 546f)
        canvas.drawRoundRect(headingCard, 36f, 36f,
            gradient(headingCard.left, headingCard.top, headingCard.right, headingCard.bottom,
                0xfff9c9dd.toInt(), 0xffffeaf2.toInt(), 0xfff4c3d7.toInt()))
        val heading = textPaint(31f, brand, bold = true)
        canvas.drawText("စဉ်", 87f, 518f, heading)
        canvas.drawText("ထိုးကွက်", betTextX, 518f, heading)
        val headRight = textPaint(29f, brand, bold = true, rightAligned = true)
        canvas.drawText("ကွက်ရေ", qtyRight, 518f, headRight)
        canvas.drawText("ထိုးကြေး", amountRight, 518f, headRight)
        stroke(canvas, tableLeft + 25, 549f, tableRight - 25, 549f, rule, 2f)

        var y = dataTop.toFloat()
        for (slice in pages[pageIndex].slices) {
            val record = document.records[slice.rowIndex]
            val number = if (slice.firstLine == 0) (slice.rowIndex + 1).toString() else "ဆက်"
            canvas.drawText(number, 91f, y + 52f, textPaint(30f, ink, bold = slice.firstLine == 0))
            val layout = rows[slice.rowIndex]
            val textTop = y + VoucherPaginator.rowTopPadding
            val visualTop = layout.getLineTop(slice.firstLine)
            val visualBottom = layout.getLineBottom(slice.untilLine - 1)
            canvas.save()
            // Myanmar above/below-base vowel marks can extend beyond the
            // glyph's tight line bounds; reserve ink overflow inside the row.
            canvas.clipRect(betTextX, textTop - 8f, betTextX + betTextWidth,
                textTop + visualBottom - visualTop + 8f)
            canvas.translate(betTextX, textTop - visualTop)
            layout.draw(canvas)
            canvas.restore()

            // Only the final fragment of a very long entry shows Qty and Amount.
            if (slice.untilLine == layout.lineCount) {
                val baseline = y + slice.height / 2f + 10f
                val digits = textPaint(29f, ink, rightAligned = true)
                val amount = textPaint(29f, brand, bold = true, rightAligned = true)
                canvas.drawText(record.digits.toString(), qtyRight, baseline, digits)
                fittedRightText(canvas, number(record.amount), amountRight, baseline, 170f, amount, 23f)
            }
            y += slice.height
            stroke(canvas, tableLeft + 27, y, tableRight - 27, y, rule, 1.7f)
        }
        if (showsTotals(pageIndex)) drawTotals(canvas)
    }

    private fun drawTotals(canvas: Canvas) {
        // Keep the existing reserved final-page region; no row may overlap it.
        val area = RectF(72f, VoucherArtGeometry.TOTAL_TOP, 1008f, VoucherArtGeometry.TOTAL_BOTTOM)
        glossyPill(canvas, area, 32f, light = true)
        canvas.drawText("စုစုပေါင်း", 105f, 1726f, textPaint(29f, brand, bold = true))
        fittedText(canvas, "ကွက်ရေ ${document.totalDigits}", 105f, 1771f, 282f,
            textPaint(32f, brand, bold = true), 18f)
        val amountArea = RectF(404f, 1689f, 990f, 1788f)
        glossyPill(canvas, amountArea, 26f, light = false)
        // Keep distinct vertical bands, including Myanmar above/below-base marks.
        val label = textPaint(21f, 0xffffdfeb.toInt()).apply { textAlign = Paint.Align.CENTER }
        fittedBandText(canvas, "စုစုပေါင်းထိုးကြေး", amountArea.centerX(), 1695f, 1724f,
            amountArea.width() - 34f, label)
        drawGrandAmount(canvas, amountArea, number(document.totalAmount))
    }

    /** Keep the Latin digits large even when the Myanmar currency glyph has tall marks. */
    private fun drawGrandAmount(canvas: Canvas, area: RectF, digits: String) {
        val numberStyle = textPaint(60f, Color.WHITE, bold = true).apply {
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        val currencyStyle = textPaint(27f, Color.WHITE, bold = true)
        val unit = "ကျပ်"
        val gap = 11f
        val availableWidth = area.width() - 44f
        val bounds = android.graphics.Rect()
        numberStyle.getTextBounds(digits, 0, digits.length, bounds)
        val top = 1728f
        val bottom = 1781f
        val availableHeight = bottom - top - 4f
        if (bounds.height() > availableHeight) {
            numberStyle.textSize *= availableHeight / bounds.height()
        }
        val unitBounds = android.graphics.Rect()
        currencyStyle.getTextBounds(unit, 0, unit.length, unitBounds)
        if (unitBounds.height() > availableHeight) {
            currencyStyle.textSize *= availableHeight / unitBounds.height()
            currencyStyle.getTextBounds(unit, 0, unit.length, unitBounds)
        }
        val remaining = availableWidth - currencyStyle.measureText(unit) - gap
        if (numberStyle.measureText(digits) > remaining) {
            numberStyle.textSize *= remaining / numberStyle.measureText(digits)
        }
        numberStyle.getTextBounds(digits, 0, digits.length, bounds)
        val numberWidth = numberStyle.measureText(digits)
        val unitWidth = currencyStyle.measureText(unit)
        val startX = area.centerX() - (numberWidth + gap + unitWidth) / 2f
        val baseline = if (bounds.height() > 0)
            (top + bottom - bounds.top - bounds.bottom) / 2f
        else (top + bottom - numberStyle.ascent() - numberStyle.descent()) / 2f
        canvas.drawText(digits, startX, baseline, numberStyle)
        // Align the smaller suffix with the amount, but protect its descenders.
        val unitBaseline = baseline.coerceIn(top - unitBounds.top, bottom - unitBounds.bottom)
        canvas.drawText(unit, startX + numberWidth + gap, unitBaseline, currencyStyle)
    }

    private fun drawPageIndex(canvas: Canvas, pageIndex: Int) {
        val pill = RectF(364f, 1825f, 716f, 1884f)
        // Ivory ornaments with a subtle burgundy outline remain legible
        // on both the pale and saturated parts of the satin wave.
        val ivory = 0xfffff3e5.toInt()
        val dark = 0xff8c1539.toInt()
        for ((left, right) in listOf(193f to 281f, 799f to 866f)) {
            stroke(canvas, left, 1854f, right, 1854f, dark, 4f)
            stroke(canvas, left, 1854f, right, 1854f, ivory, 1.8f)
        }
        for (x in listOf(320f, 760f)) {
            drawCherryMark(canvas, x, 1855f, 23f, dark)
            drawCherryMark(canvas, x, 1854f, 20f, ivory)
        }
        glossyPill(canvas, pill, 29f, light = false)
        val footer = textPaint(27f, Color.WHITE, bold = true).apply { textAlign = Paint.Align.CENTER }
        fittedText(canvas, "စာမျက်နှာ ${pageIndex + 1} / $pageCount", 540f, 1865f, 320f, footer, 18f)
    }

    /** Cover only the background; watermark is fitted, never stretched. */
    private fun drawArtFit(canvas: Canvas, bitmap: Bitmap?, rect: RectF,
        alpha: Int = 255, cover: Boolean = false): Boolean {
        if (bitmap == null || bitmap.isRecycled) return false
        val box = VoucherArtGeometry.fit(bitmap.width, bitmap.height, rect.width(), rect.height(), cover)
        val dest = RectF(rect.left + box.left, rect.top + box.top,
            rect.left + box.right, rect.top + box.bottom)
        canvas.save()
        canvas.clipRect(rect)
        canvas.drawBitmap(bitmap, null, dest,
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.alpha = alpha })
        canvas.restore()
        return true
    }

    private fun drawCalendar(canvas: Canvas, x: Float, y: Float) {
        val outline = paint(brand, 3.5f).apply { strokeCap = Paint.Cap.ROUND }
        canvas.drawRoundRect(RectF(x-19f, y-17f, x+19f, y+18f), 5f, 5f, outline)
        canvas.drawLine(x-18f, y-6f, x+18f, y-6f, outline)
        canvas.drawLine(x-10f, y-22f, x-10f, y-11f, outline)
        canvas.drawLine(x+10f, y-22f, x+10f, y-11f, outline)
        for (dy in listOf(2f, 10f)) for (dx in listOf(-9f, 0f, 9f)) {
            canvas.drawCircle(x+dx, y+dy, 2.1f, paint(brand))
        }
    }

    private fun softShadow(canvas: Canvas, rect: RectF, radius: Float,
        offsetY: Float, blur: Float, color: Int) {
        val shadow = RectF(rect).apply { offset(0f, offsetY) }
        canvas.drawRoundRect(shadow, radius, radius, paint(color).apply {
            maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
        })
    }

    private fun fittedBandText(canvas: Canvas, text: String, x: Float, top: Float, bottom: Float,
        maxWidth: Float, style: TextPaint) {
        // Measure visible glyph bounds instead of the font's tallest possible
        // glyphs, so an ordinary total stays large while Myanmar marks fit.
        val bounds = android.graphics.Rect()
        style.getTextBounds(text, 0, text.length, bounds)
        val available = bottom - top - 4f
        if (bounds.height() > available) style.textSize *= available / bounds.height()
        val measured = style.measureText(text)
        if (measured > maxWidth && measured > 0f) style.textSize *= maxWidth / measured
        style.getTextBounds(text, 0, text.length, bounds)
        val baseline = if (bounds.height() > 0)
            (top + bottom - bounds.top - bounds.bottom) / 2f
        else (top + bottom - style.ascent() - style.descent()) / 2f
        canvas.drawText(text, x, baseline, style)
    }

    /** Monochrome cherry seal; no platform emoji/font variation. */
    private fun drawCherryMark(canvas: Canvas, x: Float, y: Float, size: Float, color: Int) {
        val stems = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = size * .075f
            strokeCap = Paint.Cap.ROUND
        }
        val path = Path().apply {
            moveTo(x - size * .35f, y)
            quadTo(x - size * .22f, y - size * .63f, x + size * .07f, y - size * .98f)
            moveTo(x + size * .35f, y)
            quadTo(x + size * .30f, y - size * .65f, x + size * .07f, y - size * .98f)
        }
        canvas.drawPath(path, stems)
        val leaf = Path().apply {
            moveTo(x + size * .07f, y - size * .98f)
            quadTo(x + size * .47f, y - size * 1.22f, x + size * .70f, y - size * .97f)
            quadTo(x + size * .42f, y - size * .69f, x + size * .07f, y - size * .98f)
            close()
        }
        val fill = paint(color)
        canvas.drawPath(leaf, fill)
        canvas.drawCircle(x - size * .35f, y, size * .32f, fill)
        canvas.drawCircle(x + size * .35f, y, size * .32f, fill)
    }

    private fun gradient(x1: Float, y1: Float, x2: Float, y2: Float, vararg colors: Int): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(x1, y1, x2, y2, colors, null, Shader.TileMode.CLAMP)
        }

    private fun glossyPill(canvas: Canvas, rect: RectF, radius: Float, light: Boolean) {
        softShadow(canvas, rect, radius, 5f, if (light) 9f else 5f,
            Color.argb(if (light) 42 else 45, 112, 3, 39))
        val colors = if (light) intArrayOf(0xfffffcfe.toInt(), 0xffffe6f0.toInt(), 0xfff6ccde.toInt())
            else intArrayOf(0xffed477d.toInt(), 0xffb50942.toInt(), 0xff750321.toInt())
        canvas.drawRoundRect(rect, radius, radius, gradient(rect.left, rect.top, rect.left, rect.bottom, *colors))
        canvas.drawRoundRect(rect, radius, radius, paint(if (light) Color.WHITE else 0xfff57da4.toInt(), 2f))
        val highlight = RectF(rect.left + 7, rect.top + 4, rect.right - 7, rect.top + rect.height() * .30f)
        canvas.drawRoundRect(highlight, radius * .65f, radius * .65f,
            gradient(highlight.left, highlight.top, highlight.left, highlight.bottom,
                Color.argb(if (light) 135 else 54, 255, 255, 255), Color.TRANSPARENT))
    }

    private fun customerHeaderLayout(): StaticLayout {
        val label = "Customer: ${document.customer}"
        var size = 34f
        var layout: StaticLayout
        do {
            val headerPaint = textPaint(size, ink, bold = true)
            layout = StaticLayout.Builder.obtain(
                label, 0, label.length, headerPaint, 824,
            ).setIncludePad(false).build()
            if (layout.height <= 92 || size <= 18f) break
            size -= 1f
        } while (true)
        return layout
    }

    private fun sourceLayout(value: String): StaticLayout =
        StaticLayout.Builder.obtain(value, 0, value.length, betTextPaint, betTextWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(true)
            .setLineSpacing(8f, 1f)
            .build()

    private fun textPaint(size: Float, color: Int, bold: Boolean = false, rightAligned: Boolean = false): TextPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = if (sourceTypeface != null) Typeface.create(sourceTypeface, if (bold) Typeface.BOLD else Typeface.NORMAL)
                else Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
            textAlign = if (rightAligned) Paint.Align.RIGHT else Paint.Align.LEFT
            isSubpixelText = true
        }

    private fun paint(color: Int, strokeWidth: Float = 0f): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = if (strokeWidth == 0f) Paint.Style.FILL else Paint.Style.STROKE
        this.strokeWidth = strokeWidth
    }

    private fun stroke(canvas: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, color: Int, thickness: Float) {
        canvas.drawLine(x1, y1, x2, y2, paint(color, thickness))
    }

    private fun fittedText(canvas: Canvas, text: String, x: Float, baseline: Float, maxWidth: Float, style: TextPaint, minSize: Float) {
        while (style.measureText(text) > maxWidth && style.textSize > minSize) style.textSize -= 1f
        // Even an exceptionally long amount/name must stay inside its bounds.
        val measured = style.measureText(text)
        if (measured > maxWidth && measured > 0f) style.textScaleX *= maxWidth / measured
        canvas.drawText(text, x, baseline, style)
    }

    private fun fittedRightText(canvas: Canvas, text: String, right: Float, baseline: Float, maxWidth: Float, style: TextPaint, minSize: Float) {
        fittedText(canvas, text, right, baseline, maxWidth, style, minSize)
    }

    private fun number(value: Long): String = NumberFormat.getIntegerInstance(Locale.US).format(value)
}
