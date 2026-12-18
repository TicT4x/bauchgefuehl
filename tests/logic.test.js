const test=require('node:test')
const assert=require('node:assert/strict')
const {analyze,foods,csv,parseReply}=require('../src/main/assets/logic.js')
const h=3600000
const rows=[
 {type:'m',items:['Ei','Brot'],time:0,id:'a'},
 {type:'s',name:'Druck',time:h,level:2,note:'=1+1'},
 {type:'s',name:'Druck',time:2*h,level:4},
 {type:'m',items:['Brot'],time:4*h},
 {type:'m',items:['Milch'],time:9*h}
]
test('Keine doppelten Zutaten',()=>{
 assert.deepEqual(foods(' Ei, ei; Hafer  Milch\n'),['Ei','Hafer Milch'])
})
test('Zeitgrenzen, Vergleichsgruppe, mehrere Beschwerden und offene Fenster',()=>{
 const r=analyze(rows,2,'Druck',10*h)
 assert.equal(r.length,2)
 assert.deepEqual(r.find(x=>x.name==='Ei'),{name:'Ei',hit:1,n:1,otherHit:0,other:1})
 assert.equal(analyze(rows,1,'',10*h).find(x=>x.name==='Ei').hit,1)
 assert.equal(analyze(rows,2,'Kopf',10*h)[0].hit,0)
 assert.equal(analyze([...rows,{type:'s',time:4*h,name:'A'}],2,'A',10*h)[0].hit,0)
})
test('CSV gruppiert Zutaten per ID und entschärft Formeln',()=>{
 const out=csv(rows)
 assert.equal(out.split('\r\n').length,7)
 assert.equal(out.split('"a"').length,3)
 assert.ok(out.includes("'=1+1"))
})
test('Simulierte KI-Antworten und ungültige Daten',()=>{
 assert.deepEqual(parseReply('JSON {"foods":["Brot",4],"questions":["Belag?"]}',true),{items:['Brot'],questions:['Belag?']})
 assert.deepEqual(parseReply('{"food":"Ei","reason":"2 Treffer"}',false),{name:'Ei',note:'2 Treffer'})
 assert.throws(()=>parseReply('Fehler',true))
})
const {matchRecipe,suggest,incomplete,validateJournal}=require('../src/main/assets/smart.js')
test('Fotos finden vorhandene Rezepte über Gericht und Synonyme',()=>{
 const r={id:'a',name:'Lasagne',items:['Rind','Tomate','Nudelplatten'],auto:false}
 const result=parseReply('{"dish":"Lasagna","aliases":["Lasagne"],"foods":["Nudeln"]}',true)
 assert.equal(matchRecipe([r],result),r)
 assert.equal(matchRecipe([r],{dish:'Hausgemachte Lasagne',items:[]}),r)
 assert.equal(matchRecipe([{...r,manualOnly:true}],result),undefined)
 const chosen=suggest({recipes:[r],rows:[]},result)
 assert.equal(chosen.recipeId,r.id)
 chosen.items.push('Zwiebel')
 assert.equal(r.items.length,3)
})
test('Keine willkürliche Rezeptwahl bei Gleichstand oder einzelner Beilage',()=>{
 const recipes=['Waffeln','Kirschen'].map(name=>({name,items:[name]}))
 assert.equal(matchRecipe(recipes,{dish:'Waffeln mit Kirschen',items:[]}),undefined)
 assert.equal(matchRecipe(recipes,{dish:'Müsli',items:['Kirschen','Hafer']}),undefined)
 assert.equal(matchRecipe(recipes,{dish:'Waffeln',items:['Kirschen']}),recipes[0])
})
test('Korrekturen lokal lernen, Gleichstand und Rezeptvorrang',()=>{
 const a={type:'m',detected:'Pfannkuchen',dish:'Waffeln',items:['Hafermilch','Himbeeren']}
 const b={...a,items:['Ei','Mehl']}
 const d={dish:'Pfannkuchen',items:['Mehl']}
 const data={recipes:[],rows:[a]}
 assert.equal(suggest(data,d),undefined)
 data.rows.push(a,b)
 assert.deepEqual(suggest(data,d).items,a.items)
 data.rows.push(b)
 assert.equal(suggest(data,d),undefined)
 data.recipes.push({name:'Pfannkuchen',auto:true,items:['Butter']})
 assert.deepEqual(suggest(data,d).items,['Butter'])
})
test('Refine behält den ursprünglichen Vergleich für künftige Vorschläge',()=>{
 const item={type:'m',firstDish:'Pfannkuchen',detected:'Waffeln',dish:'Waffeln',items:['Hafermilch','Himbeeren']}
 const data={recipes:[],rows:[item,item]}
 assert.deepEqual(suggest(data,{dish:'Pfannkuchen',items:[]}).items,item.items)
})
test('Kurze Mahlzeiten nur in den vorigen 24 Stunden',()=>{
 const m={type:'m',items:['Raclette'],time:h}
 assert.deepEqual(incomplete([m,{...m,complete:true},{...m,time:0},{...m,time:26*h},{...m,items:['Ei','Salz']}],[{time:25*h}]),[m])
})
test('Backup-Struktur, Hex-IDs und ungültige Daten',()=>{
 const data={p:0,recipes:[],models:['a','b','c'],rows:[{type:'m',time:0,id:'fa-b-c-d',local:'2026-01-02T10:00',items:[]}]}
 validateJournal(data)
 data.rows[0].local='<b>test</b>'
 assert.throws(()=>validateJournal(data))
})
