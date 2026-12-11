@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.myanmar.ledger2d.feature.main

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myanmar.ledger2d.core.design.AppColors
import com.myanmar.ledger2d.core.design.LocalLanguage
import com.myanmar.ledger2d.core.repository.DirectDraftState
import com.myanmar.ledger2d.core.repository.DirectEntryDraft

/** Presentation only. Blank drafts remain neutral; no validation or save policy changes. */
internal fun directTabState(body:String,state:DirectDraftState?):DirectDraftState =
    if(body.isBlank()) DirectDraftState.UNCHECKED else state?:DirectDraftState.UNCHECKED

internal fun directTabCounts(drafts:List<DirectEntryDraft>,states:Map<String,DirectDraftState>):Map<DirectDraftState,Int> =
    drafts.groupingBy{directTabState(it.body,states[it.id])}.eachCount()

private data class TabPalette(val shine:Color,val mid:Color,val deep:Color)
private fun palette(state:DirectDraftState)=when(state){
    DirectDraftState.VALID -> TabPalette(Color(0xFF51B984),Color(0xFF248653),Color(0xFF12603A))
    DirectDraftState.CLOSED,DirectDraftState.INVALID -> TabPalette(Color(0xFFF16C7C),Color(0xFFD0394F),Color(0xFF9D1834))
    DirectDraftState.OVER_LIMIT -> TabPalette(Color(0xFFF2B858),Color(0xFFCA8319),Color(0xFF955707))
    DirectDraftState.UNCHECKED -> TabPalette(Color(0xFFB2AAB5),Color(0xFF928796),Color(0xFF756C7B))
}
@Composable private fun tabDescription(state:DirectDraftState):String{
    val l=LocalLanguage.current
    return when(state){
        DirectDraftState.VALID->l.text("အဆင်ပြေ","Valid")
        DirectDraftState.CLOSED->l.text("ပိတ်ဂဏန်း","Closed number")
        DirectDraftState.INVALID->l.text("စာရင်းအမှား","Invalid entry")
        DirectDraftState.OVER_LIMIT->l.text("Limit ကျော်","Over limit")
        DirectDraftState.UNCHECKED->l.text("မစစ်ရသေး","Unchecked")
    }
}

/** Original UTF-16 offsets, including CRLF; the text itself never changes. */
internal fun directErrorRanges(body:String,lines:Set<Int>):List<IntRange>{
    val ranges=mutableListOf<IntRange>()
    var start=0
    var line=1
    Regex("\r\n|\r|\n").findAll(body).forEach{breakAt->
        if(line in lines&&start<breakAt.range.first)ranges+=start until breakAt.range.first
        start=breakAt.range.last+1
        line++
    }
    if(line in lines&&start<body.length)ranges+=start until body.length
    return ranges
}

/** Compact, fixed-height navigator; horizontal fling never changes the selected draft.
 * Uses stable draft keys and the existing caller's persisted selection.
 */
