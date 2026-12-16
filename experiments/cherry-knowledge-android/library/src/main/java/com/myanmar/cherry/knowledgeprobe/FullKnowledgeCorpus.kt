package com.myanmar.cherry.knowledgeprobe

import java.io.InputStream
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale

/** The pinned Markdown corpus, derived from the existing D1 inventory, not a new knowledge source. */
internal class FullKnowledgeCorpus private constructor(private val chunks:List<Chunk>) {
    data class Chunk(val id:String,val doc:LocalKnowledgeLibrary.Document,val start:Int,val end:Int,
        val startLine:Int,val endLine:Int,val text:String)
    val ids:Set<String> get()=chunks.map{it.id}.toSet()
    companion object {
        private fun hash(algo:String,b:ByteArray)=MessageDigest.getInstance(algo).digest(b)
            .joinToString("") { "%02x".format(it.toInt() and 255) }
        private fun bounded(reader:InputStream,max:Int):ByteArray=reader.use { input ->
            val buf=ByteArray(max+1);var n=0
            while(n<buf.size){val k=input.read(buf,n,buf.size-n);if(k<0)break
                require(k>0){"invalid_stream"};n+=k}
            require(n<=max){"size"};buf.copyOf(n)
        }
        private fun decode(b:ByteArray):String=b.toString(Charsets.UTF_8).also {
            require(it.toByteArray(Charsets.UTF_8).contentEquals(b)){"encoding"}
        }
        fun open(reader:(String)->InputStream):FullKnowledgeCorpus {
            val manifest=decode(bounded(reader("manifest.tsv"),150000))
            val rows=manifest.trimEnd('\n').split('\n').map { it.split('\t') }
            require(rows.size in 53..2000 && rows.all{it.size==6}){"manifest"}
            val grouped=rows.groupBy{it[0]}
            val documents=KnowledgeCatalogPins.documents.associateBy{it.path.substringAfterLast('/').removeSuffix(".md")}
            require(grouped.keys==documents.keys){"document_inventory"}
            val chunks=mutableListOf<Chunk>()
            for((id,doc) in documents){
                val body=bounded(reader("$id.md"),doc.bytes)
                require(body.size==doc.bytes && hash("SHA-1",("blob "+body.size+"\u0000").toByteArray()+body)==doc.blob){"document_pin"}
                decode(body)
                var offset=0;var line=1
                for(row in grouped.getValue(id)){
                    val start=row[1].toInt();val end=row[2].toInt()
                    require(start==offset && end>start && end<=body.size && end-start<=1200){"chunk_bounds"}
                    val bytes=body.copyOfRange(start,end);val text=decode(bytes)
                    val newlines=bytes.count{it==10.toByte()}
                    val last=line+newlines-(if(bytes.last()==10.toByte())1 else 0)
                    require(row[3].toInt()==line && row[4].toInt()==last &&
                        hash("SHA-256",bytes)==row[5]){"chunk_pin"}
                    chunks.add(Chunk(id,doc,start,end,line,last,text))
                    offset=end;line+=newlines
                }
                require(offset==body.size){"coverage"}
            }
            return FullKnowledgeCorpus(chunks.toList())
        }
        private fun norm(s:String)=Normalizer.normalize(s,Normalizer.Form.NFKC).lowercase(Locale.ROOT)
        private val ignored=setOf("what","how","why","please","explain","describe","tell","the","and","for","about","is","does","in","me","app","cherry",
            "ဘာလဲ","ဘယ်လို","ရှင်းပြပါ","မေးချင်တယ်","အကြောင်း","ကော","ပေးပါ")
        private fun terms(s:String)=Regex("[\\p{L}\\p{M}\\p{N}_-]+").findAll(norm(s)).map{it.value}
            .filter{it.length>=2 && it !in ignored}.distinct().take(20).toList()
        private fun grams(s:String)=s.windowed(3,1).toSet()
        private fun myanmar(s:String)=s.any{it in '\u1000'..'\u109f'}
    }
    // The line numbers belong to the exact Git blobs verified above. Route
    // complementary facts, never inferred device state or generated text.
    private fun coverage(question:String):List<Pair<String,Int>> {
        val q=norm(question).replace(Regex("\\s+"),"")
        fun has(vararg phrases:String)=phrases.any{norm(it) in q}
        val groups=mutableListOf<List<Pair<String,Int>>>()
        fun include(id:String,vararg lines:Int){groups.add(lines.map{id to it})}
        if(has("historyresultupdate","historyupdate","အတိတ်ရလဒ်များအပ်ဒိတ်","ထီပေါက်စဉ်အပ်ဒိတ်",
                "ရလဒ်မှတ်တမ်းများဖြည့်စွက်","အတိတ်ရလဒ်ပြန်ဖြည့်")){
            when {
                has("sourceမရ","ဒေတာမစုံ","ကွဲလွဲ","error","မအောင်မြင်") ->
                    include("workflow-settings-recovery",22,18)
                has("ဘယ်နား","ဘယ်မှာ","ဘယ်ကနေ","where") -> include("workflow-settings-recovery",12)
                has("ဘယ်ကယူ","ရင်းမြစ်","luke","source") -> include("history-recovery",7,8)
                else -> include("history-recovery",8,12,13)
            }
        }
        if(has("quickentry","အမြန်စာရင်း")&&has("သိမ်း","အတည်ပြု","save","preview","မူကြမ်း"))
            include("quick-entry",10,7)
        if(has("statement","စာရင်းရှင်းတမ်း","ရှင်းတမ်း")){
            if(has("သုည","မဝင်","pending","zero","ပေါက်ဂဏန်း"))include("statement-dashboard",8,7)
            else if(has("အပေါင်း","အနုတ်","ဒိုင်","ထိုးသား","commission"))include("statement-dashboard",12,14)
        }
        if(has("restore","အရန်ဖိုင်ပြန်","အရန်သိမ်းထားတာပြန်"))include("backup-restore",18,13)
        if(has("calendar","ပြက္ခဒိန်")&&has("ပိတ်ရက်","off","ရလဒ်"))include("workflow-live-result-calendar",17,18,19)
        if(has("2dlive","ယာယီရလဒ်")&&has("ပြနေ","ယာယီ","အတည်","loading"))include("workflow-live-result-calendar",10,9)
        // Round-robin across topics before adding supporting details.
        return (0..2).flatMap{i->groups.mapNotNull{it.getOrNull(i)}}.distinct()
    }

