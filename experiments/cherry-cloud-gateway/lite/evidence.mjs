// Retrieval vocabulary only. A match can boost verified passages, never authorize
// a device read, change a provider, or supply text for an answer.
export const compact=s=>s.normalize("NFKC").toLowerCase().replace(/[\s\u200b]+/gu,"");
const home="workflow-home-navigation", flows="app-workflows", entry="quick-entry";
const times="database-context", report="statement-dashboard", finance="financial-core";
const lab="workflow-analysis-research-better-data", analysis="analysis-research";

// Labels are safe, short search expansions for elliptical follow-ups. The
// original question still contributes lexical terms and more specific hints.
const topics=[
 ["History Result Update",/history(?:result)?update|ထီပေါက်စဉ်update|ရလဒ်ပြန်ဖြည့်|အတိတ်ရလဒ်|ရက်လောက်မဖွင့်|(?:ရက်ဟောင်း|ရက်ကျော်).*(?:ပေါက်ဂဏန်း|ရလဒ်)|(?:ပေါက်ဂဏန်း|ရလဒ်).*(?:ပျောက်နေ|ပြန်ဖြည့်|လိုနေ)/u,[["history-recovery",8,12,13],["workflow-settings-recovery",12]]],
 ["input box",/inputbox|allclear|စာစောင်.*(?:ရှင်း|ဖျက်)/u,[["workflow-entry-import",20,19],[entry,10]]],
 ["Quick Entry",/quickentry|အမြန်စာရင်း/u,[[entry,10,7],["workflow-entry-import",8]]],
 ["backup restore",/backup|restore|အရန်သိမ်း|အရန်ဖိုင်/u,[["backup-restore",7,18,19]]],
 ["Better Data",/betterdata|formulaအသစ်ရှာ|လက်ရှိမူ|မွေးမူ|သင်္ချာနည်း|အောင်ချက်/u,[["better-data",7,16],[lab,30]]],
 ["calendar",/calendar|ပိတ်ရက်သတ်မှတ်/u,[["workflow-live-result-calendar",17,18,19]]],
 ["statement export",/statementexport|jpeg|(?:ရှင်းတမ်း|ထိုးသား|ဒိုင်|ဘောက်ချာ).*ပုံထုတ်|ရှင်းတမ်းထုတ်/u,[["workflow-profile-export",29,31],[flows,24]]],
 ["customer report",/customerreport|ထိုးသား(?:ရဲ့|ဘက်က)?(?:အစီရင်ခံစာ|ရှင်းတမ်း|စာရင်းရှင်းတမ်း)/u,[[flows,65],[report,8,12]]],
 ["statement",/ရှင်းတမ်း|statement|voucher|အစီရင်ခံစာ|ဘောက်ချာ/u,[[report,7,8,12],[flows,21]]],
 ["draw rates",/drawrates|နှုန်းပြင်|နှုန်းထား|နှုန်းပြောင်း|ပေါက်ကြေးနှုန်း|ကော်မရှင်နှုန်း/u,[[times,52,47]]],
 ["commission",/commission|ကော်မရှင်|အသားတင်ရငွေ|ပြန်ပေးငွေ/u,[[home,27],[finance,19],[flows,70]]],
 ["result screen",/resultscreen|ထီပေါက်စဉ်|ပေါက်ဂဏန်းထည့်|ပေါက်ဂဏန်းကိုထည့်|(?:ထွက်ဂဏန်း|ပေါက်ဂဏန်း|ရလဒ်).*(?:ဘယ်နား|ဘယ်မှာ|ကြည့်ရန်|ဘယ်ကနေ)|home.*ရလဒ်ခလုတ်/u,[["workflow-live-result-calendar",25,26,37]]],
 ["weekly results",/weeklyresults|အပတ်စဉ်ရလဒ်|အပတ်စဉ်ပေါက်|home.*(?:အပတ်|မြှား|ပွတ်)/u,[[home,13,19]]],
 ["working draw",/workingdraw|ရက်နဲ့အကြိမ်|မနက်ပွဲ|ညနေပွဲ|ဘယ်ပွဲ.*ရွေး|အလုပ်လုပ်တဲ့ရက်|အကြိမ်ရွေး|ပွဲပိတ်ချိန်|စာရင်းပိတ်ချိန်|(?:မနက်|ညနေ).*(?:နာရီ|တိတိ).*(?:စာရင်း|သွင်း)/u,[[times,45,46]]],
 ["default workspace",/defaultworkspace|အမြဲပြမည့်ရွေး|အမြဲပြမယ့်ရွေး|(?:ဆက်တင်|အမြဲသုံးမ).*?(?:ဒိုင်|ထိုးသား|ရွေးချယ်မှု)/u,[["workflow-settings-recovery",7],[flows,16]]],
 ["2D Analysis",/2danalysis|အတိတ်ကပွဲ|ရည်ညွှန်းပွဲ/u,[[analysis,15],[lab,8,15]]],
 ["Research",/research|same_day_pm|next_draw|လေ့လာရန်/u,[[analysis,30],[lab,15]]],
 ["entry limits",/entrylimits|ပိတ်ဂဏန်း|ကန့်သတ်ချက်|(?:ထိုးသား|ဒိုင်).*limit/u,[[entry,9],[finance,14,10]]],
 ["saved entries",/savedentries|စာရင်းတစ်စောင်|အရင်စာရင်း|သွင်းထားသောစာရင်း|သွင်းထားတဲ့စာရင်း/u,[[times,15],[flows,19]]],
 ["reviewed import",/reviewedimport|viber.*(?:import|preview)|ဖမ်းထားတဲ့စာ/u,[[entry,11],["workflow-entry-import",42]]],
 ["SET morning",/setmorning|(?:မနက်|ညနေ|live).*?(?<![a-z])set(?![a-z])|liveset|(?<![a-z])set(?![a-z]).*(?:မနက်|ညနေ|live)/u,[["live-result",17]]]
];
const matches=q=>topics.filter(([,pattern])=>pattern.test(q));
export const subject=s=>matches(compact(s))[0]?.[0];