@Composable
internal fun DirectPremiumInputBox(
    drafts:List<DirectEntryDraft>,activeId:String,states:Map<String,DirectDraftState>,
    errorLines:Map<String,Set<Int>>,
    editable:Boolean,importEnabled:Boolean,resuming:Boolean,onImport:(String?)->Unit,
    onSelect:(String)->Unit,onAdd:()->Unit,onDelete:()->Unit,onClear:()->Unit,onEdit:(String)->Unit,
){
    val language=LocalLanguage.current
    val view=LocalView.current
    val activeIndex=drafts.indexOfFirst{it.id==activeId}.coerceAtLeast(0)
    val active=drafts[activeIndex]
    val listState=rememberLazyListState()
    var showAll by remember{mutableStateOf(false)}
    val counts=remember(drafts,states){directTabCounts(drafts,states)}
    val errors=(counts[DirectDraftState.CLOSED]?:0)+(counts[DirectDraftState.INVALID]?:0)
    val over=counts[DirectDraftState.OVER_LIMIT]?:0
    // Only explicit selection/add/import changes the selected record. Preserve free scrolling.
    LaunchedEffect(activeId,drafts.size){
        val layout=listState.layoutInfo
        val visible=layout.visibleItemsInfo.firstOrNull{it.key==activeId}
        if(visible==null || visible.offset<layout.viewportStartOffset ||
            visible.offset+visible.size>=layout.viewportEndOffset-16){
            listState.animateScrollToItem((activeIndex-2).coerceAtLeast(0))
        }
    }
    fun choose(id:String){
        if(editable&&id!=activeId){
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            onSelect(id)
        }
    }
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(3.dp)){
        Row(Modifier.fillMaxWidth().heightIn(min=52.dp),verticalAlignment=Alignment.CenterVertically){
            Text("Input Box",Modifier.weight(1f),fontWeight=FontWeight.Bold,
                style=MaterialTheme.typography.titleMedium,color=AppColors.PrimaryDeep)
            if(drafts.size>1||drafts.any{it.body.isNotBlank()}){
                Cherry3DCompactSecondaryButton(onClick=onClear,enabled=editable,contentPadding=PaddingValues(horizontal=6.dp,vertical=0.dp)){
                    Icon(Icons.Default.DeleteOutline,contentDescription=null,modifier=Modifier.size(15.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("All Clear",fontSize=11.sp,maxLines=1)
                }
            }
            CherryImportAction(importEnabled,resuming,onImport)
        }
        val cardShape=RoundedCornerShape(17.dp)
        Column(Modifier.fillMaxWidth()
            .shadow(3.dp,cardShape,ambientColor=Color(0x267C163D),spotColor=Color(0x407C163D))
            .clip(cardShape)
            .background(Brush.verticalGradient(listOf(Color.White,Color(0xFFFFF6FA))))
            .border(1.dp,Color.White,cardShape).padding(horizontal=7.dp,vertical=4.dp)){
            Row(Modifier.fillMaxWidth().height(44.dp),verticalAlignment=Alignment.CenterVertically,
                horizontalArrangement=Arrangement.spacedBy(3.dp)){
                BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()){
                // The trailing inset lets the last tab move into view even when all tabs initially fit.
                LazyRow(Modifier.fillMaxSize(),state=listState,
                    contentPadding=PaddingValues(start=2.dp,end=if(drafts.size>1)(maxWidth-36.dp).coerceAtLeast(2.dp) else 2.dp),
                    horizontalArrangement=Arrangement.spacedBy(2.dp),
                    verticalAlignment=Alignment.CenterVertically){
                    itemsIndexed(drafts,key={_,d->d.id}){i,d->
                        val state=directTabState(d.body,states[d.id])
                        GlassNumberTab(i+1,state,d.id==activeId,editable){choose(d.id)}
                    }
                }
                }
                val countDescription=language.text(
                    "စာစောင် ${activeIndex+1} / ${drafts.size}၊ အမှား $errors၊ Limit ကျော် $over။ အားလုံးကြည့်ရန်",
                    "Entry ${activeIndex+1} of ${drafts.size}, $errors errors, $over over limit. Show all entries")
                Column(Modifier.height(40.dp).widthIn(min=64.dp)
                    .clip(RoundedCornerShape(10.dp)).clickable(role=Role.Button){showAll=true}
                    .semantics{contentDescription=countDescription}.padding(horizontal=3.dp),
                    verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
                    Text(language.text("စာစောင် ","Entry ")+"${activeIndex+1}/${drafts.size}",fontSize=10.sp,fontWeight=FontWeight.Bold,color=AppColors.PrimaryDeep,maxLines=1)
                    if(errors>0||over>0)Row(horizontalArrangement=Arrangement.spacedBy(3.dp),verticalAlignment=Alignment.CenterVertically){
                        if(errors>0)Text(language.text("မှား ","Error ")+errors,fontSize=9.sp,color=palette(DirectDraftState.INVALID).deep,maxLines=1)
                        if(over>0)Text("Limit "+over,fontSize=9.sp,color=palette(DirectDraftState.OVER_LIMIT).deep,maxLines=1)
                    }
                }
                Box(Modifier.size(38.dp).clip(CircleShape)
                    .clickable(enabled=editable&&drafts.size<200,role=Role.Button){
                        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);onAdd()
                    }.semantics{contentDescription=language.text("စာစောင် ထပ်ထည့်ရန်","Add entry")},
                    contentAlignment=Alignment.Center){
                    Box(Modifier.size(25.dp).clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(Color.White,Color(0xFFF1C9D8))))
                        .border(1.dp,Color.White,CircleShape),contentAlignment=Alignment.Center){
                        Icon(Icons.Default.Add,contentDescription=null,
                            tint=AppColors.PrimaryDeep.copy(alpha=if(editable&&drafts.size<200)1f else .45f),modifier=Modifier.size(17.dp))
                    }
                }
            }
            HorizontalDivider(color=Color(0xFFF0DCE4))
            key(active.id){
                Row(Modifier.fillMaxWidth().padding(start=5.dp,top=3.dp,bottom=3.dp),
                    verticalAlignment=Alignment.Top){
                    BasicTextField(value=active.body,onValueChange=onEdit,enabled=editable,
                        modifier=Modifier.weight(1f).padding(vertical=5.dp),
                        textStyle=MaterialTheme.typography.bodyMedium.copy(color=Color(0xFF30252B)),
                        cursorBrush=SolidColor(AppColors.PrimaryDeep),minLines=3,maxLines=4,
                        visualTransformation=remember(errorLines[active.id]){
                            val marked=errorLines[active.id].orEmpty()
                            VisualTransformation { original ->
                                val highlighted=buildAnnotatedString {
                                    append(original)
                                    directErrorRanges(original.text,marked).forEach{range->
                                        addStyle(SpanStyle(color=Color(0xFFB42335),background=Color(0x22DC3545)),
                                            range.first,range.last+1)
                                    }
                                }
                                TransformedText(highlighted,OffsetMapping.Identity)
                            }
                        },
                        decorationBox={inner->
                            Box{
                                if(active.body.isEmpty())Text(language.translate("စာရင်းထည့်ရန်"),
                                    style=MaterialTheme.typography.bodyMedium,color=Color(0xFF9A7B88))
                                inner()
                            }
                        })
                    if(drafts.size>1||active.body.isNotBlank()){
                        Cherry3DIconButton(onClick=onDelete,enabled=editable,modifier=Modifier.size(36.dp)){
                            Icon(Icons.Default.DeleteOutline,contentDescription=language.text("စာစောင် ဖယ်ရှားရန်","Remove entry"),
                                tint=AppColors.PrimaryDeep.copy(alpha=if(editable)1f else .4f),modifier=Modifier.size(19.dp))
                        }
                    }
                }
            }
        }
    }
    if(showAll){
        AlertDialog(onDismissRequest={showAll=false},
            title={Text(language.text("စာစောင်အားလုံး","All entries")+" (${drafts.size})")},
            text={
                Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                    FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                        DirectDraftState.entries.forEach{state->
                            Row(horizontalArrangement=Arrangement.spacedBy(4.dp),verticalAlignment=Alignment.CenterVertically){
                                StatusCount(counts[state]?:0,state)
                                Text(tabDescription(state),style=MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    LazyVerticalGrid(columns=GridCells.Adaptive(42.dp),modifier=Modifier.fillMaxWidth().height(240.dp),
                        horizontalArrangement=Arrangement.spacedBy(5.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                        itemsIndexed(drafts,key={_,d->d.id}){i,d->
                            val state=directTabState(d.body,states[d.id])
                            GlassNumberTab(i+1,state,d.id==activeId,editable,grid=true){
                                choose(d.id);showAll=false
                            }
                        }
                    }
                }
            },confirmButton={Cherry3DCompactPrimaryButton(onClick={showAll=false}){Text(language.text("ပိတ်မည်","Close"))}})
    }
}

@Composable private fun StatusCount(n:Int,state:DirectDraftState){
    val p=palette(state)
    Box(Modifier.clip(RoundedCornerShape(4.dp)).background(p.deep).padding(horizontal=3.dp,vertical=1.dp),
        contentAlignment=Alignment.Center){
        Text(n.toString(),fontSize=9.sp,lineHeight=11.sp,color=Color.White,fontWeight=FontWeight.Bold,maxLines=1)
    }
}

@Composable private fun GlassNumberTab(number:Int,state:DirectDraftState,selected:Boolean,enabled:Boolean,
    grid:Boolean=false,onClick:()->Unit){
    val p=palette(state)
    val description=tabDescription(state)
    val language=LocalLanguage.current
    val wide=number>=100
    val width by animateDpAsState(
        targetValue=if(grid) (if(wide)40.dp else 34.dp) else if(selected) (if(wide)39.dp else 34.dp) else (if(wide)29.dp else 22.dp),
        animationSpec=spring(dampingRatio=.78f,stiffness=500f),label="draftWidth")
    val height by animateDpAsState(targetValue=if(selected)32.dp else if(grid)28.dp else 22.dp,
        animationSpec=spring(dampingRatio=.78f,stiffness=500f),label="draftHeight")
    val font by animateFloatAsState(targetValue=if(selected)16f else 11f,
        animationSpec=spring(dampingRatio=.85f,stiffness=550f),label="draftText")
    val interaction=remember{MutableInteractionSource()}
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if(pressed).90f else 1f,spring(dampingRatio=.68f,stiffness=600f),label="draftPress")
    val shape=RoundedCornerShape(if(selected)10.dp else 6.dp)
    Box(Modifier.widthIn(min=if(grid)42.dp else 28.dp).height(42.dp)
        .selectable(selected=selected,enabled=enabled,role=Role.Tab,interactionSource=interaction,indication=null,onClick=onClick)
        .semantics{contentDescription=language.text("စာစောင် $number","Entry $number");stateDescription=description},
        contentAlignment=Alignment.Center){
        Box(Modifier.width(width).height(height).graphicsLayer{scaleX=press;scaleY=press}
            .shadow(if(selected)3.dp else 1.dp,shape)
            .clip(shape).background(Brush.verticalGradient(listOf(p.shine,p.mid,p.deep)))
            .border(if(selected)1.5.dp else .6.dp,Color.White.copy(alpha=if(selected).96f else .55f),shape),
            contentAlignment=Alignment.Center){
            Box(Modifier.align(Alignment.TopCenter).padding(horizontal=3.dp,vertical=2.dp)
                .fillMaxWidth().height(if(selected)9.dp else 6.dp).clip(RoundedCornerShape(5.dp))
                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha=.36f),Color.Transparent))))
            Text(number.toString(),color=Color.White,fontSize=font.sp,lineHeight=(font+2).sp,
                fontWeight=FontWeight.Bold,maxLines=1,textAlign=TextAlign.Center)
        }
        if(selected)Box(Modifier.align(Alignment.BottomCenter).padding(bottom=1.dp).width(12.dp).height(2.dp)
            .clip(CircleShape).background(AppColors.PrimaryDeep))
    }
}

