package com.myanmar.ledger2d.feature.main

/** Pure geometry for the voucher's decorative layer; pagination is independent. */
internal object VoucherArtGeometry {
    const val TABLE_BOTTOM = 1808f
    const val TOTAL_TOP = 1680f
    const val TOTAL_BOTTOM = 1796f
    // The decorative layer is behind the table; only the exposed footer zone
    // begins here. The image itself extends above this line with a soft mask.
    const val FOOTER_TOP = 1812f
    const val HEADER_BLEND_START = 212f
    const val HEADER_BLEND_END = 254f
    const val FOOTER_ART_HEIGHT = 180f
    const val FOOTER_BLEND_START = 1740f
    const val FOOTER_BLEND_END = 1790f
    const val BACKGROUND_CROP_FRACTION = .80f

    data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float)
    data class Slice(val sourceLeft: Int, val sourceRight: Int, val left: Float, val right: Float)

    fun fit(sw: Int, sh: Int, dw: Float, dh: Float, cover: Boolean = false): Box {
        require(sw > 0 && sh > 0 && dw > 0 && dh > 0)
        val scale = if (cover) maxOf(dw / sw, dh / sh) else minOf(dw / sw, dh / sh)
        val w = sw * scale
        val h = sh * scale
        return Box((dw-w)/2f, (dh-h)/2f, (dw+w)/2f, (dh+h)/2f)
    }

    /** Edge thirds use the exact same x/y scale; only the quiet center expands.
     * For a source wider than the destination, fit instead of distorting/cropping. */
    fun panorama(sw: Int, sh: Int, dw: Float, dh: Float): List<Slice> {
        require(sw > 0 && sh > 0 && dw > 0 && dh > 0)
        if (sw < 3 || sw * (dh / sh) > dw) return emptyList()
        val left = sw / 3
        val right = sw - left
        val scale = dh / sh
        val edge = left * scale
        return listOf(Slice(0,left,0f,edge), Slice(left,right,edge,dw-edge), Slice(right,sw,dw-edge,dw))
    }
}
