package com.myanmar.cherry.knowledgeprobe

import android.content.res.AssetManager
import java.io.InputStream
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale

/** Isolated review-only content; not installed APK attestation or runtime approval. */
internal class CuratedReview private constructor(private val content:Map<String,String>) {
    data class Pin(val id:String,val kind:FixtureKind,val title:String,val commit:String,val path:String,
        val blob:String,val startLine:Int,val endLine:Int,val bytes:Int,val sha256:String,val caveat:String)
    data class Evidence(val pin:Pin,val text:String,val status:String="partial-candidate",
        val evidenceOnly:Boolean=true,val runtime:String="not-approved",val egress:String="denied")
    companion object {
        const val PRODUCT="4d17d85097f3f14f0f2f368e1b1e9076797b3255"
        const val KNOWLEDGE="601b85e74d56ca7a65b93be3b6c4ae8a70487866"
        private val pins=listOf(
            Pin("home-summary-states",FixtureKind.KNOWLEDGE,"Weekly summary state labels","601b85e74d56ca7a65b93be3b6c4ae8a70487866","docs/cherry-knowledge-2205/workflow-home-navigation.md","ad63e43c544d8e5aade323319187e7c14fb02856",15,24,873,"8e95cd1efcc09f013f940504e4c5e5ff70a82c3b9724075b02d58d8e7e56d1b4","Native read required; no actual ledger value."),
            Pin("theme-language",FixtureKind.KNOWLEDGE,"Theme and bilingual presentation","601b85e74d56ca7a65b93be3b6c4ae8a70487866","docs/cherry-knowledge-2205/theme-presentation.md","2843686ddc0fa8c12267f3e0e8b1d55db18b2ad0",7,8,1627,"ea33b0e61ba9abb186706aa545497ed16c1cefa81b5cde64222bcd1b5e71025d","Not a complete device visual audit."),
            Pin("session-terms",FixtureKind.KNOWLEDGE,"Session, result and OFF terminology","601b85e74d56ca7a65b93be3b6c4ae8a70487866","docs/cherry-knowledge-2205/myanmar-domain-glossary.md","12181548a0406befe6f00e9687e33cb0a7f59431",9,13,694,"d4d57a4fc67a3205cecd2ef606199588898a78a077229526fe5c012581f3489c","Separate live and stored state; no inferred result."),
            Pin("control-dimensions",FixtureKind.SOURCE,"Shared form geometry","4d17d85097f3f14f0f2f368e1b1e9076797b3255","app/src/main/java/com/myanmar/ledger2d/core/design/LedgerControlDimensions.kt","11bf633217d100a174e0e9748d971443f9730c89",6,16,358,"c14c2f456802141e6087a8c49569e99a803eef08a12f695502443de54fced282","Exact source declaration, not measured device layout."),
            Pin("label-catalog-boundary",FixtureKind.SOURCE,"Presentation vocabulary boundary","4d17d85097f3f14f0f2f368e1b1e9076797b3255","app/src/main/java/com/myanmar/ledger2d/core/design/UiLabelCatalog.kt","6993bd19038adc348bac378e490e0b25cd9a55b6",3,9,353,"ee4b4bb1f7085878c85bf707314af3beea43f30ec4ea184c4caa5fbe59698167","Source comment and declaration; not parser behavior."),
            Pin("device-calendar",FixtureKind.SOURCE,"Device calendar date","4d17d85097f3f14f0f2f368e1b1e9076797b3255","app/src/main/java/com/myanmar/ledger2d/core/domain/DeviceCalendar.kt","471bb6665a8d9bc382aa697fc97f761a68791555",6,9,211,"3416a8cdb5cc777f8d3feb0a4872ce318e12f8715cc71b3914ce92d6d6cf2cfa","Declaration only; distinct from working context and Yangon LIVE clock.")
        )
        private fun hash(b:ByteArray)=MessageDigest.getInstance("SHA-256").digest(b)
            .joinToString("") { "%02x".format(it.toInt() and 255) }
        fun open(assets:AssetManager,build:Int,product:String,knowledge:String)=
            open(build,product,knowledge) { assets.open("d2a-curated/"+it) }
        internal fun open(build:Int,product:String,knowledge:String,reader:(String)->InputStream):CuratedReview {
            require(build==2205 && product==PRODUCT && knowledge==KNOWLEDGE) { "version_mismatch" }
            val data=pins.associate { p ->
                val b=reader(p.id+".txt").use { input ->
                    val buf=ByteArray(p.bytes+1)
                    var n=0
                    while(n<buf.size){
                        val count=input.read(buf,n,buf.size-n)
                        if(count<0)break
                        require(count>0) { "invalid_stream" }
                        n+=count
                    }
                    buf.copyOf(n)
                }
                require(b.size==p.bytes && hash(b)==p.sha256) { "content_mismatch" }
                val t=b.toString(Charsets.UTF_8)
                require(t.toByteArray(Charsets.UTF_8).contentEquals(b) && t.split('\n').size==p.endLine-p.startLine+1)
                p.id to t
            }
            return CuratedReview(data.toMap())
        }
        // Reviewed topic aliases only, not a language model or intent/permission inference.
        private val questionAliases=mapOf(
            "home-summary-states" to listOf("စာရင်းမရှိသေး", "စာရင်းဖတ်မရ", "စာရင်းရလဒ် အတည်မပြု", "weekly summary", "စာရင်းအနှစ်ချုပ်"),
            "theme-language" to listOf("မြန်မာဖောင့်", "မြန်မာ font", "မြန်မာစာလုံး", "dark mode", "light mode", "noto sans myanmar"),
            "session-terms" to listOf("ပိတ်ရက်", "အတိတ်ရလဒ်များ", "ထီပေါက်စဉ်", "မနက် ညနေ", "draw session"),
            "control-dimensions" to listOf("selectorMinHeight", "fabSafeBottom", "selector အမြင့်", "fab အောက်နေရာ"),
            "label-catalog-boundary" to listOf("UiLabelCatalog", "ဘာသာပြန် catalog", "presentation-only vocabulary"),
            "device-calendar" to listOf("DeviceCalendar", "ဖုန်းရက်စွဲ", "device date", "Clock.systemDefaultZone")
        )
        private fun compact(s:String)=norm(s).filterNot { it.isWhitespace() }
        private fun norm(s:String)=Normalizer.normalize(s,Normalizer.Form.NFKC).lowercase(Locale.ROOT)
    }
    enum class QuestionStatus { CANDIDATE, AMBIGUOUS, UNAVAILABLE }
    data class QuestionMatches(val status:QuestionStatus,val ids:List<String>,
        val review:String="partial-candidate",val egress:String="denied")
    fun task(destination:Destination,allowed:Set<String>):Task {
        require(destination==Destination.LOCAL) { "egress_denied" }
        require(allowed.isNotEmpty() && allowed.all { content.containsKey(it) }) { "scope" }
        return Task(allowed.toSet())
    }
    inner class Task internal constructor(private val scope:Set<String>){
        private var closed=false
        private var ops=0
        private var bytes=0
        private fun begin(){require(!closed && ops<12) { "closed_or_limit" };ops++}
        @Synchronized fun search(kind:FixtureKind,query:String):List<String>{
            begin()
            require(query.isNotBlank() && query.length<=160)
            val words=norm(query).trim().split(Regex("\\s+"))
            require(words.size<=12)
            return pins.filter { it.kind==kind && it.id in scope }.filter { p ->
                val hay=norm(p.title+" "+p.id+" "+content.getValue(p.id))
                words.all { it in hay }
            }.map { it.id }.take(5)
        }
        /** Candidate routing only. Unknown and multi-topic questions never select a fact. */
        @Synchronized fun question(kind:FixtureKind,query:String):QuestionMatches {
            begin()
            require(query.isNotBlank() && query.length<=320) { "query" }
            val normalized=compact(query)
            require(normalized.isNotEmpty() && normalized.length<=320) { "query" }
            val matches=pins.filter { p ->
                p.kind==kind && p.id in scope &&
                    questionAliases.getValue(p.id).any { compact(it) in normalized }
            }.map { it.id }
            return when(matches.size){
                0 -> QuestionMatches(QuestionStatus.UNAVAILABLE,emptyList())
                1 -> QuestionMatches(QuestionStatus.CANDIDATE,matches)
                else -> QuestionMatches(QuestionStatus.AMBIGUOUS,matches)
            }
        }
        @Synchronized fun read(kind:FixtureKind,id:String):Evidence {
            begin()
            val p=requireNotNull(pins.singleOrNull { it.kind==kind && it.id==id && it.id in scope })
            require(bytes+p.bytes<=8192) { "payload_limit" }
            bytes+=p.bytes
            return Evidence(p,content.getValue(id))
        }
        @Synchronized fun cancel(){closed=true}
    }
}