// A targeted field can outrank a generic screen, e.g. a report's commission
// column versus its period selector. The line numbers use the pinned corpus.
export function evidenceHints(query){
 const q=compact(query), found=matches(q);
 const has=label=>found.some(([name])=>name===label);
 // A generic statement match must not displace the selected report or export.
 const specific=has("customer report")||has("statement export");
 const refs=found.filter(([name])=>!specific||name!=="statement").flatMap(([, ,groups])=>groups);
 if(has("Quick Entry")&&/ယခင်အတည်ပြု|ထပ်သိမ်း|ထပ်နှိပ်|ပြန်ရယူ|ပြေစာ/u.test(q))refs.unshift(["workflow-entry-import",22]);
 if(has("customer report"))refs.unshift([report,has("commission")?12:8],[flows,65]);
 else if(!specific&&has("statement")&&has("commission"))refs.unshift([report,14],[finance,19],[home,27]);
 if(has("statement export")){
  refs.unshift(["workflow-profile-export",31,29]);
  if(has("commission"))refs.unshift(["workflow-profile-export",31,30]);
  if(has("customer report"))refs.unshift([flows,65]);
 }
 if(has("input box")||has("Quick Entry")&&/အားလုံးဖျက်|ဖယ်ရှား/u.test(q))refs.unshift(["workflow-entry-import",20]);
 if((has("working draw")||has("Quick Entry"))&&/(?:၁၂|12|နာရီ|တိတိ|ပိတ်ချိန်)/u.test(q))refs.unshift([times,46,45]);
 if(has("draw rates")&&/လက်ရှိ|နာရီ|ဘယ်အချိန်/u.test(q))refs.unshift([times,47,52]);
 if(has("Research"))refs.unshift([lab,15],[analysis,30]);
 if(has("weekly results"))refs.unshift([home,13]);
 if(has("commission")&&!has("statement")&&!specific)refs.unshift([finance,19],[home,27]);
 if(has("SET morning"))refs.unshift(["live-result",17]);
 if(has("backup restore")&&/restore|ပြန်|ပိတ်/u.test(q))refs.unshift(["backup-restore",18,19]);
 if(has("Better Data")&&/အောင်ချက်|မှတ်|သိမ်း/u.test(q))refs.unshift(["better-data",16],[lab,33]);
 if(/ထိုးသားစာရင်း|ဒိုင်စာရင်း/u.test(q))refs.push(["management-navigation",12,14],[flows,19,65]);
 if(has("result screen")&&!has("History Result Update"))refs.unshift(["workflow-live-result-calendar",25,26]);
 if(has("entry limits"))refs.unshift([entry,9],[finance,14,10]);
 return refs;
}
