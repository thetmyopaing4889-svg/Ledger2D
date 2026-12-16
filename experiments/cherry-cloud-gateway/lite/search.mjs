const norm=s=>s.normalize("NFKC").toLowerCase();
const ignore=new Set(["what","how","why","please","explain","the","and","for","about","is","app","cherry","to","of","in","a","an","or","with","from","this","that","it","be","on","as"]);
export function keys(s){
 const out=new Set();
 for(const w of norm(s).match(/[\p{L}\p{M}\p{N}_-]+/gu)??[]){
  if(w.length<2||ignore.has(w))continue;
  if(/[\u1000-\u109f]/u.test(w)){
   if(w.length<4)out.add(w);
   else for(let i=0;i<=w.length-3;i++)out.add(w.slice(i,i+3));
  }else if(w.length<=60)out.add(w);
 }
 return [...out];
}
const hints=[
 [["history result update","history update","အတိတ်ရလဒ်","ထီပေါက်စဉ်အပ်ဒိတ်","ရလဒ်ပြန်ဖြည့်"],"history-recovery",[8,12,13]],
 [["quick entry","အမြန်စာရင်း"],"quick-entry",[7,10]],
 [["statement","ရှင်းတမ်း"],"statement-dashboard",[7,8,12]],
 [["backup","restore","အရန်ဖိုင်","အရန်သိမ်း"],"backup-restore",[]],
 [["calendar","ပိတ်ရက်"],"workflow-live-result-calendar",[17,18,19]],
 [["glossary","ဝေါဟာရ","winner","repair","ဒိုင်","ထိုးသား"],"myanmar-domain-glossary",[]],
 [["better data","formula","ဖော်မြူလာ"],"better-data",[]]
];
export function createSearch(chunks,index){
 const docs=new Map();for(let i=0;i<chunks.length;i++){const d=chunks[i].doc;if(!docs.has(d))docs.set(d,[]);docs.get(d).push(i);}
 return function search({query,document,line}){
  if(document&&!docs.has(document))return [];
  const score=new Map(), q=norm(query).replace(/\s+/g,"");
  const allowed=i=>!document||chunks[i].doc===document;
  const add=(i,n)=>{if(allowed(i))score.set(i,(score.get(i)??0)+n)};
  if(document&&line!=null)return docs.get(document).filter(i=>chunks[i].lines[0]<=line&&line<=chunks[i].lines[1]).map(i=>chunks[i]);
  for(const [aliases,doc,lines] of hints)if(aliases.some(a=>q.includes(norm(a).replace(/\s+/g,"")))){
   for(const i of docs.get(doc)??[])add(i,lines.length?(lines.some(n=>chunks[i].lines[0]<=n&&n<=chunks[i].lines[1])?100:1):8);
  }
  // Inverted index: only look at matching postings. Ignore very common tokens.
  for(const k of keys(query).slice(0,64)){
   const matches=Object.hasOwn(index,k)?index[k]:undefined;
   if(!matches||matches.length>400)continue;
   const weight=1+Math.round(15/(1+matches.length/30));
   for(const i of matches)add(i,weight);
  }
  if(document&&!score.size)for(const i of docs.get(document).slice(0,3))add(i,3);
  const chosen=[];let size=0;
  for(const [i,n] of [...score].sort((a,b)=>(b[1]*(chunks[b[0]].review==="provenance-only"?.5:1))-(a[1]*(chunks[a[0]].review==="provenance-only"?.5:1))||a[0]-b[0])){
   const c=chunks[i];if(n<4&&!document)continue;
   if(size+c.text.length>3600)continue;
   chosen.push(c);size+=c.text.length;
   if(chosen.length>=4)break;
  }
  return chosen;
 };
}
