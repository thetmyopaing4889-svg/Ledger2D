package com.myanmar.cherry.knowledgeprobe

import android.content.res.AssetManager
import java.text.Normalizer
import java.util.Locale

/**
 * Shared caller seam for the existing D2a local review library.
 * Not a provider tool, an installed-build attestation, or runtime publication approval.
 * A trusted app dispatcher must own task scope; model arguments cannot create it.
 */
class LocalKnowledgeLibrary private constructor(private val review: CuratedReview) {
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
            LocalKnowledgeLibrary(CuratedReview.open(assets,baseBuild,product,knowledge))
        internal fun open(review:CuratedReview)=LocalKnowledgeLibrary(review)
        private fun norm(s:String)=Normalizer.normalize(s,Normalizer.Form.NFKC).lowercase(Locale.ROOT)
        private fun Kind.fixture()=if(this==Kind.KNOWLEDGE) FixtureKind.KNOWLEDGE else FixtureKind.SOURCE
    }

    // Metadata only; body availability is explicit. These are not model prompts.
    fun documents():List<Document> = KnowledgeCatalogPins.documents.toList()
    fun candidates():List<Candidate> = KnowledgeCatalogPins.candidates.toList()

    fun startLocalTask(taskId:String,allowedIds:Set<String>,clock:()->Long={android.os.SystemClock.elapsedRealtime()}):Task {
        require(taskId.matches(Regex("[A-Za-z0-9_-]{16,80}"))) { "task_id" }
        val allowed=allowedIds.toSet()
        require(allowed.isNotEmpty() && allowed.all { id->KnowledgeCatalogPins.candidates.any { it.id==id } }) { "scope" }
        val local=KnowledgeCatalogPins.candidates.filter { it.localBodyAvailable && it.id in allowed }.map { it.id }.toSet()
        return Task(taskId,allowed,if(local.isEmpty()) null else review.task(Destination.LOCAL,local),clock)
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
