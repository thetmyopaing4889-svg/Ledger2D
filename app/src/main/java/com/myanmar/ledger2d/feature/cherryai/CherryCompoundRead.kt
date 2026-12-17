package com.myanmar.ledger2d.feature.cherryai

import java.math.BigInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONArray
import org.json.JSONObject

/** V8 bounded declarative composition of existing read-only functions, not a code interpreter. */
internal object CherryCompoundRead {
    const val scope="compound_read"
    const val maxSteps=6
    private val id=Regex("[a-z][a-z0-9_]{0,15}")
    private val decimal=Regex("-?(0|[1-9][0-9]{0,23})")
    private val readTools=mapOf(
        "read_directory_count" to "count", "read_working_context" to "working_context",
        "read_saved_draw" to "draw_result", "read_directory_identity" to "directory_identity",
        "read_session_summary" to "session_summary"
    )
    private val fields=setOf("entryCount","stake","commission","payout","agents","customers")
    private fun JSONObject.keysSet()=keys().asSequence().toSet()
    private fun JSONObject.str(k:String)=opt(k) as? String
    private fun exact(j:JSONObject,vararg keys:String)=j.keysSet()==keys.toSet()
    private fun validId(s:String?)=s!=null&&id.matches(s)
    private fun readScope(tool:String,args:JSONObject):String? =
        if(tool=="read_directory_count")args.str("scope") else readTools[tool]
    private fun validRead(tool:String,args:JSONObject):Boolean {
        val type=readScope(tool,args)?:return false
        return if(tool=="read_directory_count")exact(args,"scope")&&type in setOf("agents","customers","both")
        else CherryNativeRead.validTypedAction(type,args)
    }
    private fun placeholder(key:String,v:JSONObject,step:JSONObject,previous:Map<String,JSONObject>):String? {
        if(!exact(v,"ref","field")||v.str("field")!=key||!validId(v.str("ref")))return null
        val source=previous[v.str("ref")?:return null]?:return null
        if(key in setOf("date","session")&&source.str("tool")=="read_working_context")return if(key=="date")"2000-01-01" else "MORNING"
        if(key=="id"&&source.str("tool")=="read_directory_identity"&&source.getJSONObject("args").str("kind")==step.getJSONObject("args").str("kind"))return "1"
        return null
    }
    private fun sourceSupports(field:String,source:JSONObject?):Boolean {
        if(source==null)return false
        val args=source.optJSONObject("args")?:return false
        return when(source.str("tool")){
            "calculate"->args.str("field")==field
            "read_session_summary"->field in setOf("entryCount","stake","commission","payout")
            "read_directory_count"->field in setOf("agents","customers")&&(args.str("scope")=="both"||args.str("scope")==field)
            else->false
        }
    }
    fun validAction(a:JSONObject):Boolean {
        if(!exact(a,"steps")||a.toString().toByteArray(Charsets.UTF_8).size>4200)return false
        val steps=a.optJSONArray("steps")?:return false
        if(steps.length() !in 2..maxSteps)return false
        val previous=linkedMapOf<String,JSONObject>()
        for(i in 0 until steps.length()){
            val s=steps.optJSONObject(i)?:return false
            val key=s.str("id")?:return false
            val tool=s.str("tool")?:return false
            val args=s.optJSONObject("args")?:return false
            if(!exact(s,"id","tool","args")||!validId(key)||previous.containsKey(key))return false
            if(tool=="calculate"){
                val field=args.str("field")?:return false
                val operation=args.str("operation")?:return false
                val sources=args.optJSONArray("sources")?:return false
                if(!exact(args,"operation","field","sources")||operation !in setOf("sum","difference")||field !in fields||sources.length() !in 2..maxSteps||
                    (operation=="difference"&&sources.length()!=2))return false
                val ids=(0 until sources.length()).map{sources.opt(it) as? String?:return false}
                if(ids.toSet().size!=ids.size||!ids.all{validId(it)&&sourceSupports(field,previous[it])})return false
            }else{
                if(tool !in readTools)return false
                val check=JSONObject()
                for(k in args.keysSet()){
                    val v=args.opt(k)
                    val replacement=when(v){is String->v;is JSONObject->placeholder(k,v,s,previous)?:return false;else->return false}
                    check.put(k,replacement)
                }
                if(!validRead(tool,check))return false
            }
            previous[key]=s
        }
        return true
    }
    private fun resolve(step:JSONObject,previous:Map<String,JSONObject>):JSONObject? {
        val args=step.getJSONObject("args")
        val out=JSONObject()
        for(key in args.keysSet()){
            val v=args.opt(key)
            if(v is String){out.put(key,v);continue}
            val e=previous[(v as JSONObject).str("ref")?:return null]?:return null
            if(e.str("status")!="ok")return null
            val result=e.getJSONObject("result")
            val found=if(key=="id"){
                if(result.optInt("matchCount",-1)!=1)return null
                result.optJSONArray("matches")?.optJSONObject(0)?.str("id")
            }else result.str(key)
            out.put(key,found?:return null)
        }
        return out.takeIf{validRead(step.getString("tool"),it)}
    }
    private fun number(v:Any?):BigInteger? {
        val text=when(v){is String->v;is Int->if(v>=0)v.toString() else return null;is Long->if(v>=0&&v<=9007199254740991L)v.toString() else return null;else->return null}
        if(!decimal.matches(text))return null
        return BigInteger(text)
    }
    private fun calculate(step:JSONObject,previous:Map<String,JSONObject>):JSONObject? {
        val args=step.getJSONObject("args")
        val field=args.getString("field")
        val sources=args.getJSONArray("sources")
        val numbers=(0 until sources.length()).map{i->
            val e=previous[sources.getString(i)]?:return null
            if(e.str("status")!="ok")return null
            val r=e.getJSONObject("result")
            val v=when(r.str("scope")){
                "calculation"->r.opt("value")
                "session_summary"->r.optJSONObject("summary")?.opt(field)
                else->r.opt(field)
            }
            number(v)?:return null
        }
        val total=if(args.getString("operation")=="sum")numbers.fold(BigInteger.ZERO){a,b->a+b} else numbers[0]-numbers[1]
        return JSONObject().put("scope","calculation").put("status","ok").put("field",field).put("value",total.toString())
    }
    private fun unavailable(type:String)=JSONObject().put("scope",type).put("status","unavailable")
    /** Each existing reader provides its own snapshot. Independent steps continue after missing data. */
    suspend fun execute(action:JSONObject,read:suspend (String,JSONObject)->JSONObject):JSONObject {
        require(validAction(action))
        val steps=action.getJSONArray("steps")
        val previous=linkedMapOf<String,JSONObject>()
        for(i in 0 until steps.length()){
            currentCoroutineContext().ensureActive()
            val step=steps.getJSONObject(i)
            val tool=step.getString("tool")
            val key=step.getString("id")
            val result=if(tool=="calculate")calculate(step,previous) else {
                val args=resolve(step,previous)
                if(args==null)null else {
                    val type=checkNotNull(readScope(tool,args))
                    try{
                        val r=read(type,args)
                        if(r.str("scope")==type&&r.str("status") in setOf("ok","unavailable"))r else unavailable(type)
                    }catch(e:CancellationException){throw e}
                    catch(_:Exception){unavailable(type)}
                }
            }
            val record=JSONObject().put("id",key).put("status",result?.str("status")?:"blocked")
            if(result!=null)record.put("result",result)
            previous[key]=record
        }
        val records=JSONArray();previous.values.forEach{records.put(it)}
        val result=JSONObject().put("scope",scope).put("status","ok").put("steps",records)
        return if(result.toString().toByteArray(Charsets.UTF_8).size<=16000)result else unavailable(scope)
    }
    fun counts(result:JSONObject):List<Int>? {
        if(result.str("scope")!=scope||result.str("status")!="ok")return null
        val steps=result.optJSONArray("steps")?:return null
        if(steps.length() !in 2..maxSteps)return null
        val statuses=(0 until steps.length()).map{steps.optJSONObject(it)?.str("status")}
        if(statuses.any{it !in setOf("ok","unavailable","blocked")})return null
        return listOf("ok","unavailable","blocked").map{s->statuses.count{it==s}}
    }
}
