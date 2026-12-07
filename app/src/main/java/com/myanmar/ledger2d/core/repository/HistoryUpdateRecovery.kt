package com.myanmar.ledger2d.core.repository

import android.content.Context
import androidx.room.withTransaction
import com.myanmar.ledger2d.core.database.*
import com.myanmar.ledger2d.core.domain.DrawSchedule
import com.myanmar.ledger2d.core.domain.validHistoric2D
import com.myanmar.ledger2d.core.model.DrawIdentity
import com.myanmar.ledger2d.core.model.DrawSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** No new worker or LIVE dependency. Preferences are included in existing full backup. */
internal object HistoryRecoveryStart {
    const val PREFS = "cherry_history_recovery"
    private val zone = ZoneId.of("Asia/Yangon")

    @Suppress("DEPRECATION")
    private fun installation(context: Context) = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0)
    }.getOrNull()

    fun recordFirstUiUse(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.contains("first_ui") || prefs.contains("start")) return
        val info = installation(context)
        val exact = info != null && info.firstInstallTime == info.lastUpdateTime
        prefs.edit().putString("first_ui", LocalDate.now(zone).toString())
            .putBoolean("first_ui_exact", exact).apply()
    }

    internal fun resolve(context: Context, today: LocalDate, evidence: List<LocalDate>,
                         newestHistory: LocalDate?): Pair<LocalDate, Boolean> {
        val prefs=context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        fun date(key: String) = prefs.getString(key,null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val stored=date("start")
        if (stored != null) {
            require(!stored.isAfter(today)) { "ရက်စွဲကို ပြန်စစ်ပါ" }
            return stored to prefs.getBoolean("initialized",false)
        }
        val firstUi=date("first_ui")?.takeUnless { it.isAfter(today) } ?: today
        val install=installation(context)?.firstInstallTime?.takeIf { it > 0L }?.let {
            Instant.ofEpochMilli(it).atZone(zone).toLocalDate()
        }
        val legacy=newestHistory != null
        val exact=prefs.getBoolean("first_ui_exact",false) && !legacy
        val start=if(exact) firstUi else
            (evidence + listOfNotNull(firstUi,install, if (evidence.isEmpty() && legacy) newestHistory?.plusDays(1) else null))
                .filter { !it.isAfter(today) }.minOrNull() ?: today
        check(prefs.edit().putString("start",start.toString()).putBoolean("initialized",legacy).commit()) {
            "History စတင်ရက် သိမ်း၍ မရပါ"
        }
        return start to legacy
    }
    internal fun complete(context:Context) {
        check(context.getSharedPreferences(PREFS,Context.MODE_PRIVATE)
            .edit().putBoolean("initialized",true).commit()) { "History အခြေအနေ သိမ်း၍ မရပါ" }
    }
}

internal data class HistoryRecoverySummary(
    val initial:Boolean, val from:LocalDate, val through:LocalDate,
    val history:Int=0, val daily:Int=0, val winners:Int=0,
    val pending:Int=0, val conflicts:Int=0, val sourceUnavailable:Boolean=false,
) {
    fun message():String = if(initial) "History "+history+" ရက် ဖြည့်ပြီး" else
        "Result "+daily+" ရက် • ပေါက်ဂဏန်း "+winners+" ပွဲ" +
            (if(pending>0) " • ကျန် "+pending+" ရက်" else "") +
            (if(conflicts>0) " • ကွဲလွဲ "+conflicts+" ရက်" else "") +
            (if(sourceUnavailable) " • Data မရသေး၊ ပြန်စစ်ရန်" else "")
}

