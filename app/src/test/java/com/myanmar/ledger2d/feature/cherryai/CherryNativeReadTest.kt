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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[33],manifest=Config.NONE,application=Application::class)
class CherryNativeReadTest {
    @Test fun pageRequiresCurrentNativeAgentAndCustomerPair()=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),LedgerDatabase::class.java)
            .allowMainThreadQueries().build()
        try{
            val read=CherryNativeRead(AppContainer(db))
            val a=db.agentDao().upsert(AgentEntity(name="A",rate=80,createdAt=1,updatedAt=1))
            val b=db.agentDao().upsert(AgentEntity(name="B",rate=80,createdAt=1,updatedAt=1))
            val person=CustomerEntity(agentId=a,name="Child",commissionRateBasisPoints=1000,createdAt=1,updatedAt=1)
            val id=db.customerDao().upsert(person)
            val page=CherryPage(CherryScreen.Customer,a,id)
            assertTrue(read.matchesPage(page))
            assertFalse(read.matchesPage(CherryPage(CherryScreen.Customer,b,id)))
            db.customerDao().upsert(person.copy(id=id,agentId=b))
            assertFalse(read.matchesPage(page))
            assertTrue(read.matchesPage(CherryPage(CherryScreen.Customer,b,id)))
            assertFalse(read.matchesPage(CherryPage(CherryScreen.Customer,b,999999)))
        }finally{db.close()}
    }

    private suspend fun verifySettingJournal(c:AppContainer,approval:CherrySettingApproval,write:suspend ()->Long):Long {
        val context=RuntimeEnvironment.getApplication()
        val prefs=context.getSharedPreferences("cherry_setting_approval",android.content.Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val journal=CherrySettingJournal(context)
        try {
            // A prepared review is not a journal or committed write. An interrupted approval
            // with no audit event must remain unresolved, not run the mutation on recovery.
            assertNull(journal.load())
            assertTrue(journal.begin(approval))
            assertFalse(journal.begin(approval))
            assertFalse(journal.clear(approval))
            assertNull(CherryNativeRead(c).readSettingReceipt(approval))
            journal.release(approval)
            val reopened=CherrySettingJournal(context)
            assertEquals(approval,reopened.load())
            assertNull(CherryNativeRead(c).readSettingReceipt(checkNotNull(reopened.load())))
            assertFalse(reopened.begin(approval))
            // Explicit owner acknowledgement of an uncommitted marker, then a fresh fixture approval.
            assertTrue(reopened.clear(approval))
            assertTrue(reopened.begin(approval))
            val id=write()
            reopened.release(approval) // simulate process loss after DB transaction, before UI outcome
            val recovery=CherrySettingJournal(context)
            val marker=checkNotNull(recovery.load())
            assertEquals(id,CherryNativeRead(c).readSettingReceipt(marker))
            assertEquals(id,CherryNativeRead(c).readSettingReceipt(marker))
            assertFalse(recovery.begin(approval))
            assertTrue(runCatching{CherryNativeRead(c).readSettingReceipt(marker.copy(fingerprint="0".repeat(64)))}.isFailure)
            assertTrue(recovery.clear(marker))
            assertNull(recovery.load())
            return id
        } finally {journal.release(approval);prefs.edit().clear().commit()}
    }

    @Test fun sessionRulesUseNativeOverridesAndDoNotRewriteExistingEntries()=runBlocking {
        val context=RuntimeEnvironment.getApplication()
        val db=Room.inMemoryDatabaseBuilder(context,LedgerDatabase::class.java).allowMainThreadQueries().build()
        try{
            val c=AppContainer(db)
            val agent=db.agentDao().upsert(AgentEntity(name="Agent",rate=80,createdAt=1,updatedAt=1))
            val other=db.agentDao().upsert(AgentEntity(name="Other",rate=80,createdAt=1,updatedAt=1))
            val customer=db.customerDao().upsert(CustomerEntity(agentId=agent,name="Customer",commissionRateBasisPoints=1000,createdAt=1,updatedAt=1))
            val date=LocalDate.parse("2099-01-05");val am=DrawSession.MORNING;val pm=DrawSession.EVENING
            c.agentLimits.setAll(agent,date,am,1000)
            c.agentLimits.setSpecial(agent,date,am,"00",2000)
            c.agentLimits.setAll(agent,date,pm,9000)
            suspend fun entry(amount:Long):Long{
                val id=db.betDao().insertEntry(BetEntryEntity(customerId=customer,agentId=agent,drawDate=date,drawSession=am,
                    sourceText="fixture",commissionRateBasisPoints=1000,commissionAmount=amount/10,payoutRate=80,createdAt=1,updatedAt=1))
                db.betDao().insertLines(listOf(BetLineEntity(betEntryId=id,digit="12",amount=amount)))
                return id
            }
            val first=entry(600)
            fun action(op:String,member:Boolean=false,amount:String?=null,digits:List<String>?=null)=JSONObject()
                .put("agentId",agent.toString()).put("date",date.toString()).put("session",am.name).put("operation",op).apply{
                    if(member)put("customerId",customer.toString())
                    if(amount!=null)put("amount",amount)
                    if(digits!=null)put("digits",org.json.JSONArray(digits))
                }
            suspend fun review(a:JSONObject)=checkNotNull(CherrySessionRule.prepare(c,a).review)
            suspend fun apply(a:JSONObject)=CherrySessionRule.confirm(c,review(a))
            val setAll=action("SET_ALL_LIMIT",amount="500")
            val preview=review(setAll)
            assertEquals(1000L,c.agentLimits.get(agent,date,am).allLimit)
            assertEquals(99,preview.rows.size)
            assertEquals(600L,preview.rows.first{it.digit=="12"}.stake)
            assertEquals(500L,preview.rows.first{it.digit=="12"}.after)
            entry(100)
            try{CherrySessionRule.confirm(c,preview);fail("stale totals executed")}catch(_:CherryCommissionChanged){}
            val fresh=review(setAll);val receipt=verifySettingJournal(c,CherrySettingApproval.rule(fresh)){CherrySessionRule.confirm(c,fresh)}
            assertEquals(receipt,CherrySessionRule.confirm(c,fresh))
            assertEquals(500L,c.agentLimits.get(agent,date,am).allLimit)
            assertEquals(2000L,c.agentLimits.get(agent,date,am).specialLimits["00"])
            assertEquals(9000L,c.agentLimits.get(agent,date,pm).allLimit)
            apply(action("SET_SPECIAL_LIMIT",amount="900",digits=listOf("12","34")))
            assertEquals(900L,c.agentLimits.get(agent,date,am).specialLimits["12"])
            apply(action("CLEAR_SPECIAL_LIMIT",digits=listOf("12")))
            assertNull(c.agentLimits.get(agent,date,am).specialLimits["12"])
            apply(action("CLEAR_ALL_LIMIT"))
            assertNull(c.agentLimits.get(agent,date,am).allLimit)
            assertEquals(2000L,c.agentLimits.get(agent,date,am).specialLimits["00"])
            apply(action("SET_ALL_LIMIT",member=true,amount="300"))
            apply(action("SET_SPECIAL_LIMIT",member=true,amount="400",digits=listOf("12","34")))
            assertEquals(400L,c.limits.get(customer,date,am).specialLimits["12"])
            apply(action("CLEAR_SPECIAL_LIMIT",member=true,digits=listOf("12")))
            apply(action("CLEAR_ALL_LIMIT",member=true))
            assertNull(c.limits.get(customer,date,am).allLimit)
            assertEquals(400L,c.limits.get(customer,date,am).specialLimits["34"])
            apply(action("CLOSE_DIGITS",digits=listOf("00","12")))
            assertEquals(setOf("00","12"),c.closedNumbers.getDigits(agent,date,am).toSet())
            apply(action("OPEN_DIGITS",digits=listOf("12")))
            assertEquals(setOf("00"),c.closedNumbers.getDigits(agent,date,am).toSet())
            assertFalse(CherrySessionRule.valid(action("CLOSE_DIGITS",member=true,digits=listOf("12"))))
            assertFalse(CherrySessionRule.valid(action("SET_SPECIAL_LIMIT",amount="0",digits=listOf("00"))))
            val moved=review(action("SET_ALL_LIMIT",member=true,amount="400"))
            db.customerDao().upsert(db.customerDao().get(customer)!!.copy(agentId=other,updatedAt=2))
            try{CherrySessionRule.confirm(c,moved);fail("transferred member executed")}catch(_:CherryCommissionChanged){}
            assertNull(CherrySessionRule.prepare(c,action("SET_ALL_LIMIT",member=true,amount="400")).review)
            assertNull(CherrySessionRule.prepare(c,JSONObject(setAll.toString()).put("date","2024-02-29")).review)
            val saved=db.betDao().getEntry(first)!!
            assertEquals(600L,saved.lines.single().amount);assertEquals(80L,saved.entry.payoutRate);assertEquals(60L,saved.entry.commissionAmount)
            assertTrue(c.closedNumbers.getDigits(other,date,am).isEmpty())
        }finally{db.close()}
    }

    @Test fun payoutChangeUsesNativeScheduleAndSelectedDrawRestoration()=runBlocking {
        val context=RuntimeEnvironment.getApplication()
        val db=Room.inMemoryDatabaseBuilder(context,LedgerDatabase::class.java).allowMainThreadQueries().build()
        try{
            val c=AppContainer(db)
            val agent=db.agentDao().upsert(AgentEntity(name="Agent",rate=80,createdAt=1,updatedAt=1))
            val other=db.agentDao().upsert(AgentEntity(name="Other",rate=70,createdAt=1,updatedAt=1))
            val customer=db.customerDao().upsert(CustomerEntity(agentId=agent,name="Customer",commissionRateBasisPoints=1000,createdAt=1,updatedAt=1))
            val outsider=db.customerDao().upsert(CustomerEntity(agentId=other,name="Outside",commissionRateBasisPoints=1000,createdAt=1,updatedAt=1))
            val day=LocalDate.parse("2099-01-05");val am=DrawSession.MORNING;val pm=DrawSession.EVENING
            fun key(d:LocalDate,s:DrawSession)=com.myanmar.ledger2d.core.domain.DrawRatePolicy.key(d,s)
            suspend fun rule(d:LocalDate,s:DrawSession,rate:Long){
                db.agentRateChangeDao().upsert(com.myanmar.ledger2d.core.database.AgentRateChangeEntity(
                    agentId=agent,effectiveDrawKey=key(d,s),rate=rate,createdAt=1))
            }
            db.agentRateChangeDao().upsert(com.myanmar.ledger2d.core.database.AgentRateChangeEntity(
                agentId=agent,effectiveDrawKey=Long.MIN_VALUE,rate=80,createdAt=1))
            rule(day.plusDays(1),am,100)
            suspend fun entry(parent:Long,member:Long,d:LocalDate,s:DrawSession,rate:Long):Long{
                val id=db.betDao().insertEntry(BetEntryEntity(customerId=member,agentId=parent,drawDate=d,drawSession=s,
                    sourceText="fixture",commissionRateBasisPoints=1000,commissionAmount=100,payoutRate=rate,createdAt=1,updatedAt=1))
                db.betDao().insertLines(listOf(BetLineEntity(betEntryId=id,digit="00",amount=1000)))
                return id
            }
            val past=entry(agent,customer,day.minusDays(3),am,80)
            val first=entry(agent,customer,day,am,80);val evening=entry(agent,customer,day,pm,80)
            val later=entry(agent,customer,day.plusDays(1),am,100)
            val outside=entry(other,outsider,day,am,70)
            val a=JSONObject().put("agentId",agent.toString()).put("date",day.toString()).put("session",am.name)
                .put("rate","90").put("mode","FORWARD")
            val initial=checkNotNull(CherryPayoutChange.prepare(c,a).review)
            assertEquals(3,initial.entries.size);assertEquals(2,initial.entries.count{it.oldRate!=it.newRate})
            assertEquals(80L,db.betDao().getEntry(first)!!.entry.payoutRate)
            rule(day.plusDays(2),am,110)
            try{CherryPayoutChange.confirm(c,initial);fail("stale payout preview executed")}catch(_:CherryCommissionChanged){}
            assertEquals(80L,db.betDao().getEntry(first)!!.entry.payoutRate)
            val fresh=checkNotNull(CherryPayoutChange.prepare(c,a).review)
            val receipt=verifySettingJournal(c,CherrySettingApproval.payout(fresh)){CherryPayoutChange.confirm(c,fresh)}
            assertEquals(receipt,CherryPayoutChange.confirm(c,fresh))
            for((id,rate) in listOf(past to 80L,first to 90L,evening to 90L,later to 100L,outside to 70L)){
                val saved=db.betDao().getEntry(id)!!.entry
                assertEquals(rate,saved.payoutRate);assertEquals(100L,saved.commissionAmount)
            }
            val draw=JSONObject(a.toString()).put("rate","95").put("mode","DRAW")
            val exact=checkNotNull(CherryPayoutChange.prepare(c,draw).review)
            assertEquals(90L,exact.followingRate)
            CherryPayoutChange.confirm(c,exact)
            assertEquals(95L,db.betDao().getEntry(first)!!.entry.payoutRate)
            assertEquals(90L,db.betDao().getEntry(evening)!!.entry.payoutRate)
            assertEquals(90L,db.agentDao().get(agent)!!.rate)
            assertEquals(100L,c.agents.rateForDraw(agent,day.plusDays(1),am))
            val historical=JSONObject(draw.toString()).put("date","2024-02-29")
            assertNull(CherryPayoutChange.prepare(c,JSONObject(historical.toString()).put("mode","FORWARD")).review)
            val old=checkNotNull(CherryPayoutChange.prepare(c,historical).review)
            CherryPayoutChange.confirm(c,old)
            assertEquals(95L,c.agents.rateForDraw(agent,LocalDate.parse("2024-02-29"),am))
            assertEquals(80L,c.agents.rateForDraw(agent,LocalDate.parse("2024-02-29"),pm))
            db.settlementDao().upsert(com.myanmar.ledger2d.core.database.SettlementEntity(
                agentId=agent,date=day,session=am,totalBet=1000,payout=0,commission=100,netSettlement=900,settledAt=1))
            assertNull(CherryPayoutChange.prepare(c,JSONObject(draw.toString()).put("rate","96")).review)
            assertNull(CherryPayoutChange.prepare(c,JSONObject(a.toString()).put("rate","91")).review)
        }finally{db.close()}
    }

    @Test fun bulkCommissionReviewsExactMembershipAndOnlyCommitsAllTogether()=runBlocking {
        val context=RuntimeEnvironment.getApplication()
        val db=Room.inMemoryDatabaseBuilder(context,LedgerDatabase::class.java).allowMainThreadQueries().build()
        try{
            val c=AppContainer(db)
            val agent=db.agentDao().upsert(AgentEntity(name="Agent",rate=80,createdAt=1,updatedAt=1))
            val other=db.agentDao().upsert(AgentEntity(name="Other",rate=80,createdAt=1,updatedAt=1))
            suspend fun member(parent:Long,name:String,bp:Int)=db.customerDao().upsert(CustomerEntity(
                agentId=parent,name=name,commissionRateBasisPoints=bp,createdAt=1,updatedAt=1))
            val first=member(agent,"First",1000);val second=member(agent,"Second",2000);val outsider=member(other,"Outside",500)
            val day=LocalDate.parse("2099-01-05");val am=DrawSession.MORNING;val pm=DrawSession.EVENING
            suspend fun entry(customer:Long,parent:Long,session:DrawSession,bp:Int):Long{
                val id=db.betDao().insertEntry(BetEntryEntity(customerId=customer,agentId=parent,drawDate=day,drawSession=session,
                    sourceText="fixture",commissionRateBasisPoints=bp,commissionAmount=bp.toLong()/10,payoutRate=80,createdAt=1,updatedAt=1))
                db.betDao().insertLines(listOf(BetLineEntity(betEntryId=id,digit="00",amount=1000)))
                return id
            }
            val firstAm=entry(first,agent,am,1000);val secondAm=entry(second,agent,am,2000)
            val firstPm=entry(first,agent,pm,1000);val outside=entry(outsider,other,am,500)
            val action=JSONObject().put("agentId",agent.toString()).put("date",day.toString()).put("session",am.name)
                .put("rateBasisPoints",1500).put("mode","BULK_DRAW")
            assertFalse(CherryCommissionChange.valid(action,allowBulk=false))
            assertFalse(CherryCommissionChange.valid(JSONObject(action.toString()).put("customerId",first.toString())))
            val preview=checkNotNull(CherryCommissionChange.prepare(c,action).review)
            assertEquals(2,preview.members.size);assertEquals(300L,preview.oldCommission);assertEquals(300L,preview.newCommission)
            assertEquals(100L,db.betDao().getEntry(firstAm)!!.entry.commissionAmount)
            val added=member(agent,"Added",700)
            try{CherryCommissionChange.confirm(c,preview);fail("stale membership executed")}catch(_:CherryCommissionChanged){}
            assertEquals(100L,db.betDao().getEntry(firstAm)!!.entry.commissionAmount)
            assertEquals(200L,db.betDao().getEntry(secondAm)!!.entry.commissionAmount)
            val fresh=checkNotNull(CherryCommissionChange.prepare(c,action).review)
            assertEquals(3,fresh.members.size)
            val receipt=verifySettingJournal(c,CherrySettingApproval.commission(fresh)){CherryCommissionChange.confirm(c,fresh)}
            assertEquals(receipt,CherryCommissionChange.confirm(c,fresh))
            assertEquals(150L,db.betDao().getEntry(firstAm)!!.entry.commissionAmount)
            assertEquals(150L,db.betDao().getEntry(secondAm)!!.entry.commissionAmount)
            assertEquals(100L,db.betDao().getEntry(firstPm)!!.entry.commissionAmount)
            assertEquals(50L,db.betDao().getEntry(outside)!!.entry.commissionAmount)
            assertEquals(700,db.customerDao().get(added)!!.commissionRateBasisPoints)
            val fwd=JSONObject(action.toString()).put("mode","BULK_FORWARD").put("rateBasisPoints",1800)
            val forward=checkNotNull(CherryCommissionChange.prepare(c,fwd).review)
            assertEquals(3,forward.members.size)
            CherryCommissionChange.confirm(c,forward)
            for(id in listOf(firstAm,secondAm,firstPm))assertEquals(180L,db.betDao().getEntry(id)!!.entry.commissionAmount)
            for(id in listOf(first,second,added))assertEquals(1800,db.customerDao().get(id)!!.commissionRateBasisPoints)
            assertEquals(50L,db.betDao().getEntry(outside)!!.entry.commissionAmount)
            entry(second,other,am,1800)
            assertNull(CherryCommissionChange.prepare(c,action).review)
        }finally{db.close()}
    }

    @Test fun commissionForwardSchedulePreservesLaterRatesAndPastDraws()=runBlocking {
        val context=RuntimeEnvironment.getApplication()
        val db=Room.inMemoryDatabaseBuilder(context,LedgerDatabase::class.java).allowMainThreadQueries().build()
        try{
            val c=AppContainer(db)
            val agent=db.agentDao().upsert(AgentEntity(name="Agent",rate=80,createdAt=1,updatedAt=1))
            val customer=db.customerDao().upsert(CustomerEntity(agentId=agent,name="Customer",commissionRateBasisPoints=1000,createdAt=1,updatedAt=1))
            val start=LocalDate.parse("2099-01-05")
            val am=DrawSession.MORNING;val pm=DrawSession.EVENING
            fun key(date:LocalDate,session:DrawSession)=com.myanmar.ledger2d.core.domain.DrawRatePolicy.key(date,session)
            suspend fun rule(type:String,k:Long,bp:Int){
                db.customerCommissionRuleDao().upsert(com.myanmar.ledger2d.core.database.CustomerCommissionRuleEntity(
                    customerId=customer,ruleType=type,drawKey=k,rateBasisPoints=bp,createdAt=1))
            }
            rule("FORWARD",Long.MIN_VALUE,1000)
            rule("FORWARD",key(start.plusDays(2),am),2000)
            rule("DRAW",key(start,am),500)
            rule("DRAW",key(start.plusDays(1),am),2500)
            suspend fun entry(date:LocalDate,session:DrawSession,bp:Int):Long{
                val id=db.betDao().insertEntry(BetEntryEntity(customerId=customer,agentId=agent,drawDate=date,drawSession=session,
                    sourceText="fixture",commissionRateBasisPoints=bp,commissionAmount=bp.toLong()/10,payoutRate=80,createdAt=1,updatedAt=1))
                db.betDao().insertLines(listOf(BetLineEntity(betEntryId=id,digit="00",amount=1000)))
                return id
            }
            val past=entry(start.minusDays(3),am,1000)
            val begin=entry(start,am,500)
            val sameDay=entry(start,pm,1000)
            val overrideId=entry(start.plusDays(1),am,2500)
            val later=entry(start.plusDays(2),am,1000) // native schedule also corrects stale saved rates under later rules
            val action=JSONObject().put("agentId",agent.toString()).put("customerId",customer.toString()).put("date",start.toString())
                .put("session",am.name).put("rateBasisPoints",1500).put("mode","FORWARD")
            assertFalse(CherryCommissionChange.valid(action,allowForward=false))
            val review=checkNotNull(CherryCommissionChange.prepare(c,action).review)
            assertEquals(4,review.entries);assertEquals(3,review.changedEntries)
            assertEquals(500L,review.oldCommission);assertEquals(750L,review.newCommission)
            assertEquals("2099-01-07 · MORNING",review.nextChange)
            assertEquals(50L,db.betDao().getEntry(begin)!!.entry.commissionAmount)
            // A new later schedule during the preview invalidates the original approval.
            rule("FORWARD",key(start.plusDays(3),am),3000)
            try{CherryCommissionChange.confirm(c,review);fail("stale forward preview executed")}catch(_:CherryCommissionChanged){}
            val fresh=checkNotNull(CherryCommissionChange.prepare(c,action).review)
            val receipt=CherryCommissionChange.confirm(c,fresh)
            assertEquals(receipt,CherryCommissionChange.confirm(c,fresh))
            for((id,expected) in listOf(past to 100L,begin to 150L,sameDay to 150L,overrideId to 250L,later to 200L))
                assertEquals(expected,db.betDao().getEntry(id)!!.entry.commissionAmount)
            assertEquals(1500,db.customerDao().get(customer)!!.commissionRateBasisPoints)
            assertEquals(2000,c.commissions.rateForDraw(customer,start.plusDays(2),am))
            assertEquals(2500,c.commissions.rateForDraw(customer,start.plusDays(1),am))
            assertEquals(1000,c.commissions.rateForDraw(customer,start.minusDays(3),am))
            assertNull(CherryCommissionChange.prepare(c,JSONObject(action.toString()).put("date","2024-02-29")).review)
        }finally{db.close()}
    }

    @Test fun commissionDrawOverrideRequiresExactFreshOwnerReviewAndIsIdempotent()=runBlocking {
        val context=RuntimeEnvironment.getApplication()
        val db=Room.inMemoryDatabaseBuilder(context,LedgerDatabase::class.java).allowMainThreadQueries().build()
        try{
            val c=AppContainer(db)
            val agent=db.agentDao().upsert(AgentEntity(name="Current",rate=80,createdAt=1,updatedAt=1))
            val former=db.agentDao().upsert(AgentEntity(name="Former",rate=80,createdAt=1,updatedAt=1))
            val customer=db.customerDao().upsert(CustomerEntity(agentId=agent,name="Customer",commissionRateBasisPoints=1000,createdAt=1,updatedAt=1))
            val day=LocalDate.parse("2024-02-29")
            val am=DrawSession.MORNING
            suspend fun add(agentId:Long,draw:DrawSession):Long {
                val id=db.betDao().insertEntry(BetEntryEntity(customerId=customer,agentId=agentId,drawDate=day,drawSession=draw,
                    sourceText="fixture",commissionRateBasisPoints=1000,commissionAmount=100,payoutRate=80,createdAt=1,updatedAt=1))
                db.betDao().insertLines(listOf(BetLineEntity(betEntryId=id,digit="00",amount=1000)))
                return id
            }
            val first=add(agent,am);val other=add(agent,DrawSession.EVENING)
            val action=JSONObject().put("agentId",agent.toString()).put("customerId",customer.toString()).put("date",day.toString())
                .put("session",am.name).put("rateBasisPoints",1500)
            val review=checkNotNull(CherryCommissionChange.prepare(c,action).review)
            assertEquals(100L,review.oldCommission);assertEquals(150L,review.newCommission);assertEquals(1,review.entries)
            assertEquals(100L,db.betDao().getEntry(first)!!.entry.commissionAmount)
            // Cancelling a prepared change does not mutate the database. Stale preview cannot write.
            db.betDao().updateEntry(db.betDao().getEntry(first)!!.entry.copy(updatedAt=2))
            try{CherryCommissionChange.confirm(c,review);fail("stale preview executed")}catch(_:CherryCommissionChanged){}
            assertEquals(100L,db.betDao().getEntry(first)!!.entry.commissionAmount)
            val fresh=checkNotNull(CherryCommissionChange.prepare(c,action).review)
            val receipt=CherryCommissionChange.confirm(c,fresh)
            assertTrue(receipt>0)
            assertEquals(receipt,CherryCommissionChange.confirm(c,fresh))
            assertEquals(150L,db.betDao().getEntry(first)!!.entry.commissionAmount)
            assertEquals(100L,db.betDao().getEntry(other)!!.entry.commissionAmount)
            assertEquals(1000,db.customerDao().get(customer)!!.commissionRateBasisPoints)
            assertNull(CherryCommissionChange.prepare(c,action).review)
            val next=JSONObject(action.toString()).put("rateBasisPoints",0)
            val changed=checkNotNull(CherryCommissionChange.prepare(c,next).review)
            assertEquals(0L,changed.newCommission)
            add(former,am)
            assertNull(CherryCommissionChange.prepare(c,next).review)
            try{CherryCommissionChange.confirm(c,changed);fail("mixed scope executed")}catch(_:CherryCommissionChanged){}
            assertEquals(150L,db.betDao().getEntry(first)!!.entry.commissionAmount)
        }finally{db.close()}
    }

    @Test fun historicalAnalyticsUsesNativeProjectionAndPreservesMissingDraws()=runBlocking {
        val context=RuntimeEnvironment.getApplication()
        val db=Room.inMemoryDatabaseBuilder(context,LedgerDatabase::class.java).allowMainThreadQueries().build()
        try{
            val container=AppContainer(db);val reader=CherryNativeRead(container)
            val am=DrawSession.MORNING
            val day=LocalDate.parse("2024-02-29")
            suspend fun add(date:LocalDate,morning:String,evening:String){
                db.historyResultDao().upsert(HistoryResultEntity(date=date,morning2d=morning,morningSet="",morningValue="",
                    evening2d=evening,eveningSet="",eveningValue="",modern930="",internet930="",modern200="",internet200=""))
            }
            add(day.minusWeeks(1),"00","--")
            add(day,"05","11")
            db.winningNumberDao().upsert(WinningNumberEntity(date=day,session=am,digit="00",createdAt=1,updatedAt=1))
            val before=db.winningNumberDao().getAll()
            val scope=CherryDashboardRead.scope
            fun range(view:String)=JSONObject().put("view",view).put("start","2024-02-01").put("end","2024-03-07")
            suspend fun read(a:JSONObject):JSONObject=reader.readReviewed(scope,a,checkNotNull(reader.describeReview(scope,a)))
            val analysis=range("HISTORY_ANALYSIS").put("date","2024-03-07").put("session","MORNING")
            val r=read(analysis)
            assertEquals("ok",r.getString("status"))
            val same=r.getJSONObject("analytics").getJSONObject("sameSlot")
            assertEquals(2,same.getInt("samples"))
            assertEquals("00",same.getJSONArray("pairs").getJSONObject(0).getString("digit"))
            assertEquals(2,same.getJSONArray("pairs").getJSONObject(0).getInt("count"))
            assertEquals(4,same.getJSONArray("singles").getJSONObject(0).getInt("count"))
            val research=range("HISTORY_RESEARCH").put("sourceKind","PAIR").put("sourceValue","00")
                .put("sourceScope","AM").put("relation","SAME_DAY_PM").put("targetKind","DOUBLE").put("targetValue","")
            val full=JSONObject(research.toString()).apply{put("view","HISTORY_RESEARCH_ALL");remove("start");remove("end")}
            assertEquals(2,read(full).getJSONObject("analytics").getInt("sources"))
            assertFalse(CherryDashboardRead.validAction(JSONObject(full.toString()).put("start","2024-01-01")))
            val longStats=range("HISTORY_LONG_STATISTICS").put("start","2016-01-01").put("sourceScope","ALL")
            assertEquals(3,read(longStats).getJSONObject("analytics").getInt("totalDraws"))
            assertFalse(CherryDashboardRead.validAction(JSONObject(longStats.toString()).put("view","HISTORY_STATISTICS")))
            assertFalse(CherryDashboardRead.validAction(JSONObject(longStats.toString()).put("start","1999-01-01")))
            val q=read(research).getJSONObject("analytics")
            assertEquals(2,q.getInt("sources"))
            assertEquals(1,q.getInt("observed"))
            assertEquals(1,q.getInt("matches"))
            assertEquals(1,q.getInt("missing"))
            assertEquals(0,q.getInt("other"))
            val statsAction=range(CherryHistoryStatistics.statistics).put("start","2024-02-26").put("sourceScope","ALL")
            val stats=read(statsAction).getJSONObject("analytics")
            assertEquals(2,stats.getInt("totalDraws"))
            assertEquals(3,stats.getInt("observedThroughEnd"))
            assertEquals(1,stats.getJSONObject("sourceCounts").getInt("WINNER"))
            assertEquals(1,stats.getJSONObject("sourceCounts").getInt("HISTORY"))
            assertEquals(1,stats.getInt("conflicts"))
            assertEquals(100,stats.getJSONArray("counts").length())
            assertEquals(1,stats.getJSONArray("counts").getJSONObject(0).getInt("count"))
            assertEquals(1,stats.getJSONArray("counts").getJSONObject(0).getInt("observedDrawsSince"))
            assertEquals(0,stats.getJSONArray("counts").getJSONObject(11).getInt("observedDrawsSince"))
            val rows=read(JSONObject(statsAction.toString()).put("view",CherryHistoryStatistics.results).put("digit","00")).getJSONObject("analytics")
            assertEquals(1,rows.getInt("matched"))
            assertEquals("WINNER",rows.getJSONArray("rows").getJSONObject(0).getString("source"))
            val empty=read(JSONObject(statsAction.toString()).put("start","2024-03-01")).getJSONObject("analytics")
            assertEquals(0,empty.getInt("totalDraws"))
            assertEquals(0,empty.getJSONArray("missingDigits").length())
            assertTrue(empty.isNull("lastResult"))
            val evidence=JSONObject(research.toString()).put("view",CherryResearchDetail.evidenceView).put("evidenceFilter","UNAVAILABLE")
            val evidenceResult=reader.readReviewed(scope,evidence,checkNotNull(reader.describeReview(scope,evidence)),snapshotKey="fixture")
            assertEquals("ok",evidenceResult.getString("status"))
            assertEquals(1,evidenceResult.getInt("rowCount"))
            val missing=evidenceResult.getJSONArray("rows").getJSONObject(0)
            assertEquals("MISSING",missing.getString("status"))
            assertTrue(missing.isNull("following"))
            assertEquals("2024-02-22",missing.getJSONObject("source").getString("date"))
            assertTrue(CherryLocalPage.from(evidenceResult,"fixture","research")!=null)
            val audit=read(JSONObject().put("view",CherryResearchDetail.auditView).put("start","2024-02-22").put("end","2024-02-29")).getJSONObject("analytics")
            assertEquals(3,audit.getInt("verifiedSlots"))
            assertEquals(audit.getInt("verifiedSlots")+audit.getInt("unverifiedCount"),audit.getInt("expectedOpenSlots"))
            assertTrue(audit.getJSONArray("slots").length()>0)
            assertEquals(before,db.winningNumberDao().getAll())
            assertNull(reader.describeReview(scope,JSONObject(research.toString()).put("sourceScope","PM")))
        }finally{db.close()}
    }

    @Test fun reviewedScreenHandoffAllowsOnlyFixedDestinationsAndNoSave()=runBlocking {
        val context=RuntimeEnvironment.getApplication()
        val db=Room.inMemoryDatabaseBuilder(context,LedgerDatabase::class.java).allowMainThreadQueries().build()
        try{
            val reader=CherryNativeRead(AppContainer(db))
            val scope=CherryDashboardRead.scope
            for(destination in CherryScreenDestination.entries){
                val action=JSONObject().put("view","SCREEN_HANDOFF").put("destination",destination.name)
                val description=checkNotNull(reader.describeReview(scope,action))
                assertTrue(description.contains(destination.label))
                assertEquals("unavailable",reader.readReviewed(scope,action,"wrong review").getString("status"))
                val ready=reader.readReviewed(scope,action,description)
                assertEquals("ok",ready.getString("status"))
                assertEquals(destination.name,ready.getString("handoff"))
                assertFalse(ready.has("opened"))
            }
            val invalid=JSONObject().put("view","SCREEN_HANDOFF").put("destination","customerWorkspace/commission")
            assertNull(reader.describeReview(scope,invalid))
            val valid=JSONObject().put("view","SCREEN_HANDOFF").put("destination","CUSTOMER_COMMISSION")
            assertNull(reader.describeReview(scope,JSONObject(valid.toString()).put("customerId","1")))
            assertNull(reader.describeReview(scope,JSONObject(valid.toString()).put("rate","100")))
            assertTrue(db.winningNumberDao().getAll().isEmpty())
        }finally{db.close()}
    }

    @Test fun historyDetailUsesNativeStreakAndActualRows()=runBlocking {
        val context=RuntimeEnvironment.getApplication()
        val db=Room.inMemoryDatabaseBuilder(context,LedgerDatabase::class.java).allowMainThreadQueries().build()
        try{
            val reader=CherryNativeRead(AppContainer(db))
            val day=LocalDate.parse("2024-02-29")
            val am=DrawSession.MORNING
            val row=WinningNumberEntity(date=day,session=am,digit="00",createdAt=1,updatedAt=1)
            db.winningNumberDao().upsert(row)
            val scope=CherryDashboardRead.scope
            val action=JSONObject().put("view","HISTORY_DETAIL").put("date","2024-03-07").put("session","MORNING")
                .put("start","2024-02-01").put("end","2024-03-07").put("check","A06").put("stream","morning").put("value","00")
            val description=checkNotNull(reader.describeReview(scope,action))
            assertTrue(description.contains("00"))
            val result=reader.readReviewed(scope,action,description).getJSONObject("analytics").getJSONObject("detail")
            assertEquals(1,result.getInt("observed"))
            assertTrue(result.getBoolean("unknownSlots"))
            assertEquals("00",result.getJSONObject("lastSeen").getString("digit"))
            assertEquals(0,result.getInt("since"))
            val absent=JSONObject(action.toString()).put("value","99")
            val noMatch=reader.readReviewed(scope,absent,checkNotNull(reader.describeReview(scope,absent)))
                .getJSONObject("analytics").getJSONObject("detail")
            assertTrue(noMatch.isNull("lastSeen"))
            assertTrue(noMatch.getBoolean("truncated"))
            assertEquals(1,noMatch.getInt("since"))
            assertNull(reader.describeReview(scope,JSONObject(action.toString()).put("stream","all")))
            assertEquals("00",db.winningNumberDao().getAll().single().digit)
        }finally{db.close()}
    }

    @Test fun curatedRuleIndexSeparatesNativeColumnKeysAndMissingEvidence() {
        val context=RuntimeEnvironment.getApplication()
        val index=JSONObject().put("view","RULE_INDEX").put("offset",0)
        val books=CherryRulesRead.index(index,context)
        assertEquals(10,books.getInt("total"))
        val first=CherryRulesRead.index(JSONObject(index.toString()).put("bookId","category-follow"),context)
        assertEquals(12,first.getInt("total"))
        val second=CherryRulesRead.index(JSONObject(index.toString()).put("bookId","category-follow").put("offset",10),context)
        assertTrue(second.isNull("nextOffset"))
        val keys=listOf(first,second).flatMap{page->val rows=page.getJSONArray("rows");(0 until rows.length()).map{rows.getJSONObject(it).getString("id")}}
        assertEquals(keys.size,keys.toSet().size)
        assertTrue("cherry-008#follow" in keys)
        val evidence=JSONObject().put("view","RULE_EVIDENCE").put("bookId","category-follow").put("ruleKey","cherry-008#follow").put("period",10)
        val mark=CherryRulesRead.evidence(emptyList(),emptyList(),evidence,context)
        assertEquals(0,mark.getInt("scoredInWindow"))
        assertTrue(mark.isNull("mark"))
    }

    @Test fun nativeSuccessArchiveCountsPreCutoffSnapshotsNotMissingAsFailure() {
        val d=LocalDate.parse("2024-02-29")
        val session=DrawSession.MORNING
        val first=DrawIdentity(d,session)
        val second=DrawIdentity(d.plusDays(1),session)
        val historic=listOf(
            com.myanmar.ledger2d.core.domain.HistoricDraw(d,session,"00",com.myanmar.ledger2d.core.domain.HistoricSource.WINNER),
            com.myanmar.ledger2d.core.domain.HistoricDraw(second.date,session,"11",com.myanmar.ledger2d.core.domain.HistoricSource.WINNER))
        val rule=com.myanmar.ledger2d.core.domain.CherrySuccessRule("fixture","Fixture",com.myanmar.ledger2d.core.domain.CherryTab.CURRENT,
            com.myanmar.ledger2d.core.domain.CherrySuccessCriterion.PAIR,listOf("00"))
        val millis=d.atTime(11,0).atZone(java.time.ZoneId.of("Asia/Yangon")).toInstant().toEpochMilli()
        val snap=com.myanmar.ledger2d.core.domain.CherrySuccessSnapshot(first,millis,listOf(rule),
            com.myanmar.ledger2d.core.domain.CherrySuccessEngine.CURRENT_RULE_VERSION)
        val rank=JSONObject().put("view","SUCCESS_RANKING")
        assertEquals(0,CherrySuccessDetail.result(rank,historic,listOf(snap)).getJSONArray("leaders").length())
        val history=(0L..3L).map{historic.first().copy(date=d.minusWeeks(it))}
        val snapshots=history.take(3).map{snap.copy(target=DrawIdentity(it.date,session),
            capturedAtMillis=it.date.atTime(11,0).atZone(java.time.ZoneId.of("Asia/Yangon")).toInstant().toEpochMilli())}
        val ranked=CherrySuccessDetail.result(rank,history,snapshots)
        assertEquals(4,ranked.getInt("confirmedInWindow"))
        assertEquals(3,ranked.getInt("scoredDraws"))
        assertEquals(3,ranked.getJSONArray("leaders").getJSONObject(0).getInt("evaluated"))
        assertEquals(100,ranked.getJSONArray("leaders").getJSONObject(0).getInt("percent"))
        assertFalse(CherryDashboardRead.validAction(rank.put("period",99)))
        val result=CherryHistoryAnalytics.successSummary(historic,listOf(snap),10)
        assertEquals(2,result.getInt("confirmedInWindow"))
        assertEquals(1,result.getInt("scoredDraws"))
        val tabs=result.getJSONObject("tabs")
        assertEquals(1,tabs.getJSONObject("CURRENT").getInt("correct"))
        assertEquals(1,tabs.getJSONObject("CURRENT").getInt("eligible"))
        assertTrue(tabs.getJSONObject("BORN").isNull("percent"))
        val late=snap.copy(capturedAtMillis=d.atTime(12,1).atZone(java.time.ZoneId.of("Asia/Yangon")).toInstant().toEpochMilli())
        assertEquals(0,CherryHistoryAnalytics.successSummary(historic,listOf(late),10).getInt("scoredDraws"))
        val h=JSONObject().put("view",CherrySuccessDetail.history).put("period",10)
        val rows=CherrySuccessDetail.result(h,historic,listOf(snap,late)).getJSONArray("rows")
        assertEquals(2,rows.length())
        assertFalse(rows.getJSONObject(0).getBoolean("hasArchive"))
        assertTrue(rows.getJSONObject(1).getBoolean("hasArchive"))
        val detail=JSONObject().put("view",CherrySuccessDetail.detail).put("date",d.toString())
            .put("session","MORNING").put("successTab","CURRENT").put("ruleKey","fixture")
        val evidence=CherrySuccessDetail.result(detail,historic,listOf(snap,late))
        assertTrue(evidence.getJSONArray("checks").getJSONObject(0).getBoolean("correct"))
        assertTrue(evidence.getJSONArray("checks").getJSONObject(0).getBoolean("currentVersion"))
        assertEquals("00",evidence.getJSONObject("selected").getJSONArray("recordedValues").getString(0))
        assertEquals(millis,evidence.getJSONObject("selected").getLong("capturedAt"))
        val unavailable=JSONObject(detail.toString()).apply{remove("ruleKey");put("date",second.date.toString())}
        val noArchive=CherrySuccessDetail.result(unavailable,historic,listOf(snap,late))
        assertFalse(noArchive.getJSONObject("draw").getBoolean("hasArchive"))
        assertEquals(0,noArchive.getJSONArray("checks").length())
        assertTrue(noArchive.isNull("selected"))
        assertFalse(CherrySuccessDetail.valid(JSONObject(detail.toString()).put("successTab","SUMMARY")))

    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test fun settingsReportsCurrentSelectionAndRecoveryWithoutMutating()=runBlocking {
        val context=RuntimeEnvironment.getApplication()
        val db=Room.inMemoryDatabaseBuilder(context,LedgerDatabase::class.java).allowMainThreadQueries().build()
        // The paused Robolectric looper cannot service a Main hop while runBlocking
        // waits for the IO reader. This fixture supplies only an in-memory snapshot.
        Dispatchers.setMain(Dispatchers.Unconfined)
        try {
            val container=AppContainer(db)
            val agent=db.agentDao().upsert(AgentEntity(name="Fixture A",rate=80,createdAt=1,updatedAt=1))
            val other=db.agentDao().upsert(AgentEntity(name="Fixture B",rate=80,createdAt=1,updatedAt=1))
            val customer=db.customerDao().upsert(CustomerEntity(agentId=agent,name="Fixture C",createdAt=1,updatedAt=1))
            val idle=com.myanmar.ledger2d.feature.main.HistoryUpdateState.Idle
            var current=CherrySettingsSnapshot("my",agent,customer,idle,null)
            val reader=CherryNativeRead(container){current}
            val scope=CherryDashboardRead.scope
            val settings=JSONObject().put("view","APP_SETTINGS")
            val history=JSONObject().put("view","HISTORY_RECOVERY")
            suspend fun read(a:JSONObject):JSONObject=reader.readReviewed(scope,a,checkNotNull(reader.describeReview(scope,a)))
            val desc=checkNotNull(reader.describeReview(scope,settings))
            val first=read(settings).getJSONObject("settings")
            assertEquals("my",first.getString("language"))
            assertEquals(agent.toString(),first.getJSONObject("agent").getString("id"))
            assertEquals(customer.toString(),first.getJSONObject("customer").getString("id"))
            current=current.copy(agentId=other)
            assertEquals("unavailable",reader.readReviewed(scope,settings,desc).getString("status"))
            val stale=read(settings).getJSONObject("settings")
            assertTrue(stale.isNull("customer"))
            assertEquals("STALE",stale.getString("customerSelection"))
            assertEquals("IDLE",read(history).getJSONObject("settings").getString("state"))
            current=current.copy(history=com.myanmar.ledger2d.feature.main.HistoryUpdateState.Error("private exception"))
            val error=read(history)
            assertEquals("ERROR",error.getJSONObject("settings").getString("state"))
            assertFalse(error.toString().contains("private exception"))
            val day=LocalDate.of(2026,12,15)
            val result=com.myanmar.ledger2d.core.repository.HistoryRecoverySummary(false,day,day.plusDays(1),
                history=2,daily=1,winners=1,pending=2,conflicts=1,sourceUnavailable=true)
            current=current.copy(history=com.myanmar.ledger2d.feature.main.HistoryUpdateState.Success(result.message()),recovery=result)
            val finished=read(history).getJSONObject("settings")
            assertEquals("FINISHED",finished.getString("state"))
            assertEquals(2,finished.getJSONObject("result").getInt("pending"))
            assertTrue(finished.getJSONObject("result").getBoolean("sourceUnavailable"))
            assertEquals(agent,db.customerDao().get(customer)?.agentId)
            assertNull(CherryNativeRead(container).describeReview(scope,settings))
            assertNull(reader.describeReview(scope,JSONObject(settings.toString()).put("language","en")))
        } finally {
            Dispatchers.resetMain()
            db.close()
        }
    }

    @Test fun drawOverviewPreservesRecordedOwnershipAndHomeVisibleWinner()=runBlocking {
        val context=RuntimeEnvironment.getApplication()
        val db=Room.inMemoryDatabaseBuilder(context,LedgerDatabase::class.java).allowMainThreadQueries().build()
        try {
            val container=AppContainer(db);val reader=CherryNativeRead(container)
            val old=db.agentDao().upsert(AgentEntity(name="Old",rate=80,createdAt=1,updatedAt=1))
            val current=db.agentDao().upsert(AgentEntity(name="Current",rate=80,createdAt=1,updatedAt=1))
            val customer=db.customerDao().upsert(CustomerEntity(agentId=current,name="Moved",createdAt=1,updatedAt=1))
            val date=LocalDate.of(2026,12,15);val am=DrawSession.MORNING
            for((agent,amount) in listOf(old to 1000L,current to 2000L)){
                val id=db.betDao().insertEntry(BetEntryEntity(agentId=agent,customerId=customer,drawDate=date,
                    drawSession=am,sourceText="fixture",commissionAmount=amount/10,payoutRate=80,createdAt=1,updatedAt=1))
                db.betDao().insertLines(listOf(BetLineEntity(betEntryId=id,digit="00",amount=amount)))
            }
            db.winningNumberDao().upsert(WinningNumberEntity(date=date,session=am,digit="00",createdAt=1,updatedAt=1))
            val before=container.bets.observeCustomerEntries(customer,date,am).first()
            val scope=CherryDashboardRead.scope
            fun action(view:String)=JSONObject().put("view",view).put("date",date.toString()).put("session","MORNING")
            suspend fun read(a:JSONObject):JSONObject=reader.readReviewed(scope,a,checkNotNull(reader.describeReview(scope,a)))
            val today=read(action("TODAY_LEDGER"))
            assertEquals("ok",today.getString("status"))
            val rows=today.getJSONArray("rows")
            assertEquals(3,rows.length())
            assertEquals("1000",rows.getJSONObject(0).getString("stake"))
            assertTrue(rows.getJSONObject(0).isNull("customerId"))
            assertEquals("2000",rows.getJSONObject(1).getString("stake"))
            assertEquals("3000",rows.getJSONObject(2).getString("stake"))
            assertEquals("2000",rows.getJSONObject(2).getString("recordedHereStake"))
            assertEquals(current.toString(),rows.getJSONObject(2).getString("agentId"))
            val home=action("HOME_WEEKLY_SUMMARY")
            val reviewed=checkNotNull(reader.describeReview(scope,home))
            val result=read(home)
            assertEquals("ok",result.getString("status"))
            assertTrue(result.getJSONObject("summary").getBoolean("resultKnown"))
            assertEquals("00",result.getJSONObject("summary").getString("visibleWinner"))
            val native=com.myanmar.ledger2d.feature.main.readHomeWeeklyQuickSummary(container,date,am,"00")
            assertEquals(native.totalStake.toString(),result.getJSONObject("summary").getString("totalStake"))
            val homeRows=result.getJSONArray("rows")
            assertEquals(2,homeRows.length())
            assertEquals(old.toString(),homeRows.getJSONObject(0).getString("agentId"))
            assertEquals(current.toString(),homeRows.getJSONObject(1).getString("agentId"))
            assertEquals("80000",homeRows.getJSONObject(0).getString("payout"))
            assertEquals("160000",homeRows.getJSONObject(1).getString("payout"))
            val gridAction=JSONObject().put("view",CherryHomeWeeklyGrid.view).put("date",date.toString()).put("includeFinancials",true)
            val grid=read(gridAction)
            assertEquals("ok",grid.getString("status"))
            assertEquals("2026-12-14",grid.getString("weekStart"))
            assertEquals(10,grid.getJSONArray("rows").length())
            val tuesday=grid.getJSONArray("rows").getJSONObject(2)
            assertTrue(tuesday.getBoolean("resultKnown"))
            assertEquals(native.totalStake.toString(),tuesday.getJSONObject("financials").getString("totalStake"))
            assertEquals("240000",grid.getJSONObject("totals").getString("confirmedPayout"))
            assertEquals("300",grid.getJSONObject("totals").getString("grossCommission"))
            val displayOnly=read(JSONObject(gridAction.toString()).put("includeFinancials",false))
            assertTrue(displayOnly.isNull("totals"))
            assertTrue(displayOnly.getJSONArray("rows").getJSONObject(2).isNull("financials"))
            db.closedDayDao().upsert(ClosedDayEntity(date=date,createdAt=1,updatedAt=1))
            val closed=read(home)
            assertFalse(closed.getJSONObject("summary").getBoolean("resultKnown"))
            assertTrue(closed.getJSONObject("summary").isNull("visibleWinner"))
            assertTrue(closed.getJSONArray("rows").getJSONObject(0).isNull("payout"))
            val closedGrid=read(gridAction)
            assertTrue(closedGrid.getJSONArray("rows").getJSONObject(2).getBoolean("closed"))
            assertTrue(closedGrid.getJSONArray("rows").getJSONObject(2).getJSONObject("financials").isNull("payout"))
            assertTrue(closedGrid.getJSONObject("totals").isNull("confirmedPayout"))
            assertNotEquals(result.getString("snapshot"),closed.getString("snapshot"))
            assertEquals("unavailable",reader.readReviewed(scope,JSONObject(home.toString()).put("session","EVENING"),reviewed).getString("status"))
            assertEquals(before,container.bets.observeCustomerEntries(customer,date,am).first())
        } finally {db.close()}
    }

    @Test fun settlementProposalOnlyAcceptsExactCustomerScopeAndExplicitRate(){
        val customer=CherrySettlementPreview.customerScope
        val agent=CherrySettlementPreview.agentScope
        val base=JSONObject().put("agentId","7").put("customerId","8").put("start","2024-02-01").put("end","2024-02-29")
        assertTrue(CherrySettlementPreview.validAction(customer,base))
        assertFalse(CherrySettlementPreview.validAction(customer,base,proposal=true))
        assertTrue(CherrySettlementPreview.validAction(customer,base,proposal=true,optionalRate=true))
        for(rate in listOf(0,500,10000)){
            val action=JSONObject(base.toString()).put("rebateBasisPoints",rate)
            assertFalse(CherrySettlementPreview.validAction(customer,action))
            assertTrue(CherrySettlementPreview.validAction(customer,action,proposal=true))
            assertTrue(CherrySettlementPreview.validAction(customer,action,proposal=true,optionalRate=true))
            assertTrue(CherryCustomerStatement.validAction(CherrySettlementPreview.identityAction(customer,action)))
            assertFalse(CherrySettlementPreview.identityAction(customer,action).has("rebateBasisPoints"))
        }
        for(rate in listOf(-1,10001,2.5,"500",JSONObject.NULL)){
            assertFalse(CherrySettlementPreview.validAction(customer,JSONObject(base.toString()).put("rebateBasisPoints",rate),proposal=true))
            assertFalse(CherrySettlementPreview.validAction(customer,JSONObject(base.toString()).put("rebateBasisPoints",rate),proposal=true,optionalRate=true))
        }
        val report=JSONObject(base.toString()).also{it.remove("customerId")}
        assertTrue(CherrySettlementPreview.validAction(agent,report,proposal=true))
        assertFalse(CherrySettlementPreview.validAction(agent,report.put("rebateBasisPoints",0),proposal=true))
    }

    @Test fun settlementJournalSeparatesAgentAndCustomerAndBlocksUnresolvedOrRepeatedExport() {
        val context=RuntimeEnvironment.getApplication()
        val prefs=listOf("agent","customer").map {
            context.getSharedPreferences("cherry_settlement_receipt_"+it,android.content.Context.MODE_PRIVATE)
        }
        prefs.forEach{it.edit().clear().commit()}
        try {
            val agent=CherrySettlementJournal(context,"agent")
            val customer=CherrySettlementJournal(context,"customer")
            assertTrue(agent.begin("agent-1",2))
            assertFalse(agent.begin("agent-2",1))
            assertTrue(customer.begin("customer-1",3))
            assertEquals("saved",agent.finish("agent-1",CherrySettlementReceipt("agent","saved",2)).state)
            assertFalse(agent.begin("agent-1",2))
            assertEquals("rebate_pending",customer.finish("customer-1",CherrySettlementReceipt("customer","rebate_pending",3)).state)
            assertEquals(3,CherrySettlementJournal(context,"customer").receipt()?.pages)
            assertFalse(customer.begin("customer-2",1))
            assertFalse(customer.acknowledgeUncertain(false))
            assertTrue(customer.acknowledgeUncertain(true))
            assertFalse(customer.begin("customer-1",3))
            assertTrue(customer.begin("customer-2",1))
            customer.finish("customer-2",CherrySettlementReceipt("customer","uncertain"))
            assertFalse(customer.begin("customer-3",1))
            assertTrue(customer.acknowledgeUncertain(true))
        } finally { prefs.forEach{it.edit().clear().commit()} }
    }

    @Test fun voucherPreviewChecksMultiPageEvidenceAndExportsOnceWithFakeGallery()=runBlocking {
        val context=RuntimeEnvironment.getApplication()
        val prefs=context.getSharedPreferences("cherry_voucher_review_receipt",android.content.Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val db=Room.inMemoryDatabaseBuilder(context,LedgerDatabase::class.java).allowMainThreadQueries().build()
        try {
            val container=AppContainer(db);val reader=CherryNativeRead(container)
            val agent=db.agentDao().upsert(AgentEntity(name="Fixture A",rate=80,createdAt=1,updatedAt=1))
            val customer=db.customerDao().upsert(CustomerEntity(agentId=agent,name="Fixture C",createdAt=1,updatedAt=1))
            val date=LocalDate.parse("2024-02-29")
            val ids=(1..9).map {
                val id=db.betDao().insertEntry(BetEntryEntity(customerId=customer,agentId=agent,drawDate=date,drawSession=DrawSession.MORNING,
                    sourceText="00 1000",createdAt=1,updatedAt=1))
                db.betDao().insertLines(listOf(BetLineEntity(betEntryId=id,digit="00",amount=1000)))
                id
            }
            val base=JSONObject().put("agentId",agent.toString()).put("customerId",customer.toString()).put("date",date.toString()).put("session","MORNING")
            val proof=mutableMapOf<Long,String>()
            reader.typedRead(CherryEntryMutation.readScope,base,proof)
            reader.typedRead(CherryEntryMutation.readScope,JSONObject(base.toString()).put("afterId",ids[4].toString()),proof)
            val action=JSONObject(base.toString()).put("entryIds",org.json.JSONArray(listOf(ids[0].toString(),ids[7].toString())))
            assertNull(reader.prepareVoucher(action,emptyMap()).review)
            val prepared=reader.prepareVoucher(action,proof)
            assertEquals("ready",prepared.response.getString("state"))
            assertEquals("2000",prepared.response.getString("stake"))
            val review=checkNotNull(prepared.review)
            val renderer=com.myanmar.ledger2d.feature.main.VoucherRenderer(com.myanmar.ledger2d.feature.main.voucherDocument(review.customerName,date,DrawSession.MORNING,review.entries))
            var writes=0
            val fake:(android.content.Context,com.myanmar.ledger2d.feature.main.VoucherRenderer)->Int={_,r->writes++;r.pageCount}
            assertEquals(0,writes) // preparation/preview has no side effect
            val saved=exportReviewedVoucher(context,reader,review,renderer,fake)
            assertEquals("saved",saved.state)
            assertEquals(renderer.pageCount,saved.pages)
            assertEquals("blocked",exportReviewedVoucher(context,reader,review,renderer,fake).state)
            assertEquals(1,writes)
            val old=checkNotNull(db.betDao().getEntry(ids[7])).entry
            db.betDao().updateEntry(old.copy(sourceText="42 1000",updatedAt=2))
            assertNull(reader.prepareVoucher(action,proof).review)
            assertEquals("stale",exportReviewedVoucher(context,reader,review,renderer,fake).state)
            assertEquals(1,writes)
            reader.typedRead(CherryEntryMutation.readScope,JSONObject(base.toString()).put("afterId",ids[4].toString()),proof)
            val newReview=checkNotNull(reader.prepareVoucher(action,proof).review)
            val newRenderer=com.myanmar.ledger2d.feature.main.VoucherRenderer(com.myanmar.ledger2d.feature.main.voucherDocument(newReview.customerName,date,DrawSession.MORNING,newReview.entries))
            val failing:(android.content.Context,com.myanmar.ledger2d.feature.main.VoucherRenderer)->Int={_,_->writes++;throw java.io.IOException("fake partial Gallery failure")}
            assertEquals("uncertain",exportReviewedVoucher(context,reader,newReview,newRenderer,failing).state)
            val journal=CherryVoucherJournal(context)
            assertEquals("uncertain",journal.receipt()?.state)
            val fresh=checkNotNull(reader.prepareVoucher(action,proof).review)
            assertEquals("blocked",exportReviewedVoucher(context,reader,fresh,newRenderer,fake).state)
            assertEquals(2,writes)
            assertTrue(journal.acknowledgeUncertain())
            assertEquals("blocked",exportReviewedVoucher(context,reader,newReview,newRenderer,fake).state)
            assertEquals(2,writes)

        } finally {db.close();prefs.edit().clear().commit()}
    }

    @Test fun recordedAgentHistoryPagesKeepTransferredCustomersAndRejectChangedSnapshot()=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),LedgerDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val reader=CherryNativeRead(AppContainer(db))
            val old=db.agentDao().upsert(AgentEntity(name="Old",rate=80,createdAt=1,updatedAt=1))
            val other=db.agentDao().upsert(AgentEntity(name="Other",rate=80,createdAt=1,updatedAt=1))
            val first=db.customerDao().upsert(CustomerEntity(agentId=old,name="Stayer",createdAt=1,updatedAt=1))
            val moved=db.customerDao().upsert(CustomerEntity(agentId=old,name="Moved",createdAt=1,updatedAt=1))
            val day=LocalDate.parse("2024-02-29")
            suspend fun add(agent:Long,customer:Long,session:DrawSession=DrawSession.MORNING):Long {
                val id=db.betDao().insertEntry(BetEntryEntity(customerId=customer,agentId=agent,drawDate=day,
                    drawSession=session,sourceText="private fixture",createdAt=1,updatedAt=1))
                db.betDao().insertLines(listOf(BetLineEntity(betEntryId=id,digit="00",amount=100)))
                return id
            }
            val ids=(1..5).map{add(old,first)}+add(old,moved)
            db.customerDao().upsert(checkNotNull(db.customerDao().get(moved)).copy(agentId=other))
            add(other,moved);add(old,first,DrawSession.EVENING)
            val a=JSONObject().put("view","AGENT_ENTRY_HISTORY").put("agentId",old.toString())
                .put("date",day.toString()).put("session","MORNING")
            val proof=mutableMapOf<Long,String>()
            suspend fun read(action:JSONObject,key:String="history-test"):JSONObject {
                val desc=checkNotNull(reader.describeReview(CherryDashboardRead.scope,action))
                return reader.readReviewed(CherryDashboardRead.scope,action,desc,proof,snapshotKey=key)
            }
            val start=read(a)
            assertEquals("ok",start.getString("status"))
            assertEquals(6,start.getInt("entryCount"));assertEquals(2,start.getInt("customerCount"))
            assertEquals("600",start.getString("totalStake"));assertEquals(5,start.getInt("nextOffset"))
            val rows=start.getJSONArray("rows")
            assertEquals(ids.take(5).map{it.toString()},(0 until rows.length()).map{rows.getJSONObject(it).getString("entryId")})
            assertFalse(start.toString().contains("private fixture"))
            val page=JSONObject(a.toString()).put("offset",5).put("snapshot",start.getString("snapshot"))
            add(other,moved)
            val end=read(page)
            assertEquals("ok",end.getString("status"));assertTrue(end.isNull("nextOffset"))
            val last=end.getJSONArray("rows").getJSONObject(0)
            assertEquals(ids.last().toString(),last.getString("entryId"))
            assertEquals(moved.toString(),last.getString("customerId"));assertEquals(other.toString(),last.getString("currentAgentId"))
            assertTrue(proof.isEmpty())
            assertEquals("unavailable",read(page,"different-turn").getString("status"))
            add(old,first)
            assertEquals("unavailable",read(page).getString("status"))
        } finally {db.close()}
    }

    @Test fun latestVoucherRechecksFullSnapshotAtPreparationAndBeforeGallery()=runBlocking {
        val context=RuntimeEnvironment.getApplication()
        val prefs=context.getSharedPreferences("cherry_voucher_review_receipt",android.content.Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val db=Room.inMemoryDatabaseBuilder(context,LedgerDatabase::class.java).allowMainThreadQueries().build()
        try{
            val container=AppContainer(db);val reader=CherryNativeRead(container)
            val agent=db.agentDao().upsert(AgentEntity(name="A",rate=80,createdAt=1,updatedAt=1))
            val customer=db.customerDao().upsert(CustomerEntity(agentId=agent,name="C",createdAt=1,updatedAt=1))
            val date=LocalDate.parse("2024-02-29")
            suspend fun add():Long{
                val id=db.betDao().insertEntry(BetEntryEntity(customerId=customer,agentId=agent,drawDate=date,
                    drawSession=DrawSession.MORNING,sourceText="00 100",createdAt=1,updatedAt=1))
                db.betDao().insertLines(listOf(BetLineEntity(betEntryId=id,digit="00",amount=100)))
                return id
            }
            val ids=(1..9).map{add()}
            val base=JSONObject().put("agentId",agent.toString()).put("customerId",customer.toString()).put("date",date.toString()).put("session","MORNING")
            val proof=mutableMapOf<Long,String>();val key="latest-test"
            suspend fun read(a:JSONObject):JSONObject{
                val d=checkNotNull(reader.describeReview(CherryEntryMutation.readScope,a,recorded=true,latestExtended=true))
                return reader.readReviewed(CherryEntryMutation.readScope,a,d,proof,recorded=true,snapshotKey=key,latestExtended=true)
            }
            val latest=JSONObject(base.toString()).put("latestCount",8)
            assertFalse(CherryEntryMutation.validRead(latest,recorded=true))
            val first=read(latest);assertEquals(8,first.getInt("count"))
            val snapshot=first.getString("snapshot")
            val second=read(JSONObject(latest.toString()).put("afterId",first.getString("nextAfterId")).put("snapshot",snapshot))
            assertEquals(3,second.getInt("count"))
            val action=JSONObject(latest.toString()).put("snapshot",snapshot).put("entryIds",org.json.JSONArray(ids.drop(1).map{it.toString()}))
            val incomplete=JSONObject(action.toString()).put("entryIds",org.json.JSONArray(ids.drop(1).take(5).map{it.toString()}))
            assertNull(reader.prepareVoucher(incomplete,proof,bound=true,snapshotKey=key).review)
            val reviewed=checkNotNull(reader.prepareVoucher(action,proof,bound=true,snapshotKey=key).review)
            assertEquals(ids.drop(1),reviewed.entryIds)
            val renderer=com.myanmar.ledger2d.feature.main.VoucherRenderer(com.myanmar.ledger2d.feature.main.voucherDocument(reviewed.customerName,date,DrawSession.MORNING,reviewed.entries))
            add() // new latest entry, even though none of the eight selected rows changed
            assertNull(reader.prepareVoucher(action,proof,bound=true,snapshotKey=key).review)
            assertFalse(reader.voucherStillCurrent(reviewed))
            var writes=0
            val result=exportReviewedVoucher(context,reader,reviewed,renderer){_,r->writes++;r.pageCount}
            assertEquals("stale",result.state)
            assertEquals(0,writes)
        }finally{db.close();prefs.edit().clear().commit()}
    }
    @Test fun reviewedLatestSelectsAcrossPageBoundary()=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),LedgerDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val reader=CherryNativeRead(AppContainer(db))
            val a=db.agentDao().upsert(AgentEntity(name="Fixture A",rate=80,createdAt=1,updatedAt=1))
            val c=db.customerDao().upsert(CustomerEntity(agentId=a,name="Fixture C",createdAt=1,updatedAt=1))
            val date=LocalDate.parse("2024-02-29")
            val ids=(1..9).map {
                val id=db.betDao().insertEntry(BetEntryEntity(customerId=c,agentId=a,drawDate=date,drawSession=DrawSession.MORNING,
                    sourceText="00 1000",createdAt=1,updatedAt=1))
                db.betDao().insertLines(listOf(BetLineEntity(betEntryId=id,digit="00",amount=1000)))
                id.toString()
            }
            val action=JSONObject().put("agentId",a.toString()).put("customerId",c.toString()).put("date",date.toString())
                .put("session","MORNING").put("latestCount",3)
            val before=db.betDao().getEntriesForCustomerDraw(c,date,DrawSession.MORNING)
            val desc=checkNotNull(reader.describeReview(CherryEntryMutation.readScope,action))
            assertEquals("unavailable",reader.readReviewed(CherryEntryMutation.readScope,action,"changed scope").getString("status"))
            val result=reader.readReviewed(CherryEntryMutation.readScope,action,desc)
            assertEquals(3,result.getInt("count"))
            assertTrue(result.isNull("nextAfterId"))
            val entries=result.getJSONArray("entries")
            assertEquals(ids.takeLast(3),(0 until entries.length()).map{entries.getJSONObject(it).getString("entryId")})
            assertEquals(before,db.betDao().getEntriesForCustomerDraw(c,date,DrawSession.MORNING))
            assertFalse(CherryEntryMutation.validRead(JSONObject(action.toString()).put("latestCount",6)))
            val other=db.agentDao().upsert(AgentEntity(name="Fixture B",rate=80,createdAt=1,updatedAt=1))
            db.customerDao().upsert(checkNotNull(db.customerDao().get(c)).copy(agentId=other))
            suspend fun add(agent:Long):Long{
                val id=db.betDao().insertEntry(BetEntryEntity(customerId=c,agentId=agent,drawDate=date,
                    drawSession=DrawSession.MORNING,sourceText="fixture",createdAt=1,updatedAt=1))
                db.betDao().insertLines(listOf(BetLineEntity(betEntryId=id,digit="01",amount=100)))
                return id
            }
            val newId=add(other)
            assertNull(reader.describeReview(CherryEntryMutation.readScope,action))
            val evidence=mutableMapOf<Long,String>()
            suspend fun readRecorded(a:JSONObject,key:String="fixture-session"):JSONObject{
                val d=checkNotNull(reader.describeReview(CherryEntryMutation.readScope,a,recorded=true))
                return reader.readReviewed(CherryEntryMutation.readScope,a,d,evidence,recorded=true,snapshotKey=key)
            }
            val historical=readRecorded(action)
            assertEquals(ids.takeLast(3),(0 until historical.getJSONArray("entries").length()).map{historical.getJSONArray("entries").getJSONObject(it).getString("entryId")})
            assertTrue(evidence.isEmpty()) // historical reads are not voucher authorizations
            val list=JSONObject(action.toString()).also{it.remove("latestCount")}
            val first=readRecorded(list)
            assertEquals(9,first.getInt("count"))
            val page=JSONObject(list.toString()).put("afterId",first.getString("nextAfterId")).put("snapshot",first.getString("snapshot"))
            val next=readRecorded(page)
            assertEquals(4,next.getInt("count"))
            assertEquals(ids.drop(5),(0 until next.getJSONArray("entries").length()).map{next.getJSONArray("entries").getJSONObject(it).getString("entryId")})
            assertEquals("unavailable",readRecorded(page,"different-turn").getString("status"))
            val newOwner=readRecorded(JSONObject(list.toString()).put("agentId",other.toString()))
            assertEquals(newId.toString(),newOwner.getJSONArray("entries").getJSONObject(0).getString("entryId"))
            val mutation=JSONObject(list.toString()).put("entryId",ids.first()).put("operation","delete")
            assertEquals("rejected",reader.typedRead(CherryEntryMutation.scope,mutation).getString("state"))
            add(a)
            assertEquals("unavailable",readRecorded(page).getString("status"))
            assertEquals(11,db.betDao().getEntriesForCustomerDraw(c,date,DrawSession.MORNING).size)
        }finally{db.close()}
    }
    @Test fun periodBreakdownPreservesRecordedOwnershipSeparateDuesAndSnapshotPages()=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),LedgerDatabase::class.java).allowMainThreadQueries().build()
        try {
            val container=AppContainer(db);val reader=CherryNativeRead(container)
            val a=db.agentDao().upsert(AgentEntity(name="Period A",rate=80,createdAt=1,updatedAt=1))
            val b=db.agentDao().upsert(AgentEntity(name="Period B",rate=80,createdAt=1,updatedAt=1))
            suspend fun customer(agent:Long,n:String)=db.customerDao().upsert(CustomerEntity(agentId=agent,name=n,createdAt=1,updatedAt=1))
            val c=customer(a,"Winner C");val d=customer(a,"Loser D");val e=customer(b,"Loser E")
            val date=LocalDate.parse("2024-02-28");val session=DrawSession.MORNING
            suspend fun add(aid:Long,cid:Long,day:LocalDate,digit:String,stake:Long,commission:Long){
                val entry=db.betDao().insertEntry(BetEntryEntity(customerId=cid,agentId=aid,drawDate=day,
                    drawSession=session,sourceText="fixture",payoutRate=80,commissionAmount=commission,createdAt=1,updatedAt=1))
                db.betDao().insertLines(listOf(BetLineEntity(betEntryId=entry,digit=digit,amount=stake)))
            }
            add(a,c,date,"42",1000,100);add(a,d,date,"00",1000,100);add(b,e,date,"00",1000,100)
            add(a,d,date.plusDays(1),"00",500,50)
            db.winningNumberDao().upsert(WinningNumberEntity(date=date,session=session,digit="42",createdAt=1,updatedAt=2))
            db.customerDao().upsert(checkNotNull(db.customerDao().get(c)).copy(agentId=b)) // historic owner is still A
            fun action(view:String)=JSONObject().put("view",view).put("start",date.toString()).put("end",date.plusDays(1).toString()).put("breakdown","ACCOUNT")
            suspend fun read(a:JSONObject):JSONObject {
                val desc=reader.describeReview(CherryDashboardRead.scope,a)
                return reader.readReviewed(CherryDashboardRead.scope,a,desc?:"missing")
            }
            val all=read(action("AGENT_PERIOD"))
            val t=all.getJSONObject("summary")
            assertEquals("3500",t.getString("stake"));assertEquals("900",t.getString("userPays"))
            assertEquals("78200",t.getString("userReceives"));assertEquals(1,t.getInt("pending"))
            val scoped=action("CUSTOMER_PERIOD").put("agentId",a.toString())
            val result=read(scoped);val ct=result.getJSONObject("summary")
            assertEquals("2500",ct.getString("stake"));assertEquals("79000",ct.getString("userPays"))
            assertEquals("1000",ct.getString("userReceives"));assertFalse(ct.has("commission"))
            val single=read(JSONObject(scoped.toString()).put("customerId",c.toString()))
            assertEquals("1000",single.getJSONObject("summary").getString("stake"))
            repeat(9){val id=customer(a,"Page $it");add(a,id,date.plusDays(1),"01",100,0)}
            val page=read(scoped);assertEquals(10,page.getJSONArray("rows").length())
            val continuation=JSONObject(scoped.toString()).put("offset",page.getInt("nextOffset")).put("snapshot",page.getString("snapshot"))
            assertEquals(1,read(continuation).getJSONArray("rows").length())
            add(a,d,date.plusDays(1),"00",100,0)
            assertEquals("unavailable",read(continuation).getString("status"))
            assertEquals("1000",container.bets.getAgentTotals(b,date,session).values.sum().toString())
            // Same native report over an entire leap year, including a transferred customer's recorded agent.
            val jan=LocalDate.parse("2024-01-01");val dec=LocalDate.parse("2024-12-31")
            add(a,c,jan,"00",200,20);add(a,c,dec,"00",300,30)
            val year=JSONObject(scoped.toString()).put("customerId",c.toString())
                .put("start",jan.toString()).put("end",dec.toString())
            assertTrue(CherryPeriodBreakdown.valid(year))
            assertFalse(CherryPeriodBreakdown.valid(year,extended=false))
            val annual=read(year).getJSONObject("summary")
            assertEquals("1500",annual.getString("stake"))
            assertEquals("1000",annual.getString("completedStake"))
            assertEquals("79000",annual.getString("userPays"))
            assertEquals(2,annual.getInt("pending"))
            val agentYear=action("AGENT_PERIOD").put("agentId",a.toString())
                .put("start",jan.toString()).put("end",dec.toString())
            assertEquals("4000",read(agentYear).getJSONObject("summary").getString("stake"))
            assertFalse(CherryPeriodBreakdown.valid(JSONObject(year.toString()).put("end","2025-01-01")))
        } finally {db.close()}
    }

    @Test fun dashboardInventoryUsesNativeAllocatedCommissionAndCurrentDirectoryPages()=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),LedgerDatabase::class.java).allowMainThreadQueries().build()
        try {
            val container=AppContainer(db);val reader=CherryNativeRead(container)
            val a=db.agentDao().upsert(AgentEntity(name="Inventory A",rate=80,createdAt=1,updatedAt=1))
            val b=db.agentDao().upsert(AgentEntity(name="Inventory B",rate=90,createdAt=1,updatedAt=1))
            val c=db.customerDao().upsert(CustomerEntity(agentId=a,name="Inventory C",createdAt=1,updatedAt=1))
            val d=db.customerDao().upsert(CustomerEntity(agentId=b,name="Inventory D",createdAt=1,updatedAt=1))
            val date=LocalDate.parse("2024-02-29");val session=DrawSession.MORNING
            suspend fun add(aid:Long,cid:Long,commission:Long){
                val entry=db.betDao().insertEntry(BetEntryEntity(customerId=cid,agentId=aid,drawDate=date,
                    drawSession=session,sourceText="fixture",payoutRate=80,commissionAmount=commission,createdAt=1,updatedAt=1))
                db.betDao().insertLines(listOf(BetLineEntity(betEntryId=entry,digit="00",amount=101),
                    BetLineEntity(betEntryId=entry,digit="42",amount=899)))
            }
            add(a,c,101);add(b,d,99)
            suspend fun read(action:JSONObject):JSONObject {
                val desc=reader.describeReview(CherryDashboardRead.scope,action)
                return reader.readReviewed(CherryDashboardRead.scope,action,desc?:"missing")
            }
            val list=read(JSONObject().put("view","AGENT_LIST"))
            assertEquals(2,list.getInt("totalCount"))
            assertEquals(a.toString(),list.getJSONArray("items").getJSONObject(0).getString("id"))
            assertFalse(list.getJSONArray("items").getJSONObject(0).has("phone"))
            val customerList=JSONObject().put("view","CUSTOMER_LIST").put("agentId",a.toString())
            assertEquals(c.toString(),read(customerList).getJSONArray("items").getJSONObject(0).getString("id"))
            val ledger=JSONObject().put("view","AGENT_DIGIT_LEDGER").put("date",date.toString()).put("session",session.name)
            val grouped=JSONObject(ledger.toString()).put("view","AGENT_DIGIT_GROUPS").put("digit","42")
            val groups=read(grouped)
            assertEquals("1798",groups.getString("stake"))
            assertEquals(2,groups.getJSONArray("agents").length())
            assertEquals("899",groups.getJSONArray("agents").getJSONObject(0).getString("stake"))
            assertFalse(CherryDashboardRead.validAction(grouped.put("agentId",a.toString())))
            val agentProfile=JSONObject(ledger.toString()).put("view","AGENT_PROFILE").put("agentId",a.toString())
            val ap=read(agentProfile)
            assertEquals("80",ap.getString("profileRate"))
            assertEquals(1,ap.getInt("customerCount"))
            assertFalse(ap.has("phone"))
            val profile=JSONObject(agentProfile.toString()).put("view","CUSTOMER_PROFILE").put("customerId",c.toString())
            val cp=read(profile)
            assertEquals("Inventory C",cp.getString("customerName"))
            assertEquals(0,cp.getInt("profileBps"))
            assertFalse(cp.has("address")||cp.has("phone")||cp.has("remark"))
            assertEquals("unavailable",read(profile.put("agentId",b.toString())).getString("status"))
            val nativeRows=container.bets.observeAgentTotalsWithCommission(a,date,session).first()
            val selected=read(JSONObject(ledger.toString()).put("agentId",a.toString()))
            assertEquals(nativeRows.sumOf{it.amount}.toString(),selected.getString("stake"))
            assertEquals(nativeRows.sumOf{it.commission}.toString(),selected.getString("allocatedCommission"))
            val combined=read(ledger)
            assertEquals("2000",combined.getString("stake"))
            assertEquals("200",combined.getString("allocatedCommission"))
            assertEquals(2,combined.getJSONArray("agents").length())
            val desc=checkNotNull(reader.describeReview(CherryDashboardRead.scope,ledger))
            db.agentDao().upsert(AgentEntity(name="New inventory agent",rate=80,createdAt=1,updatedAt=1))
            assertEquals("unavailable",reader.readReviewed(CherryDashboardRead.scope,ledger,desc).getString("status"))
            assertEquals("1000",container.bets.getAgentTotals(a,date,session).values.sum().toString())
            assertFalse(CherryDashboardRead.validAction(JSONObject(ledger.toString()).put("customerId",c.toString())))
        } finally {db.close()}
    }

    @Test fun quickReviewUsesOriginalRiskPlannerAndRejectsCrossAgentOrChangedApproval()=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),LedgerDatabase::class.java).allowMainThreadQueries().build()
        try {
            val container=AppContainer(db);val reader=CherryNativeRead(container)
            val a=db.agentDao().upsert(AgentEntity(name="Risk A",rate=80,createdAt=1,updatedAt=1))
            val b=db.agentDao().upsert(AgentEntity(name="Risk B",rate=90,createdAt=1,updatedAt=1))
            val c=db.customerDao().upsert(CustomerEntity(agentId=a,name="Risk C",createdAt=1,updatedAt=1))
            val date=LocalDate.parse("2024-02-29");val session=DrawSession.MORNING
            suspend fun add(agent:Long,draw:DrawSession,rate:Long,amount:Long){
                val entry=db.betDao().insertEntry(BetEntryEntity(customerId=c,agentId=agent,drawDate=date,
                    drawSession=draw,sourceText="fixture",payoutRate=rate,createdAt=1,updatedAt=1))
                db.betDao().insertLines(listOf(BetLineEntity(betEntryId=entry,digit="42",amount=amount)))
            }
            add(a,session,80,1000);add(a,session,90,500);add(a,DrawSession.EVENING,80,999)
            val action=JSONObject().put("agentId",a.toString()).put("customerId",c.toString())
                .put("date",date.toString()).put("session",session.name).put("view","QUICK_REVIEW").put("lossBudget","1000")
            val desc=checkNotNull(reader.describeReview(CherryDashboardRead.scope,action))
            val before=db.betDao().getEntriesForCustomerDraw(c,date,session)
            val nativeSource=com.myanmar.ledger2d.feature.main.CustomerRiskReadSource(container).analysis(c,date,session)
            val rate=container.agents.rateForDraw(a,date,session)?:0L
            val planner=com.myanmar.ledger2d.core.domain.CustomerRiskPlanner(hedgeStep=50)
            val native=planner.calculate(nativeSource,rate)
            val result=reader.readReviewed(CherryDashboardRead.scope,action,desc)
            assertEquals("ok",result.getString("status"))
            val baseline=result.getJSONObject("baseline")
            assertEquals(native.baseline.totalStake.toString(),baseline.getString("stake"))
            assertEquals("1500",baseline.getString("stake"))
            assertEquals(native.baseline.worstProfit.toString(),baseline.getString("worst"))
            assertEquals(native.baseline.profitableDigits,baseline.getInt("profitCount"))
            assertEquals("80",result.getJSONArray("savedRates").getString(0))
            assertEquals("90",result.getJSONArray("savedRates").getString(1))
            val budget=planner.planForLossBudget(nativeSource,rate,1000)
            if(budget==null)assertTrue(result.isNull("budgetPlan"))
            else assertEquals(budget.worstLoss.toString(),result.getJSONObject("budgetPlan").getString("worstLoss"))
            assertEquals(before,db.betDao().getEntriesForCustomerDraw(c,date,session))
            assertEquals("unavailable",reader.readReviewed(CherryDashboardRead.scope,
                JSONObject(action.toString()).put("lossBudget","500"),desc).getString("status"))
            assertFalse(CherryDashboardRead.validAction(JSONObject(action.toString()).put("lossBudget","-1")))
            val detail=JSONObject(action.toString()).apply{remove("lossBudget")}.put("view","QUICK_REVIEW_DETAIL").put("digit","42")
            val detailDesc=checkNotNull(reader.describeReview(CherryDashboardRead.scope,detail))
            val resultDetail=reader.readReviewed(CherryDashboardRead.scope,detail,detailDesc)
            val row=resultDetail.getJSONArray("rows").getJSONObject(0)
            val expected=nativeSource.scenarios.single{it.digit=="42"}
            assertEquals(expected.stake.toString(),row.getString("stake"))
            assertEquals(expected.payout.toString(),row.getString("payout"))
            assertEquals(expected.profitLoss.toString(),row.getString("profitLoss"))
            assertEquals("1500",resultDetail.getJSONObject("summary").getString("stake"))
            val warnings=JSONObject(detail.toString()).apply{remove("digit")}.put("view","CUSTOMER_LIMIT_WARNINGS")
            val warningResult=reader.readReviewed(CherryDashboardRead.scope,warnings,checkNotNull(reader.describeReview(CherryDashboardRead.scope,warnings)))
            assertEquals(1,warningResult.getInt("memberCount"))
            assertEquals(0,warningResult.getJSONArray("rows").length())
            val planAction=JSONObject(detail.toString()).apply{remove("digit")}
                .put("view",CherryQuickReview.planView).put("planId","budget").put("lossBudget","1000")
            val planResult=reader.readReviewed(CherryDashboardRead.scope,planAction,checkNotNull(reader.describeReview(CherryDashboardRead.scope,planAction)))
            assertEquals("ok",planResult.getString("status"))
            if(budget==null)assertTrue(planResult.isNull("selectedPlan"))
            else {
                val selected=planResult.getJSONObject("selectedPlan")
                assertEquals(budget.balanceRatioLabel,selected.getString("balanceRatio"))
                assertEquals(budget.upstreamTotal.toString(),selected.getString("upstreamTotal"))
                assertEquals(budget.hedges.size,selected.getJSONArray("rows").length())
            }
            val page=JSONObject(warnings.toString()).apply{remove("customerId")}.put("view",CherryQuickReview.warningPage)
            val pageResult=reader.readReviewed(CherryDashboardRead.scope,page,checkNotNull(reader.describeReview(CherryDashboardRead.scope,page)),snapshotKey="fixture")
            assertEquals("ok",pageResult.getString("status"))
            assertEquals(0,pageResult.getInt("rowCount"))
            assertTrue(pageResult.isNull("nextOffset"))
            assertTrue(CherryLocalPage.from(pageResult,"fixture","warnings")!=null)
            add(b,session,90,1000)
            val all=JSONObject(detail.toString()).put("view","QUICK_REVIEW_ALL_AGENTS")
            val allDesc=checkNotNull(reader.describeReview(CherryDashboardRead.scope,all))
            assertNotEquals(detailDesc,allDesc)
            assertEquals("unavailable",reader.readReviewed(CherryDashboardRead.scope,all,detailDesc).getString("status"))
            val across=reader.readReviewed(CherryDashboardRead.scope,all,allDesc)
            assertEquals(2,across.getInt("recordedAgentCount"))
            assertTrue(across.getBoolean("includesOtherAgents"))
            assertEquals("2500",across.getJSONObject("summary").getString("stake"))
            assertEquals("215000",across.getJSONArray("rows").getJSONObject(0).getString("payout"))
            assertFalse(CherryDashboardRead.validAction(all.apply{remove("customerId")}))
            assertEquals("unavailable",reader.readReviewed(CherryDashboardRead.scope,detail,detailDesc).getString("status"))
            assertEquals("unavailable",reader.readReviewed(CherryDashboardRead.scope,action,desc).getString("status"))
        } finally {db.close()}
    }

    @Test fun dashboardReadMatchesNativeAndRecordedAgent()=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),LedgerDatabase::class.java).allowMainThreadQueries().build()
        try {
            val container=AppContainer(db)
            val reader=CherryNativeRead(container)
            val a=db.agentDao().upsert(AgentEntity(name="Fixture A",rate=80,createdAt=1,updatedAt=1))
            val b=db.agentDao().upsert(AgentEntity(name="Fixture B",rate=90,createdAt=1,updatedAt=1))
            val c=db.customerDao().upsert(CustomerEntity(agentId=a,name="Fixture C",createdAt=1,updatedAt=1))
            val date=LocalDate.parse("2024-02-29")
            val session=DrawSession.MORNING
            suspend fun add(agent:Long,draw:DrawSession,amount:Long){
                val id=db.betDao().insertEntry(BetEntryEntity(customerId=c,agentId=agent,drawDate=date,drawSession=draw,
                    sourceText="fixture",createdAt=1,updatedAt=1))
                db.betDao().insertLines(listOf(BetLineEntity(betEntryId=id,digit="00",amount=amount)))
            }
            add(a,session,1000);add(a,session,500);add(a,DrawSession.EVENING,3000)
            container.agentLimits.setAll(a,date,session,9000)
            container.limits.setSpecial(c,date,session,"00",5000)
            fun action(view:String)=JSONObject().put("agentId",a.toString()).put("date",date.toString())
                .put("session",session.name).put("view",view)
            suspend fun read(action:JSONObject):JSONObject {
                val desc=reader.describeReview(CherryDashboardRead.scope,action)
                return reader.readReviewed(CherryDashboardRead.scope,action,desc?:"missing")
            }
            assertEquals(container.bets.getAgentTotals(a,date,session).getValue("00").toString(),read(action("TOTALS")).getString("stake"))
            val terms=read(action("TERMS").put("customerId",c.toString()))
            assertEquals("9000",terms.getJSONObject("agentLimits").getString("all"))
            assertEquals("5000",terms.getJSONObject("customerLimits").getJSONArray("special").getJSONObject(0).getString("amount"))
            val digits=action(CherryCustomerDigitView.view).put("customerId",c.toString())
                .put("digitFilter","STAKED").put("digitSort","STAKE_DESC").put("digitSearch","၀")
            val digitResult=read(digits)
            assertEquals("ok",digitResult.getString("status"))
            assertEquals("1500",digitResult.getString("totalStake"))
            assertEquals(1,digitResult.getInt("stakedCount"))
            val digitRow=digitResult.getJSONArray("rows").getJSONObject(0)
            assertEquals("00",digitRow.getString("digit"))
            assertEquals("5000",digitRow.getString("limit"))
            assertEquals(30,digitRow.getInt("percentUsed"))
            assertTrue(digitRow.getBoolean("special"))
            val emptyDigits=read(JSONObject(digits.toString()).put("digitFilter","EMPTY").apply{remove("digitSearch")})
            assertEquals(99,emptyDigits.getJSONArray("rows").length())
            db.customerDao().upsert(checkNotNull(db.customerDao().get(c)).copy(agentId=b))
            add(b,session,9000)
            assertEquals("1500",read(action("TOTALS").put("customerId",c.toString())).getString("stake"))
            assertEquals("unavailable",read(action("TERMS").put("customerId",c.toString())).getString("status"))
            assertEquals("unavailable",read(digits).getString("status"))
            val moved=read(JSONObject(digits.toString()).put("agentId",b.toString()))
            assertEquals("CUSTOMER_ALL_RECORDED_AGENTS",moved.getString("scopeKind"))
            assertEquals("10500",moved.getString("totalStake"))
            val aggregate=read(JSONObject(digits.toString()).apply{remove("customerId")})
            assertEquals("RECORDED_AGENT",aggregate.getString("scopeKind"))
            assertEquals("1500",aggregate.getString("totalStake"))
            assertEquals("0",read(action("TOTALS").put("date","2024-03-01")).getString("stake"))
        }finally{db.close()}
    }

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

    @Test fun drawCalendarHasCompleteDatesOneSnapshotAndRawOffSeparateFromUserClosure()=runBlocking{
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),LedgerDatabase::class.java)
            .allowMainThreadQueries().build()
        try{
            val container=AppContainer(db);val reader=CherryNativeRead(container)
            val date=LocalDate.of(2024,2,29);val am=DrawSession.MORNING
            db.winningNumberDao().upsert(WinningNumberEntity(date=date,session=am,digit="00",createdAt=1,updatedAt=2))
            db.historyResultDao().upsert(HistoryResultEntity(date=date,morning2d="OFF",morningSet="",morningValue="",
                evening2d="off",eveningSet="",eveningValue="",modern930="",internet930="",modern200="",internet200=""))
            db.manualWinnerLockDao().upsert(ManualWinnerLockEntity(date=date,session=am,createdAt=1,updatedAt=1))
            val before=db.winningNumberDao().getAll()
            val a=JSONObject().put("start",date.toString()).put("end",date.plusDays(1).toString())
            val result=reader.typedRead(CherryNativeRead.calendarScope,a)
            assertEquals("ok",result.getString("status"))
            val rows=result.getJSONArray("rows")
            assertEquals(4,rows.length())
            val first=rows.getJSONObject(0)
            assertEquals("00",first.getString("savedDigit"));assertTrue(first.getBoolean("archiveOffMarker"))
            assertFalse(first.getBoolean("closedDay"));assertTrue(first.getBoolean("manualLock"))
            assertEquals("EVENING",rows.getJSONObject(1).getString("session"))
            assertEquals("2024-03-01",rows.getJSONObject(2).getString("date"))
            assertTrue(rows.getJSONObject(2).isNull("savedDigit"))
            assertFalse(rows.getJSONObject(2).getBoolean("archiveRowPresent"))
            for(i in 0 until rows.length())assertEquals(result.getLong("observedAt"),rows.getJSONObject(i).getLong("observedAt"))
            assertEquals(false,CherryNativeRead.typedReadEmpty(CherryNativeRead.calendarScope,result))
            val evening=reader.typedRead(CherryNativeRead.calendarScope,JSONObject(a.toString()).put("session","EVENING"))
            assertEquals(2,evening.getJSONArray("rows").length())
            assertFalse(CherryNativeRead.validTypedAction(CherryNativeRead.calendarScope,JSONObject(a.toString()).put("end",date.plusDays(7).toString())))
            assertEquals(before,db.winningNumberDao().getAll())
        }finally{db.close()}
    }

    @Test fun agentDrawReportUsesNativeCurrentMemberAndRecordedHeadingScopes()=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),LedgerDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val c=AppContainer(db);val reader=CherryNativeRead(c)
            val agent=db.agentDao().upsert(AgentEntity(name="Fixture agent",rate=80,createdAt=1,updatedAt=1))
            val other=db.agentDao().upsert(AgentEntity(name="Other",rate=80,createdAt=1,updatedAt=1))
            val customers=(1..6).map{db.customerDao().upsert(CustomerEntity(agentId=agent,name="Fixture $it",createdAt=1,updatedAt=1))}
            val former=db.customerDao().upsert(CustomerEntity(agentId=other,name="Former",createdAt=1,updatedAt=1))
            val date=LocalDate.parse("2024-02-01");val am=DrawSession.MORNING
            suspend fun add(aid:Long,cid:Long,amount:Long){
                val id=db.betDao().insertEntry(BetEntryEntity(agentId=aid,customerId=cid,drawDate=date,drawSession=am,
                    sourceText="private fixture",commissionAmount=10,commissionRateBasisPoints=1000,payoutRate=80,createdAt=1,updatedAt=1))
                db.betDao().insertLines(listOf(BetLineEntity(betEntryId=id,digit="00",amount=amount)))
            }
            add(agent,customers.first(),100);add(other,customers.first(),200);add(agent,former,50)
            val a=JSONObject().put("view","AGENT_DRAW_REPORT").put("agentId",agent.toString()).put("date",date.toString())
                .put("session","MORNING").put("reportMode","BEFORE")
            suspend fun read(action:JSONObject,key:String="agent-draw-test"):JSONObject {
                val desc=checkNotNull(reader.describeReview(CherryDashboardRead.scope,action))
                return reader.readReviewed(CherryDashboardRead.scope,action,desc,snapshotKey=key)
            }
            val first=read(a)
            assertEquals("ok",first.getString("status"));assertEquals("PROVISIONAL",first.getString("reportState"))
            assertEquals("150",first.getJSONObject("heading").getString("stake"))
            assertEquals(6,first.getInt("rowCount"))
            assertEquals("300",first.getJSONArray("rows").getJSONObject(0).getJSONObject("financial").getString("stake"))
            assertEquals("0",first.getJSONArray("rows").getJSONObject(1).getJSONObject("financial").getString("stake"))
            assertFalse(first.toString().contains("private fixture"))
            val customerDraw=JSONObject(a.toString()).put("view","CUSTOMER_DRAW_REPORT").put("customerId",customers.first().toString())
            val individual=read(customerDraw)
            assertEquals("CUSTOMER_ALL_RECORDED_AGENTS",individual.getString("scopeKind"))
            assertEquals("300",individual.getJSONObject("summary").getString("stake"))
            val aggregate=read(JSONObject(customerDraw.toString()).apply{remove("customerId")})
            assertEquals("RECORDED_AGENT",aggregate.getString("scopeKind"))
            assertEquals("150",aggregate.getJSONObject("summary").getString("stake"))
            val week=JSONObject(customerDraw.toString()).apply{put("view","CUSTOMER_WEEK_REPORT");remove("session")}
            assertEquals(10,read(week).getJSONArray("rows").length())
            assertEquals("300",read(week).getJSONObject("summary").getString("stake"))
            val aggregateWeek=read(JSONObject(week.toString()).apply{remove("customerId")})
            assertEquals("CURRENT_CUSTOMERS_ALL_RECORDED_AGENTS",aggregateWeek.getString("scopeKind"))
            assertEquals("300",aggregateWeek.getJSONObject("summary").getString("stake"))
            assertNull(reader.describeReview(CherryDashboardRead.scope,JSONObject(customerDraw.toString()).put("agentId",other.toString())))
            val pendingCustomer=read(JSONObject(customerDraw.toString()).put("reportMode","AFTER"))
            assertTrue(pendingCustomer.isNull("summary"))
            assertEquals("PENDING",pendingCustomer.getJSONArray("rows").getJSONObject(0).getString("state"))
            val page=JSONObject(a.toString()).put("offset",5).put("snapshot",first.getString("snapshot"))
            assertEquals("ok",read(page).getString("status"))
            assertEquals("unavailable",read(page,"new-turn").getString("status"))
            val after=JSONObject(a.toString()).put("reportMode","AFTER")
            val pending=read(after)
            assertEquals("PENDING",pending.getString("reportState"));assertTrue(pending.isNull("heading"))
            assertEquals(0,pending.getJSONArray("rows").length())
            db.winningNumberDao().upsert(WinningNumberEntity(date=date,session=am,digit="00",createdAt=1,updatedAt=1))
            val confirmed=read(after)
            assertEquals("CONFIRMED",confirmed.getString("reportState"));assertEquals("00",confirmed.getString("winner"))
            assertEquals("12000",confirmed.getJSONObject("heading").getString("payout"))
            assertEquals("24000",confirmed.getJSONArray("rows").getJSONObject(0).getJSONObject("financial").getString("payout"))
            val confirmedWeek=read(JSONObject(week.toString()).put("reportMode","AFTER"))
            assertEquals("24000",confirmedWeek.getJSONObject("summary").getString("payout"))
            val rows=confirmedWeek.getJSONArray("rows")
            assertEquals(1,(0 until rows.length()).count{rows.getJSONObject(it).getString("state")=="CONFIRMED"})
            assertEquals(9,(0 until rows.length()).count{rows.getJSONObject(it).isNull("financial")})
            assertEquals("ok",read(page).getString("status")) // BEFORE deliberately ignores winner
            add(other,customers.last(),100)
            assertEquals("unavailable",read(page).getString("status"))
        } finally {db.close()}
    }

    @Test fun commissionDetailMatchesNativeLedgerAndRejectsStalePage()=runBlocking {
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),LedgerDatabase::class.java)
            .allowMainThreadQueries().build()
        try{
            val c=AppContainer(db);val reader=CherryNativeRead(c)
            val agent=db.agentDao().upsert(AgentEntity(name="Fixture agent",rate=80,createdAt=1,updatedAt=1))
            val other=db.agentDao().upsert(AgentEntity(name="Other",rate=80,createdAt=1,updatedAt=1))
            val customer=db.customerDao().upsert(CustomerEntity(agentId=agent,name="Fixture customer",createdAt=1,updatedAt=1))
            val date=LocalDate.parse("2024-02-01");val am=DrawSession.MORNING
            suspend fun add(d:LocalDate,aid:Long=agent){
                val id=db.betDao().insertEntry(BetEntryEntity(agentId=aid,customerId=customer,drawDate=d,drawSession=am,
                    sourceText="private fixture",commissionAmount=100,commissionRateBasisPoints=1000,payoutRate=80,createdAt=1,updatedAt=1))
                db.betDao().insertLines(listOf(BetLineEntity(betEntryId=id,digit="00",amount=1000)))
            }
            for(i in 0L..4L)add(date.plusDays(i))
            add(date,other)
            suspend fun rebate(d:LocalDate,amount:Long,stake:Long)=db.customerCommissionRebateDao().upsertAll(listOf(
                com.myanmar.ledger2d.core.database.CustomerCommissionRebateEntity(agentId=agent,customerId=customer,drawDate=d,drawSession=am,
                    agentName="Fixture agent",customerName="Fixture customer",stake=stake,earnedCommission=100,rateBasisPoints=100,rebateAmount=amount,updatedAt=1)))
            rebate(date.plusDays(4),10,1000)
            rebate(date.plusDays(5),20,1000) // orphan, conflict
            val a=JSONObject().put("view","COMMISSION_DETAIL").put("agentId",agent.toString()).put("start",date.toString())
                .put("end",date.plusDays(6).toString()).put("session","MORNING")
            suspend fun read(action:JSONObject,key:String="commission-detail-test"):JSONObject{
                val desc=checkNotNull(reader.describeReview(CherryDashboardRead.scope,action))
                return reader.readReviewed(CherryDashboardRead.scope,action,desc,snapshotKey=key)
            }
            val first=read(a)
            assertEquals("ok",first.getString("status"));assertEquals(6,first.getInt("rowCount"))
            assertEquals("500",first.getString("gross"));assertEquals("30",first.getString("rebate"))
            assertEquals(2,first.getInt("confirmed"));assertEquals(1,first.getInt("conflicts"));assertTrue(first.isNull("net"))
            assertTrue(first.getJSONArray("rows").getJSONObject(0).isNull("savedRebate"))
            assertFalse(first.toString().contains("private fixture"))
            val page=JSONObject(a.toString()).put("offset",5).put("snapshot",first.getString("snapshot"))
            val last=read(page);assertEquals("ok",last.getString("status"))
            assertTrue(last.getJSONArray("rows").getJSONObject(0).getBoolean("orphan"))
            assertTrue(last.isNull("nextOffset"))
            val report=CherryAgentReport.read(c,JSONObject().put("agentId",agent.toString()).put("start",a.getString("start"))
                .put("end",a.getString("end")).put("session","MORNING").put("view","COMMISSION"))
            for(field in listOf("gross","rebate","net","confirmed","conflicts","orphans"))assertEquals(report.get(field),first.get(field))
            assertEquals("unavailable",read(page,"new-turn").getString("status"))
            add(date.plusDays(6),other)
            assertEquals("ok",read(page).getString("status"))
            add(date.plusDays(6))
            assertEquals("unavailable",read(page).getString("status"))
        }finally{db.close()}
    }

    @Test fun homeCommissionReadsOriginalCardTotalsWithoutExposingLinesOrChangingLedger()=runBlocking{
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),LedgerDatabase::class.java)
            .allowMainThreadQueries().build()
        try{
            val container=AppContainer(db);val reader=CherryNativeRead(container)
            val agent=db.agentDao().upsert(AgentEntity(name="Fixture Agent",rate=80,createdAt=1,updatedAt=1))
            val customer=db.customerDao().upsert(CustomerEntity(agentId=agent,name="Private fixture customer",createdAt=1,updatedAt=1))
            val date=LocalDate.of(2026,12,15)
            suspend fun add(day:LocalDate,session:DrawSession,commission:Long){
                val entry=db.betDao().insertEntry(BetEntryEntity(agentId=agent,customerId=customer,drawDate=day,drawSession=session,
                    sourceText="private source",commissionAmount=commission,payoutRate=80,createdAt=1,updatedAt=1))
                db.betDao().insertLines(listOf(BetLineEntity(betEntryId=entry,digit="00",amount=1000)))
            }
            add(date.minusDays(1),DrawSession.MORNING,30)
            add(date,DrawSession.MORNING,100)
            add(date,DrawSession.EVENING,80)
            add(date.plusDays(1),DrawSession.MORNING,999)
            val action=JSONObject().put("view","HOME_COMMISSION").put("date",date.toString())
            val scope=CherryDashboardRead.scope
            val description=checkNotNull(reader.describeReview(scope,action))
            val before=container.bets.observeAgentEntries(agent,date,DrawSession.MORNING).first()
            val result=reader.readReviewed(scope,action,description)
            val original=com.myanmar.ledger2d.core.domain.CommissionLedgerCalculator.overview(db.betDao().observeCommissionLedger(date).first(),date)
            val originalNet=com.myanmar.ledger2d.core.domain.NetCommissionLedger.overview(db.customerCommissionRebateDao().observeNetCommissionLedger(date).first(),date)
            assertEquals("ok",result.getString("status"))
            assertEquals("210",result.getJSONObject("gross").getString("throughTotal"))
            assertEquals(original.toDateTotal.toString(),result.getJSONObject("gross").getString("throughTotal"))
            assertEquals(originalNet.toDateTotal.toString(),result.getJSONObject("net").getString("throughTotal"))
            assertEquals(3,result.getInt("unconfirmed"))
            assertFalse(result.toString().contains("Private fixture"))
            assertFalse(result.toString().contains("private source"))
            val changed=JSONObject(action.toString()).put("date",date.plusDays(1).toString())
            assertEquals("unavailable",reader.readReviewed(scope,changed,description).getString("status"))
            db.customerCommissionRebateDao().upsertAll(listOf(com.myanmar.ledger2d.core.database.CustomerCommissionRebateEntity(
                agentId=agent,customerId=customer,drawDate=date,drawSession=DrawSession.MORNING,agentName="Fixture Agent",
                customerName="Private fixture customer",stake=2000,earnedCommission=100,rateBasisPoints=100,rebateAmount=20,updatedAt=1)))
            val conflict=reader.readReviewed(scope,action,description)
            assertEquals("210",conflict.getJSONObject("gross").getString("throughTotal"))
            assertTrue(conflict.getJSONObject("net").isNull("morning"))
            assertTrue(conflict.getJSONObject("net").isNull("throughTotal"))
            assertEquals(1,conflict.getInt("conflicts"))
            assertEquals(before,container.bets.observeAgentEntries(agent,date,DrawSession.MORNING).first())
        }finally{db.close()}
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
            val description=checkNotNull(reader.describeReview("session_summary",action))
            assertTrue(description.contains("Fixture C"))
            assertTrue(description.contains("#$c"))
            assertEquals("1500",reader.readReviewed("session_summary",action,description).getJSONObject("summary").getString("stake"))
            val changed=JSONObject(action.toString()).put("session","EVENING")
            assertEquals("unavailable",reader.readReviewed("session_summary",changed,description).getString("status"))
            val statement=JSONObject().put("agentId",a.toString()).put("customerId",c.toString())
                .put("start",date.toString()).put("end",date.toString()).put("session","MORNING")
            val statementDescription=checkNotNull(reader.describeReview(CherryCustomerStatement.scope,statement))
            assertEquals("ok",reader.readReviewed(CherryCustomerStatement.scope,statement,statementDescription).getString("status"))
            assertEquals("unavailable",reader.readReviewed(CherryCustomerStatement.scope,JSONObject(statement.toString()).put("customerId",d.toString()),statementDescription).getString("status"))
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
            assertNull(reader.readProfileReceipt(agentReview))
            assertEquals(1,c.agents.observeAll().first().size)
            val added=reader.confirmProfileReview(agentReview)
            assertEquals(90L,c.agents.get(added)?.rate)
            // Simulate death after Room commit and before the journal receipt.
            val reopened=CherryProfileJournal(context)
            assertNull(reopened.load()?.savedId)
            assertEquals(added,reader.readProfileReceipt(checkNotNull(reopened.load()).review))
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
            assertTrue(runCatching{reader.readProfileReceipt(ready.copy(snapshot="0".repeat(64)))}.isFailure)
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

    @Test fun calendarAnchorsAreCapturedWithoutLanguagePatternsAndKeepLegacyWireCompatibility() {
        val day=CherryConversation.captureCalendarDay(LocalDate.of(2026,12,19))
        val messages=listOf(CherryMessage("user","အဲဒီဟာ",day),CherryMessage("assistant","ရှင်းပြချက်"),
            CherryMessage("user","မနေ့က",day),CherryMessage("assistant","အဖြေ"),
            CherryMessage("user","အဟောင်း",null),CherryMessage("assistant","အဖြေ"))
        val current="အရင်အတိုင်းပဲ"
        val modern=JSONObject().put("version",24)
        CherryConversation.attachReadDays(modern,messages,day,current)
        val dates=modern.getJSONArray("readDays")
        assertEquals(4,dates.length())
        assertEquals(day,dates.getString(0));assertEquals(day,dates.getString(1))
        assertTrue(dates.isNull(2));assertEquals(day,dates.getString(3))
        val old=JSONObject().put("version",23)
        CherryConversation.attachReadDays(old,messages,day,current)
        val legacy=old.getJSONArray("readDays")
        assertTrue(legacy.isNull(0));assertEquals(day,legacy.getString(1))
        assertTrue(legacy.isNull(2));assertTrue(legacy.isNull(3))
    }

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
