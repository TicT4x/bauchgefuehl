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
