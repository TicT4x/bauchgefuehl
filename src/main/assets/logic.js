'use strict';
function foods(value){
 const seen=new Set()
 return value.split(/[,;\n]/).map(s=>s.trim().replace(/\s+/g,' ')).filter(s=>{
  const k=s.toLowerCase()
  if(!s||seen.has(k))return false
  seen.add(k)
  return true
 })
}
function analyze(rows,hours,kind='',now=Date.now()){
 const windowMs=hours*3600000
 const symptoms=rows.filter(r=>r.type==='s'&&(!kind||r.name===kind))
 const map=new Map()
 let total=0,positive=0
 for(const m of rows){
  if(m.type!=='m'||!m.items.length||m.time+windowMs>now)continue
  total++
  const hits=symptoms.filter(s=>s.time>m.time&&s.time<=m.time+windowMs)
  if(hits.length)positive++
  for(const name of foods(m.items.join(','))){
   const key=name.toLowerCase()
   const row=map.get(key)||{name,n:0,hit:0}
   row.n++
   if(hits.length)row.hit++
   map.set(key,row)
  }
 }
 return [...map.values()].map(r=>({...r,other:total-r.n,otherHit:positive-r.hit}))
  .sort((a,b)=>b.hit-a.hit||b.n-a.n||a.name.localeCompare(b.name,'de'))
}
function csv(rows){
 const quote=v=>{
  let t=String(v??'')
  if(/^[\s\u0000-\u001f]*[=+@-]/.test(t))t="'"+t
  return '"'+t.replaceAll('"','""')+'"'
 }
 const lines=[['ID','Zeit (UTC)','Lokale Zeit','Typ','Lebensmittel','Beschwerde','Stärke (1–10)','Notiz','Verdacht','Antworten','Gericht','Dauer (Minuten)']]
 for(const r of rows){
  for(const food of r.items?.length?r.items:['']){
   lines.push([r.id,new Date(r.time).toISOString(),r.local,({m:'Mahlzeit',s:'Beschwerde',h:'Verdacht'})[r.type],
    food,r.type==='s'?r.name:'',r.level,r.note,r.type==='h'?r.name:'',r.qa?.map(q=>q.q+' '+q.a).join(' | '),r.dish,r.duration])
  }
 }
 return '\uFEFF'+lines.map(line=>line.map(quote).join(';')).join('\r\n')
}
function parseReply(raw,meal){
 const j=JSON.parse(raw.slice(raw.indexOf('{'),raw.lastIndexOf('}')+1))
 const list=v=>Array.isArray(v)?v.filter(x=>typeof x==='string'&&x.trim()).slice(0,40).map(x=>x.trim().slice(0,250)):[]
 if(meal&&Array.isArray(j.foods))return {items:list(j.foods),questions:list(j.questions).slice(0,5),...(Array.isArray(j.aliases)?{aliases:list(j.aliases).slice(0,3)}:{}),...(typeof j.dish==='string'?{dish:j.dish.trim().slice(0,120)}:{})}
 if(!meal&&typeof j.reason==='string'&&typeof j.food==='string')return {name:j.food.slice(0,100),note:j.reason.slice(0,1800)}
 throw Error()
}
if(typeof module!=='undefined')module.exports={foods,analyze,csv,parseReply}