internal object MissingHistoryPolicy {
    private val zone=ZoneId.of("Asia/Yangon")
    fun digit(value:String?):String? = value?.takeIf(::validHistoric2D)
    fun money(value:String?):String? = value?.trim()?.takeIf {
        it.matches(Regex("""(?:[0-9]+|[0-9]{1,3}(?:,[0-9]{3})+)(?:\.[0-9]+)?"""))
    }
    private fun score(row:HistoryResultEntity):Int =
        listOf(row.morning2d,row.evening2d,row.modern930,row.internet930,row.modern200,row.internet200).count{digit(it)!=null} +
            listOf(row.morningSet,row.morningValue,row.eveningSet,row.eveningValue).count{money(it)!=null}
    data class Selection(val row:HistoryResultEntity?,val conflict:Boolean=false,val closed:Boolean=false)
    /** Reject competing final digits before the legacy first-in-source projection can hide them. */
    fun select(rows:List<HistoryResultEntity>):Selection {
        if(rows.isEmpty())return Selection(null)
        val valid=rows.filter { digit(it.morning2d)!=null || digit(it.evening2d)!=null }
        if(valid.isEmpty())return Selection(null,closed=rows.all {
            it.morning2d.equals("off",true)&&it.evening2d.equals("off",true)
        })
        if(valid.mapNotNull{digit(it.morning2d)}.distinct().size>1 ||
            valid.mapNotNull{digit(it.evening2d)}.distinct().size>1)return Selection(null,conflict=true)
        val best=valid.maxByOrNull{score(it)+10*listOf(it.morning2d,it.evening2d).count{d->digit(d)!=null}}!!
        fun stable(field:(HistoryResultEntity)->String, numeric:Boolean=false):String {
            val normalize:(String?)->String? = if(numeric) ::money else ::digit
            val values=valid.mapNotNull{normalize(field(it))}
            val keys=if(numeric)values.map{it.replace(",","").toBigDecimal().stripTrailingZeros().toPlainString()} else values
            return if(keys.distinct().size>1) "-" else normalize(field(best))?:"-"
        }
        // Never synthesize a combined row across partial observations. Mask conflicting metadata.
        return Selection(best.copy(
            morningSet=stable({it.morningSet},true),morningValue=stable({it.morningValue},true),
            eveningSet=stable({it.eveningSet},true),eveningValue=stable({it.eveningValue},true),
            modern930=stable({it.modern930}),internet930=stable({it.internet930}),
            modern200=stable({it.modern200}),internet200=stable({it.internet200}),
        ))
    }
    fun result(row:LiveDailyResultEntity?,session:DrawSession):String? =
        digit(if(session==DrawSession.MORNING)row?.morning2d else row?.evening2d)
    fun result(row:HistoryResultEntity?,session:DrawSession):String? =
        digit(if(session==DrawSession.MORNING)row?.morning2d else row?.evening2d)
    fun trustedLive(row:LiveDailyResultEntity?,session:DrawSession):String? {
        val at=(if(session==DrawSession.MORNING)row?.morningSourceAt else row?.eveningSourceAt) ?: return null
        val observed=Instant.ofEpochMilli(at).atZone(zone)
        val close=if(session==DrawSession.MORNING)DrawSchedule.morningResultTime else DrawSchedule.eveningResultTime
        if(row==null || observed.toLocalDate()!=row.date || observed.toLocalTime().isBefore(close.minusSeconds(10)))return null
        return result(row,session)
    }
    fun missing(row:LiveDailyResultEntity?,skipAM:Boolean=false,skipPM:Boolean=false):Boolean =
        digit(row?.modern930)==null || digit(row?.internet930)==null ||
        digit(row?.modern200)==null || digit(row?.internet200)==null ||
        (!skipAM && (digit(row?.morning2d)==null || money(row?.morningSet)==null || money(row?.morningValue)==null)) ||
        (!skipPM && (digit(row?.evening2d)==null || money(row?.eveningSet)==null || money(row?.eveningValue)==null))

