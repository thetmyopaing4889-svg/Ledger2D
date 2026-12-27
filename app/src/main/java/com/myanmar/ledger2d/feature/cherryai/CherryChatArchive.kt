package com.myanmar.ledger2d.feature.cherryai

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.Locale

internal data class CherryArchivedChat(val id:String, val created:Long, val updated:Long,
    val previous:String?, val messages:List<CherryMessage>) {
    val title get()=messages.firstOrNull()?.content?.replace(Regex("\\s+")," ")?.take(72) ?: "စကားဝိုင်းအသစ်"
}
internal data class CherryMemory(val id:String,val text:String,val updated:Long)
internal data class CherryChatState(val active:CherryArchivedChat,val memories:List<CherryMemory>,
    val memoryEnabled:Boolean,val budget:Int) {
    val enabledNotes get() = if (memoryEnabled) memories else emptyList()
}
internal data class CherryHistoryHit(val chatId:String,val index:Int,val role:String,val text:String)
internal val chatIdPattern = Regex("[a-f0-9-]{36}")

/** Canonical transcripts are separate from ledger storage and excluded from automatic device backup.
 * Atomic files retain the original complete messages. Never replace a corrupt archive with an empty one. */
internal class CherryChatArchive(private val root:File) {
    companion object {
        private var shared:CherryChatArchive?=null
        @Synchronized fun get(context:Context):CherryChatArchive =
            shared ?: CherryChatArchive(File(context.applicationContext.noBackupFilesDir,"cherry_ai_chat_v1")).also{shared=it}
    }
    private val meta get()=AtomicFile(File(root,"state.json"))
    private fun file(id:String):AtomicFile {
        require(chatIdPattern.matches(id))
        return AtomicFile(File(root,"chat-$id.json"))
    }
    private fun read(f:AtomicFile):JSONObject=JSONObject(String(f.readFully(),Charsets.UTF_8))
    private fun write(f:AtomicFile,value:JSONObject){
        check(root.isDirectory||root.mkdirs())
        val stream=f.startWrite()
        try{stream.write(value.toString().toByteArray(Charsets.UTF_8));f.finishWrite(stream)}
        catch(e:Exception){f.failWrite(stream);throw e}
    }
    private fun exists(f:AtomicFile)=f.baseFile.exists()||File(f.baseFile.path+".bak").exists()
    private fun initial(previous:String?=null):CherryArchivedChat {
        val now=System.currentTimeMillis()
        return CherryArchivedChat(UUID.randomUUID().toString(),now,now,previous,emptyList())
    }
    private fun writeChat(chat:CherryArchivedChat){
        val messages=JSONArray()
        chat.messages.forEach { message ->
            val row = JSONObject().put("role",message.role).put("content",message.content)
            message.calendarDay?.let { row.put("calendarDay",it) }
            messages.put(row)
        }
        write(file(chat.id),JSONObject().put("version",1).put("id",chat.id).put("created",chat.created)
            .put("updated",chat.updated).put("previous",chat.previous?:JSONObject.NULL).put("messages",messages))
    }
    private fun readChat(id:String):CherryArchivedChat {
        val x=read(file(id));check(x.getInt("version")==1&&x.getString("id")==id)
        val a=x.getJSONArray("messages")
        val messages=(0 until a.length()).map { i->
            val m=a.getJSONObject(i)
            val day = if (m.isNull("calendarDay")) null else m.getString("calendarDay").also {
                check(i % 2 == 0 && java.time.LocalDate.parse(it).toString() == it)
            }
            CherryMessage(m.getString("role"),m.getString("content"),day)
        }
        check(messages.size%2==0&&messages.withIndex().all{(i,m)->m.role==(if(i%2==0)"user" else "assistant")&&m.content.isNotBlank()})
        val prev=if(x.isNull("previous"))null else x.getString("previous").also{check(chatIdPattern.matches(it))}
        return CherryArchivedChat(id,x.getLong("created"),x.getLong("updated"),prev,messages)
    }
    private fun readState():CherryChatState {
        val x=read(meta);check(x.getInt("version")==1)
        val a=x.getJSONArray("memories")
        val memories=(0 until a.length()).map{
            val m=a.getJSONObject(it);CherryMemory(m.getString("id"),m.getString("text"),m.getLong("updated"))
        }
        check(memories.size<=8&&memories.all { chatIdPattern.matches(it.id)&&it.text.isNotBlank()&&it.text.toByteArray().size<=360 })
        val b=x.getInt("budget");check(b in CherryContextBudget.MIN..CherryContextBudget.MAX)
        return CherryChatState(readChat(x.getString("active")),memories,x.getBoolean("memoryEnabled"),b)
    }
    private fun writeState(s:CherryChatState){
        val a=JSONArray()
        s.memories.forEach { a.put(JSONObject().put("id",it.id).put("text",it.text).put("updated",it.updated)) }
        write(meta,JSONObject().put("version",1).put("active",s.active.id).put("memories",a)
            .put("memoryEnabled",s.memoryEnabled).put("budget",s.budget))
    }
    @Synchronized fun load():CherryChatState {
        if(exists(meta))return readState()
        // A missing index in a nonempty archive is an error, not permission to reset it.
        check(root.listFiles().orEmpty().none { it.name.startsWith("chat-") })
        val s=CherryChatState(initial(),emptyList(),true,CherryContextBudget.DEFAULT)
        writeChat(s.active);writeState(s);return s
    }
    @Synchronized fun append(chatId:String,question:String,answer:String,calendarDay:String? = null):CherryChatState {
        require(question.isNotBlank()&&answer.isNotBlank())
        val s=load();check(s.active.id==chatId)
        val next=s.active.copy(updated=System.currentTimeMillis(),messages=s.active.messages+
            listOf(CherryMessage("user",question,calendarDay),CherryMessage("assistant",answer)))
        writeChat(next)
        return s.copy(active=next)
    }
    @Synchronized fun newChat():CherryChatState {
        val s=load();if(s.active.messages.isEmpty())return s
        val next=s.copy(active=initial(s.active.id))
        writeChat(next.active);writeState(next);return next
    }
    /** Owner-approved rollover. Copy only a contiguous suffix of exact complete turns.
     * The previous archive, date anchors and owner notes remain intact; no model summary. */
    @Synchronized fun continueChat(expectedActive:String,question:String):CherryChatState {
        val s=load();check(s.active.id==expectedActive)
        if(s.active.messages.isEmpty())return s
        require(question.toByteArray().size<=8000)
        val recent=s.active.messages
        var carry=emptyList<CherryMessage>()
        for(n in 2..minOf(6,recent.size) step 2){
            val candidate=recent.takeLast(n)
            val assessment=CherryContextBudget.assess(candidate,question.ifBlank{"?"},s.enabledNotes,s.budget)
            // Reserve room for bounded history retrieval rather than filling the entire next window.
            val used=CherryContextBudget.estimateHistory(candidate)+CherryContextBudget.estimateMemory(s.enabledNotes)
            if(assessment.blocked||used>s.budget-1000)break
            carry=candidate
        }
        val next=s.copy(active=initial(s.active.id).copy(messages=carry))
        writeChat(next.active);writeState(next);return next
    }
    @Synchronized fun configure(budget:Int,memoryEnabled:Boolean):CherryChatState {
        require(budget in CherryContextBudget.MIN..CherryContextBudget.MAX)
        val s=load().copy(budget=budget,memoryEnabled=memoryEnabled);writeState(s);return s
    }
    @Synchronized fun saveMemory(id:String?,text:String):CherryChatState {
        val value=text.trim();require(value.isNotBlank()&&value.toByteArray().size<=360)
        val s=load()
        val items=s.memories.toMutableList()
        if(id==null){require(items.size<8);items.add(CherryMemory(UUID.randomUUID().toString(),value,System.currentTimeMillis()))}
        else {val i=items.indexOfFirst{it.id==id};require(i>=0);items[i]=CherryMemory(id,value,System.currentTimeMillis())}
        val next=s.copy(memories=items);writeState(next);return next
    }
    @Synchronized fun removeMemory(id:String):CherryChatState {
        val s=load();require(s.memories.any{it.id==id})
        val next=s.copy(memories=s.memories.filterNot{it.id==id});writeState(next);return next
    }
    // Separate file so earlier clients can update state.json without losing these records.
    private val checkpointFile get() = AtomicFile(File(root, "checkpoints-v1.json"))

