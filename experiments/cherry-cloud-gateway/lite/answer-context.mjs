import {evidenceHints} from "./evidence.mjs";

// Initial request only. Keep lexical fallback for unknown subjects, the best
// hit, adjacent passages from the same sources, and every targeted dependency.
// Never filter an explicit search_cherry result or rewrite a pinned passage.
function focus(refs,hits){
 const docs=new Set(refs.map(([doc])=>doc));
 const related=hits.filter(h=>docs.has(h.doc));
 if(related.length<2)return hits;
 return hits.filter((h,i)=>i===0||docs.has(h.doc));
}

// Conditional UI constraints verified at ec4143a2ce55. See the source links
// in CHERRY_ANSWER_REVIEW.md. The protocol does not identify the installed APK.
// Keep these separate from the immutable Build 2205 excerpts and user input.
function screenGuidance(refs,hits){
 // Unrelated lines can share a chunk. Require the topic and the actual hit.
 const covers=(doc,n)=>refs.some(([d,...lines])=>d===doc&&lines.includes(n))&&hits.some(h=>h.doc===doc&&h.lines[0]<=n&&n<=h.lines[1]);
 const notes=[];
 if(covers("quick-entry",10)||covers("workflow-entry-import",8)||covers("workflow-entry-import",20)||covers("workflow-entry-import",22)){
  notes.push("Quick Entry in .cherryailite opens the single-entry form. Batch Input Box and retry by receipt apply only to Direct Quick Entry. If the difference matters and the variant is unclear, ask which form is visible.");
 }
 if(covers("workflow-live-result-calendar",25)||covers("workflow-live-result-calendar",26)){
  notes.push("Home button ရလဒ် opens the page titled ထီပေါက်စဉ်. Distinguish ပေါက်ဂဏန်းထည့်ရန် from ထီပေါက်စဉ်ကြည့်ရန်.");
 }
 if(covers("workflow-home-navigation",27)){
  notes.push("Home commission card page 2 is အသားတင်ရငွေ. Swipe if needed, then tap the card for details.");
 }
 if(covers("workflow-profile-export",29)||covers("workflow-profile-export",31)||covers("app-workflows",65)){
  notes.push("Customer defaults are DAY for the report and WEEK for JPEG, both sessions. On JPEG, the initial morning choice applies only to the single-draw preset. Check the actual filters.");
 }
 return notes.length?" UI constraints (ec4143a2ce55). Do not infer the installed version. "+notes.join(" "):"";
}

export function answerContext(query,hits){
 const refs=evidenceHints(query);
 const evidence=focus(refs,hits);
 const guidance=screenGuidance(refs,evidence);
 const json=JSON.stringify({build:2205,evidence});
 return {evidence,guidance,json};
}
