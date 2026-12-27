package com.myanmar.ledger2d.feature.cherryai

import com.myanmar.ledger2d.core.backup.CherryBackupCipher
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/** Only completed chat turns and optional owner notes. No active session,
 * preferences that grant permission, tool transcripts or pending work. */
internal data class CherryPortableArchive(
    val chats:List<CherryArchivedChat>,val notes:List<CherryMemory>
){
    fun validate(){
        require(chats.size<=500 && notes.size<=8 && (chats.isNotEmpty()||notes.isNotEmpty()))
        require(chats.distinctBy{it.id}.size==chats.size&&notes.distinctBy{it.id}.size==notes.size)
        fun validId(id:String)=UUID.fromString(id).toString()==id
        notes.forEach{require(validId(it.id)&&it.updated>0&&it.text.isNotBlank()&&it.text.toByteArray().size<=360)}
        var total=0
        chats.forEach { chat->
            require(validId(chat.id)&&chat.created>0&&chat.updated>0)
            require(chat.messages.isNotEmpty()&&chat.messages.size%2==0)
            total+=chat.messages.size
            require(total<=24000)
            chat.messages.forEachIndexed { index,message->
                require(message.role==(if(index%2==0)"user" else "assistant")&&message.content.isNotBlank())
                message.calendarDay?.let { require(index%2==0 && LocalDate.parse(it).toString()==it) }
            }
        }
    }
}

internal object CherryPortableCodec {
    private const val MAX=8*1024*1024
    private const val KIND="cherry-ai-history"
    // Distinct envelope prevents accidentally choosing a ledger backup.
    private val header="CHERRY-AI-1\n".toByteArray()
    fun save(snapshot:CherryPortableArchive,password:CharArray,output:OutputStream){
        snapshot.validate()
        val rows=JSONArray()
        snapshot.chats.forEach{ c->
            val content=JSONArray()
            c.messages.forEach { m->
                content.put(JSONObject().put("role",m.role).put("text",m.content).put("day",m.calendarDay?:JSONObject.NULL))
            }
            rows.put(JSONObject().put("id",c.id).put("created",c.created).put("updated",c.updated).put("messages",content))
        }
        val notes=JSONArray()
        snapshot.notes.forEach{notes.put(JSONObject().put("id",it.id).put("updated",it.updated).put("text",it.text))}
        val bytes=JSONObject().put("kind",KIND).put("version",1).put("chats",rows).put("notes",notes).toString().toByteArray()
        try {
            require(bytes.size<=MAX&&password.size>=8)
            output.write(header)
            CherryBackupCipher.encrypt(bytes.inputStream(),output,password)
        } finally { bytes.fill(0) }
    }
    fun open(input:InputStream,password:CharArray):CherryPortableArchive{
        header.forEach{require(input.read()==it.toInt())}
        val packed=ByteArrayOutputStream()
        val buffer=ByteArray(8192)
        while(true){
            val n=input.read(buffer)
            if(n<0)break
            require(n>0&&packed.size()+n<=MAX+256)
            packed.write(buffer,0,n)
        }
        val plain=ByteArrayOutputStream()
        CherryBackupCipher.decrypt(packed.toByteArray().inputStream(),plain,password)
        require(plain.size() in 1..MAX)
        val doc=JSONObject(plain.toString("UTF-8"))
        require(doc.get("kind")==KIND&&doc.get("version")==1)
        val rows=doc.getJSONArray("chats")
        val notes=doc.getJSONArray("notes")
        require(rows.length()<=500&&notes.length()<=8)
        var total=0
        val chats=List(rows.length()){i->
            val c=rows.getJSONObject(i)
            val lines=c.getJSONArray("messages")
            total+=lines.length()
            require(total<=24000)
            CherryArchivedChat(c.get("id") as String,c.getLong("created"),c.getLong("updated"),null,
                List(lines.length()){ j->
                    val m=lines.getJSONObject(j)
                    CherryMessage(m.get("role") as String,m.get("text") as String,if(m.isNull("day"))null else m.get("day") as String)
                })
        }
        return CherryPortableArchive(chats,List(notes.length()){i->
            val n=notes.getJSONObject(i)
            CherryMemory(n.get("id") as String,n.get("text") as String,n.getLong("updated"))
        }).also{it.validate()}
    }
}
