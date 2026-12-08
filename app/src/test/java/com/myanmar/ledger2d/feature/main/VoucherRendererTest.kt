package com.myanmar.ledger2d.feature.main

import android.graphics.Typeface
import android.graphics.Bitmap
import android.graphics.Color
import com.myanmar.ledger2d.core.model.DrawSession
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE, application = android.app.Application::class)
class VoucherRendererTest {
    private fun document(rows: List<VoucherRecord>) = VoucherDocument(
        customer = "Mg Mg",
        date = LocalDate.of(2026, 10, 2),
        session = DrawSession.MORNING,
        records = rows,
    )

    @Test fun generatedPagesAreFullPortraitAndOnlyLastHasBottomTotalBox() {
        val records = (1..28).map { index ->
            VoucherRecord(index.toLong(), "19R500", 2, 1000)
        }
        val renderer = VoucherRenderer(document(records))
        assertTrue(renderer.pageCount > 1)

        val first = renderer.render(0)
        val last = renderer.render(renderer.pageCount - 1)
        try {
            assertEquals(1080, first.width)
            assertEquals(1920, first.height)
            assertEquals(1080, last.width)
            assertEquals(1920, last.height)
            // Robolectric's legacy Canvas shadow does not return real pixel data.
            // Test the exact condition that gates the total bar in the renderer.
            assertFalse(renderer.showsTotals(0))
            assertTrue(renderer.showsTotals(renderer.pageCount - 1))
            assertEquals(56L, renderer.document.totalDigits)
            assertEquals(28000L, renderer.document.totalAmount)
        } finally {
            first.recycle()
            last.recycle()
        }
    }

    @Test fun multilineRowsHaveDifferentHeightsAndNoLinesAreDropped() {
        val source = listOf("8ပါ1000", "4567ခွေ500", "အပူး1000", "9ထိပ်1000").joinToString("\n")
        val renderer = VoucherRenderer(document(listOf(
            VoucherRecord(1, source, 0, 1),
            VoucherRecord(2, "19R500", 2, 1000),
            VoucherRecord(3, "ပါဝါ2000\n56.1000", 11, 22000),
        )))
        val parts = renderer.pages.flatMap { it.slices }
        assertEquals(listOf(0, 1, 2), parts.map { it.rowIndex })
        assertTrue(parts[0].height > parts[1].height)
        assertTrue(parts[2].height > parts[1].height)
    }

    @Test fun oversizedTransactionContinuesToFollowingPagesWithoutReordering() {
        val longText = List(95) { "8ပါ1000" }.joinToString("\n")
        val renderer = VoucherRenderer(document(listOf(
            VoucherRecord(1, longText, 950, 950000),
            VoucherRecord(2, "19R500", 2, 1000),
        )))
        val parts = renderer.pages.flatMap { it.slices }
        val longRowParts = parts.filter { it.rowIndex == 0 }
        assertTrue(longRowParts.size > 1)
        assertEquals(0, longRowParts.first().firstLine)
        assertEquals(95, longRowParts.last().untilLine)
        longRowParts.zipWithNext { a, b -> assertEquals(a.untilLine, b.firstLine) }
        assertEquals(1, parts.last().rowIndex)
    }
    @Test fun explicitlySelectedMyanmarFontKeepsMultilineVoucherAndAmounts() {
        val source = listOf("4567ခွေ5000", "အပူး1000", "9ထိပ်1000", "မနက်အကြိမ်")
            .joinToString("\n")
        val renderer = VoucherRenderer(document(listOf(
            VoucherRecord(1, source, 12, 60000),
            VoucherRecord(2, "ပါဝါ2000", 10, 20000),
        )), Typeface.create("sans-serif", Typeface.NORMAL))
        val slices = renderer.pages.flatMap { it.slices }
        assertEquals(listOf(0, 1), slices.map { it.rowIndex })
        assertEquals(80000L, renderer.document.totalAmount)
        val bitmap = renderer.render(0)
        try {
            assertEquals(1080, bitmap.width)
            assertEquals(1920, bitmap.height)
        } finally {
            bitmap.recycle()
        }
    }


