package com.myanmar.ledger2d.feature.main

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.myanmar.ledger2d.core.model.DrawSession
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

/**
 * Same 1080x1920 portrait page and Cherry branding as VoucherRenderer.
 * Independent renderer means the existing selected-transaction voucher is unchanged.
 */
internal class CustomerSettlementJpegRenderer(
    val document: CustomerSettlementDocument,
    sourceTypeface: Typeface? = null,
    private val headerPhoto: Bitmap? = null,
    private val artwork: VoucherArtwork = VoucherArtwork(),
) {
    companion object {
        const val width = 1080
        const val height = 1920
        private const val sourceX = 131f
        private const val sourceWidth = 320
        private const val bodyTop = 560
        private const val bodyBottom = 1780
        private const val bodyCapacity = bodyBottom - bodyTop
        private const val headerHeight = 68
        private const val footerHeight = 62
        private const val totalHeight = 74
        private const val minRowHeight = 65
        private val ink = Color.rgb(29, 27, 29)
        private val muted = Color.rgb(107, 100, 103)
        private val brand = Color.rgb(146, 20, 55)
        private val rule = Color.rgb(213, 204, 207)
        private val subtotalBack = Color.rgb(255, 243, 217)
        private val subtotalText = Color.rgb(149, 96, 27)
        private const val SUMMARY_AMOUNT_TOP = 1410f
        private const val SUMMARY_AMOUNT_BOTTOM = 1660f
    }

    private sealed interface Item {
        val height: Int
        data class Session(val draw: CustomerSettlementDraw, val continued: Boolean) : Item {
            override val height = headerHeight
        }
        data class Entry(
            val row: CustomerSettlementRow, val number: Int,
            val first: Int, val until: Int, override val height: Int,
        ) : Item
        data class Subtotal(val draw: CustomerSettlementDraw) : Item {
            override val height = footerHeight
        }
        data object Total : Item {
            override val height = totalHeight
        }
    }

    private val sourcePaint = textPaint(24f, ink).apply {
        if (sourceTypeface != null) typeface = sourceTypeface
    }
    private val textLayouts: Map<Long, StaticLayout> = document.draws.flatMap { it.rows }
        .associate { it.id to sourceLayout(it.source) }
    private val pages: List<List<Item>> = paginate()
    internal val masterBackground: Bitmap by lazy { buildVoucherMasterBackground(artwork) }
    /** Last page is always a separate money-settlement summary. */
    val pageCount: Int get() = pages.size + 1

    internal fun isSummary(page: Int) = page == pageCount - 1
    internal fun pageEntryIds(page: Int): List<Long> = pages[page]
        .filterIsInstance<Item.Entry>().filter { it.first == 0 }.map { it.row.id }

    fun render(pageIndex: Int): Bitmap {
        require(pageIndex in 0 until pageCount)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            canvas.drawBitmap(masterBackground, 0f, 0f, null)
            drawHeader(canvas, isSummary(pageIndex))
            if (isSummary(pageIndex)) drawSummary(canvas) else drawRows(canvas, pages[pageIndex])
            drawPageIndex(canvas, pageIndex)
            return bitmap
        } catch (error: Throwable) {
            bitmap.recycle()
            throw error
        }
    }

    private fun paginate(): List<List<Item>> {
        val result = mutableListOf<List<Item>>()
        var page = mutableListOf<Item>()
        var used = 0
        fun nextPage() {
            if (page.isNotEmpty()) result += page.toList()
            page = mutableListOf()
            used = 0
        }
        fun add(item: Item) {
            require(item.height + used <= bodyCapacity)
            page += item
            used += item.height
        }
        fun ensureSpace(height: Int, draw: CustomerSettlementDraw? = null) {
            if (used + height > bodyCapacity) {
                nextPage()
                if (draw != null) add(Item.Session(draw, continued = true))
            }
        }

        var sequence = 0
        document.draws.forEach { draw ->
            ensureSpace(headerHeight + minRowHeight)
            add(Item.Session(draw, continued = false))
            draw.rows.forEach { row ->
                sequence++
                val layout = requireNotNull(textLayouts[row.id])
                val full = rowHeight(layout, 0, layout.lineCount)
                if (full <= bodyCapacity - headerHeight) {
                    ensureSpace(full, draw)
                    add(Item.Entry(row, sequence, 0, layout.lineCount, full))
                } else {
                    // A single Messenger entry may be longer than a whole JPEG page.
                    if (used > headerHeight) {
                        nextPage()
                        add(Item.Session(draw, continued = true))
                    }
                    var first = 0
                    while (first < layout.lineCount) {
                        var until = first
                        while (until < layout.lineCount &&
                            rowHeight(layout, first, until + 1) <= bodyCapacity - used
                        ) until++
                        if (until == first) {
                            nextPage()
                            add(Item.Session(draw, continued = true))
                            continue
                        }
                        add(Item.Entry(row, sequence, first, until, rowHeight(layout, first, until)))
                        first = until
                        if (first < layout.lineCount) {
                            nextPage()
                            add(Item.Session(draw, continued = true))
                        }
                    }
                }
            }
            ensureSpace(footerHeight, draw)
            add(Item.Subtotal(draw))
        }
        ensureSpace(totalHeight)
        add(Item.Total)
        nextPage()
        return result
    }

    private fun rowHeight(layout: StaticLayout, first: Int, until: Int): Int {
        require(first < until)
        val textHeight = layout.getLineBottom(until - 1) - layout.getLineTop(first)
        return maxOf(minRowHeight, 14 + textHeight + 16)
    }

    private fun drawWatermark(canvas: Canvas, cy: Float) {
        val mark = artwork.watermark
        if (mark != null && !mark.isRecycled && mark.width > 0 && mark.height > 0) {
            val fit = VoucherArtGeometry.fit(mark.width, mark.height, 488f, 244f)
            canvas.drawBitmap(mark, null, RectF(296f + fit.left, cy - 122f + fit.top,
                296f + fit.right, cy - 122f + fit.bottom),
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = 26 })
        } else {
            val p = textPaint(35f, Color.argb(16, 165, 24, 73), true).apply { textAlign = Paint.Align.CENTER }
            canvas.save()
            canvas.rotate(-21f, 540f, cy)
            canvas.drawText("Cherry's 2D Ledger", 540f, cy, p)
            canvas.restore()
        }
    }

    private fun drawHeader(canvas: Canvas, summary: Boolean) {
        centeredText(canvas, "Cherry's 2D Ledger", 540f, 111f, 615f, 56f, Color.WHITE)
        centeredText(canvas, if (summary) "ငွေစာရင်းရှင်းတမ်း" else "စာရင်းရှင်းတမ်း — ထိုးကွက်စာရင်း",
            540f, 174f, 620f, 33f, Color.WHITE)
        stroke(canvas, 380f, 201f, 515f, 201f, 0xfff9c1d4.toInt(), 2f)
        stroke(canvas, 565f, 201f, 700f, 201f, 0xfff9c1d4.toInt(), 2f)
        cherryMark(canvas, 540f, 204f, 0xffffd6e3.toInt())
        drawJpegProfileAvatar(canvas, headerPhoto, left = 54f, top = 248f, diameter = 104f)
        stroke(canvas, 174f, 260f, 174f, 342f, brand, 2f)
        val label = "Customer: ${document.customerName}"
        var size = 38f
        var layout: StaticLayout
        do {
            layout = StaticLayout.Builder.obtain(label, 0, label.length, textPaint(size, brand, true), 824)
                .setIncludePad(false).build()
            if (layout.height <= 92 || size <= 18f) break
            size -= 1f
        } while (true)
        canvas.save()
        canvas.translate(194f, 255f + (92 - minOf(92, layout.height)) / 2f)
        if (layout.height > 92) canvas.scale(1f, 92f / layout.height)
        layout.draw(canvas)
        canvas.restore()
        val range = document.range
        val dates = if (range.start == range.end) niceDate(range.start)
            else "${niceDate(range.start)} မှ ${niceDate(range.end)} အထိ"
        val pill = RectF(130f, 365f, 950f, 429f)
        glossy(canvas, pill, 32f, false)
        calendar(canvas, 183f, 396f)
        centeredText(canvas, dates, 570f, 410f, 684f, 36f, brand)
    }

    private fun drawRows(canvas: Canvas, items: List<Item>) {
        val card = RectF(44f, 445f, 1036f, 1808f)
        glass(canvas, card)
        drawWatermark(canvas, 1042f)
        glossy(canvas, RectF(58f, 465f, 1022f, 539f), 24f, true)
        val left = textPaint(24f, Color.WHITE, true)
        val right = textPaint(23f, Color.WHITE, true, rightAligned = true)
        canvas.drawText("စဉ်", 64f, 514f, left)
        canvas.drawText("ထိုးကွက်", sourceX, 514f, left)
        canvas.drawText("ကွက်", 520f, 514f, right)
        canvas.drawText("ထိုးငွေ", 658f, 514f, right)
        fittedRightText(canvas, "ပေါက်ကြေး(ထွက်)", 857f, 514f, 185f, right, 17f)
        canvas.drawText("လျော်ငွေ", 1015f, 514f, right)
        stroke(canvas, 60f, 541f, 1018f, 541f, rule, 2f)

        var y = bodyTop.toFloat()
        items.forEach { item ->
            when (item) {
                is Item.Session -> {
                    canvas.drawRoundRect(RectF(58f, y + 3f, 1022f, y + item.height - 5f),
                        13f, 13f, gradient(y, y + item.height, 0xffffe7f0.toInt(), 0xfff8cbdc.toInt()))
                    val text = niceDate(item.draw.date) + " " +
                        if (item.draw.session == DrawSession.MORNING) "မနက်အကြိမ်" else "ညနေအကြိမ်"
                    canvas.drawText(text + if (item.continued) " (ဆက်)" else "",
                        76f, y + 44f, textPaint(28f, brand, true))
                }
                is Item.Entry -> {
                    val layout = requireNotNull(textLayouts[item.row.id])
                    if (item.first == 0) {
                        canvas.drawText(item.number.toString(), 68f, y + 40f, textPaint(23f, ink, true))
                    } else canvas.drawText("ဆက်", 62f, y + 39f, textPaint(20f, muted))
                    val visibleTop = layout.getLineTop(item.first)
                    val visibleBottom = layout.getLineBottom(item.until - 1)
                    canvas.save()
                    // Leave ink overhang for Myanmar stacked letters and
                    // above/below-base marks within the measured row padding.
                    canvas.clipRect(sourceX, y + 6f, sourceX + sourceWidth,
                        y + 14f + visibleBottom - visibleTop + 8f)
                    canvas.translate(sourceX, y + 14f - visibleTop)
                    layout.draw(canvas)
                    canvas.restore()
                    if (item.until == layout.lineCount) {
                        val baseline = y + item.height / 2f + 8f
                        val rightData = textPaint(22f, ink, rightAligned = true)
                        val boldData = textPaint(22f, brand, true, rightAligned = true)
                        canvas.drawText(item.row.digits.toString(), 520f, baseline, rightData)
                        fittedRightText(canvas, number(item.row.bet), 658f, baseline, 130f, boldData, 17f)
                        val winning = number(item.row.winningStake) + "(" + item.row.winner + ")"
                        fittedRightText(canvas, winning, 857f, baseline, 186f, rightData, 15f)
                        fittedRightText(canvas, number(item.row.payout), 1015f, baseline, 150f, boldData, 15f)
                    }
                    stroke(canvas, 60f, y + item.height, 1018f, y + item.height, rule, 1.3f)
                }
                is Item.Subtotal -> {
                    canvas.drawRoundRect(RectF(58f, y + 2f, 1022f, y + item.height - 2f), 14f, 14f,
                        gradient(y, y + item.height, subtotalBack, 0xffffdf9e.toInt()))
                    drawTotalsRow(canvas, "Subtotal", item.draw.digits, item.draw.bet,
                        item.draw.winningStake, item.draw.payout, y, subtotalText)
                }
                Item.Total -> {
                    glossy(canvas, RectF(58f, y + 2f, 1022f, y + item.height - 2f), 15f, true)
                    drawTotalsRow(canvas, "TOTAL", document.digits, document.totalBet,
                        document.totalWinningStake, document.totalPayout, y + 5f, Color.WHITE)
                }
            }
            y += item.height
        }
    }

    private fun drawTotalsRow(
        canvas: Canvas, label: String, digits: Long, bet: Long, winning: Long, payout: Long,
        top: Float, color: Int,
    ) {
        val baseline = top + 41f
        canvas.drawText(label, 75f, baseline, textPaint(25f, color, true))
        val right = textPaint(23f, color, true, rightAligned = true)
        canvas.drawText(digits.toString(), 520f, baseline, right)
        fittedRightText(canvas, number(bet), 658f, baseline, 130f, right, 16f)
        fittedRightText(canvas, number(winning), 857f, baseline, 186f, right, 16f)
        fittedRightText(canvas, number(payout), 1015f, baseline, 150f, right, 15f)
    }

    private data class SummaryRow(val icon: Int, val label: String, val value: String, val emphasis: Boolean = false)

    // One master layout for both rebate modes; only the optional row is omitted.
    private fun summaryRows(): List<SummaryRow> = buildList {
        add(SummaryRow(0, "စုစုပေါင်းထိုးကြေး", number(document.totalBet)))
        add(SummaryRow(1, "ပေါက်ကြေး (" + number(document.totalWinningStake) + ") အတွက်\nလျော်ငွေ (−)", number(document.totalPayout)))
        document.rebateBasisPoints?.let {
            val percent = BigDecimal.valueOf(it.toLong(), 2).stripTrailingZeros().toPlainString()
            add(SummaryRow(2, "ကော်မရှင်ခ (" + percent + "%) (−)", number(document.rebateAmount)))
        }
        add(SummaryRow(3, "စုစုပေါင်းနှုတ်ငွေ (−)", number(document.totalDeduction)))
        add(SummaryRow(4, "စာရင်းရှင်းလင်းရန်ငွေ",
            (if (document.settlement < 0L) "−" else "") + numberAbsolute(document.settlement), true))
    }

    internal fun summaryRowCount(): Int = summaryRows().size
    internal fun summaryAmountBounds(): RectF = RectF(74f, SUMMARY_AMOUNT_TOP, 1006f, SUMMARY_AMOUNT_BOTTOM)
    internal fun settlementDirection(): String = when {
        document.settlement < 0L -> "Customer ကို ပေးရန်"
        document.settlement > 0L -> "Customer မှ ပေးရန်"
        else -> "ရရန်/ပေးရန် မရှိ"
    }

    private fun drawSummary(canvas: Canvas) {
        glass(canvas, RectF(44f, 455f, 1036f, 1704f))
        drawWatermark(canvas, 1140f)
        val rows = summaryRows()
        val top = 490f
        val rowHeight = (1370f - top) / rows.size
        rows.forEachIndexed { index, row ->
            val y = top + index * rowHeight
            val middle = y + rowHeight / 2f
            if (row.icon == 3 || row.emphasis) {
                val colors = if (row.icon == 3) intArrayOf(0xfffff7e6.toInt(), 0xffffe8c1.toInt())
                    else intArrayOf(0xffffedf4.toInt(), 0xfff9c9dc.toInt())
                canvas.drawRoundRect(RectF(66f, y + 7f, 1014f, y + rowHeight - 7f), 25f, 25f,
                    gradient(y, y + rowHeight, *colors))
            }
            glossy(canvas, RectF(85f, middle - 42f, 173f, middle + 42f), 20f, false)
            summaryIcon(canvas, row.icon, 129f, middle)
            val color = if (row.emphasis) brand else ink
            val label = row.label
            val p = textPaint(32f, color, true)
            val layout = StaticLayout.Builder.obtain(label, 0, label.length, p, 475)
                .setIncludePad(false).build()
            canvas.save()
            canvas.translate(194f, middle - layout.height / 2f)
            layout.draw(canvas)
            canvas.restore()
            fittedRightText(canvas, row.value, 988f, middle + 14f, 310f,
                textPaint(43f, color, true, true), 20f)
            stroke(canvas, 83f, y + rowHeight, 997f, y + rowHeight, rule, 1.3f)
        }
        val amount = summaryAmountBounds()
        glossy(canvas, amount, 42f, true)
        wallet(canvas, 106f, amount.top + 50f)
        stroke(canvas, 320f, amount.top + 42f, 320f, amount.bottom - 42f, 0xfff6c7d8.toInt(), 2f)
        centeredText(canvas, settlementDirection(), 658f, amount.top + 78f, 630f, 39f, Color.WHITE)
        drawAmount(canvas, 658f, amount.top + 104f, amount.bottom - 29f, 626f)
    }

    /** Separate Latin digits from the taller Myanmar currency glyph. */
    private fun drawAmount(canvas: Canvas, cx: Float, top: Float, bottom: Float, maxWidth: Float) {
        val digits = numberAbsolute(document.settlement)
        val unit = "ကျပ်"
        val numberPaint = textPaint(84f, Color.WHITE, true)
        val unitPaint = textPaint(39f, Color.WHITE, true)
        val gap = 14f
        val available = maxWidth - unitPaint.measureText(unit) - gap
        if (numberPaint.measureText(digits) > available)
            numberPaint.textSize *= available / numberPaint.measureText(digits)
        val bounds = Rect()
        numberPaint.getTextBounds(digits, 0, digits.length, bounds)
        val baseline = (top + bottom - bounds.top - bounds.bottom) / 2f
        val left = cx - (numberPaint.measureText(digits) + gap + unitPaint.measureText(unit)) / 2f
        canvas.drawText(digits, left, baseline, numberPaint)
        canvas.drawText(unit, left + numberPaint.measureText(digits) + gap, baseline, unitPaint)
    }

    private fun gradient(top: Float, bottom: Float, vararg colors: Int) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, top, 0f, bottom, colors, null, Shader.TileMode.CLAMP)
        }

    private fun glass(canvas: Canvas, area: RectF) {
        canvas.drawRoundRect(RectF(area.left + 2f, area.top + 8f, area.right + 2f, area.bottom + 8f),
            40f, 40f, paint(Color.argb(30, 150, 28, 73)))
        canvas.drawRoundRect(area, 40f, 40f, gradient(area.top, area.bottom,
            0xfafffcfe.toInt(), 0xf6fff7fb.toInt(), 0xfafffcfe.toInt()))
        canvas.drawRoundRect(area, 40f, 40f, gradient(area.top, area.bottom,
            Color.WHITE, 0xffeeb9d0.toInt(), Color.WHITE).apply {
            style = Paint.Style.STROKE; strokeWidth = 3f
        })
    }

    private fun glossy(canvas: Canvas, area: RectF, radius: Float, dark: Boolean) {
        val colors = if (dark) intArrayOf(0xffed5186.toInt(), 0xffb50c42.toInt(), 0xff850027.toInt())
            else intArrayOf(Color.WHITE, 0xffffeaf3.toInt(), 0xfff5c3d7.toInt())
        canvas.drawRoundRect(area, radius, radius, gradient(area.top, area.bottom, *colors))
        canvas.drawRoundRect(area, radius, radius, paint(if (dark) 0xffffc4dc.toInt() else Color.WHITE, 2.5f))
    }

    private fun centeredText(canvas: Canvas, value: String, cx: Float, baseline: Float,
        maxWidth: Float, size: Float, color: Int) {
        val p = textPaint(size, color, true).apply { textAlign = Paint.Align.CENTER }
        if (p.measureText(value) > maxWidth) p.textSize *= maxWidth / p.measureText(value)
        canvas.drawText(value, cx, baseline, p)
    }

    private fun calendar(canvas: Canvas, x: Float, y: Float) {
        canvas.drawRoundRect(RectF(x-17f,y-15f,x+17f,y+18f), 5f, 5f, paint(brand, 3f))
        stroke(canvas,x-17f,y-5f,x+17f,y-5f,brand,3f)
        stroke(canvas,x-9f,y-21f,x-9f,y-10f,brand,3f)
        stroke(canvas,x+9f,y-21f,x+9f,y-10f,brand,3f)
        for (i in -1..1) for (j in 0..1)
            canvas.drawCircle(x+i*8f,y+2f+j*8f,1.9f,paint(brand))
    }

    private fun cherryMark(canvas: Canvas, x: Float, y: Float, color: Int) {
        canvas.drawCircle(x-6f,y+5f,6f,paint(color))
        canvas.drawCircle(x+7f,y+6f,6f,paint(color))
        stroke(canvas,x-6f,y,x+1f,y-13f,color,2f)
        stroke(canvas,x+7f,y,x+1f,y-13f,color,2f)
    }

    private fun coins(canvas: Canvas, x: Float, y: Float, scale: Float = 1f) {
        canvas.save()
        canvas.translate(x,y)
        canvas.scale(scale,scale)
        for (offset in listOf(14f, 5f, -4f)) {
            canvas.drawRoundRect(RectF(-20f, offset - 7f, 20f, offset + 8f), 6f, 6f, paint(0xffbd7e19.toInt()))
            canvas.drawOval(RectF(-20f,offset-11f,20f,offset+2f),paint(0xffffdf84.toInt()))
            canvas.drawOval(RectF(-15f,offset-8f,15f,offset-1f),paint(0xffb97816.toInt(),1.5f))
        }
        canvas.restore()
    }

    private fun summaryIcon(canvas: Canvas, kind: Int, x: Float, y: Float) {
        when (kind) {
            0 -> coins(canvas, x, y, 1.15f)
            1 -> {
                coins(canvas, x + 9f, y + 8f, .72f)
                val arrow = Path().apply {
                    moveTo(x-18f,y+6f); quadTo(x-18f,y-20f,x+15f,y-20f)
                    moveTo(x+4f,y-30f); lineTo(x+16f,y-20f); lineTo(x+4f,y-10f)
                }
                canvas.drawPath(arrow,paint(brand,4f))
            }
            2 -> centeredText(canvas, "%", x, y+21f, 66f, 58f, brand)
            3 -> {
                canvas.drawRoundRect(RectF(x-21f,y-29f,x+21f,y+29f),6f,6f,paint(brand,4f))
                canvas.drawRoundRect(RectF(x-13f,y-20f,x+13f,y-10f),2f,2f,paint(brand))
                for (i in -1..1) for (j in 0..2)
                    canvas.drawCircle(x+i*10f,y-1f+j*9f,3f,paint(brand))
            }
            else -> {
                canvas.drawRoundRect(RectF(x-23f,y-12f,x+23f,y+26f),18f,18f,paint(brand))
                canvas.drawRoundRect(RectF(x-12f,y-26f,x+12f,y-14f),4f,4f,paint(brand))
                centeredText(canvas,"Ks",x,y+13f,35f,20f,Color.WHITE)
            }
        }
    }

    private fun wallet(canvas: Canvas, x: Float, y: Float) {
        canvas.save()
        canvas.rotate(-9f,x+91f,y+65f)
        canvas.drawRoundRect(RectF(x+29f,y+3f,x+158f,y+73f),8f,8f,paint(0xffffe3a3.toInt()))
        canvas.drawRoundRect(RectF(x+42f,y+13f,x+146f,y+62f),6f,6f,paint(0xffc38e39.toInt(),2f))
        canvas.restore()
        val body = RectF(x,y+36f,x+181f,y+144f)
        glossy(canvas,body,20f,true)
        canvas.drawRoundRect(RectF(x+8f,y+44f,x+173f,y+136f),16f,16f,paint(0xfff7c66e.toInt(),2f))
        cherryMark(canvas,x+66f,y+88f,0xffffd6e3.toInt())
        canvas.drawRoundRect(RectF(x+125f,y+72f,x+194f,y+112f),10f,10f,
            gradient(y+72f,y+112f,0xfff7c76c.toInt(),0xffb8771a.toInt()))
        canvas.drawCircle(x+172f,y+92f,7f,paint(0xfffff0bf.toInt()))
        coins(canvas,x+148f,y+144f,1.25f)
        coins(canvas,x+99f,y+153f,.9f)
    }

    private fun drawPageIndex(canvas: Canvas, index: Int) {
        val y = 1865f
        stroke(canvas, 250f, y, 351f, y, brand, 3f)
        stroke(canvas, 729f, y, 830f, y, brand, 3f)
        glossy(canvas, RectF(355f, 1836f, 725f, 1896f), 30f, true)
        cherryMark(canvas, 385f, 1865f, 0xffffe1e9.toInt())
        cherryMark(canvas, 695f, 1865f, 0xffffe1e9.toInt())
        centeredText(canvas, "စာမျက်နှာ ${index + 1} / $pageCount", 540f, 1876f, 270f, 27f, Color.WHITE)
    }

    private fun sourceLayout(source: String): StaticLayout =
        StaticLayout.Builder.obtain(source, 0, source.length, sourcePaint, sourceWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(true).setLineSpacing(5f, 1f).build()

    private fun textPaint(
        size: Float, color: Int, bold: Boolean = false, rightAligned: Boolean = false,
    ): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
        textAlign = if (rightAligned) Paint.Align.RIGHT else Paint.Align.LEFT
        isSubpixelText = true
    }

    private fun paint(color: Int, strokeWidth: Float = 0f) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = if (strokeWidth == 0f) Paint.Style.FILL else Paint.Style.STROKE
        this.strokeWidth = strokeWidth
    }

    private fun stroke(canvas: Canvas, a: Float, b: Float, c: Float, d: Float, color: Int, width: Float) {
        canvas.drawLine(a, b, c, d, paint(color, width))
    }

    private fun fittedText(
        canvas: Canvas, text: String, x: Float, baseline: Float,
        maxWidth: Float, style: TextPaint, minSize: Float,
    ) {
        while (style.measureText(text) > maxWidth && style.textSize > minSize) style.textSize -= 1f
        canvas.drawText(text, x, baseline, style)
    }

    private fun fittedRightText(
        canvas: Canvas, text: String, right: Float, baseline: Float,
        maxWidth: Float, style: TextPaint, minSize: Float,
    ) = fittedText(canvas, text, right, baseline, maxWidth, style, minSize)

    private fun niceDate(d: java.time.LocalDate) =
        "${d.dayOfMonth}.${d.monthValue}.${d.year % 100}"
    private fun number(value: Long): String = NumberFormat.getIntegerInstance(Locale.US).format(value)
    private fun numberAbsolute(value: Long): String = NumberFormat.getIntegerInstance(Locale.US)
        .format(java.math.BigInteger.valueOf(value).abs())
}
