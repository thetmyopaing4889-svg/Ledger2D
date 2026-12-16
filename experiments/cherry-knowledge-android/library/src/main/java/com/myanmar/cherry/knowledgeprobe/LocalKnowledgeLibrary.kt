package com.myanmar.cherry.knowledgeprobe

import android.content.res.AssetManager
import java.text.Normalizer
import java.util.Locale

/**
 * Shared caller seam for the existing D2a local review library.
 * Not a provider tool, an installed-build attestation, or runtime publication approval.
 * A trusted app dispatcher must own task scope; model arguments cannot create it.
 */
class LocalKnowledgeLibrary private constructor(private val review: CuratedReview?,private val corpus:FullKnowledgeCorpus?=null) {
    enum class Kind { KNOWLEDGE, SOURCE }
    enum class Status { CANDIDATE, AMBIGUOUS, UNAVAILABLE, INDEX_ONLY }
    data class Document internal constructor(val path:String,val blob:String,val bytes:Int,val reviewQueue:String) {
        val runtime get() = "not-approved"
        val egress get() = "denied"
    }
    data class Candidate internal constructor(val id:String,val kind:Kind,val title:String,val path:String,
        val commit:String,val blob:String,val startLine:Int,val endLine:Int,val caveat:String,val localBodyAvailable:Boolean) {
        val review get() = "partial-candidate"
        val runtime get() = "not-approved"
        val egress get() = "denied"
    }
    data class Lookup(val status:Status,val candidates:List<Candidate>)
    data class Evidence(val candidate:Candidate,val text:String,val evidenceOnly:Boolean=true) {
        val runtime get() = "not-approved"
        val egress get() = "denied"
    }

    /**
     * Typed release envelope for the narrowly approved Dev route. It does not grant
     * installed-build attestation, perform transport, or allow other local Evidence.
     * The caller serializes the request and consent fields separately.
     */
    class ReviewedKnowledgeRequest internal constructor(
        val requestId:String, val taskId:String, val id:String, val text:String,
        val groqConsent:Boolean
    ) {
        val version=3
        val baseBuild=BASE_BUILD
        val product=PRODUCT
        val knowledge=KNOWLEDGE
        val consentVersion=1
        val cloudflareConsent=true
        val consentScope="reviewed-knowledge-v1"
        fun wireRequest():Map<String,Any> = mapOf(
            "version" to version,"requestId" to requestId,"taskId" to taskId,
            "baseBuild" to baseBuild,"product" to product,"knowledge" to knowledge,
            "id" to id,"text" to text
        )
        fun wireConsent():Map<String,Any> = mapOf(
            "version" to consentVersion,"cloudflare" to cloudflareConsent,
            "groq" to groqConsent,"scope" to consentScope
        )
    }

    companion object {
        const val BASE_BUILD=2205
        const val PRODUCT=CuratedReview.PRODUCT
        const val KNOWLEDGE=CuratedReview.KNOWLEDGE

        fun open(assets:AssetManager,baseBuild:Int,product:String,knowledge:String):LocalKnowledgeLibrary =
            LocalKnowledgeLibrary(CuratedReview.open(assets,baseBuild,product,knowledge),
                FullKnowledgeCorpus.open { assets.open("d2a-corpus/"+it) })
        /** Existing paired diagnostic packages only full Knowledge, never curated source bodies. */
        fun openContextOnly(assets:AssetManager,baseBuild:Int,product:String,knowledge:String):LocalKnowledgeLibrary {
            require(baseBuild==BASE_BUILD&&product==PRODUCT&&knowledge==KNOWLEDGE){"version_pin"}
            return openContextOnly(FullKnowledgeCorpus.open{assets.open("d2a-corpus/"+it)})
        }
        internal fun openContextOnly(corpus:FullKnowledgeCorpus)=LocalKnowledgeLibrary(null,corpus)
        internal fun open(review:CuratedReview,corpus:FullKnowledgeCorpus?=null)=LocalKnowledgeLibrary(review,corpus)
        private fun norm(s:String)=Normalizer.normalize(s,Normalizer.Form.NFKC).lowercase(Locale.ROOT)
        private fun Kind.fixture()=if(this==Kind.KNOWLEDGE) FixtureKind.KNOWLEDGE else FixtureKind.SOURCE
    }

    // Metadata only; body availability is explicit. These are not model prompts.
    fun documents():List<Document> = KnowledgeCatalogPins.documents.toList()
    fun candidates():List<Candidate> = KnowledgeCatalogPins.candidates.map { if(review==null) it.copy(localBodyAvailable=false) else it }

