package com.myanmar.cherry.aicloudprobe

/** Only complete display lines. Preserve arithmetic, literal identifiers, and code. */
internal object KnowledgeText {
    private val bold=Regex("""(?<![\w*])\*\*([^*\n]+)\*\*(?![\w*])""")
    private val bullet=Regex("""^([ \t]*)\* (?=[^*]|\*\*)""")
    fun display(raw:String):String {
        if('`' in raw || "~~~" in raw) return raw
        return raw.split('\n').joinToString("\n"){line->
            val clean=bold.replace(line){it.groupValues[1]}
            bullet.replaceFirst(clean,"$1• ")
        }
    }
}
