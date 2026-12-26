package com.myanmar.ledger2d.feature.cherryai

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[26,33],manifest=Config.NONE,application=android.app.Application::class,qualifiers="w360dp-h740dp")
class CherryLivingUiTest {
    @Test fun reducedMotionUsesSameConversationWithSmallerFocusHeader(){
        val controller=Robolectric.buildActivity(ComponentActivity::class.java).setup()
        try {
            val focus=mutableStateOf(false)
            var reportHeight=0
            var inputHeight=0
            var statusHeight=0
            val report=CherryReportCard("ဒိုင် #1",listOf("ထိုးငွေ" to "0 ကျပ်"),listOf("ရရန်" to "—"))
            var appliedFocus:Boolean?=null
            var height=0
            var leaves=0
            var exit:(()->Unit)?=null
            val reduced=mutableStateOf(true)
            val looper=shadowOf(Looper.getMainLooper())
            // Deliver changed state to Compose explicitly, then verify that the requested
            // mode has committed before reading measured bounds from the same conversation.
            fun settle(expected:Boolean){
                Snapshot.sendApplyNotifications()
                // The asynchronously decoded art can invalidate the tree during the
                // same frame. Give the host an explicit traversal after recomposition.
                looper.idleFor(125,TimeUnit.MILLISECONDS)
                controller.get().window.decorView.requestLayout()
                Snapshot.sendApplyNotifications()
                looper.idleFor(125,TimeUnit.MILLISECONDS)
                assertEquals(expected,appliedFocus)
            }
            controller.get().setContent{
                val requested=focus.value
                MaterialTheme(colorScheme=if(requested)darkColorScheme() else lightColorScheme()){
                    CherryStage(reduced=reduced.value,canBack=true,back={leaves++}){avatar,leave->
                        SideEffect{exit=leave}
                        Column{
                            // Measure the same header at layout time, independent of window-position dispatch.
                            Column(Modifier.fillMaxWidth().onSizeChanged{height=it.height}){
                                CherryHeader(requested,true,CherryActivity.Streaming,true,avatar,
                                    menu={},toggle={focus.value=!focus.value},back=leave)
                                SideEffect{appliedFocus=requested}
                            }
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
                            CherryAnswer("## စာရင်း\n**မနက်ပွဲ**\n| ဂဏန်း | ငွေ |\n| --- | --- |\n| 00 | 100 |",true)
                        }
                    }
                }
            }
            settle(false)
            assertTrue("Status $statusHeight, report $reportHeight, input $inputHeight",
                statusHeight>0&&reportHeight>statusHeight&&inputHeight>0)
            val full=height
            assertTrue(full>0)
            focus.value=true
            settle(true)
            assertTrue("Companion $full px, Focus $height px",height in 1 until full)
            focus.value=false
            settle(false)
            assertEquals(full,height)
            assertEquals(0,leaves)
            // Keep the outgoing composition alive while lifecycle and motion change.
            if(android.os.Build.VERSION.SDK_INT>=33){
                controller.get().onBackPressedDispatcher.onBackPressed()
            }else checkNotNull(exit).invoke()
            checkNotNull(exit).invoke()
            settle(false)
            assertEquals(1,leaves)
            reduced.value=false
            settle(false)
            controller.pause()
            looper.idleFor(100,TimeUnit.MILLISECONDS)
            controller.resume()
            settle(false)
            assertEquals(1,leaves)
        } finally {controller.pause().stop().destroy()}
    }
}