    fun startLocalTask(taskId:String,allowedIds:Set<String>,clock:()->Long={android.os.SystemClock.elapsedRealtime()}):Task {
        require(taskId.matches(Regex("[A-Za-z0-9_-]{16,80}"))) { "task_id" }
        val localReview=requireNotNull(review){"curated_review_unavailable"}
        val allowed=allowedIds.toSet()
        require(allowed.isNotEmpty() && allowed.all { id->KnowledgeCatalogPins.candidates.any { it.id==id } }) { "scope" }
        val local=KnowledgeCatalogPins.candidates.filter { it.localBodyAvailable && it.id in allowed }.map { it.id }.toSet()
        return Task(taskId,allowed,if(local.isEmpty()) null else localReview.task(Destination.LOCAL,local),clock)
    }

    /** Caller owns task identity and standing consent; no model-supplied scope. */
    fun startContextTask(taskId:String,allowedDocumentIds:Set<String>?=null,
        clock:()->Long={android.os.SystemClock.elapsedRealtime()}):ContextTask {
        require(taskId.matches(Regex("[A-Za-z0-9_-]{16,80}"))) {"task_id"}
        val full=requireNotNull(corpus){"full_corpus_unavailable"}
        val scope=allowedDocumentIds?.toSet()?:full.ids
        require(scope.isNotEmpty()&&scope.all{it in full.ids}){"scope"}
        val curatedIds=KnowledgeCatalogPins.candidates.filter{it.kind==Kind.KNOWLEDGE&&it.localBodyAvailable}.map{it.id}.toSet()
        return ContextTask(taskId,full,scope,curatedIds,clock)
    }
    internal fun agentRead(query:String,collection:String,document:String?,line:Int?,
        limit:Int,allowed:Boolean,canceled:()->Boolean):List<FullKnowledgeCorpus.Chunk>{
        require(allowed && !canceled()){"consent_or_canceled"}
        val source=requireNotNull(corpus)
        require(query.isNotBlank() && query.length<=160 && query.none{it.code<32})
        require(limit in 0..3600)
        val scope=when(collection){
            "knowledge" -> if(document==null) source.ids else setOf(document).also{require(document in source.ids)}
            "glossary" -> setOf("myanmar-domain-glossary").also{require(document==null)}
            else -> throw IllegalArgumentException("collection")
        }
        val hits=if(line!=null){
            listOf(source.atLine(requireNotNull(document),line)).filter{it.end-it.start<=limit}
        }else{
            val matches=CuratedReview.aliasMatches(FixtureKind.KNOWLEDGE,query,
                KnowledgeCatalogPins.candidates.filter{it.kind==Kind.KNOWLEDGE && it.localBodyAvailable}.map{it.id}.toSet())
            source.select(query,scope,KnowledgeCatalogPins.candidates.filter{it.id in matches},limit)
        }
        require(!canceled()){"canceled"}
        return hits
    }

    class ContextualKnowledgeRequest internal constructor(
        val requestId:String,val taskId:String,val question:String,
        private val evidence:List<FullKnowledgeCorpus.Chunk>,val groqConsent:Boolean
    ){
        fun wireRequest():Map<String,Any> = mapOf(
            "version" to 4,"requestId" to requestId,"taskId" to taskId,"baseBuild" to BASE_BUILD,
            "product" to PRODUCT,"knowledge" to KNOWLEDGE,"question" to question,
            "entries" to evidence.map{mapOf("id" to it.id,"start" to it.start,"text" to it.text)}
        )
        fun wireConsent():Map<String,Any> = mapOf("version" to 1,
            "cloudflare" to true,"groq" to groqConsent,"scope" to "app-knowledge-v2")
        fun evidenceReferences():List<Map<String,Any>> = evidence.map{
            mapOf("path" to it.doc.path,"blob" to it.doc.blob,"startLine" to it.startLine,
                "endLine" to it.endLine,"review" to it.doc.reviewQueue)
        }
    }
    class ContextTask internal constructor(private val taskId:String,private val corpus:FullKnowledgeCorpus,
        private val scope:Set<String>,private val aliases:Set<String>,private val clock:()->Long){
        private val start=clock()
        private var closed=false
        @Synchronized fun prepare(requestId:String,question:String,cloudflareConsent:Boolean,
            groqConsent:Boolean,maxEvidenceBytes:Int=2400):ContextualKnowledgeRequest? {
            require(!closed&&cloudflareConsent){"consent_or_closed"}
            require(requestId.matches(Regex("[A-Za-z0-9_-]{16,80}"))&&requestId!=taskId){"request_id"}
            require(question.isNotBlank()&&question.length<=320&&question.toByteArray(Charsets.UTF_8).size<=1200&&'\u0000' !in question){"question"}
            require(maxEvidenceBytes in 1200..3600){"byte_budget"}
            val now=clock();require(start>=0&&now>=start&&now-start<5000){"deadline"}
            val matches=CuratedReview.aliasMatches(FixtureKind.KNOWLEDGE,question,aliases).toSet()
            val boosted=KnowledgeCatalogPins.candidates.filter{it.id in matches}
            val result=corpus.select(question,scope,boosted,maxEvidenceBytes)
            val end=clock();require(end>=now&&end-start<5000){"deadline"}
            closed=true
            if(result.isEmpty())return null
            return ContextualKnowledgeRequest(requestId,taskId,question,result,groqConsent)
        }
        @Synchronized fun cancel(){closed=true}
    }

