package com.myanmar.cherrydirectcapture

import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import java.util.function.BooleanSupplier

/** Narrow actions on a fresh foreground tree. An unsupported screen stays under owner control. */
@Suppress("DEPRECATION")
internal object SmartNavigation {
    private fun AccessibilityNodeInfo.live(pkg:String,window:Int)=
        window>=0&&windowId==window&&packageName?.toString()==pkg&&isVisibleToUser&&isEnabled&&!isPassword

    fun listId(pkg:String,id:String?):Boolean=MessengerStructure.previewSupported(pkg)&&
        id in setOf(pkg+":id/chat_search_results",pkg+":id/conversation_search_results",pkg+":id/thread_search_results")

    fun uniqueResult(expected:String,query:String,label:String,count:Int,columns:Int,visibleChildren:Int,scrollable:Boolean)=
        expected.isNotBlank()&&query==expected&&label==expected&&count==1&&columns==1&&visibleChildren==1&&!scrollable

    /** No arbitrary clickable ancestor, query suggestions, message search or coordinate taps. */
    @JvmStatic fun openResult(root:AccessibilityNodeInfo,pkg:String,title:String,guard:BooleanSupplier):Boolean{
        val window=root.windowId
        if(!root.live(pkg,window)||!MessengerStructure.previewSupported(pkg))return false
        val field=root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?:return false
        val results=mutableListOf<AccessibilityNodeInfo>()
        try{
            if(!field.live(pkg,window)||!field.isEditable||!field.isFocused||field.isShowingHintText||
                field.className?.toString()!="android.widget.EditText"||
                !SmartSearchPolicy.permits(pkg,field.viewIdResourceName,field.hintText.toString())||
                field.text?.toString()!=title)return false
            val matches=root.findAccessibilityNodeInfosByText(title)
            results.addAll(matches)
            val label=matches.filter{it.live(pkg,window)&&!it.isEditable&&it.text?.toString()==title}.singleOrNull()?:return false
            if(label.viewIdResourceName !in setOf(pkg+":id/chat_title",pkg+":id/conversation_title",pkg+":id/thread_name"))return false
            val row=label.parent?.also{results.add(it)}?:return false
            val list=row.parent?.also{results.add(it)}?:return false
            if(!row.live(pkg,window)||row.isEditable||!row.isClickable||row.isCheckable||row.isScrollable||
                !list.live(pkg,window)||!listId(pkg,list.viewIdResourceName))return false
            val info=list.collectionInfo?:return false
            if(!uniqueResult(title,field.text.toString(),label.text.toString(),info.rowCount,info.columnCount,
                    list.childCount,list.isScrollable))return false
            if(!row.actionList.contains(AccessibilityAction.ACTION_CLICK)||!guard.getAsBoolean())return false
            if(!list.refresh()||!row.refresh()||!label.refresh()||!field.refresh()||
                !label.live(pkg,window)||label.text?.toString()!=title||!row.live(pkg,window)||
                !field.live(pkg,window)||field.text?.toString()!=title||!field.isFocused||
                !list.live(pkg,window)||list.collectionInfo?.rowCount!=1||list.childCount!=1||
                list.isScrollable||!listId(pkg,list.viewIdResourceName))return false
            return guard.getAsBoolean()&&row.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }finally{results.forEach{it.recycle()};field.recycle()}
    }

    private fun titleMatches(root:AccessibilityNodeInfo,pkg:String,title:String):Boolean {
        val nodes=root.findAccessibilityNodeInfosByText(title)
        return try{
            nodes.count{n->
                if(!n.live(pkg,root.windowId)||n.isEditable)false
                else if(pkg==ViberStructure.PKG)n.viewIdResourceName==ViberStructure.ID+"title"&&n.text?.toString()==title
                else MessengerStructure.relevantLabel(n.text?.toString().orEmpty(),n.contentDescription?.toString().orEmpty())
                    .removeSuffix(".")==title+MessengerStructure.HEADER
            }==1
        }finally{nodes.forEach{it.recycle()}}
    }

    @JvmStatic fun sameChat(root:AccessibilityNodeInfo,pkg:String,title:String,window:Int)=
        root.live(pkg,window)&&titleMatches(root,pkg,title)

    @JvmStatic fun move(root:AccessibilityNodeInfo,pkg:String,title:String,window:Int,
                        page:SmartSessionPage.Page,guard:BooleanSupplier):Boolean{
        val action=when(page.decision.move){
            SmartSessionPage.Move.OLDER->AccessibilityAction.ACTION_SCROLL_UP
            SmartSessionPage.Move.NEWER->AccessibilityAction.ACTION_SCROLL_DOWN
            SmartSessionPage.Move.STOP->return false
        }
        if(!guard.getAsBoolean()||!sameChat(root,pkg,title,window))return false
        val path=page.pane.split('/')
        if(path.firstOrNull()!="0"||path.size !in 2..101)return false
        var node=root
        try{
            for(segment in path.drop(1)){
                val i=segment.toIntOrNull()?:return false
                if(i !in 0 until node.childCount)return false
                val next=node.getChild(i)?:return false
                if(node!==root)node.recycle()
                node=next
            }
            if(!node.refresh()||!node.live(pkg,window)||!node.isScrollable||node.isEditable||
                !node.actionList.contains(action))return false
            if(pkg==ViberStructure.PKG){
                if(node.viewIdResourceName!=ViberStructure.ID+"conversation_recycler_view")return false
            }else if(pkg!=MessengerStructure.PKG||node.className?.toString()?.substringAfterLast('.') !in setOf("RecyclerView","ListView"))return false
            return guard.getAsBoolean()&&node.performAction(action.id)
        }finally{if(node!==root)node.recycle()}
    }
}
