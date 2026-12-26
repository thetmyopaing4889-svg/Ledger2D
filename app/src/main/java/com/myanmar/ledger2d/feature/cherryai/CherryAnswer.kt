package com.myanmar.ledger2d.feature.cherryai

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Render only static text. Unclosed fences and incomplete table rows stay readable
// during streaming. There is no WebView, URL handler, HTML or remote image loader.
internal data class CherryBlock(
    val text:String, val level:Int=0, val code:Boolean=false,
    val table:List<List<String>> = emptyList()
)
private fun cells(line:String):List<String>? {
    val s=line.trim()
    if('|' !in s || s.count{it=='|'}>9)return null
    return s.removePrefix("|").removeSuffix("|").split('|').map{it.trim()}.takeIf{it.size in 2..8}
}
private val separator=Regex(":?-{3,}:?")
private val heading=Regex("^(#{1,6}) +(.+)$")
internal fun cherryBlocks(raw:String):List<CherryBlock> {
    val lines=raw.lines()
    // Bound the number of UI nodes for an unusually long or fragmented answer.
    if(lines.size>300||raw.length>32000)return listOf(CherryBlock(raw))
    val out=mutableListOf<CherryBlock>()
    var i=0
    while(i<lines.size){
        val line=lines[i++]
        val s=line.trimStart()
        if(s.isBlank())continue
        if(s.startsWith("```")){
            val start=i
            while(i<lines.size&&!lines[i].trimStart().startsWith("```"))i++
            out.add(CherryBlock(lines.subList(start,i).joinToString("\n"),code=true))
            if(i<lines.size)i++
            continue
        }
        val header=cells(line)
        val rule=lines.getOrNull(i)?.let(::cells)
        if(header!=null&&rule!=null&&rule.size==header.size&&rule.all(separator::matches)){
            val rows=mutableListOf(header)
            i++
            while(i<lines.size){
                val row=cells(lines[i])?:break
                if(row.size!=header.size)break
                rows.add(row)
                i++
            }
            out.add(CherryBlock("",table=rows))
            continue
        }
        val title=heading.matchEntire(s)
        out.add(when{
            title!=null->CherryBlock(title.groupValues[2],level=title.groupValues[1].length)
            s.startsWith("- ")||s.startsWith("* ")->CherryBlock("• "+s.drop(2))
            else->CherryBlock(line)
        })
    }
    return out
}

internal fun cherryInline(text:String):AnnotatedString=buildAnnotatedString {
    var start=0
    while(start<text.length){
        val mark=text.indexOf("**",start)
        if(mark<0){append(text.substring(start));break}
        append(text.substring(start,mark))
        val end=text.indexOf("**",mark+2)
        if(end<0){append(text.substring(mark+2));break}
        withStyle(SpanStyle(fontWeight=FontWeight.Bold)){append(text.substring(mark+2,end))}
        start=end+2
    }
}

@Composable internal fun CherryAnswer(raw:String,streaming:Boolean) {
    val blocks=remember(raw){cherryBlocks(raw)}
    val clipboard=LocalClipboardManager.current
    Column(Modifier.fillMaxWidth()){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Text("Cherry AI",style=MaterialTheme.typography.labelLarge,
                color=MaterialTheme.colorScheme.primary,fontWeight=FontWeight.SemiBold)
            Spacer(Modifier.width(12.dp))
            HorizontalDivider(Modifier.weight(1f),color=MaterialTheme.colorScheme.outlineVariant.copy(alpha=.52f))
        }
        Spacer(Modifier.height(10.dp))
        SelectionContainer {
            Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(11.dp)){
                for(b in blocks){
                    when{
                        b.table.firstOrNull()?.size==2->Column(Modifier.fillMaxWidth().cherryGlass(18)){
                            b.table.forEachIndexed { index,row ->
                                if(index>0)HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant.copy(alpha=.48f))
                                Row(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=10.dp),
                                    verticalAlignment=Alignment.CenterVertically){
                                    row.forEachIndexed { col,value ->
                                        Text(cherryInline(value),Modifier.weight(if(col==0)1.25f else 1f),
                                            style=MaterialTheme.typography.bodyMedium.copy(lineHeight=25.sp),
                                            textAlign=if(col==0)androidx.compose.ui.text.style.TextAlign.Start
                                                else androidx.compose.ui.text.style.TextAlign.End,
                                            color=if(index==0)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            fontWeight=if(index==0||col==1)FontWeight.SemiBold else FontWeight.Normal)
                                        if(col==0)Spacer(Modifier.width(10.dp))
                                    }
                                }
                            }
                        }
                        b.table.isNotEmpty()->Column(Modifier.cherryGlass(16).horizontalScroll(rememberScrollState())){
                            b.table.forEachIndexed{n,row->
                                Surface(color=if(n==0)MaterialTheme.colorScheme.secondaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha=if(n%2==0).45f else .16f)){
                                    Row{row.forEach{cell->
                                        Text(cherryInline(cell),Modifier.width(135.dp).padding(8.dp),
                                            style=MaterialTheme.typography.bodyMedium,
                                            fontWeight=if(n==0)FontWeight.Bold else FontWeight.Normal)
                                    }}
                                }
                            }
                        }
                        b.code->Text(b.text,fontFamily=FontFamily.Monospace)
                        b.level==0&&b.text.startsWith("• ")->Row(Modifier.fillMaxWidth()){
                            Text("•",Modifier.width(18.dp),color=MaterialTheme.colorScheme.primary,
                                style=MaterialTheme.typography.bodyLarge.copy(lineHeight=28.sp))
                            Text(cherryInline(b.text.drop(2)),Modifier.weight(1f),
                                style=MaterialTheme.typography.bodyLarge.copy(lineHeight=28.sp))
                        }
                        else->Text(cherryInline(b.text),style=when(b.level){
                            0->MaterialTheme.typography.bodyLarge.copy(lineHeight=28.sp)
                            1->MaterialTheme.typography.titleLarge
                            else->MaterialTheme.typography.titleMedium
                        },fontWeight=if(b.level>0)FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
        }
        if(!streaming)IconButton({clipboard.setText(AnnotatedString(raw))},Modifier.align(Alignment.End)){
            Icon(Icons.Outlined.ContentCopy,"အဖြေမူရင်း ကူးယူမည်",modifier=Modifier.size(18.dp))
        }
    }
}