    class Task internal constructor(val taskId:String,private val scope:Set<String>,
        private val local:CuratedReview.Task?,private val clock:()->Long) {
        private val start=clock()
        private var last=start
        private var closed=false
        private var ops=0
        private var releasePrepared=false
        private fun begin(){
            require(!closed && ops<12) { "closed_or_limit" }
            val now=clock()
            require(start>=0 && now>=last && now-start<5000) { "deadline_or_clock" }
            last=now;ops++
        }
        private fun visible(kind:Kind)=KnowledgeCatalogPins.candidates.filter { it.kind==kind && it.id in scope }
        @Synchronized fun search(kind:Kind,query:String):Lookup {
            begin()
            require(query.isNotBlank() && query.length<=160) { "query" }
            val words=norm(query).trim().split(Regex("\\s+"))
            require(words.size<=12) { "query" }
            val ids=local?.search(kind.fixture(),query).orEmpty().toSet()
            val matches=visible(kind).filter { p ->
                val hay=norm(p.title+" "+p.id+" "+p.path)
                p.id in ids || words.all { it in hay }
            }.take(5)
            return Lookup(when {
                matches.isEmpty()->Status.UNAVAILABLE
                matches.size>1->Status.AMBIGUOUS
                !matches[0].localBodyAvailable->Status.INDEX_ONLY
                else->Status.CANDIDATE
            },matches)
        }
        @Synchronized fun question(kind:Kind,query:String):Lookup {
            begin()
            require(query.isNotBlank() && query.length<=320) { "query" }
            val ids=local?.question(kind.fixture(),query)?.ids.orEmpty()
            val found=visible(kind).filter { it.id in ids }
            return Lookup(when(found.size){0->Status.UNAVAILABLE;1->Status.CANDIDATE;else->Status.AMBIGUOUS},found)
        }
        @Synchronized fun read(kind:Kind,id:String):Evidence {
            begin()
            val candidate=requireNotNull(visible(kind).singleOrNull { it.id==id }) { "unavailable" }
            require(candidate.localBodyAvailable && local!=null) { "index_only" }
            val result=local.read(kind.fixture(),id)
            require(result.pin.blob==candidate.blob && result.pin.commit==candidate.commit &&
                result.pin.startLine==candidate.startLine && result.pin.endLine==candidate.endLine &&
                result.pin.caveat==candidate.caveat) { "provenance_mismatch" }
            return Evidence(candidate,result.text)
        }
        /**
         * One explicitly consented, local, scoped candidate only. The gateway independently
         * validates the exact approved bytes and chooses the provider using existing Auto.
         * No user question, history, source text, provider override or database input.
         */
        @Synchronized fun prepareReviewedKnowledge(
            requestId:String,id:String,cloudflareConsent:Boolean,groqConsent:Boolean
        ):ReviewedKnowledgeRequest {
            require(!releasePrepared && cloudflareConsent) { "consent_or_release_limit" }
            require(requestId.matches(Regex("[A-Za-z0-9_-]{16,80}")) && requestId!=taskId) { "request_id" }
            require(id in setOf("home-summary-states","theme-language","session-terms")) { "release_denied" }
            val evidence=read(Kind.KNOWLEDGE,id)
            releasePrepared=true
            return ReviewedKnowledgeRequest(requestId,taskId,id,evidence.text,groqConsent)
        }
        @Synchronized fun cancel(){closed=true;local?.cancel()}
    }
}
