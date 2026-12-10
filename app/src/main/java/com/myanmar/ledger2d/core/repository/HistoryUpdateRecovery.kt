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
        val exact=prefs.getBoolean("first_ui_exact",false) && !legacy && evidence.none { it.isBefore(firstUi) }
        // Backdated draw identities are handled separately, not used to extend
        // the entire daily recovery interval. Installation time is only a hint.
        val start=if(exact) firstUi else
            (evidence + listOfNotNull(firstUi,install, if (evidence.isEmpty() && legacy) newestHistory?.plusDays(1) else null))
                .filter { it.year >= 2000 && !it.isAfter(today) }.minOrNull() ?: today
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
    fun message():String {
        val range=if(through.isBefore(from)) "" else " $from → $through"
        val updated=if(initial) "History$range ($history updates)"
            else "History $history ရက် • Result $daily ရက် • ပေါက်ဂဏန်း $winners ပွဲ"
        return updated +
            (if(pending>0) " • ဒေတာမစုံ/စစ်ရန် $pending ရက်" else "") +
            (if(conflicts>0) " • ကွဲလွဲ $conflicts ရက်" else "") +
            (if(sourceUnavailable) " • Source မရသေး" else "")
    }
}

internal object MissingHistoryPolicy {
    private val zone=ZoneId.of("Asia/Yangon")
    fun digit(value:String?):String? = value?.takeIf(::validHistoric2D)
    fun money(value:String?):String? = value?.trim()?.takeIf {
        it.matches(Regex("""(?:[0-9]+|[0-9]{1,3}(?:,[0-9]{3})+)(?:\.[0-9]+)?"""))
    }
    data class Selection(
        val row:HistoryResultEntity?,
        val conflictingSessions:Set<DrawSession> = emptySet(),
        val closed:Boolean=false,
    ) {
        val conflict:Boolean get()=conflictingSessions.isNotEmpty()
    }
    fun explicitClosed(row:HistoryResultEntity?):Boolean =
        row!=null && row.morning2d.trim().equals("off",true) && row.evening2d.trim().equals("off",true)
    /** Each independent checkpoint is selected from one internally consistent
     * observation. A conflicting AM digit cannot veto a corroborated PM digit. */
    fun select(rows:List<HistoryResultEntity>):Selection {
        if(rows.isEmpty())return Selection(null)
        val day=rows.first().date
        require(rows.all{it.date==day})
        val valid=rows.filter { digit(it.morning2d)!=null || digit(it.evening2d)!=null }
        if(valid.isEmpty())return Selection(null,closed=rows.all(::explicitClosed))
        val conflicts=mutableSetOf<DrawSession>()
        data class Group(val digit:String="-",val set:String="-",val value:String="-")
        fun normalizedMoney(x:String):String?=money(x)?.replace(",","")?.toBigDecimal()?.stripTrailingZeros()?.toPlainString()
        fun group(session:DrawSession):Group {
            fun d(r:HistoryResultEntity)=result(r,session)
            fun set(r:HistoryResultEntity)=if(session==DrawSession.MORNING)r.morningSet else r.eveningSet
            fun value(r:HistoryResultEntity)=if(session==DrawSession.MORNING)r.morningValue else r.eveningValue
            val candidates=valid.filter{d(it)!=null}
            if(candidates.mapNotNull(::d).distinct().size>1){conflicts.add(session);return Group()}
            val best=candidates.maxByOrNull{(if(money(set(it))!=null)1 else 0)+(if(money(value(it))!=null)1 else 0)}?:return Group()
            fun stable(field:(HistoryResultEntity)->String):String =
                if(candidates.mapNotNull{normalizedMoney(field(it))}.distinct().size>1)"-" else money(field(best))?:"-"
            return Group(d(best)!!,stable(::set),stable(::value))
        }
        val am=group(DrawSession.MORNING);val pm=group(DrawSession.EVENING)
        fun refs(first:(HistoryResultEntity)->String,second:(HistoryResultEntity)->String):Pair<String,String>{
            val a=valid.mapNotNull{digit(first(it))}.distinct()
            val b=valid.mapNotNull{digit(second(it))}.distinct()
            if(a.size!=1||b.size!=1||valid.none{digit(first(it))==a.single()&&digit(second(it))==b.single()})return "-" to "-"
            return a.single() to b.single()
        }
        val r930=refs({it.modern930},{it.internet930});val r200=refs({it.modern200},{it.internet200})
        val row=HistoryResultEntity(date=day,morning2d=am.digit,morningSet=am.set,morningValue=am.value,
            evening2d=pm.digit,eveningSet=pm.set,eveningValue=pm.value,
            modern930=r930.first,internet930=r930.second,modern200=r200.first,internet200=r200.second)
        return Selection(row,conflicts)
    }
    /** Cache rows are legacy first-wins projections. They can enrich only a
     * matching existing daily result; never establish a missing final digit. */
    fun localMetadata(old:LiveDailyResultEntity?,cached:HistoryResultEntity?):HistoryResultEntity? {
        if(old==null||cached==null)return null
        val am=result(old,DrawSession.MORNING)!=null&&result(old,DrawSession.MORNING)==result(cached,DrawSession.MORNING)
        val pm=result(old,DrawSession.EVENING)!=null&&result(old,DrawSession.EVENING)==result(cached,DrawSession.EVENING)
        if(!am&&!pm)return null
        return cached.copy(
            morning2d=if(am)cached.morning2d else "-", morningSet=if(am)cached.morningSet else "-", morningValue=if(am)cached.morningValue else "-",
            evening2d=if(pm)cached.evening2d else "-", eveningSet=if(pm)cached.eveningSet else "-", eveningValue=if(pm)cached.eveningValue else "-",
            modern930="-",internet930="-",modern200="-",internet200="-")
    }
    fun completeHistory(row:HistoryResultEntity?):Boolean =
        explicitClosed(row) || (row!=null && digit(row.morning2d)!=null && digit(row.evening2d)!=null &&
            money(row.morningSet)!=null && money(row.morningValue)!=null && money(row.eveningSet)!=null && money(row.eveningValue)!=null &&
            digit(row.modern930)!=null && digit(row.internet930)!=null && digit(row.modern200)!=null && digit(row.internet200)!=null)
    /** Fill only missing fields in the pre-use archive. Never overwrite a valid
     * cached digit or attach metadata from a conflicting session. */
    fun fillArchive(old:HistoryResultEntity?,incoming:HistoryResultEntity?):HistoryResultEntity? {
        if(incoming==null)return old
        if(old==null)return incoming.takeIf { explicitClosed(it)||digit(it.morning2d)!=null||digit(it.evening2d)!=null }
        if(old.date!=incoming.date)return old
        if(explicitClosed(incoming)) {
            // A source OFF may complete a placeholder archive, but it must
            // never replace an already saved numeric history digit.
            if(explicitClosed(old) || digit(old.morning2d)!=null || digit(old.evening2d)!=null) return old
            return old.copy(morning2d="off",evening2d="off")
        }
        val am=digit(incoming.morning2d)!=null&&(digit(old.morning2d)==null||old.morning2d==incoming.morning2d)
        val pm=digit(incoming.evening2d)!=null&&(digit(old.evening2d)==null||old.evening2d==incoming.evening2d)
        fun d(a:String,b:String)=digit(a)?:digit(b)?:a
        fun m(a:String,b:String)=if(money(a)!=null)a else money(b)?:a
        return old.copy(morning2d=if(am)d(old.morning2d,incoming.morning2d)else old.morning2d,
            morningSet=if(am)m(old.morningSet,incoming.morningSet)else old.morningSet,
            morningValue=if(am)m(old.morningValue,incoming.morningValue)else old.morningValue,
            evening2d=if(pm)d(old.evening2d,incoming.evening2d)else old.evening2d,
            eveningSet=if(pm)m(old.eveningSet,incoming.eveningSet)else old.eveningSet,
            eveningValue=if(pm)m(old.eveningValue,incoming.eveningValue)else old.eveningValue,
            modern930=d(old.modern930,incoming.modern930),internet930=d(old.internet930,incoming.internet930),
            modern200=d(old.modern200,incoming.modern200),internet200=d(old.internet200,incoming.internet200))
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
        fun compatibleMoney(a:String?,b:String?):Boolean {
            val x=money(a)?.replace(",","")?.toBigDecimal()
            val y=money(b)?.replace(",","")?.toBigDecimal()
            return x==null||y==null||x.compareTo(y)==0
        }
        val allowAM=!skipAM&&am!=null&&(result(old,DrawSession.MORNING)==null||result(old,DrawSession.MORNING)==am)&&
            compatibleMoney(base.morningSet,source.morningSet)&&compatibleMoney(base.morningValue,source.morningValue)
        val allowPM=!skipPM&&pm!=null&&(result(old,DrawSession.EVENING)==null||result(old,DrawSession.EVENING)==pm)&&
            compatibleMoney(base.eveningSet,source.eveningSet)&&compatibleMoney(base.eveningValue,source.eveningValue)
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
        if(session in source.conflictingSessions)return null
        val local=result(old,session)
        val remote=result(source.row,session)
        if(local!=null && remote!=null && local!=remote)return null
        if(source.closed)return null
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

    /** External OFF is not allowed to outrank a user closure or saved result evidence. */
    private suspend fun externalClosureBlocked(date:LocalDate):Boolean {
        if(db.closedDayDao().isClosed(date)) return true
        val daily=db.liveDailyResultDao().get(date)
        if(DrawSession.entries.any { MissingHistoryPolicy.result(daily,it)!=null }) return true
        return DrawSession.entries.any {
            db.winningNumberDao().get(date,it)!=null || db.manualWinnerLockDao().get(date,it)!=null
        }
    }

    suspend fun update():HistoryRecoverySummary=withContext(Dispatchers.IO) {
        mutex.withLock {
            val today=clock()
            val evidence=db.liveDailyResultDao().observeAll().first().map{it.date}+
                db.winningNumberDao().observeAll().first().map{it.date}+
                db.manualWinnerLockDao().observeAll().first().map{it.date}+
                db.betDao().recoveryEntryCreationTimes().mapNotNull{stamp->
                    runCatching{Instant.ofEpochMilli(stamp).atZone(ZoneId.of("Asia/Yangon")).toLocalDate()}
                        .getOrNull()?.takeIf{it.year>=2000 && !it.isAfter(today)}
                }
            val (start,initialized)=HistoryRecoveryStart.resolve(context,today,evidence,db.historyResultDao().maxDate())
            if(!initialized)initial(start,today) else recover(start,today)
        }
    }
    private fun weekdays(from:LocalDate,through:LocalDate):List<LocalDate> =
        if(through.isBefore(from))emptyList() else generateSequence(from){it.plusDays(1)}
            .takeWhile{!it.isAfter(through)}.filter(DrawSchedule::isWeekday).toList()

    private suspend fun initial(start:LocalDate,today:LocalDate):HistoryRecoverySummary {
        val from=LocalDate.of(today.year-3,1,1)
        val through=start.minusDays(1)
        val rows=if(through.isBefore(from))emptyList() else fetch(from,through).filter{it.date in from..through}
        if(!through.isBefore(from))check(rows.any{
            MissingHistoryPolicy.digit(it.morning2d)!=null||MissingHistoryPolicy.digit(it.evening2d)!=null
        }){"History data မရသေးပါ"}
        check(clock()==today){"ရက်စွဲ ပြောင်းသွားပါသည်၊ ပြန်စစ်ပါ"}
        val summary=db.withTransaction {
            var count=0;var conflicts=0;var pending=0
            val dao=db.historyResultDao()
            val byDate=rows.groupBy{it.date}
            for(day in weekdays(from,through)){
                val group=byDate[day].orEmpty()
                val selected=MissingHistoryPolicy.select(group)
                if(selected.conflict)conflicts++
                val old=dao.get(day)
                val incoming=if(selected.closed) {
                    if(!externalClosureBlocked(day)) group.firstOrNull() else null
                } else selected.row
                val next=MissingHistoryPolicy.fillArchive(old,incoming)
                if(next!=null&&next!=old){dao.upsert(next);count++}
                if(!MissingHistoryPolicy.completeHistory(next)||selected.conflict)pending++
            }
            HistoryRecoverySummary(true,from,through,history=count,pending=pending,conflicts=conflicts)
        }
        // Partial source responses remain retryable in the archive on every
        // later tap. This flag records successful bootstrap, not completeness.
        HistoryRecoveryStart.complete(context)
        return summary
    }

    private suspend fun recover(start:LocalDate,today:LocalDate):HistoryRecoverySummary {
        val through=today.minusDays(1)
        val archiveFrom=LocalDate.of(today.year-3,1,1)
        val archiveDays=weekdays(archiveFrom,start.minusDays(1).coerceAtMost(through))
        val daily=db.liveDailyResultDao().observeAll().first().associateBy{it.date}
        val winners=db.winningNumberDao().observeAll().first().associateBy{DrawIdentity(it.date,it.session)}
        val locks=db.manualWinnerLockDao().observeAll().first().map{DrawIdentity(it.date,it.session)}.toSet()
        val entries=db.betDao().recoveryDrawsThrough(through).toSet()
        // Include older explicitly used draw identities without widening the
        // whole interval to an arbitrary backdated entry.
        val days=(weekdays(start,through)+entries.map{it.date}.filter(DrawSchedule::isWeekday)).distinct().sorted()
        val closed=if(days.isEmpty())emptySet() else db.closedDayDao().between(days.first(),days.last()).map{it.date}.toSet()
        val cached=db.historyResultDao().observeAll().first().associateBy{it.date}
        fun needsSource(day:LocalDate):Boolean {
            if(day in closed)return false
            // External off is provisional evidence, not a user-owned closure.
            // Recheck on each explicit update so a corrected source can recover.
            if(MissingHistoryPolicy.explicitClosed(cached[day]))return true
            val am=DrawIdentity(day,DrawSession.MORNING);val pm=DrawIdentity(day,DrawSession.EVENING)
            val local=MissingHistoryPolicy.fill(daily[day],MissingHistoryPolicy.localMetadata(daily[day],cached[day]),day,0,
                am in locks && am !in winners,pm in locks && pm !in winners)
            if(MissingHistoryPolicy.missing(local,am in locks && am !in winners,pm in locks && pm !in winners))return true
            return listOf(am,pm).any{it in entries && it !in locks && it !in winners &&
                MissingHistoryPolicy.trustedLive(daily[day],it.session)==null}
        }
        val missingDays=(days.filter(::needsSource)+archiveDays.filter{
            !MissingHistoryPolicy.completeHistory(cached[it])||MissingHistoryPolicy.explicitClosed(cached[it])
        }).distinct().sorted()
        var sourceUnavailable=false
        val raw=if(missingDays.isEmpty())emptyList() else try {
            fetch(missingDays.first(),missingDays.last()).also{if(it.isEmpty())sourceUnavailable=true}
        }catch(cancelled:CancellationException){throw cancelled}
        catch(error:Exception){sourceUnavailable=true;emptyList()}
        val groups=raw.filter{it.date in (missingDays.firstOrNull()?:through)..through}.groupBy{it.date}
        val source=groups.mapValues{MissingHistoryPolicy.select(it.value)}
        check(clock()==today){"ရက်စွဲ ပြောင်းသွားပါသည်၊ ပြန်စစ်ပါ"}
        return db.withTransaction {
            var historyChanged=0;var changed=0;var saved=0
            val pending=mutableSetOf<LocalDate>();val conflicts=mutableSetOf<LocalDate>()
            val liveDao=db.liveDailyResultDao();val winnerDao=db.winningNumberDao();val lockDao=db.manualWinnerLockDao()
            val historyDao=db.historyResultDao()
            for(day in archiveDays){
                val old=historyDao.get(day)
                val selected=source[day]
                val incoming=if(selected?.closed==true) {
                    if(!externalClosureBlocked(day)) groups[day]?.firstOrNull() else null
                } else selected?.row
                val next=MissingHistoryPolicy.fillArchive(old,incoming)
                if(next!=null&&next!=old){historyDao.upsert(next);historyChanged++}
                if(selected?.conflict==true)conflicts.add(day)
                if(!MissingHistoryPolicy.completeHistory(next)||selected?.conflict==true)pending.add(day)
            }
            val currentEntries=db.betDao().recoveryDrawsThrough(through).toSet()
            for(day in days){
                if(db.closedDayDao().isClosed(day))continue
                val old=liveDao.get(day)
                val selection=source[day]?:MissingHistoryPolicy.Selection(null)
                val sessions=DrawSession.entries
                val currentWinners=sessions.associateWith{winnerDao.get(day,it)}
                val currentLocks=sessions.associateWith{lockDao.get(day,it)!=null}
                val hasEvidence=old!=null||currentWinners.values.any{it!=null}||
                    sessions.any{DrawIdentity(day,it) in currentEntries}
                val cachedRow=historyDao.get(day)
                if(!hasEvidence&&(selection.closed||(source[day]==null&&MissingHistoryPolicy.explicitClosed(cachedRow)))){
                    if(selection.closed) {
                        if(!externalClosureBlocked(day)) {
                            val closedRow=MissingHistoryPolicy.fillArchive(cachedRow,groups[day]?.firstOrNull())
                            if(closedRow!=null&&closedRow!=cachedRow){historyDao.upsert(closedRow);historyChanged++}
                        } else {
                            conflicts.add(day)
                        }
                    }
                    continue
                }
                if(MissingHistoryPolicy.explicitClosed(cachedRow)&&selection.row!=null){
                    val corrected=MissingHistoryPolicy.fillArchive(cachedRow,selection.row)
                    if(corrected!=null&&corrected!=cachedRow){
                        historyDao.upsert(corrected);historyChanged++
                    }
                }
                val mismatch=sessions.any{session->
                    val incoming=MissingHistoryPolicy.result(selection.row,session)
                    val known=MissingHistoryPolicy.result(old,session)
                    val winner=currentWinners[session]?.digit
                    (incoming!=null&&((known!=null&&incoming!=known)||(winner!=null&&incoming!=winner)))||
                        (known!=null&&winner!=null&&known!=winner)
                }
                if(selection.conflict||mismatch||(selection.closed&&hasEvidence))conflicts.add(day)
                fun blocked(session:DrawSession):Boolean {
                    val existing=currentWinners[session]
                    val incoming=MissingHistoryPolicy.result(selection.row,session)
                    return session in selection.conflictingSessions||
                        (currentLocks[session]==true && existing==null)||
                        (existing!=null&&incoming!=null&&existing.digit!=incoming)
                }
                // Cache can supplement matching prior-day metadata, not
                // replace explicit remote conflict/closure or certify a winner.
                val supplement=if(source[day]==null)MissingHistoryPolicy.localMetadata(old,cachedRow)else selection.row
                val next=MissingHistoryPolicy.fill(old,supplement,day,System.currentTimeMillis(),
                    blocked(DrawSession.MORNING),blocked(DrawSession.EVENING))
                if(next!=null&&next!=old){
                    liveDao.upsert(next);changed++
                    // Provenance is appended in the SAME Room transaction.
                    // Keep old schema, timestamps and normal LIVE writer intact.
                    for(session in sessions){
                        val digit=MissingHistoryPolicy.result(next,session)
                        if(digit!=null&&MissingHistoryPolicy.result(old,session)==null&&
                            digit==MissingHistoryPolicy.result(selection.row,session)){
                            db.auditDao().insert(AuditEventEntity(entityType=HistoryRecoveryEvidence.TYPE,
                                entityId=day.toEpochDay(),action=session.name,detail=digit,
                                createdAt=System.currentTimeMillis()))
                        }
                    }
                }
                var missingWinner=false
                for(session in sessions){
                    val key=DrawIdentity(day,session)
                    if(key !in currentEntries||currentWinners[session]!=null||currentLocks[session]==true)continue
                    val value=MissingHistoryPolicy.winner(old,selection,session)
                    // A newly filled source digit must agree with the actual
                    // persisted daily result; otherwise retain unresolved state.
                    if(value==null||MissingHistoryPolicy.result(next,session)!=value){missingWinner=true;continue}
                    if(winnerDao.get(day,session)==null&&lockDao.get(day,session)==null){
                        val time=System.currentTimeMillis()
                        winnerDao.upsert(WinningNumberEntity(date=day,session=session,digit=value,createdAt=time,updatedAt=time))
                        if(MissingHistoryPolicy.trustedLive(old,session)!=value &&
                            MissingHistoryPolicy.result(selection.row,session)==value &&
                            !db.auditDao().isRecoveredHistoryDigit(day.toEpochDay(),session.name,value)){
                            db.auditDao().insert(AuditEventEntity(entityType=HistoryRecoveryEvidence.TYPE,
                                entityId=day.toEpochDay(),action=session.name,detail=value,createdAt=time))
                        }
                        saved++
                    }
                }
                if(missingWinner||day in conflicts||MissingHistoryPolicy.missing(next,
                    currentLocks[DrawSession.MORNING]==true&&currentWinners[DrawSession.MORNING]==null,
                    currentLocks[DrawSession.EVENING]==true&&currentWinners[DrawSession.EVENING]==null))pending.add(day)
            }
            HistoryRecoverySummary(false,start,through,history=historyChanged,daily=changed,winners=saved,pending=pending.size,
                conflicts=conflicts.size,sourceUnavailable=sourceUnavailable)
        }
    }
}