    @Test fun premiumArtworkNeverChangesMeasuredRowsOrLastPageTotals() {
        val sample = document((1..19).map { i ->
            VoucherRecord(i.toLong(), if (i % 3 == 0) "3456ခွေ3000\n7ပါ1000\n44/55/66=2000" else "19R500",
                i, i * 1000L)
        })
        val header = Bitmap.createBitmap(120, 40, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        val backdrop = Bitmap.createBitmap(90, 160, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
        val footer = Bitmap.createBitmap(120, 40, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.MAGENTA) }
        val watermark = Bitmap.createBitmap(60, 30, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        try {
            val plain = VoucherRenderer(sample)
            val premium = VoucherRenderer(sample, artwork = VoucherArtwork(header, backdrop, footer, watermark))
            assertEquals(plain.pages, premium.pages)
            assertEquals(plain.document.totalDigits, premium.document.totalDigits)
            assertEquals(plain.document.totalAmount, premium.document.totalAmount)
            for (index in premium.pages.indices) {
                assertEquals(index == premium.pages.lastIndex, premium.showsTotals(index))
                val page = premium.render(index)
                try { assertEquals(1080, page.width); assertEquals(1920, page.height) }
                finally { page.recycle() }
            }
            assertFalse(header.isRecycled)
            assertFalse(watermark.isRecycled)
        } finally { listOf(header, backdrop, footer, watermark).forEach { it.recycle() } }
    }

    @Test fun approvedExampleKeepsAllNineRecordsAndGrandTotal() {
        val counts = listOf(25, 3, 8, 19, 28, 50, 10, 39, 21)
        val amounts = listOf(25000L, 24000L, 40000L, 38000L, 114000L, 130000L, 29000L, 76000L, 118800L)
        val renderer = VoucherRenderer(document(counts.indices.map { i ->
            VoucherRecord((i+1).toLong(), if (i >= 4) "23/45\n67/89\n11/22" else "19R500", counts[i], amounts[i])
        }))
        assertEquals(203L, renderer.document.totalDigits)
        assertEquals(594800L, renderer.document.totalAmount)
        assertEquals(counts.indices.toList(), renderer.pages.flatMap { it.slices }.map { it.rowIndex }.distinct())
        assertEquals(1, renderer.pages.indices.count(renderer::showsTotals))
    }

    @Test fun longCustomerAndLargeAmountRenderWithoutChangingMoneyOrPageSize() {
        val sample = document(listOf(VoucherRecord(1, "19R500", 2, Long.MAX_VALUE)))
            .copy(customer = "Customer ".repeat(35))
        val renderer = VoucherRenderer(sample)
        val page = renderer.render(0)
        try {
            assertEquals(Long.MAX_VALUE, renderer.document.totalAmount)
            assertEquals(1080, page.width)
            assertEquals(1920, page.height)
        } finally { page.recycle() }
    }

    @Test fun panoramicArtKeepsOuterImagesAtNaturalScaleAndFillsWidth() {
        for (height in listOf(232f, 102f)) {
            val slices = VoucherArtGeometry.panorama(1440, 480, 1080f, height)
            assertEquals(3, slices.size)
            val scale = height / 480f
            for (edge in listOf(slices.first(), slices.last())) {
                assertEquals((edge.sourceRight-edge.sourceLeft)*scale, edge.right-edge.left, .01f)
            }
            assertEquals(0f, slices.first().left, .01f)
            assertEquals(1080f, slices.last().right, .01f)
            slices.zipWithNext().forEach { (a,b) ->
                assertEquals(a.right,b.left,.01f)
                assertEquals(a.sourceRight,b.sourceLeft)
            }
        }
        assertTrue(VoucherArtGeometry.panorama(5000, 100, 1080f, 232f).isEmpty())
    }

    @Test fun watermarkIsAspectFitAndFooterDoesNotCoverDataOrTotals() {
        val box = VoucherArtGeometry.fit(850,395,610f,304f)
        assertEquals(850f/395f,(box.right-box.left)/(box.bottom-box.top),.001f)
        assertTrue(box.left >= 0 && box.top >= 0 && box.right <= 610.01f && box.bottom <= 304.01f)
        assertTrue(VoucherArtGeometry.TOTAL_TOP > 1664)
        assertTrue(VoucherArtGeometry.TOTAL_BOTTOM+5 <= VoucherArtGeometry.TABLE_BOTTOM)
        assertTrue(VoucherArtGeometry.TABLE_BOTTOM < VoucherArtGeometry.FOOTER_TOP)
    }

    @Test fun masterIsSingleReusableFullSizeBitmapAndDoesNotChangePagination() {
        val original = document((1..12).map { VoucherRecord(it.toLong(), "19R500", 2, 1000) })
        val renderer = VoucherRenderer(original)
        val master = renderer.masterBackground
        assertEquals(1080, master.width)
        assertEquals(1920, master.height)
        assertSame(master, renderer.masterBackground)
        renderer.render(0).recycle()
        renderer.render(renderer.pageCount-1).recycle()
        assertFalse(master.isRecycled)
        assertSame(master, renderer.masterBackground)
        assertEquals(24L, renderer.document.totalDigits)
        assertEquals(12000L, renderer.document.totalAmount)
        assertEquals(1, renderer.pages.indices.count(renderer::showsTotals))
    }

    @Test fun approvedArtworkFilesDecodeAndComposeIntoMaster() {
        val directory = java.io.File("src/main/assets/voucher")
        fun decode(name: String): Bitmap {
            val file = java.io.File(directory,name)
            assertTrue(name,file.isFile && file.length()>0)
            return requireNotNull(android.graphics.BitmapFactory.decodeFile(file.absolutePath))
        }
        val art = VoucherArtwork(decode("header.webp"),decode("background.webp"),decode("footer.webp"),decode("watermark.png"))
        val master = buildVoucherMasterBackground(art)
        try {
            assertEquals(1080,master.width)
            assertEquals(1920,master.height)
            assertTrue(VoucherArtGeometry.HEADER_BLEND_START < VoucherArtGeometry.HEADER_BLEND_END)
            assertTrue(VoucherArtGeometry.FOOTER_BLEND_START < VoucherArtGeometry.FOOTER_BLEND_END)
            assertTrue(VoucherArtGeometry.BACKGROUND_CROP_FRACTION < 1f)
        } finally {
            master.recycle()
            listOf(art.header,art.background,art.footer,art.watermark).forEach { it?.recycle() }
        }
    }

    @Test fun photographedTwelveEntryExampleHasExactTotalsAndOnlyFinalTotal() {
        val counts = listOf(39,21,12,31,10,20,25,3,8,19,28,50)
        val amounts = listOf(76000L,118800L,42800L,86000L,10000L,100000L,25000L,24000L,40000L,38000L,114000L,130000L)
        val renderer = VoucherRenderer(document(counts.indices.map { i ->
            VoucherRecord((i+1).toLong(), if (i in listOf(0,1,3,10,11)) "19R500\n23/45\n67/89" else "19R500",counts[i],amounts[i])
        }))
        assertEquals(266L,renderer.document.totalDigits)
        assertEquals(804600L,renderer.document.totalAmount)
        assertEquals(counts.indices.toList(),renderer.pages.flatMap { it.slices }.map { it.rowIndex }.distinct())
        assertEquals(1,renderer.pages.indices.count(renderer::showsTotals))
    }

    @Test fun finalFooterArtPreservesEdgeScaleAndKeepsAllDataAboveTotals() {
        val height = VoucherArtGeometry.FOOTER_ART_HEIGHT
        val slices = VoucherArtGeometry.panorama(1440,480,1080f,height)
        assertEquals(3,slices.size)
        assertEquals(height,slices.last().right-slices.last().left,.01f)
        assertEquals(1920f-height,VoucherArtGeometry.FOOTER_BLEND_START,.01f)
        assertTrue(VoucherArtGeometry.FOOTER_BLEND_END < VoucherArtGeometry.TABLE_BOTTOM)
        assertTrue(VoucherArtGeometry.TOTAL_TOP > 1664)
        assertTrue(VoucherArtGeometry.TOTAL_BOTTOM+5 <= VoucherArtGeometry.TABLE_BOTTOM)
        assertTrue(VoucherArtGeometry.TABLE_BOTTOM < VoucherArtGeometry.FOOTER_TOP)
    }
}