    @Synchronized fun checkpoints(): List<CherryCheckpoint> {
        val file = checkpointFile
        if (!exists(file)) return emptyList()
        val data = read(file)
        check(data.getInt("version") == 1)
        val items = data.getJSONArray("items")
        check(items.length() <= CherryCheckpoint.MAX_COUNT)
        val records = List(items.length()) { i ->
            val item = items.getJSONObject(i)
            CherryCheckpoint(
                item.getString("id"), CherryCheckpointKind.valueOf(item.getString("kind")),
                item.getString("goal"), item.getString("progress"), item.getString("nextStep"),
                item.getBoolean("done"), item.getLong("revision")
            ).also { it.validate() }
        }
        check(records.distinctBy { it.id }.size == records.size)
        return records
    }

    /** Reject stale editors, deleted notes and an unreadable store. */
    @Synchronized fun updateCheckpoint(
        original: CherryCheckpoint?, replacement: CherryCheckpoint?
    ): List<CherryCheckpoint> {
        val records = checkpoints().toMutableList()
        if (original != null) {
            check(records.remove(original))
        } else {
            require(replacement != null && replacement.revision == 1L)
        }
        if (replacement != null) {
            replacement.validate()
            require(records.size < CherryCheckpoint.MAX_COUNT && records.none { it.id == replacement.id })
            if (original != null) {
                require(original.id == replacement.id && original.kind == replacement.kind &&
                    replacement.revision == original.revision)
            }
            val saved = if (original == null) replacement else
                replacement.copy(revision = Math.addExact(original.revision, 1L))
            records.add(0, saved)
        }
        val items = JSONArray()
        for (record in records) {
            items.put(JSONObject().put("id", record.id).put("kind", record.kind.name)
                .put("goal", record.goal).put("progress", record.progress).put("nextStep", record.nextStep)
                .put("done", record.done).put("revision", record.revision))
        }
        write(checkpointFile, JSONObject().put("version", 1).put("items", items))
        return records
    }