/** Signature silhouette rather than another rectangular button. Gesture animation is
 * finite and only reacts to user input. Existing import action is passed through.
 */
@Composable internal fun CherrySignatureImport(enabled:Boolean,resuming:Boolean,red:Boolean,checking:Boolean,ring:Float,status:String,recoveryAction:Boolean=false,onClick:()->Unit){
    val view=LocalView.current
    val language=LocalLanguage.current
    val interaction=remember{MutableInteractionSource()}
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if(pressed).86f else 1f,
        spring(dampingRatio=.60f,stiffness=520f),label="cherryImportPress")
    val label=when{
        resuming->language.text("Import ဆက်လုပ်ရန်","Resume import")
        recoveryAction->language.text("စာဖမ်းခွင့် ပြန်ဖွင့်ပြီး Import","Re-enable capture permission and import")
        else->"Import"
    }
    Column(Modifier.widthIn(min=62.dp).heightIn(min=52.dp)
        .clickable(enabled=enabled&&!checking,interactionSource=interaction,indication=null,role=Role.Button){
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);onClick()
        }.semantics{contentDescription=label;stateDescription=status}
        .graphicsLayer{alpha=if(enabled)1f else .46f;scaleX=scale;scaleY=scale},
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
        Canvas(Modifier.size(width=62.dp,height=39.dp)){
            val u=minOf(size.width/76f,size.height/48f)
            val ox=(size.width-76*u)/2f
            val oy=(size.height-48*u)/2f
            fun pt(x:Float,y:Float)=Offset(ox+x*u,oy+y*u)
            // Soft silhouette shadow and curved stems, no surrounding rectangle.
            drawOval(Color(0x26800C36),topLeft=pt(9f,38f),size=Size(56*u,8*u))
            val stem=Path().apply{
                moveTo(pt(22f,23f).x,pt(22f,23f).y)
                cubicTo(pt(23f,12f).x,pt(23f,12f).y,pt(31f,6f).x,pt(31f,6f).y,pt(40f,3f).x,pt(40f,3f).y)
                moveTo(pt(49f,25f).x,pt(49f,25f).y)
                cubicTo(pt(48f,13f).x,pt(48f,13f).y,pt(44f,7f).x,pt(44f,7f).y,pt(40f,3f).x,pt(40f,3f).y)
            }
            drawPath(stem,Color(0xFF4D7138),style=Stroke(width=3*u,cap=StrokeCap.Round))
            val leaf=Path().apply{
                moveTo(pt(40f,5f).x,pt(40f,5f).y)
                cubicTo(pt(50f,-1f).x,pt(50f,-1f).y,pt(59f,1f).x,pt(59f,1f).y,pt(66f,5f).x,pt(66f,5f).y)
                cubicTo(pt(55f,15f).x,pt(55f,15f).y,pt(46f,12f).x,pt(46f,12f).y,pt(40f,5f).x,pt(40f,5f).y)
                close()
            }
            drawPath(leaf,Brush.linearGradient(listOf(Color(0xFFA3C97E),Color(0xFF47763A)),start=pt(44f,2f),end=pt(61f,13f)))
            fun fruit(x:Float,y:Float,r:Float){
                drawCircle(Brush.radialGradient(if(red)listOf(Color(0xFFFFA8BE),Color(0xFFE33A64),Color(0xFFB00E43),Color(0xFF77092F))
                    else listOf(Color.White,Color(0xFFFFF8FC),Color(0xFFE1D4DE),Color(0xFFBCA9B6)),
                    center=pt(x-r*.30f,y-r*.42f),radius=r*1.55f*u),radius=r*u,center=pt(x,y))
                drawOval(Color.White.copy(alpha=.68f),topLeft=pt(x-r*.53f,y-r*.66f),size=Size(r*.53f*u,r*.19f*u))
            }
            fruit(22f,29f,14f);fruit(48f,31f,17f)
            val ink=if(red)Color.White else Color(0xFF876677)
            drawLine(ink,pt(48f,22f),pt(48f,33f),2*u,StrokeCap.Round)
            drawLine(ink,pt(42f,28f),pt(48f,34f),2*u,StrokeCap.Round)
            drawLine(ink,pt(48f,34f),pt(54f,28f),2*u,StrokeCap.Round)
            val tray=Path().apply{
                moveTo(pt(40f,35f).x,pt(40f,35f).y);lineTo(pt(40f,40f).x,pt(40f,40f).y)
                lineTo(pt(56f,40f).x,pt(56f,40f).y);lineTo(pt(56f,35f).x,pt(56f,35f).y)
            }
            drawPath(tray,ink,style=Stroke(width=1.8f*u,cap=StrokeCap.Round))
            if(ring>=0f){
                val top=pt(2f,1f)
                val bounds=Size(72*u,45*u)
                val alpha=if(ring<.12f)ring/.12f else if(ring>.8f)(1f-ring)/.2f else 1f
                drawArc(Color(0xFF32FF91).copy(alpha=.27f*alpha),-90f+360f*ring,85f,false,topLeft=top,size=bounds,style=Stroke(5*u,cap=StrokeCap.Round))
                drawArc(Color(0xFF00BD58).copy(alpha=alpha),-90f+360f*ring,85f,false,topLeft=top,size=bounds,style=Stroke(2*u,cap=StrokeCap.Round))
            }else if(checking){
                drawArc(Color(0xFF9D7C91),-90f,82f,false,topLeft=pt(2f,1f),size=Size(72*u,45*u),style=Stroke(1.5f*u,cap=StrokeCap.Round))
            }
        }
        Text(when{
            resuming->"Import ↻"
            recoveryAction->language.text("Import ပြန်ဖွင့်ရန်","Re-enable Import")
            else->"Import"
        },color=AppColors.PrimaryDeep,fontSize=10.sp,
            lineHeight=12.sp,fontWeight=FontWeight.Bold,maxLines=1)
    }
}