    // Agent reads only known documents and previously verified manifest chunks.
    internal fun atLine(id:String,line:Int):Chunk =
        requireNotNull(chunks.firstOrNull{it.id==id && line in it.startLine..it.endLine}){"invalid_line"}

    /** Lexical + alias boost + Myanmar character matching. Not vector/semantic inference. */
    fun select(question:String,scope:Set<String>,boosted:List<LocalKnowledgeLibrary.Candidate>,maxBytes:Int):List<Chunk> {
        val wanted=coverage(question)
        val chosen=mutableListOf<Chunk>();var used=0
        for((id,line) in wanted){
            if(id !in scope || chosen.size==8)continue
            val c=chunks.firstOrNull{it.id==id && line in it.startLine..it.endLine}?:continue
            if(c !in chosen && used+c.end-c.start<=maxBytes){
                chosen.add(c);used+=c.end-c.start
            }
        }
        val tokens=terms(question)
        if(tokens.isEmpty()&&boosted.isEmpty())return chosen
        val scored=chunks.asSequence().filter{it.id in scope && it !in chosen}.map { c ->
            val hay=norm(c.text);val title=norm(c.id.replace('-',' '))
            var score=0
            for(t in tokens){
                if(t in hay)score+=12+minOf(t.length,12)
                else if(myanmar(t)&&t.length>=5){
                    val g=grams(t);val overlap=g.count{it in hay}
                    if(g.isNotEmpty()&&overlap*3>=g.size*2)score+=3
                }
                if(t in title)score+=9
            }
            // Reuse the existing reviewed aliases and their exact source line spans.
            // Do not boost unrelated paragraphs just because the document matched.
            if(boosted.any{it.path==c.doc.path&&it.startLine<=c.endLine&&it.endLine>=c.startLine})score+=30
            if(c.doc.reviewQueue=="provenance-only")score=(score*2)/3
            // Once a focused passage was found, skip incidental hits from
            // unrelated headers or source links. Explicit aliases remain eligible.
            if(chosen.isNotEmpty() && score<30)score=0
            c to score
        }.filter{it.second>=12}.sortedWith(compareByDescending<Pair<Chunk,Int>>{it.second}
            .thenBy{it.first.id}.thenBy{it.first.start}).toList()
        val remaining=scored.toMutableList()
        while(chosen.size<8){
            val best=remaining.filter{used+it.first.end-it.first.start<=maxBytes}
                .maxByOrNull{(c,score)->score*(if(chosen.any{it.id==c.id})80 else 100)}?:break
            val c=best.first;remaining.remove(best);chosen.add(c);used+=c.end-c.start
        }
        return chosen
    }
}