    @Synchronized fun checkpointDraft(selected: CherryCheckpoint, composer: String): String {
        check(selected in checkpoints())
        return selected.draft(composer)
    }

    @Synchronized fun chats():List<CherryArchivedChat> {
        load()
        return root.listFiles().orEmpty().mapNotNull { f->
            Regex("^chat-([a-f0-9-]{36})\\.json(?:\\.bak)?$").matchEntire(f.name)?.groupValues?.get(1)
        }.distinct().map(::readChat).filter{it.messages.isNotEmpty()}.sortedByDescending{it.updated}
    }
    @Synchronized fun portable(includeNotes:Boolean):CherryPortableArchive {
        val state=load()
        val files=root.listFiles()?:error("archive unreadable")
        val ids=files.mapNotNull{Regex("^chat-([a-f0-9-]{36})\\.json(?:\\.bak)?$").matchEntire(it.name)?.groupValues?.get(1)}.distinct()
        require(ids.size<=501&&files.filter{it.name.startsWith("chat-")}.sumOf{it.length()}<=8L*1024*1024)
        val rows=ids.map(::readChat).filter{it.messages.isNotEmpty()}.map{it.copy(previous=null)}
        return CherryPortableArchive(rows,if(includeNotes)state.memories else emptyList()).also{it.validate()}
    }
    // Restore only absent records. The input never picks an active chat or
    // reattaches an older-chat link. A partial IO failure can be retried.
    @Synchronized fun additions(snapshot:CherryPortableArchive):List<CherryArchivedChat>{
        snapshot.validate()
        val current=load()
        return snapshot.chats.filter{it.id!=current.active.id&&!exists(file(it.id))}
    }
    @Synchronized fun merge(snapshot:CherryPortableArchive,expected:CherryChatState,includeNotes:Boolean):CherryChatState{
        val current=load()
        check(current==expected)
        if(includeNotes)require(current.memories.isEmpty()&&snapshot.notes.isNotEmpty())
        val incoming=additions(snapshot)
        incoming.forEach { writeChat(it.copy(previous=null)) }
        if(includeNotes)writeState(current.copy(memories=snapshot.notes,memoryEnabled=false))
        return load()
    }

