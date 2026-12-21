package com.myanmar.ledger2d.feature.cherryai

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[33],manifest=Config.NONE,application=android.app.Application::class,qualifiers="w360dp-h740dp")
class CherryLivingUiTest {
    @Test @Config(sdk=[26,33])
    fun staticGlassStatusReportAndComposerFitNarrowChat(){
        val controller=Robolectric.buildActivity(ComponentActivity::class.java).setup()
        try {
            var reportHeight=0
            var inputHeight=0
            var statusHeight=0
            val report=CherryReportCard("ဒိုင် #1",listOf("ထိုးငွေ" to "0 ကျပ်"),listOf("ရရန်" to "—"))
            controller.get().setContent{
                MaterialTheme(colorScheme=darkColorScheme()){
                    Column(Modifier.fillMaxWidth()){
                        Column(Modifier.onGloballyPositioned{statusHeight=it.size.height}){
                            CherryLiveStatus("စာရင်း စစ်နေပါတယ်…",true)
                        }
                        Column(Modifier.onGloballyPositioned{reportHeight=it.size.height}){
                            CherryInlineReport(report)
                        }
                        androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().onGloballyPositioned{inputHeight=it.size.height}){
                            CherryComposerField("မနက်ပွဲ",false){}
                            CherrySend(true,true){}
                        }
                    }
                }
            }
            shadowOf(Looper.getMainLooper()).idleFor(250,TimeUnit.MILLISECONDS)
            assertTrue("Status $statusHeight, report $reportHeight, input $inputHeight",
                statusHeight>0&&reportHeight>statusHeight&&inputHeight>0)
        } finally {controller.pause().stop().destroy()}
    }

    @Test fun reducedMotionUsesSameConversationWithSmallerFocusHeader(){
        val controller=Robolectric.buildActivity(ComponentActivity::class.java).setup()
        try {
            val focus=mutableStateOf(false)
            var height=0
            var leaves=0
            val looper=shadowOf(Looper.getMainLooper())
            controller.get().setContent{
                MaterialTheme(colorScheme=if(focus.value)darkColorScheme() else lightColorScheme()){
                    CherryStage(reduced=true,canBack=true,back={leaves++}){avatar,leave->
                        Column{
                            Column(Modifier.fillMaxWidth().onGloballyPositioned{height=it.size.height}){
                                CherryHeader(focus.value,true,CherryActivity.Streaming,true,avatar,
                                    menu={},toggle={focus.value=!focus.value},back=leave)
                            }
                            CherryAnswer("## စာရင်း\n**မနက်ပွဲ**\n| ဂဏန်း | ငွေ |\n| --- | --- |\n| 00 | 100 |",true)
                        }
                    }
                }
            }
            looper.idleFor(250,TimeUnit.MILLISECONDS)
            val full=height
            assertTrue(full>0)
            focus.value=true
            looper.idleFor(250,TimeUnit.MILLISECONDS)
            assertTrue("Companion $full px, Focus $height px",height in 1 until full)
            focus.value=false
            looper.idleFor(250,TimeUnit.MILLISECONDS)
            assertEquals(full,height)
            assertEquals(0,leaves)
        } finally {controller.pause().stop().destroy()}
    }
}
