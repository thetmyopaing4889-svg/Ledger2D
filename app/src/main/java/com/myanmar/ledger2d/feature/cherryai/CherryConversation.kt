package com.myanmar.ledger2d.feature.cherryai

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

// A long last item can be visible while its bottom is several screens away.
internal fun cherryTailGap(last:Int, total:Int, bottom:Int, end:Int):Int? =
    if(total<=0 || last!=total-1)null else (bottom-end).coerceAtLeast(0)

private fun LazyListState.tailGap(): Int? {
    val info=layoutInfo
    val last=info.visibleItemsInfo.lastOrNull() ?: return null
    return cherryTailGap(last.index,info.totalItemsCount,last.offset+last.size+info.afterContentPadding,info.viewportEndOffset)
}

private suspend fun LazyListState.readLatest() {
    val last=layoutInfo.totalItemsCount-1
    if(last<0)return
    if(tailGap()==null)scrollToItem(last)
    tailGap()?.takeIf{it>0}?.let { scrollBy(it.toFloat()) }
}

@Composable internal fun BoxScope.CherryTail(list:LazyListState,conversation:String?,sending:Boolean){
    val scope=rememberCoroutineScope()
    var follow by remember(list,conversation){mutableStateOf(true)}
    LaunchedEffect(list,conversation){
        list.interactionSource.interactions.collect { if(it is DragInteraction.Start) follow=false }
    }
    LaunchedEffect(list,conversation,sending){
        if(sending)follow=true
        snapshotFlow {
            val info=list.layoutInfo
            Triple(info.totalItemsCount,info.visibleItemsInfo.lastOrNull()?.size,info.viewportEndOffset)
        }.collectLatest {
            if(follow&&!list.isScrollInProgress)list.readLatest()
        }
    }
    LaunchedEffect(list,conversation){
        snapshotFlow { !list.isScrollInProgress&&!list.canScrollForward }.collect { if(it)follow=true }
    }
    val show by remember(list){derivedStateOf { list.canScrollForward&&list.layoutInfo.viewportSize.height>0 }}
    if(show&&!follow){
        FilledTonalIconButton(onClick={scope.launch{list.readLatest();follow=true}},
            modifier=Modifier.align(Alignment.BottomCenter).padding(bottom=8.dp).size(48.dp)){
            Icon(Icons.Outlined.ArrowDownward,"နောက်ဆုံးစာကို ကြည့်ရန်")
        }
    }
}

@Composable internal fun CherryWelcome(welcome:String,onPrompt:(String)->Unit){
    val tint=MaterialTheme.colorScheme.primary
    Column(Modifier.fillMaxWidth().padding(vertical=10.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
        Text(welcome,Modifier.semantics{heading()},style=MaterialTheme.typography.titleLarge.copy(lineHeight=36.sp),
            fontWeight=FontWeight.SemiBold)
        Text("ဒီလို မေးကြည့်နိုင်ပါတယ်",style=MaterialTheme.typography.labelLarge,color=tint)
        for(question in listOf("ဒိုင်နဲ့ ထိုးသား ဘယ်နှယောက်ရှိလဲ။","Quick Entry ကို ဘယ်လိုသုံးရမလဲ။")){
            Surface(onClick={onPrompt(question)},shape=RoundedCornerShape(19.dp),color=Color.Transparent){
                Row(Modifier.fillMaxWidth().cherryGlass(19).heightIn(min=54.dp).padding(horizontal=16.dp,vertical=12.dp),
                    verticalAlignment=Alignment.CenterVertically){
                    Text(question,Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium.copy(lineHeight=25.sp))
                    Spacer(Modifier.width(12.dp))
                    Icon(Icons.Outlined.ArrowDownward,null,Modifier.size(18.dp),tint=tint)
                }
            }
        }
    }
}

@Composable internal fun Modifier.cherryQuestionSurface():Modifier {
    val dark=MaterialTheme.colorScheme.background.luminance()<.4f
    val colors=if(dark)listOf(Color(0xff742041),Color(0xff522039)) else listOf(Color(0xffffe0e9),Color(0xffffeef2))
    val shape=RoundedCornerShape(23.dp,23.dp,7.dp,23.dp)
    return clip(shape).background(Brush.linearGradient(colors))
        .border(1.dp,MaterialTheme.colorScheme.primary.copy(alpha=.17f),shape)
}

@Composable internal fun CherryAnswerLabel(streaming:Boolean){
    val colors=MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
        Box(Modifier.size(8.dp).background(Brush.verticalGradient(listOf(Color(0xffff94ad),Color(0xffda245c))),CircleShape))
        Text("Cherry AI",Modifier.semantics{heading()},style=MaterialTheme.typography.labelLarge,
            color=colors.primary,fontWeight=FontWeight.Bold)
        if(streaming)Text("ဖြေနေပါတယ်…",style=MaterialTheme.typography.labelMedium,color=colors.onSurfaceVariant)
    }
}