    // Delete deliberately removes only that older chat; confirmed owner memories are independent.
    @Synchronized fun deleteChat(id:String){
        val s=load();require(id!=s.active.id)
        val f=file(id);check(exists(f));f.delete();check(!exists(f))
    }
    /** Read only from the chat snapshot that requested the tool. A missing source is different
     * from a successful search without a match. Hold the same lock as newChat and deleteChat. */
    @Synchronized fun olderEvidence(
        active: String, query: String, chatId: String?, index: Int?, limit: Int
    ): List<CherryHistoryHit>? {
        if (readState().active.id != active) return null
        if (chatId == active) return emptyList()
        if (chatId != null && !exists(file(chatId))) return null
        if (index != null) {
            val source = readSource(chatId ?: return null, index) ?: return null
            return listOf(source)
        }
        val hits = search(query, limit, exclude = active, onlyChat = chatId, preferQuestions = limit == 6)
        // For a two-message recap keep the most recent pair, with the question first if space is tight.
        return if (limit == 2 && query.isBlank()) hits.sortedBy { it.index } else hits
    }

    @Synchronized fun search(query:String,limit:Int=2,exclude:String?=null, onlyChat:String?=null,preferQuestions:Boolean=false):List<CherryHistoryHit> {
        require((query.isNotBlank()||onlyChat!=null)&&query.toByteArray().size<=720&&limit in 1..20)
        val q=normalize(query)
        val terms=q.split(Regex("\\s+")).filter{it.length>=2}.distinct()
        if(q.isBlank()){
            if(onlyChat==exclude||onlyChat==null||!exists(file(onlyChat)))return emptyList()
            val recent=readChat(onlyChat).messages.withIndex().toList().asReversed()
            // A recap needs the preceding user's questions, not just the last assistant reply.
            val ranked=if(preferQuestions)recent.sortedBy{if(it.value.role=="user")0 else 1} else recent
            return ranked.take(limit).map{(i,m)->
                CherryHistoryHit(onlyChat,i,m.role,excerpt(m.content,""))
            }
        }
        val candidates = when {
            onlyChat == null -> chats().filter { it.id != exclude }
            onlyChat == exclude || !exists(file(onlyChat)) -> emptyList()
            else -> listOf(readChat(onlyChat))
        }
        return candidates.flatMap { chat->
            chat.messages.mapIndexedNotNull { i,m->
                val n=normalize(m.content)
                val score=(if(n.contains(q))100 else 0)+terms.count { n.contains(it) }*10
                if(score==0)null else Triple(score,chat.updated,CherryHistoryHit(chat.id,i,m.role,excerpt(m.content,query)))
            }
        }.sortedWith(compareByDescending<Triple<Int,Long,CherryHistoryHit>>{it.first}.thenByDescending{it.second}
            .thenByDescending { it.third.index })
            .take(limit).map{it.third}
    }
    @Synchronized fun readSource(id:String,index:Int):CherryHistoryHit? {
        require(chatIdPattern.matches(id)&&index>=0)
        if(!exists(file(id)))return null
        val m=readChat(id).messages.getOrNull(index)?:return null
        return CherryHistoryHit(id,index,m.role,excerpt(m.content,""))
    }
    /** A truncated search result must still contain the matched phrase or term. */
    fun retainsMatch(original: String, snippet: String, query: String): Boolean {
        val q = normalize(query)
        if (q.isBlank()) return true
        val shown = normalize(snippet)
        if (normalize(original).contains(q)) return shown.contains(q)
        return q.split(' ').any { it.length >= 2 && shown.contains(it) }
    }

    private fun normalize(s:String)=java.text.Normalizer.normalize(s,java.text.Normalizer.Form.NFKC)
        .lowercase(Locale.ROOT).replace(Regex("\\s+")," ").trim()
    private fun excerpt(s:String,q:String):String {
        val exact=s.indexOf(q,ignoreCase=true)
        val i=if(exact>=0)exact else q.split(Regex("\\s+")).filter{it.length>=2}
            .map{s.indexOf(it,ignoreCase=true)}.filter{it>=0}.minOrNull()?:0
        var start=(i-24).coerceAtLeast(0)
        if(start>0&&Character.isLowSurrogate(s[start]))start--
        return s.substring(start).let { text->
            // Bound by UTF-8 bytes without splitting surrogate pairs.
            val b=StringBuilder();var bytes=0;var k=0
            while(k<text.length){
                val cp=text.codePointAt(k);val chars=String(Character.toChars(cp));val size=chars.toByteArray().size
                if(bytes+size>720)break
                b.append(chars);bytes+=size;k+=Character.charCount(cp)
            }
            b.toString()
        }
    }
}
