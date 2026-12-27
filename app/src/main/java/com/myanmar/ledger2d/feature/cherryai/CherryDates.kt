package com.myanmar.ledger2d.feature.cherryai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.io.File
import java.security.KeyStore
import java.time.LocalDateTime
import java.time.MonthDay
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal enum class CherryOccasion(val label:String){
    Birthday("မွေးနေ့"), Together("ချစ်သူဖြစ်တဲ့ နှစ်ပတ်လည်"), Wedding("မင်္ဂလာနှစ်ပတ်လည်")
}

internal fun cherryDay(value:String):MonthDay?{
    val parts=value.trim().map{if(it in '၀'..'၉')'0'+(it-'၀') else it}.joinToString("")
    if(!Regex("[0-9]{1,2}/[0-9]{1,2}").matches(parts))return null
    return runCatching{MonthDay.of(parts.substringAfter('/').toInt(),parts.substringBefore('/').toInt())}.getOrNull()
}

internal data class CherryDates(val days:Map<CherryOccasion,MonthDay> = emptyMap(),val enabled:Boolean=false){
    init { require(!enabled||days.isNotEmpty()) }

    /** Fixed v1 order, independent of language and calendar year. Never added to ChatState. */
    fun encode():ByteArray{
        val result=byteArrayOf(1,if(enabled)1 else 0,0,0,0,0,0,0)
        listOf(CherryOccasion.Birthday,CherryOccasion.Together,CherryOccasion.Wedding).forEachIndexed{i,k->
            days[k]?.let{result[2+i*2]=it.monthValue.toByte();result[3+i*2]=it.dayOfMonth.toByte()}
        }
        return result
    }
    companion object{
        fun decode(raw:ByteArray):CherryDates{
            require(raw.size==8&&raw[0].toInt()==1&&raw[1].toInt() in 0..1)
            val days=mutableMapOf<CherryOccasion,MonthDay>()
            listOf(CherryOccasion.Birthday,CherryOccasion.Together,CherryOccasion.Wedding).forEachIndexed{i,k->
                val month=raw[2+i*2].toInt()
                val day=raw[3+i*2].toInt()
                if(month!=0||day!=0)days[k]=MonthDay.of(month,day)
            }
            return CherryDates(days,raw[1].toInt()==1)
        }
    }
}

internal fun cherryGreeting(now:LocalDateTime,dates:CherryDates):String{
    val hello=when(now.hour){
        in 5..10->"မင်္ဂလာနံနက်ခင်းပါရှင့်။"
        in 11..15->"မင်္ဂလာနေ့လယ်ခင်းပါရှင့်။"
        in 16..18->"မင်္ဂလာညနေခင်းပါရှင့်။"
        else->"မင်္ဂလာညချမ်းပါရှင့်။"
    }
    if(dates.enabled)for(offset in 0..3){
        val day=MonthDay.from(now.toLocalDate().plusDays(offset.toLong()))
        val matches=CherryOccasion.entries.filter{dates.days[it]==day}
        if(matches.isEmpty())continue
        val names=matches.joinToString(" နဲ့ "){it.label}
        return hello+" "+when(offset){
            0->"ဒီနေ့က မှတ်ထားတဲ့ $names ပါရှင့်။"
            1->"မနက်ဖြန်က မှတ်ထားတဲ့ $names ပါရှင့်။"
            else->"နောက် $offset ရက်ဆို မှတ်ထားတဲ့ $names ရောက်ပါပြီရှင့်။"
        }
    }
    return hello+" Cherry ဘာကူညီပေးရမလဲ။"
}

private const val dateKey="cherry_private_days_v1"

internal fun sealCherryDates(key:SecretKey,dates:CherryDates):ByteArray{
    val cipher=Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE,key)
    cipher.updateAAD(dateKey.toByteArray())
    val data=cipher.iv+cipher.doFinal(dates.encode())
    check(data.size==36)
    return data
}

internal fun openCherryDates(key:SecretKey,data:ByteArray):CherryDates{
    require(data.size==36)
    val cipher=Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.DECRYPT_MODE,key,GCMParameterSpec(128,data,0,12))
    cipher.updateAAD(dateKey.toByteArray())
    return CherryDates.decode(cipher.doFinal(data,12,data.size-12))
}

/** Private preview storage with an independent non-exportable key. Only run on IO. */
internal class CherryDatesStore(context:Context){
    private val file=AtomicFile(File(context.applicationContext.noBackupFilesDir,"cherry_days_v1"))
    private val alias=dateKey
    private fun key(create:Boolean)=cherryLocalKey(alias,create)
    private fun exists()=file.baseFile.exists()||File(file.baseFile.path+".bak").exists()
    fun load():CherryDates=synchronized(CherryDatesStore::class.java){loadFile()}
    private fun loadFile():CherryDates{
        if(!exists())return CherryDates()
        return openCherryDates(key(false),file.readFully())
    }
    fun replace(expected:CherryDates,next:CherryDates)=synchronized(CherryDatesStore::class.java){
        check(load()==expected)
        if(next.days.isEmpty()){
            file.delete()
            check(!exists())
        }else{
            val data=sealCherryDates(key(true),next)
            val stream=file.startWrite()
            try{stream.write(data);file.finishWrite(stream)}
            catch(e:Exception){file.failWrite(stream);throw e}
        }
        check(load()==next)
    }
}

internal fun cherryLocalKey(alias:String,create:Boolean):SecretKey{
        val store=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
        (store.getKey(alias,null) as? SecretKey)?.let{return it}
        check(create)
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").run{
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
            generateKey()
        }
    }
