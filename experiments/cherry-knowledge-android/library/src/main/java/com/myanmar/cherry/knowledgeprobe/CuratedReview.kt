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
            Pin("device-calendar",FixtureKind.SOURCE,"Device calendar date","4d17d85097f3f14f0f2f368e1b1e9076797b3255","app/src/main/java/com/myanmar/ledger2d/core/domain/DeviceCalendar.kt","471bb6665a8d9bc382aa697fc97f761a68791555",6,9,211,"3416a8cdb5cc777f8d3feb0a4872ce318e12f8715cc71b3914ce92d6d6cf2cfa","Declaration only; distinct from working context and Yangon LIVE clock."),
            Pin("home-navigation",FixtureKind.KNOWLEDGE,"Home navigation and route distinction","601b85e74d56ca7a65b93be3b6c4ae8a70487866","docs/cherry-knowledge-2205/workflow-home-navigation.md","ad63e43c544d8e5aade323319187e7c14fb02856",7,10,1645,"b1485ea4b52a24a59936014e40cb7803427f22209bde1f8f727328e927c0e34a","Preserve display/scope caveats; no navigation permission."),
            Pin("settings-defaults",FixtureKind.KNOWLEDGE,"Settings and default workspace","601b85e74d56ca7a65b93be3b6c4ae8a70487866","docs/cherry-knowledge-2205/workflow-settings-recovery.md","1ac2c87898f532c410e8519b3678d1ca2849e6d6",5,7,826,"b5bfb14646933cab4c50ab32fae02d307c0dc0c34c0269a10ba6d79d9b583d9d","Default is not current scope."),
            Pin("history-update-states",FixtureKind.KNOWLEDGE,"History Update outcome distinctions","601b85e74d56ca7a65b93be3b6c4ae8a70487866","docs/cherry-knowledge-2205/workflow-settings-recovery.md","1ac2c87898f532c410e8519b3678d1ca2849e6d6",12,27,3226,"132dfe6dd60b7fbef4038a51c05a3b85d587939478ab806cab90c93c2477c9eb","Source-only; no proof of device state or actual repair."),
            Pin("history-initial-later",FixtureKind.KNOWLEDGE,"Initial vs subsequent History Update","601b85e74d56ca7a65b93be3b6c4ae8a70487866","docs/cherry-knowledge-2205/history-recovery.md","938ccaec0d3709d1574424fa70b23a8fb3017a4f",7,8,1290,"41d4406b072123122c2c9d5a95852219e171db30ef2db00df3d364db23666c57","F2 LIVE distinction remains; source-only."),
            Pin("entry-draft-lifecycle",FixtureKind.KNOWLEDGE,"Native draft and preview lifecycle","601b85e74d56ca7a65b93be3b6c4ae8a70487866","docs/cherry-knowledge-2205/quick-entry.md","c3184111dfe1a92bd9586ae98d0d6d5d060e5fbe",5,7,1664,"5adeffa56c203cf5db492a01b5629629739a26cfafce8165061dcb067d6eb55a","Native receipt required; no private draft reads."),
            Pin("commission-provenance",FixtureKind.KNOWLEDGE,"Gross and rebate-adjusted commission","601b85e74d56ca7a65b93be3b6c4ae8a70487866","docs/cherry-knowledge-2205/financial-core.md","8686bce17d3526c6b093d15bb13b3af4ab30959b",18,19,1144,"80d34ef74a3a6706ce6c25c1baf8566af8be5fae7a6412038df8da0d66830a80","F2-FIN-01/02/03: preserve native scope and distinct fields; no financial write or substitute calculation."),
            Pin("statement-periods",FixtureKind.KNOWLEDGE,"Statement periods and pending result","601b85e74d56ca7a65b93be3b6c4ae8a70487866","docs/cherry-knowledge-2205/statement-dashboard.md","bf712cf35eb88ee1fafb7ab1c1f1fc7cfd7bf42f",7,8,1245,"9debcf086ae803bf947b7a52878df1eebed3d090de2ea42dc9f869f55b266114","F2-FIN-01/02: recorded identity, saved rate and native totals; no inferred amounts."),
            Pin("statement-perspective",FixtureKind.KNOWLEDGE,"Customer and agent sign conventions","601b85e74d56ca7a65b93be3b6c4ae8a70487866","docs/cherry-knowledge-2205/statement-dashboard.md","bf712cf35eb88ee1fafb7ab1c1f1fc7cfd7bf42f",12,13,1077,"e383f5de8f86ba589286638a1628e7c5038f824ba7661acb8564ec634d428527","F2-FIN-01/02: native fields and commission provenance must not be conflated."),
            Pin("voucher-document-types",FixtureKind.KNOWLEDGE,"Three document paths","601b85e74d56ca7a65b93be3b6c4ae8a70487866","docs/cherry-knowledge-2205/voucher-settlement.md","f11918f5f74313b33a06d867705cd37cfc98e181",7,10,1973,"d1be3717ce5de05b3a8bce6dc8cfeb4e64bf9d4eb1b3907188487dc848f69550","F2-FIN-01/02/03: export may have side effects; no export or settlement authorization."),
            Pin("live-display-states",FixtureKind.KNOWLEDGE,"LIVE display and result distinctions","601b85e74d56ca7a65b93be3b6c4ae8a70487866","docs/cherry-knowledge-2205/workflow-live-result-calendar.md","3a4974626a5cb29a07a36bc5c60b392281bc6282",8,11,1766,"25893256f9978e3e72cd749ca98dbabc8b37f3079f24dce446a82d571885a12c","F2-LIVE-01: actual saved results require native evidence; no repair or inference from display."),
            Pin("analysis-summary",FixtureKind.KNOWLEDGE,"Analysis and Summary navigation","601b85e74d56ca7a65b93be3b6c4ae8a70487866","docs/cherry-knowledge-2205/workflow-analysis-research-better-data.md","9ffc74db414b698fd9aebd3cae5583b6fe47d7a0",8,10,1335,"6c93e1428ece753130a6fdb3f809e1b289090b58820f636443524df6ad854b49","Historical observations only; not prediction or an additional engine."),
            Pin("research-boundary",FixtureKind.KNOWLEDGE,"Research query and evidence boundary","601b85e74d56ca7a65b93be3b6c4ae8a70487866","docs/cherry-knowledge-2205/workflow-analysis-research-better-data.md","9ffc74db414b698fd9aebd3cae5583b6fe47d7a0",15,18,1336,"4e0a63af01d1af36dc09b244c9770f51a493b250eda3920e84dfa2fd135dcf81","Preserve Research unchanged; no autonomous query or wagering optimization."),
            Pin("feedback-evidence",FixtureKind.KNOWLEDGE,"Prospective feedback and ranking evidence","601b85e74d56ca7a65b93be3b6c4ae8a70487866","docs/cherry-knowledge-2205/rules-feedback.md","36461dc6d302dbfb3e96351a815e2e3c5b759686",23,24,1578,"f34744011de57a08040d53897e0fcb632bc3cb39b43601a32fea3cfd996f2d2b","F2-RULE-01/02: no assertion about unresolved individual rules, no prediction."),
            Pin("better-data-tabs",FixtureKind.KNOWLEDGE,"Current Better Data tab identity","601b85e74d56ca7a65b93be3b6c4ae8a70487866","docs/cherry-knowledge-2205/better-data.md","39af5d5dc27686cdb457f07326f01bf1e1d1e47d",7,7,1329,"758a62d0a087ca02e6bbda193b6ba55fb6ab0a32ea214c261eec3289b2dfd6f7","F2-RULE-01/02: active source description only; actual state from native scope."),
            Pin("better-data-engine-boundary",FixtureKind.KNOWLEDGE,"Existing engine versus retained helpers","601b85e74d56ca7a65b93be3b6c4ae8a70487866","docs/cherry-knowledge-2205/better-data.md","39af5d5dc27686cdb457f07326f01bf1e1d1e47d",11,12,1133,"65bb87068e7532f39df0f42021e44322d90ae98e058b8d4abc110d7de345ccb4","F2-RULE-01/02: no new predictions, legacy math is not current UI."),
            Pin("management-scope",FixtureKind.KNOWLEDGE,"Native navigation and identity scope","601b85e74d56ca7a65b93be3b6c4ae8a70487866","docs/cherry-knowledge-2205/management-navigation.md","fa0823ffd0d9f87449ba63715632067d8e7d74d8",7,12,1032,"edeb1153e44e84d55e6f0fd68660b034d172c0a08ca23a91b7c9a460f9836d77","F2-FIN-02: route presence is not permission or actual identity.")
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
            "device-calendar" to listOf("DeviceCalendar", "ဖုန်းရက်စွဲ", "device date", "Clock.systemDefaultZone"),
            "home-navigation" to listOf("Home လမ်းကြောင်း", "home navigation", "ပင်မစာမျက်နှာ"),
            "settings-defaults" to listOf("default workspace", "အမြဲပြမည့် ရွေးချယ်မှုများ"),
            "history-update-states" to listOf("history result update", "အတိတ်ရလဒ်များ အပ်ဒိတ်", "ရလဒ်မှတ်တမ်းများ ဖြည့်စွက်"),
            "history-initial-later" to listOf("first history update", "ပထမအကြိမ် history", "ဒုတိယအကြိမ် history"),
            "entry-draft-lifecycle" to listOf("အမြန်စာရင်းသွင်းရန်", "direct entry journal", "all clear"),
            "commission-provenance" to listOf("net commission", "ကော်မရှင် စုစုပေါင်း", "rebate"),
            "statement-periods" to listOf("statement period", "စာရင်းရှင်းတမ်း ရက်အပိုင်းအခြား"),
            "statement-perspective" to listOf("customer win loss", "statement sign", "စာရင်းရှင်းတမ်း အပေါင်းအနုတ်"),
            "voucher-document-types" to listOf("voucher အမျိုးအစား", "ordinary voucher", "settlement jpeg"),
            "live-display-states" to listOf("ယာယီရလဒ်", "2d live", "အတည်ပြုချက်စောင့်နေ"),
            "analysis-summary" to listOf("2d analysis", "စစ်ဆေးမှုအသေးစိတ်"),
            "research-boundary" to listOf("research lab", "သမိုင်းလေ့လာရန်"),
            "feedback-evidence" to listOf("အောင်ခဲ့သောမူများ", "feedback evidence", "အောင်ချက်အမှတ်"),
            "better-data-tabs" to listOf("better data tab", "better data အပိုင်း"),
            "better-data-engine-boundary" to listOf("better data engine", "legacy math"),
            "management-scope" to listOf("agent dashboard", "customer dashboard", "ဒိုင် dashboard", "ထိုးသား dashboard")
        )
        // Alias routing is independent of curated/source asset bodies.
        internal fun aliasMatches(kind:FixtureKind,query:String,scope:Set<String>):List<String>{
            require(query.isNotBlank() && query.length<=320) { "query" }
            val normalized=compact(query)
            require(normalized.isNotEmpty() && normalized.length<=320) { "query" }
            return pins.filter { p ->
                p.kind==kind && p.id in scope &&
                    questionAliases[p.id].orEmpty().any { compact(it) in normalized }
            }.map { it.id }
        }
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
            val matches=aliasMatches(kind,query,scope)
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