    fun fill(old:LiveDailyResultEntity?, source:HistoryResultEntity?, date:LocalDate, now:Long,
             skipAM:Boolean=false,skipPM:Boolean=false):LiveDailyResultEntity? {
        if(source==null || source.date!=date)return old
        val base=old?:LiveDailyResultEntity(date=date,modern930=null,internet930=null,modern200=null,internet200=null,
            morning2d=null,morningSet=null,morningValue=null,evening2d=null,eveningSet=null,eveningValue=null,
            reference930SourceAt=null,reference200SourceAt=null,morningSourceAt=null,eveningSourceAt=null,updatedAt=now)
        fun fillDigit(previous:String?,incoming:String?):String?=if(digit(previous)!=null)previous else digit(incoming)?:previous
        fun fillMoney(previous:String?,incoming:String?):String?=if(money(previous)!=null)previous else money(incoming)?:previous
        val am=result(source,DrawSession.MORNING)
        val pm=result(source,DrawSession.EVENING)
        val allowAM=!skipAM&&am!=null&&(result(old,DrawSession.MORNING)==null||result(old,DrawSession.MORNING)==am)
        val allowPM=!skipPM&&pm!=null&&(result(old,DrawSession.EVENING)==null||result(old,DrawSession.EVENING)==pm)
        val ref930=digit(source.modern930)!=null&&digit(source.internet930)!=null&&
            (digit(base.modern930)==null||base.modern930==source.modern930)&&
            (digit(base.internet930)==null||base.internet930==source.internet930)
        val ref200=digit(source.modern200)!=null&&digit(source.internet200)!=null&&
            (digit(base.modern200)==null||base.modern200==source.modern200)&&
            (digit(base.internet200)==null||base.internet200==source.internet200)
        val next=base.copy(
            modern930=if(ref930)fillDigit(base.modern930,source.modern930)else base.modern930,
            internet930=if(ref930)fillDigit(base.internet930,source.internet930)else base.internet930,
            modern200=if(ref200)fillDigit(base.modern200,source.modern200)else base.modern200,
            internet200=if(ref200)fillDigit(base.internet200,source.internet200)else base.internet200,
            morning2d=if(allowAM)fillDigit(base.morning2d,source.morning2d)else base.morning2d,
            morningSet=if(allowAM)fillMoney(base.morningSet,source.morningSet)else base.morningSet,
            morningValue=if(allowAM)fillMoney(base.morningValue,source.morningValue)else base.morningValue,
            evening2d=if(allowPM)fillDigit(base.evening2d,source.evening2d)else base.evening2d,
            eveningSet=if(allowPM)fillMoney(base.eveningSet,source.eveningSet)else base.eveningSet,
            eveningValue=if(allowPM)fillMoney(base.eveningValue,source.eveningValue)else base.eveningValue,
        )
        return if(next==base)old else next.copy(updatedAt=now)
    }
    fun winner(old:LiveDailyResultEntity?, source:Selection, session:DrawSession):String? {
        if(source.conflict)return null
        val local=result(old,session)
        val remote=result(source.row,session)
        if(local!=null && remote!=null && local!=remote)return null
        if(source.closed && local==null)return null
        return trustedLive(old,session) ?: remote?.takeIf{local==null||local==it}
    }
}

