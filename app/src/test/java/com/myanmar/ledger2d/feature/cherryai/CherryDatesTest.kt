package com.myanmar.ledger2d.feature.cherryai

import java.time.LocalDateTime
import java.time.MonthDay
import org.junit.Assert.*
import org.junit.Test

class CherryDatesTest {
    private val now=LocalDateTime.of(2026,12,29,8,30)
    private fun greeting(day:MonthDay,enabled:Boolean=true)=cherryGreeting(now,
        CherryDates(mapOf(CherryOccasion.Birthday to day),enabled))
    @Test fun burmeseAndWesternDayMonthAgree(){
        assertEquals(MonthDay.of(12,25),cherryDay("၂၅/၁၂"))
        assertEquals(cherryDay("၂၅/၁၂"),cherryDay("25/12"))
        assertNotNull(cherryDay("29/2"))
        for(bad in listOf("","31/4","13/13","၀/၁","1/0","1/2/2026","12.4","1//2"))
            assertNull(cherryDay(bad))
    }
    @Test fun onlyOptedInNearestThreeDaysIncludingYearChange(){
        assertTrue(greeting(MonthDay.of(12,29)).contains("ဒီနေ့"))
        assertTrue(greeting(MonthDay.of(12,30)).contains("မနက်ဖြန်"))
        assertTrue(greeting(MonthDay.of(1,1)).contains("3 ရက်"))
        assertFalse(greeting(MonthDay.of(1,2)).contains("မွေးနေ့"))
        assertFalse(greeting(MonthDay.of(12,29),false).contains("မွေးနေ့"))
    }
    @Test fun leapDayDoesNotMoveToFebruary28(){
        val leap=CherryDates(mapOf(CherryOccasion.Wedding to MonthDay.of(2,29)),true)
        assertFalse(cherryGreeting(LocalDateTime.of(2026,2,28,10,0),leap).contains("နှစ်ပတ်လည်"))
        assertTrue(cherryGreeting(LocalDateTime.of(2028,2,28,10,0),leap).contains("မနက်ဖြန်"))
    }
    @Test fun neutralGreetingVariesByTimeAndNeverAssumesAnIdentity(){
        val greetings=listOf(7,12,17,22).map{cherryGreeting(now.withHour(it),CherryDates())}
        assertEquals(4,greetings.distinct().size)
        assertTrue(greetings.all{"Cherry" in it&&"မေမေ" !in it&&"ဖေဖေ" !in it})
    }
    @Test fun encryptedDatesRoundTripWithSyntheticKey(){
        val key=javax.crypto.KeyGenerator.getInstance("AES").apply{init(128)}.generateKey()
        val days=CherryDates(mapOf(CherryOccasion.Together to MonthDay.of(3,22)),true)
        val data=sealCherryDates(key,days)
        assertEquals(days,openCherryDates(key,data))
        assertTrue(runCatching{openCherryDates(key,data.copyOf(12))}.isFailure)
    }
    @Test fun fixedFormatRoundTripsAndRejectsIncompleteValues(){
        val day=MonthDay.of(1,1)
        val full=CherryDates(CherryOccasion.entries.associateWith{day},true)
        for(value in listOf(CherryDates(),full,full.copy(enabled=false))){
            assertEquals(value,CherryDates.decode(value.encode()))
        }
        assertTrue(runCatching{CherryDates.decode(full.encode().drop(1).toByteArray())}.isFailure)
        assertTrue(runCatching{CherryDates.decode(full.encode().apply{this[0]=0})}.isFailure)
        assertTrue(runCatching{CherryDates.decode(full.encode().apply{this[2]=0})}.isFailure)
    }
}
