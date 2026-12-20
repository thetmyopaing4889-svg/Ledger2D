package com.myanmar.ledger2d.feature.cherryai

import android.content.Context
import com.myanmar.ledger2d.LedgerApplicationContextHolder
import com.myanmar.ledger2d.core.domain.*
import com.myanmar.ledger2d.core.model.DrawIdentity
import com.myanmar.ledger2d.feature.main.*
import org.json.JSONArray
import org.json.JSONObject

/** Read-only projection of the curated reader and its native visible evidence mark. */
internal object CherryRulesRead {
    val views=setOf("RULE_INDEX","RULE_EVIDENCE")
    private fun key(v:Any?)=v is String&&v.matches(Regex("[A-Za-z0-9_#-]{1,100}"))
    fun valid(a:JSONObject):Boolean {
        val keys=a.keys().asSequence().toSet()
        return when(a.opt("view")){
            "RULE_INDEX"->keys==setOf("view","offset")||keys==setOf("view","offset","bookId")&&key(a.opt("bookId"))
            "RULE_EVIDENCE"->keys==setOf("view","bookId","ruleKey","period")&&key(a.opt("bookId"))&&key(a.opt("ruleKey"))&&a.opt("period") is Int&&a.optInt("period") in setOf(10,20)
            else->false
        }&&(a.opt("view")!="RULE_INDEX"||a.opt("offset") is Int&&a.optInt("offset") in 0..1000)
    }
    private fun books(context:Context):List<TwoDReaderBook>{
        val assets=context.assets
        val reader=assets.open("two_d_rules_reader.json").bufferedReader(Charsets.UTF_8).use{it.readText()}
        val source=assets.open("two_d_rules_source.txt").bufferedReader(Charsets.UTF_8).use{it.readText()}
        TwoDRulesCatalog.fromSource(source)
        return TwoDReaderCatalog.booksFromJson(reader)
    }
    private fun label(id:String,title:String):JSONObject {
        require(key(id)&&title.isNotBlank()&&title.length<=240)
        return JSONObject().put("id",id).put("title",title)
    }
    fun index(a:JSONObject,context:Context=LedgerApplicationContextHolder.context):JSONObject {
        val books=books(context)
        val labels=if(a.has("bookId")){
            val book=books.single{it.id==a.getString("bookId")}
            book.rules.map{label(CherryLibraryPresentation.key(book.id,it),it.title)}
        }else books.map{label(it.id,it.title)}
        val offset=a.getInt("offset")
        require(labels.size<=1000&&offset<=labels.size)
        val rows=labels.drop(offset).take(10)
        return JSONObject().put("total",labels.size).put("rows",JSONArray(rows))
            .put("nextOffset",if(offset+rows.size<labels.size)offset+rows.size else JSONObject.NULL)
    }
    fun evidence(draws:List<HistoricDraw>,snapshots:List<CherrySuccessSnapshot>,a:JSONObject,context:Context=LedgerApplicationContextHolder.context):JSONObject {
        require(snapshots.size<=12000)
        val books=books(context)
        val book=books.single{it.id==a.getString("bookId")}
        val rule=book.rules.single{CherryLibraryPresentation.key(book.id,it)==a.getString("ruleKey")}
        val ruleKey=CherryLibraryPresentation.key(book.id,rule)
        val latest=CherryVerifiedHistory.normalize(draws).asReversed()
        val completed=CherrySuccessEngine.completed(snapshots,latest.associate{DrawIdentity(it.date,it.session) to it.digit})
        val completedByTarget=completed.associateBy{it.snapshot.target}
        val recent=latest.take(a.getInt("period"))
        val period=recent.mapNotNull{completedByTarget[DrawIdentity(it.date,it.session)]}
        val ids=books.flatMap{it.rules}.map{it.id}.toSet()
        val keys=books.flatMap{b->b.rules.map{CherryLibraryPresentation.key(b.id,it)}}.toSet()
        val scores=CherryLibrarySuccessBridge.scoredCompleted(period,ids)
        val source=CherryLibraryPresentation.mergeForPresentation(
            CherryLibraryPresentation.projected(CherryLibrarySourceEvidence.scoredCompleted(period,ids)),
            CherryLibraryPresentation.projected(CherryLibrarySourceEvidence.scoredCompleted(completed,ids)))
        val archive=CherryLibraryArchive.mergeForPresentation(CherryLibraryArchive.build(period,keys),CherryLibraryArchive.build(completed,keys))
        val mark=CherryLibraryPresentation.displayEvidence(scores[ruleKey],source[ruleKey].orEmpty(),archive[ruleKey].orEmpty())
        return JSONObject().put("rule",label(ruleKey,rule.title)).put("confirmedInWindow",recent.size).put("scoredInWindow",period.size)
            .put("mark",mark?.let{JSONObject().put("kind",it.kind.name).put("group",it.group.name)
                .put("correct",it.correct).put("evaluated",it.evaluated)}?:JSONObject.NULL)
    }
}
