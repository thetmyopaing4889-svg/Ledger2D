package com.myanmar.ledger2d.feature.cherryai

import android.app.Application
import androidx.room.Room
import com.myanmar.ledger2d.AppContainer
import com.myanmar.ledger2d.core.database.BetEntryEntity
import com.myanmar.ledger2d.core.database.BetLineEntity
import com.myanmar.ledger2d.core.database.AgentEntity
import com.myanmar.ledger2d.core.database.CustomerEntity
import com.myanmar.ledger2d.core.database.LedgerDatabase
import com.myanmar.ledger2d.core.database.WinningNumberEntity
import com.myanmar.ledger2d.core.database.HistoryResultEntity
import com.myanmar.ledger2d.core.database.LiveDailyResultEntity
import com.myanmar.ledger2d.core.database.ManualWinnerLockEntity
import com.myanmar.ledger2d.core.database.ClosedDayEntity
import com.myanmar.ledger2d.core.model.DrawSession
import com.myanmar.ledger2d.core.model.DrawIdentity
import java.time.LocalDate
import org.json.JSONObject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[33],manifest=Config.NONE,application=Application::class)
class CherryNativeReadTest {
    @Test fun trueZeroAndCurrentDirectoryCountsWithoutMutation() = runBlocking {
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),LedgerDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val container=AppContainer(db)
            val reader=CherryNativeRead(container)
            val empty=reader.directoryCount("both")
            assertEquals("ok",empty.getString("status"))
            assertEquals(0,empty.getInt("agents"));assertEquals(0,empty.getInt("customers"))
            val a=db.agentDao().upsert(AgentEntity(name="Fixture A",rate=80,createdAt=1,updatedAt=1))
            val b=db.agentDao().upsert(AgentEntity(name="Fixture B",rate=80,createdAt=1,updatedAt=1))
            db.customerDao().upsert(CustomerEntity(agentId=a,name="Fixture C",createdAt=1,updatedAt=1))
            db.customerDao().upsert(CustomerEntity(agentId=b,name="Fixture D",createdAt=1,updatedAt=1))
            val beforeAgents=container.agents.observeAll().first()
            val beforeCustomers=container.customers.getForAgent(a)+container.customers.getForAgent(b)
            val both=reader.directoryCount("both")
            assertEquals("ok",both.getString("status"));assertEquals(2,both.getInt("agents"));assertEquals(2,both.getInt("customers"))
            val agents=reader.directoryCount("agents")
            assertEquals(2,agents.getInt("agents"));assertFalse(agents.has("customers"))
            val customers=reader.directoryCount("customers")
            assertEquals(2,customers.getInt("customers"));assertFalse(customers.has("agents"))
            assertEquals(beforeAgents,container.agents.observeAll().first())
            assertEquals(beforeCustomers,container.customers.getForAgent(a)+container.customers.getForAgent(b))
            assertTrue(runCatching { reader.directoryCount("arbitrary_query") }.isFailure)
        } finally { if(db.isOpen)db.close() }
    }

    @Test fun savedDrawSnapshotDistinguishesZeroMissingConflictAndManualLock()=runBlocking{
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),LedgerDatabase::class.java)
            .allowMainThreadQueries().build()
        try{
            val container=AppContainer(db);val reader=CherryNativeRead(container)
            val date=LocalDate.of(2026,12,15);val morning=DrawSession.MORNING;val evening=DrawSession.EVENING
            fun action(session:DrawSession)=JSONObject().put("date",date.toString()).put("session",session.name)
            val first=reader.typedRead("draw_result",action(morning))
            assertEquals("ok",first.getString("status"));assertTrue(first.isNull("savedDigit"))
            assertEquals(true,CherryNativeRead.typedReadEmpty("draw_result",first))
            db.winningNumberDao().upsert(WinningNumberEntity(date=date,session=morning,digit="00",createdAt=1,updatedAt=2))
            db.historyResultDao().upsert(HistoryResultEntity(date=date,morning2d="42",morningSet="",morningValue="",
                evening2d="--",eveningSet="",eveningValue="",modern930="",internet930="",modern200="",internet200=""))
            db.liveDailyResultDao().upsert(LiveDailyResultEntity(date=date,modern930=null,internet930=null,modern200=null,internet200=null,
                morning2d="33",morningSet=null,morningValue=null,evening2d=null,eveningSet=null,eveningValue=null,
                reference930SourceAt=null,reference200SourceAt=null,morningSourceAt=3,eveningSourceAt=null,updatedAt=3))
            db.manualWinnerLockDao().upsert(ManualWinnerLockEntity(date=date,session=morning,createdAt=1,updatedAt=1))
            db.manualWinnerLockDao().upsert(ManualWinnerLockEntity(date=date,session=evening,createdAt=1,updatedAt=1))
            db.closedDayDao().upsert(ClosedDayEntity(date=date,createdAt=1,updatedAt=1))
            val before=db.winningNumberDao().getAll()
            val result=reader.typedRead("draw_result",action(morning))
            assertEquals("ok",result.getString("status"))
            assertEquals("00",result.getString("savedDigit"));assertEquals("42",result.getString("archiveDigit"))
            assertEquals("33",result.getString("liveDigit"));assertEquals(3L,result.getLong("liveSourceAt"))
            assertTrue(result.getBoolean("manualLock"));assertTrue(result.getBoolean("closedDay"));assertTrue(result.getBoolean("conflict"))
            assertEquals(false,CherryNativeRead.typedReadEmpty("draw_result",result))
            val other=reader.typedRead("draw_result",action(evening))
            assertTrue(other.isNull("savedDigit"));assertTrue(other.isNull("archiveDigit"));assertTrue(other.isNull("liveDigit"))
            assertTrue(other.getBoolean("archiveRowPresent"));assertTrue(other.getBoolean("liveRowPresent"));assertTrue(other.getBoolean("manualLock"))
            assertFalse(other.getBoolean("conflict"))
            assertEquals(before,db.winningNumberDao().getAll())
            assertEquals("42",container.history.get(date)?.morning2d)
            assertTrue(runCatching{reader.typedRead("draw_result",JSONObject().put("date","2026-02-30").put("session","MORNING"))}.isFailure)
            assertTrue(runCatching{reader.typedRead("draw_result",action(morning).put("sql","SELECT"))}.isFailure)
        }finally{if(db.isOpen)db.close()}
    }

    @Test fun workingContextReadsActualSelectionWithoutInitializingOrChangingIt()=runBlocking{
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),LedgerDatabase::class.java)
            .allowMainThreadQueries().build()
        try{
            val c=AppContainer(db);val reader=CherryNativeRead(c)
            assertEquals("unavailable",reader.typedRead("working_context",JSONObject()).getString("status"))
            val date=LocalDate.of(2026,12,10)
            c.workingContext.initialize(DrawIdentity(date,DrawSession.EVENING))
            val result=reader.typedRead("working_context",JSONObject())
            assertEquals("ok",result.getString("status"));assertEquals(date.toString(),result.getString("date"))
            assertEquals("EVENING",result.getString("session"))
            assertEquals(DrawIdentity(date,DrawSession.EVENING),c.workingContext.current)
            assertNull(CherryNativeRead.typedReadEmpty("working_context",result))
        }finally{if(db.isOpen)db.close()}
    }

    @Test fun exactIdentityAndScopedSessionSummaryPreserveOriginalRecords()=runBlocking{
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),LedgerDatabase::class.java)
            .allowMainThreadQueries().build()
        try{
            val container=AppContainer(db);val reader=CherryNativeRead(container)
            val a=db.agentDao().upsert(AgentEntity(name="Fixture A",rate=80,phone="private phone",createdAt=1,updatedAt=1))
            val b=db.agentDao().upsert(AgentEntity(name="Fixture B",rate=90,address="private address",createdAt=1,updatedAt=1))
            val c=db.customerDao().upsert(CustomerEntity(agentId=a,name="Fixture C",phone="private contact",createdAt=1,updatedAt=1))
            val d=db.customerDao().upsert(CustomerEntity(agentId=b,name="Fixture C",createdAt=1,updatedAt=1))
            val date=LocalDate.of(2026,12,15);val morning=DrawSession.MORNING;val evening=DrawSession.EVENING
            suspend fun add(agent:Long,customer:Long,session:DrawSession,day:LocalDate,amount:Long,rate:Long,commission:Long,digit:String){
                val id=db.betDao().insertEntry(BetEntryEntity(customerId=customer,agentId=agent,drawDate=day,drawSession=session,
                    sourceText="private raw source",commissionAmount=commission,payoutRate=rate,createdAt=1,updatedAt=1))
                db.betDao().insertLines(listOf(BetLineEntity(betEntryId=id,digit=digit,amount=amount)))
            }
            add(a,c,morning,date,1000,80,100,"00")
            add(a,c,morning,date,500,90,50,"42")
            add(b,d,morning,date,9000,90,900,"00")
            add(a,c,evening,date,2000,80,200,"00")
            add(a,c,morning,date.minusDays(1),3000,80,300,"00")
            db.winningNumberDao().upsert(WinningNumberEntity(date=date,session=morning,digit="00",createdAt=1,updatedAt=2))
            val before=container.bets.observeAgentEntries(a,date,morning).first()
            fun selector()=JSONObject().put("kind","customer").put("name","Fixture C")
            fun summary(a:JSONObject,session:DrawSession=morning)=a.put("date",date.toString()).put("session",session.name)
            val ambiguous=reader.typedRead("directory_identity",selector())
            assertEquals("ok",ambiguous.getString("status"));assertEquals(2,ambiguous.getInt("matchCount"))
            assertEquals("ambiguous",CherryScopedLedgerRead.resolution(ambiguous))
            assertNull(CherryNativeRead.typedReadEmpty("directory_identity",ambiguous))
            assertEquals(a.toString(),ambiguous.getJSONArray("matches").getJSONObject(0).getString("agentId"))
            assertEquals(b.toString(),ambiguous.getJSONArray("matches").getJSONObject(1).getString("agentId"))
            val noAmounts=reader.typedRead("session_summary",summary(selector()))
            assertTrue(noAmounts.isNull("summary"))
            val action=summary(selector().put("agentId",a.toString()))
            val result=reader.typedRead("session_summary",action)
            assertEquals("matched",CherryScopedLedgerRead.resolution(result));assertFalse(result.toString().contains("private"))
            val amounts=result.getJSONObject("summary")
            assertEquals(2,amounts.getInt("entryCount"));assertEquals("1500",amounts.getString("stake"))
            assertEquals("150",amounts.getString("commission"));assertEquals("00",amounts.getString("savedDigit"))
            assertEquals("80000",amounts.getString("payout"))
            assertEquals(false,CherryNativeRead.typedReadEmpty("session_summary",result))
            val agent=reader.typedRead("session_summary",summary(JSONObject().put("kind","agent").put("id",b.toString())))
            assertEquals("9000",agent.getJSONObject("summary").getString("stake"))
            assertEquals("810000",agent.getJSONObject("summary").getString("payout"))
            val eveningResult=reader.typedRead("session_summary",summary(JSONObject().put("kind","customer").put("id",c.toString()),evening))
            val eve=eveningResult.getJSONObject("summary")
            assertEquals("2000",eve.getString("stake"));assertTrue(eve.isNull("savedDigit"));assertTrue(eve.isNull("payout"))
            val zero=reader.typedRead("session_summary",summary(JSONObject().put("kind","customer").put("id",d.toString()),evening))
            assertEquals(true,CherryNativeRead.typedReadEmpty("session_summary",zero))
            assertEquals("0",zero.getJSONObject("summary").getString("stake"));assertTrue(zero.getJSONObject("summary").isNull("payout"))
            val missing=reader.typedRead("session_summary",summary(JSONObject().put("kind","customer").put("id",c.toString()).put("agentId",b.toString())))
            assertEquals("not_found",CherryScopedLedgerRead.resolution(missing));assertTrue(missing.isNull("summary"))
            assertNull(CherryNativeRead.typedReadEmpty("session_summary",missing))
            // Compound execution uses the existing real Room readers, not a duplicate ledger engine.
            val plan=JSONObject("""{"steps":[
                {"id":"who","tool":"read_directory_identity","args":{"kind":"customer","name":"Fixture C","agentId":"$a"}},
                {"id":"am","tool":"read_session_summary","args":{"kind":"customer","id":{"ref":"who","field":"id"},"date":"$date","session":"MORNING"}},
                {"id":"pm","tool":"read_session_summary","args":{"kind":"customer","id":{"ref":"who","field":"id"},"date":"$date","session":"EVENING"}},
                {"id":"total","tool":"calculate","args":{"operation":"sum","field":"stake","sources":["am","pm"]}},
                {"id":"payout","tool":"calculate","args":{"operation":"sum","field":"payout","sources":["am","pm"]}}
            ]}""")
            val compound=CherryCompoundRead.execute(plan){type,args->reader.typedRead(type,args)}
            assertEquals(listOf(4,0,1),CherryCompoundRead.counts(compound))
            val steps=compound.getJSONArray("steps")
            assertEquals("3500",steps.getJSONObject(3).getJSONObject("result").getString("value"))
            assertEquals("blocked",steps.getJSONObject(4).getString("status"))
            assertFalse(compound.toString().contains("private"))
            assertEquals(before,container.bets.observeAgentEntries(a,date,morning).first())
            assertTrue(runCatching{reader.typedRead("directory_identity",selector().put("id",c.toString()))}.isFailure)
            assertTrue(runCatching{reader.typedRead("session_summary",action.put("session","ALL"))}.isFailure)
        }finally{if(db.isOpen)db.close()}
    }
    @Test fun directoryCandidatesBoundedAndExactNameNotFuzzy()=runBlocking{
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),LedgerDatabase::class.java)
            .allowMainThreadQueries().build()
        try{
            val reader=CherryNativeRead(AppContainer(db))
            repeat(5){db.agentDao().upsert(AgentEntity(name="Duplicate",rate=80,createdAt=1,updatedAt=1))}
            fun name(n:String)=JSONObject().put("kind","agent").put("name",n)
            val result=reader.typedRead("directory_identity",name("Duplicate"))
            assertEquals(5,result.getInt("matchCount"));assertEquals(3,result.getJSONArray("matches").length())
            assertEquals("ambiguous",CherryScopedLedgerRead.resolution(result))
            val noMatch=reader.typedRead("directory_identity",name("Duplic"))
            assertEquals("not_found",CherryScopedLedgerRead.resolution(noMatch));assertEquals(true,CherryNativeRead.typedReadEmpty("directory_identity",noMatch))
        }finally{if(db.isOpen)db.close()}
    }
    @Test fun directoryProfilePreviewPreservesExistingDirectoryAndFinancialTerms()=runBlocking{
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),LedgerDatabase::class.java)
            .allowMainThreadQueries().build()
        try{
            val c=AppContainer(db);val reader=CherryNativeRead(c)
            val a=db.agentDao().upsert(AgentEntity(name="Fixture A",rate=80,phone="private",createdAt=1,updatedAt=1))
            val b=db.agentDao().upsert(AgentEntity(name="Fixture B",rate=90,createdAt=1,updatedAt=1))
            val x=db.customerDao().upsert(CustomerEntity(agentId=a,name="Fixture C",commissionRateBasisPoints=1500,phone="private",createdAt=1,updatedAt=1))
            val createAgent=JSONObject().put("kind","agent").put("operation","create").put("name","Fixture D").put("rate","80")
            val createCustomer=JSONObject().put("kind","customer").put("operation","create").put("name","Fixture D").put("agentId",a.toString()).put("commissionBasisPoints",0)
            val rename=JSONObject().put("kind","customer").put("operation","rename").put("name","Fixture E").put("agentId",a.toString()).put("targetId",x.toString())
            suspend fun preview(action:JSONObject)=reader.typedRead(CherryDirectoryProfile.scope,action)
            assertEquals("ready",preview(createAgent).getString("state"))
            assertEquals(0,preview(createCustomer).getJSONObject("profile").getInt("commissionBasisPoints"))
            val result=preview(rename)
            assertEquals("ready",result.getString("state"))
            assertEquals("Fixture C",result.getJSONObject("profile").getString("previousName"))
            assertEquals(1500,result.getJSONObject("profile").getInt("commissionBasisPoints"))
            assertFalse(result.toString().contains("private"))
            assertEquals("wrong_parent",preview(JSONObject(rename.toString()).put("agentId",b.toString())).getString("issue"))
            assertEquals("duplicate_name",preview(JSONObject(createAgent.toString()).put("name","fixture a")).getString("issue"))
            assertEquals("duplicate_name",preview(JSONObject(createCustomer.toString()).put("name","Fixture C")).getString("issue"))
            assertEquals("no_change",preview(JSONObject(rename.toString()).put("name","Fixture C")).getString("issue"))
            assertTrue(runCatching{preview(JSONObject(rename.toString()).put("commissionBasisPoints",0))}.isFailure)
            assertEquals(2,c.agents.observeAll().first().size)
            assertEquals(1,c.customers.getForAgent(a).size)
            assertEquals("Fixture C",c.customers.get(x)?.name)
            assertEquals(1500,c.customers.get(x)?.commissionRateBasisPoints)
            assertEquals("private",c.customers.get(x)?.phone)
            assertEquals(80L,c.agents.get(a)?.rate)
        }finally{if(db.isOpen)db.close()}
    }


    @Test fun directoryConfirmationCreatesAndRenamesExactlyOnceWithDurableReceipt()=runBlocking{
        val context=RuntimeEnvironment.getApplication()
        val db=Room.inMemoryDatabaseBuilder(context,LedgerDatabase::class.java).allowMainThreadQueries().build()
        val journal=CherryProfileJournal(context)
        try{
            val c=AppContainer(db);val reader=CherryNativeRead(c)
            val a=db.agentDao().upsert(AgentEntity(name="Fixture A",rate=80,phone="private",createdAt=1,updatedAt=1))
            val x=db.customerDao().upsert(CustomerEntity(agentId=a,name="Fixture C",commissionRateBasisPoints=1500,phone="private",createdAt=1,updatedAt=1))
            val original=checkNotNull(c.customers.get(x))
            val newAgent=JSONObject().put("kind","agent").put("operation","create").put("name","Fixture D").put("rate","90")
            val newCustomer=JSONObject().put("kind","customer").put("operation","create").put("name","Fixture E").put("agentId",a.toString()).put("commissionBasisPoints",0)
            val rename=JSONObject().put("kind","customer").put("operation","rename").put("name","Fixture F").put("agentId",a.toString()).put("targetId",x.toString())
            suspend fun prepare(action:JSONObject)=checkNotNull(reader.prepareProfileReview(action).review)
            val agentReview=prepare(newAgent)
            assertEquals(1,c.agents.observeAll().first().size)
            assertEquals(agentReview,journal.begin(agentReview).review)
            val added=reader.confirmProfileReview(agentReview)
            assertEquals(90L,c.agents.get(added)?.rate)
            // Simulate death after Room commit and before the journal receipt.
            val reopened=CherryProfileJournal(context)
            assertNull(reopened.load()?.savedId)
            assertEquals(added,reader.confirmProfileReview(checkNotNull(reopened.load()).review))
            reopened.saved(agentReview,added)
            assertEquals(added,reopened.load()?.savedId)
            reopened.clear(agentReview)
            assertNull(reopened.load())
            assertEquals(2,c.agents.observeAll().first().size)
            val customerReview=prepare(newCustomer)
            val customer=reader.confirmProfileReview(customerReview)
            assertEquals(customer,reader.confirmProfileReview(customerReview))
            assertEquals(0,c.customers.get(customer)?.commissionRateBasisPoints)
            val r=prepare(rename)
            assertEquals(x,reader.confirmProfileReview(r))
            assertEquals(x,reader.confirmProfileReview(r))
            val updated=checkNotNull(c.customers.get(x))
            assertEquals(original.copy(name="Fixture F",updatedAt=updated.updatedAt),updated)
            assertEquals(2,c.customers.getForAgent(a).size)
            val renameAgent=JSONObject().put("kind","agent").put("operation","rename").put("name","Fixture Z").put("targetId",a.toString())
            val old=checkNotNull(c.agents.get(a))
            assertEquals(a,reader.confirmProfileReview(prepare(renameAgent)))
            val changed=checkNotNull(c.agents.get(a))
            assertEquals(old.copy(name="Fixture Z",updatedAt=changed.updatedAt),changed)
            assertEquals(a,c.customers.get(x)?.agentId)
        }finally{
            journal.load()?.let{journal.clear(it.review)}
            db.close()
        }
    }

    @Test fun directoryConfirmationRejectsStaleParentTargetDuplicateAndChangedReceipt()=runBlocking{
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),LedgerDatabase::class.java).allowMainThreadQueries().build()
        try{
            val c=AppContainer(db);val reader=CherryNativeRead(c)
            val a=db.agentDao().upsert(AgentEntity(name="Fixture A",rate=80,createdAt=1,updatedAt=1))
            val x=db.customerDao().upsert(CustomerEntity(agentId=a,name="Fixture C",createdAt=1,updatedAt=1))
            val rename=JSONObject().put("kind","customer").put("operation","rename").put("name","Fixture D").put("agentId",a.toString()).put("targetId",x.toString())
            suspend fun prepare()=checkNotNull(reader.prepareProfileReview(rename).review)
            val stale=prepare()
            c.customers.save(checkNotNull(c.customers.get(x)).copy(phone="changed"))
            assertTrue(runCatching{reader.confirmProfileReview(stale)}.exceptionOrNull() is com.myanmar.ledger2d.core.repository.DirectEntryReviewChangedException)
            val staleParent=prepare()
            c.agents.save(checkNotNull(c.agents.get(a)).copy(rate=90))
            assertTrue(runCatching{reader.confirmProfileReview(staleParent)}.exceptionOrNull() is com.myanmar.ledger2d.core.repository.DirectEntryReviewChangedException)
            val duplicate=prepare()
            val other=db.customerDao().upsert(CustomerEntity(agentId=a,name="Fixture D",createdAt=1,updatedAt=1))
            assertTrue(runCatching{reader.confirmProfileReview(duplicate)}.exceptionOrNull() is com.myanmar.ledger2d.core.repository.DirectEntryReviewChangedException)
            assertEquals("Fixture C",c.customers.get(x)?.name)
            assertEquals("Fixture D",c.customers.get(other)?.name)
            val ready=checkNotNull(reader.prepareProfileReview(JSONObject(rename.toString()).put("name","Fixture E")).review)
            assertEquals(x,reader.confirmProfileReview(ready))
            assertTrue(runCatching{reader.confirmProfileReview(ready.copy(snapshot="0".repeat(64)))}.isFailure)
            assertEquals("Fixture E",c.customers.get(x)?.name)
            assertEquals("changed",c.customers.get(x)?.phone)
        }finally{db.close()}
    }

    private fun period(agent: Long, customer: Long, start: String = "2026-12-01", end: String = "2026-12-31") =
        JSONObject().put("agentId", agent.toString()).put("customerId", customer.toString())
            .put("start", start).put("end", end)

    @Test fun customerPeriodIsStrictAndSeparateFromLegacyScopes() {
        val scope = CherryCustomerStatement.scope
        assertFalse(scope in CherryNativeRead.typedScopes)
        assertTrue(CherryNativeRead.validTypedAction(scope, period(1, 2)))
        assertTrue(CherryNativeRead.validTypedAction(scope, period(1, 2, "2024-02-29", "2024-02-29")))
        for (action in listOf(
            period(1, 2, "2026-11-30"), period(1, 2, "2026-12-02", "2026-12-01"),
            period(1, 2, "2026-02-29", "2026-03-01"), period(-1, 2), period(1, -1),
            period(1, 2).put("session", "ALL"), period(1, 2).put("session", JSONObject.NULL),
            period(1, 2).put("customerId", 2), period(1, 2).put("agentId", "9223372036854775808"),
            period(1, 2).put("extra", true)
        )) assertFalse(CherryNativeRead.validTypedAction(scope, action))
    }

    @Test fun customerPeriodNeedsTwoResolvedIdentitiesFromThisRequest() {
        fun evidence(kind: String, id: String, count: Int) = JSONObject().put("scope","directory_identity")
            .put("kind",kind).put("status","ok").put("matchCount",count)
            .put("matches",org.json.JSONArray().put(JSONObject().put("id",id).put("agentId","1")))
        val action = period(1, 2)
        val ids = CherryCustomerStatement.Identities()
        ids.observe(evidence("customer","2",1))
        assertFalse(ids.permits(action))
        ids.observe(evidence("agent","1",2))
        assertFalse(ids.permits(action))
        val step = JSONObject().put("status","ok").put("result",evidence("agent","1",1))
        ids.observe(JSONObject().put("scope","compound_read").put("status","ok")
            .put("steps",org.json.JSONArray().put(step)))
        assertTrue(ids.permits(action))
        assertFalse(ids.permits(period(1, 3)))
        assertFalse(CherryCustomerStatement.Identities().permits(action))
    }

    @Test fun recordedAgentPeriodUsesSavedRatesAndKeepsPendingOutOfCustomerWinLoss() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), LedgerDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val container = AppContainer(db)
            val reader = CherryNativeRead(container)
            val scope = CherryCustomerStatement.scope
            val old = db.agentDao().upsert(AgentEntity(name="Old",rate=90,createdAt=1,updatedAt=1))
            val now = db.agentDao().upsert(AgentEntity(name="Current",rate=95,createdAt=1,updatedAt=1))
            val customer = db.customerDao().upsert(CustomerEntity(agentId=old,name="Moved",createdAt=1,updatedAt=1))
            val day = LocalDate.parse("2026-12-01")
            val am = DrawSession.MORNING
            val pm = DrawSession.EVENING
            suspend fun add(agent: Long, d: LocalDate, session: DrawSession, amount: Long, rate: Long) {
                val entry = db.betDao().insertEntry(BetEntryEntity(customerId=customer,agentId=agent,drawDate=d,
                    drawSession=session,sourceText="private fixture",commissionAmount=7,payoutRate=rate,createdAt=1,updatedAt=1))
                db.betDao().insertLines(listOf(BetLineEntity(betEntryId=entry,digit="00",amount=amount)))
            }
            add(old, day.minusDays(1), am, 999, 90)
            add(old, day, am, 100, 80)
            add(old, day, am, 50, 85)
            add(old, day, pm, 400, 90)
            add(old, day.plusDays(30), am, 200, 90)
            val moved = checkNotNull(db.customerDao().get(customer)).copy(agentId=now)
            db.customerDao().upsert(moved)
            add(now, day, am, 5000, 95)
            db.winningNumberDao().upsert(WinningNumberEntity(date=day,session=am,digit="00",createdAt=1,updatedAt=2))
            db.winningNumberDao().upsert(WinningNumberEntity(date=day.plusDays(30),session=am,digit="01",createdAt=1,updatedAt=2))
            val before = container.bets.observeAgentEntries(old,day,am).first()
            val result = reader.typedRead(scope,period(old, customer))
            assertEquals("ok", result.getString("status"))
            assertEquals(3, result.getInt("draws"))
            assertEquals(2, result.getInt("completed"))
            assertEquals(1, result.getInt("pending"))
            assertEquals("750", result.getString("stake"))
            assertEquals("350", result.getString("completedStake"))
            assertEquals("150", result.getString("winningStake"))
            assertEquals("12250", result.getString("payout"))
            assertEquals("11900", result.getString("customerWinLoss"))
            assertFalse(result.has("commission"))
            assertFalse(result.toString().contains("private fixture"))
            assertFalse(result.toString().contains("Moved"))
            val evening = reader.typedRead(scope,period(old,customer).put("session","EVENING"))
            assertEquals("400", evening.getString("stake"))
            assertTrue(evening.isNull("payout") && evening.isNull("customerWinLoss"))
            assertEquals(false, CherryNativeRead.typedReadEmpty(scope, evening))
            val last = reader.typedRead(scope,period(old,customer,"2026-12-31").put("session","MORNING"))
            assertEquals("0",last.getString("payout"))
            assertEquals("-200",last.getString("customerWinLoss"))
            val empty = reader.typedRead(scope,period(old,customer,"2026-12-02","2026-12-02"))
            assertEquals(true, CherryNativeRead.typedReadEmpty(scope,empty))
            assertTrue(empty.isNull("payout"))
            val missing = reader.typedRead(scope,period(old,customer+100))
            assertEquals("unavailable",missing.getString("status"))
            assertNull(CherryNativeRead.typedReadEmpty(scope,missing))
            assertEquals("5000",reader.typedRead(scope,period(now,customer)).getString("stake"))
            assertEquals(before,container.bets.observeAgentEntries(old,day,am).first())
            assertEquals(moved,db.customerDao().get(customer))
        } finally { db.close() }
    }
    private fun lookup(kind: String, count: Int = 1) = JSONObject()
        .put("scope","directory_identity").put("status","ok").put("kind",kind)
        .put("matchCount",count).put("matches", org.json.JSONArray().apply {
            repeat(count) { put(JSONObject().put("id", if (kind == "agent") "1" else (2+it).toString())) }
        })

    @Test fun laterMissingOrAmbiguousLookupRequiresFreshEvidenceForThatRole() {
        val action = period(1,2)
        for (count in listOf(0,2)) {
            val ids = CherryCustomerStatement.Identities(refresh = true)
            ids.observe(lookup("agent"))
            ids.observe(lookup("customer"))
            assertTrue(ids.permits(action))
            ids.observe(lookup("customer",count))
            assertFalse(ids.permits(action))
            ids.observe(lookup("customer"))
            assertTrue(ids.permits(action))
            ids.observe(JSONObject().put("scope","customer_statement").put("status","unavailable"), action)
            ids.observe(lookup("customer"))
            assertFalse(ids.permits(action))
            ids.observe(lookup("agent"))
            assertTrue(ids.permits(action))
        }
    }

    @Test fun failedCompoundLookupUsesTheRequestedRoleAndBlockedStepsSupplyNoEvidence() {
        val ids = CherryCustomerStatement.Identities(refresh = true)
        val action = period(1,2)
        val args = JSONObject().put("kind","customer").put("id","2")
        val plan = JSONObject().put("steps",org.json.JSONArray()
            .put(JSONObject().put("tool","read_directory_identity").put("args",args))
            .put(JSONObject().put("tool","read_session_summary").put("args",args)))
        val failed = JSONObject().put("scope","directory_identity").put("status","unavailable")
        val batch = JSONObject().put("scope","compound_read").put("status","ok")
            .put("steps",org.json.JSONArray()
                .put(JSONObject().put("status","unavailable").put("result",failed))
                .put(JSONObject().put("status","blocked")))
        ids.observe(lookup("agent"))
        ids.observe(lookup("customer"))
        for (r in listOf(batch,JSONObject().put("scope","compound_read").put("status","unavailable"),failed)) {
            ids.observe(r,if (r === failed) args else plan)
            assertFalse(ids.permits(action))
            ids.observe(lookup("customer"))
            assertTrue(ids.permits(action))
        }
    }

    @Test fun receiptMustMatchThePhoneEvenWhenNoAmountWasReturned() {
        val scope = "session_summary"
        for ((status,empty,resolution) in listOf(
            Triple("ok",null,"ambiguous"), Triple("ok",null,"not_found"),
            Triple("ok",true,"matched"), Triple("ok",false,"matched"),
            Triple("unavailable",null,null)
        )) {
            val expected = CherryReadReceipt(status,empty,resolution)
            fun receipt() = JSONObject().put("scope",scope).put("status",status)
                .put("readEmpty",empty ?: JSONObject.NULL).put("resolution",resolution ?: JSONObject.NULL)
            assertTrue(expected.accepts(scope,receipt()))
            assertFalse(expected.accepts(scope,receipt().put("readEmpty",empty != true)))
            assertFalse(expected.accepts(scope,receipt().put("resolution",if(resolution=="matched")"not_found" else "matched")))
            assertFalse(expected.accepts(scope,receipt().apply { remove("readEmpty") }))
            assertFalse(expected.accepts(scope,receipt().apply { remove("resolution") }))
            assertFalse(expected.accepts(scope,receipt().put("status",if(status=="ok")"unavailable" else "ok")))
            assertFalse(expected.accepts("directory_identity",receipt()))
        }
    }
}
