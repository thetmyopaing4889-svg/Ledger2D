package com.myanmar.ledger2d.feature.cherryai

import android.app.Application
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Measure Compose nodes with the real field and send button, not just the
// inset arithmetic. Feed simulated window changes independently of focus.
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[33], application=Application::class, qualifiers="w400dp-h800dp")
class CherryComposerLayoutTest {
    @get:Rule val compose = createComposeRule()

    @Test fun panningAfterKeyboardOpenKeepsBothHeaderAndComposerInView() {
        val ime=mutableIntStateOf(0)
        val pan=mutableIntStateOf(0)
        val draft=mutableStateOf("")
        var header=-1
        var bottom=-1
        var full=0
        var gap=0
        compose.setContent {
            val density=LocalDensity.current
            full=with(density){560.dp.roundToPx()}
            gap=with(density){10.dp.roundToPx()}
            Scaffold(
                modifier=Modifier.size(340.dp,560.dp).cherryWindowLayout(
                    WindowInsets(bottom=ime.intValue),WindowInsets(0,0,0,0),
                    { _,_,_ -> full },{ -pan.intValue }
                ),
                contentWindowInsets=WindowInsets(0,0,0,0),
                topBar={ Box(Modifier.fillMaxWidth().height(56.dp).onGloballyPositioned {
                    header=it.boundsInRoot().top.toInt()
                }) }
            ){ padding ->
                Column(Modifier.fillMaxSize().padding(padding)){
                    Spacer(Modifier.weight(1f))
                    Row(Modifier.fillMaxWidth().padding(bottom=10.dp).onGloballyPositioned {
                        bottom=it.boundsInRoot().bottom.toInt()
                    }){
                        CherryComposerField(draft.value,true){draft.value=it}
                        Spacer(Modifier.width(8.dp))
                        CherrySend(false,true){}
                    }
                }
            }
        }
        compose.waitForIdle()
        assertTrue(full>0)
        val keyboard=full/3
        fun verify(inset:Int,shift:Int,text:String){
            compose.runOnIdle { ime.intValue=inset;pan.intValue=shift;draft.value=text }
            compose.runOnIdle {
                assertEquals(0,header-shift)
                assertEquals(full-inset-gap,bottom-shift)
            }
        }
        verify(0,0,"")
        verify(keyboard,0,"")
        verify(keyboard,keyboard-gap*2,"")
        verify(keyboard,keyboard-gap*2,"ဒိုင်ဘယ်နှယောက်၊\nထိုးသားဘယ်နှယောက်ရှိလဲ။")
        verify(keyboard,keyboard/2,"Quick Entry")
        verify(0,0,"")
    }
}