/** Button-only repair. All network work precedes transactional rechecks; no historical timestamp is invented. */
internal class HistoryUpdateRecovery(
    private val db:LedgerDatabase, private val context:Context,
    private val clock:()->LocalDate={LocalDate.now(ZoneId.of("Asia/Yangon"))},
    private val fetch:suspend(LocalDate,LocalDate)->List<HistoryResultEntity> = HistorySync::fetchRecoveryRows,
) {
    companion object { private val mutex=Mutex() }
    suspend fun update():HistoryRecoverySummary=withContext(Dispatchers.IO) {
        mutex.withLock {
            val today=clock()
            val evidence=db.liveDailyResultDao().observeAll().first().map{it.date}+
                db.winningNumberDao().observeAll().first().map{it.date}+
                db.manualWinnerLockDao().observeAll().first().map{it.date}+
                db.betDao().recoveryDrawsThrough(today).map{it.date}
            val (start,initialized)=HistoryRecoveryStart.resolve(context,today,evidence,db.historyResultDao().maxDate())
            if(!initialized)initial(start,today) else recover(start,today)
        }
    }
    private suspend fun initial(start:LocalDate,today:LocalDate):HistoryRecoverySummary {
        val from=LocalDate.of(today.year-3,1,1)
        val through=start.minusDays(1)
        val rows=if(through.isBefore(from))emptyList() else fetch(from,through).filter{it.date in from..through}
        if(!through.isBefore(from))check(rows.any{
            MissingHistoryPolicy.digit(it.morning2d)!=null||MissingHistoryPolicy.digit(it.evening2d)!=null
        }){"History data မရသေးပါ"}
        check(clock()==today){"ရက်စွဲ ပြောင်းသွားပါသည်၊ ပြန်စစ်ပါ"}
        val changed=db.withTransaction {
            var count=0
            rows.groupBy{it.date}.forEach{(date,group)->
                // Keep the original historical display selection, separate from operational recovery.
                val row=group.maxByOrNull{listOf(it.morning2d,it.evening2d).count(::validHistoric2D)}!!
                if(db.historyResultDao().get(date)==null){db.historyResultDao().upsert(row);count++}
            }
            count
        }
        HistoryRecoveryStart.complete(context)
        return HistoryRecoverySummary(true,from,through,history=changed)
    }

    private suspend fun recover(start:LocalDate,today:LocalDate):HistoryRecoverySummary {
        val through=today.minusDays(1)
        if(through.isBefore(start))return HistoryRecoverySummary(false,start,through)
        val days=generateSequence(start){it.plusDays(1)}.takeWhile{!it.isAfter(through)}
            .filter(DrawSchedule::isWeekday).toList()
        val daily=db.liveDailyResultDao().observeAll().first().associateBy{it.date}
        val closed=db.closedDayDao().between(start,through).map{it.date}.toSet()
        val winners=db.winningNumberDao().observeAll().first().associateBy{DrawIdentity(it.date,it.session)}
        val locks=db.manualWinnerLockDao().observeAll().first().map{DrawIdentity(it.date,it.session)}.toSet()
        val entries=db.betDao().recoveryDrawsThrough(through).toSet()
        fun needsSource(day:LocalDate):Boolean {
            if(day in closed)return false
            val am=DrawIdentity(day,DrawSession.MORNING);val pm=DrawIdentity(day,DrawSession.EVENING)
            if(MissingHistoryPolicy.missing(daily[day],am in locks && am !in winners,pm in locks && pm !in winners))return true
            return listOf(am,pm).any{it in entries && it !in locks && it !in winners &&
                MissingHistoryPolicy.trustedLive(daily[day],it.session)==null}
        }
        val missingDays=days.filter(::needsSource)
        var sourceUnavailable=false
        val raw=if(missingDays.isEmpty())emptyList() else try {
            fetch(missingDays.first(),missingDays.last()).also{if(it.isEmpty())sourceUnavailable=true}
        }catch(cancelled:CancellationException){throw cancelled}
        catch(error:Exception){sourceUnavailable=true;emptyList()}
        val source=raw.filter{it.date in start..through}.groupBy{it.date}.mapValues{MissingHistoryPolicy.select(it.value)}
        check(clock()==today){"ရက်စွဲ ပြောင်းသွားပါသည်၊ ပြန်စစ်ပါ"}
        return db.withTransaction {
            var changed=0;var saved=0;var pending=0;var conflicts=0
            val liveDao=db.liveDailyResultDao();val winnerDao=db.winningNumberDao();val lockDao=db.manualWinnerLockDao()
            val currentEntries=db.betDao().recoveryDrawsThrough(through).toSet()
            for(day in days){
                if(db.closedDayDao().isClosed(day))continue
                val old=liveDao.get(day)
                val selection=source[day]?:MissingHistoryPolicy.Selection(null)
                val sessions=DrawSession.entries
                val currentWinners=sessions.associateWith{winnerDao.get(day,it)}
                val currentLocks=sessions.associateWith{lockDao.get(day,it)!=null}
                val hasLive=sessions.any{MissingHistoryPolicy.result(old,it)!=null}
                if(selection.closed&&!hasLive&&currentWinners.values.all{it==null})continue
                val mismatch=sessions.any{session->
                    val incoming=MissingHistoryPolicy.result(selection.row,session)
                    val known=MissingHistoryPolicy.result(old,session)?:currentWinners[session]?.digit
                    incoming!=null&&known!=null&&incoming!=known
                }
                if(selection.conflict||mismatch)conflicts++
                fun blocked(session:DrawSession):Boolean {
                    val existing=currentWinners[session]
                    val incoming=MissingHistoryPolicy.result(selection.row,session)
                    return (currentLocks[session]==true && existing==null)||
                        (existing!=null&&incoming!=null&&existing.digit!=incoming)
                }
                val next=MissingHistoryPolicy.fill(old,selection.row,day,System.currentTimeMillis(),
                    blocked(DrawSession.MORNING),blocked(DrawSession.EVENING))
                if(next!=null&&next!=old){liveDao.upsert(next);changed++}
                var missingWinner=false
                for(session in sessions){
                    val key=DrawIdentity(day,session)
                    if(key !in currentEntries||currentWinners[session]!=null||currentLocks[session]==true)continue
                    val value=MissingHistoryPolicy.winner(old,selection,session)
                    if(value==null){missingWinner=true;continue}
                    // Read/lock check and missing-only insert share this Room transaction.
                    if(winnerDao.get(day,session)==null&&lockDao.get(day,session)==null){
                        val time=System.currentTimeMillis()
                        winnerDao.upsert(WinningNumberEntity(date=day,session=session,digit=value,createdAt=time,updatedAt=time))
                        saved++
                    }
                }
                if(missingWinner||selection.conflict||mismatch||MissingHistoryPolicy.missing(next,
                    blocked(DrawSession.MORNING),blocked(DrawSession.EVENING)))pending++
            }
            HistoryRecoverySummary(false,start,through,daily=changed,winners=saved,pending=pending,
                conflicts=conflicts,sourceUnavailable=sourceUnavailable)
        }
    }
}
