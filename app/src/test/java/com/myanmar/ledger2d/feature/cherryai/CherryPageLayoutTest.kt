package com.myanmar.ledger2d.feature.cherryai

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.myanmar.ledger2d.core.model.DrawSession
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28],manifest=Config.NONE,application=android.app.Application::class,qualifiers="w320dp-h600dp")
class CherryPageLayoutTest {
    @Test fun compactHeaderAndSettingsDoNotTriggerActions(){
        val activity=Robolectric.buildActivity(ComponentActivity::class.java).setup()
        try{
            var calls=0
            var header=0
            var slot=0
            var cue=0
            var dashboard=0
            val launch=CherryOrigin()
            val page=CherryPage(CherryScreen.History,1,2,LocalDate.of(2026,1,1),DrawSession.MORNING)
            activity.get().setContent{
                MaterialTheme{
                    CompositionLocalProvider(LocalCherryOrigin provides launch,
                        LocalCherryAiAction provides {calls++;Unit}){
                        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())){
                            Row{
                                Spacer(Modifier.size(48.dp).onGloballyPositioned{slot=it.size.width})
                                Box(Modifier.onGloballyPositioned{header=it.size.width}){
                                    CherryPageEntry(page)
                                }
                            }
                            Column(Modifier.onGloballyPositioned{cue=it.size.height}){
                                CherryPageCue(page,false,true,{calls++},{calls++})
                            }
                            CherryDatesPanel(CherryDates(),false,false){calls++}
                            Column(Modifier.onGloballyPositioned{dashboard=it.size.height}){
                                CherryUsageDashboard(CherryUsageView())
                            }
                        }
                    }
                }
            }
            shadowOf(Looper.getMainLooper()).idleFor(300,TimeUnit.MILLISECONDS)
            assertTrue(slot>0)
            assertEquals(slot,header)
            assertTrue(cue>0&&dashboard>cue)
            assertFalse(launch.opening)
            assertNull(launch.page)
            assertEquals(0,calls)
        }finally{activity.pause().stop().destroy()}
    }
}
