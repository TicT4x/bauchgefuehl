'use strict'
function norm(t){
 return String(t||'').toLowerCase().normalize('NFKD').replace(/[\u0300-\u036f]/g,'').replace(/ß/g,'ss').replace(/[^a-z0-9]+/g,' ').trim()
}
const signature=items=>items.map(norm).filter(Boolean).sort().join('|')
function matchRecipe(recipes,result){
 const dish=norm(result.dish)
 const aliases=(result.aliases||[]).map(norm).filter(Boolean)
 const foods=result.items.map(norm)
 let best,score=0
 for(const recipe of recipes){
  if(recipe.manualOnly)continue
  const name=norm(recipe.name)
  if(!name)continue
  let rank=0
  if(dish===name)rank=5
  else if(aliases.includes(name))rank=4
  else if(name.length>=4&&(' '+dish+' ').includes(' '+name+' '))rank=3
  else if((!dish||foods.length===1)&&foods.includes(name))rank=2
  else if(foods.length>=3&&signature(recipe.items)===signature(result.items))rank=1
  if(rank>score){best=recipe;score=rank}
  else if(rank===score)best=undefined
 }
 return best
}
function suggest(db,result){
 const dish=norm(result.dish)
 const match=signature(result.items)
 const recipe=matchRecipe(db.recipes,result)
 if(recipe)return {dish:recipe.name,items:[...recipe.items],recipeId:recipe.id}
 if(db.learn===false)return
 const counts=new Map()
 let total=0
 for(const row of db.rows){
  if(row.type!=='m'||!row.items?.length||(result.exclude&&row.id===result.exclude))continue
  const known=norm(row.firstDish||row.detected||row.dish)
  const sameDish=dish&&dish===known
  const original=row.firstItems||row.extracted
  const sameRecognition=match&&original?.length&&signature(original)===match
  if(!sameDish&&!sameRecognition)continue
  const k=signature(row.items)
  const group=counts.get(k)||{dish:row.dish||result.dish,items:row.items,n:0}
  group.n++;total++;counts.set(k,group)
 }
 const best=[...counts.values()].sort((a,b)=>b.n-a.n)[0]
 if(best&&best.n>=2&&best.n>total/2)return {...best,hint:'Deine übliche Variante · '+best.n+' von '+total+' ähnlichen Mahlzeiten'}
}
function validateJournal(data){
 const strings=a=>Array.isArray(a)&&a.every(s=>typeof s==='string')
 const ids=new Set()
 function id(r){
  if(typeof r.id!=='string'||! /^[a-f0-9]+(-[a-f0-9]+){3}$/.test(r.id)||ids.has(r.id))throw Error()
  ids.add(r.id)
 }
 if(!Array.isArray(data.rows)||!Array.isArray(data.recipes)||!strings(data.models)||data.models.length!==3||![0,1,2].includes(data.p))throw Error()
 for(const r of data.rows){
  id(r)
  if(!['m','s','h'].includes(r.type)||!Number.isFinite(r.time)||!/^\d{4,6}-\d\d-\d\dT\d\d:\d\d$/.test(r.local)||typeof r.local!=='string'||!Number.isFinite(Date.parse(r.local)))throw Error()
  if(r.type==='m'&&!strings(r.items)||r.items!==undefined&&!strings(r.items))throw Error()
  if(r.type!=='m'&&typeof r.name!=='string')throw Error()
  if(r.duration!==undefined&&(!Number.isSafeInteger(r.duration)||r.duration<1))throw Error()
  if(r.type==='s'&&(!Number.isInteger(r.level)||r.level<1||r.level>10)||r.type!=='s'&&r.level!==undefined)throw Error()
  if(r.photo!==undefined&&(typeof r.photo!=='string'||!/^[a-f0-9-]{36}$/.test(r.photo)))throw Error()
  if(r.extracted!==undefined&&(!strings(r.extracted)||!Array.isArray(r.qa)))throw Error()
  if(r.firstItems!==undefined&&!strings(r.firstItems)||r.firstDish!==undefined&&typeof r.firstDish!=='string')throw Error()
  if(r.recipeId!==undefined&&typeof r.recipeId!=='string')throw Error()
  if(r.manualRecipe!==undefined&&typeof r.manualRecipe!=='boolean')throw Error()
  if(r.qa!==undefined&&(!Array.isArray(r.qa)||!r.qa.every(x=>typeof x.q==='string'&&typeof x.a==='string')))throw Error()
  for(const field of ['dish','detected','note','source','hint','name'])if(r[field]!==undefined&&typeof r[field]!=='string')throw Error()
 }
 for(const r of data.recipes){
  id(r)
  if(typeof r.name!=='string'||!strings(r.items)||typeof r.auto!=='boolean'||(r.manualOnly!==undefined&&typeof r.manualOnly!=='boolean'))throw Error()
 }
}
function incomplete(rows,symptoms){
 return rows.filter(r=>r.type==='m'&&!r.complete&&r.items.length<2&&symptoms.some(s=>s.time>=r.time&&s.time-r.time<=86400000))
}
if(typeof module!=='undefined')module.exports={matchRecipe,suggest,validateJournal,incomplete}

