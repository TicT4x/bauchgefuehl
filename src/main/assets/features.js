'use strict'
let initial,dialogAction,recipeDraft,recipeInitial,restoring=false,working=false,month
function modal(title,message,ok,action,warning=false){
 dialogAction=action
 const el=document.createElement('dialog')
 el.innerHTML=`<h2>${esc(title)}</h2><p>${esc(message)}</p><div class="row">${btn('cancelModal','Abbrechen','soft')}${btn('okModal',esc(ok),warning?'warm':'primary')}</div>`
 document.body.append(el)
 el.oncancel=e=>{e.preventDefault();closeModal(false)}
 el.showModal()
}
function closeModal(yes){
 const el=$('dialog')
 if(!el)return
 el.close();el.remove()
 const callback=dialogAction
 dialogAction=null
 callback(yes)
}
function fingerprint(){
 return JSON.stringify([draft.local,draft.note,draft.name||'',draft.level,draft.duration,draft.photo,draft.items,draft.dish||'',draft.extracted,draft.qa,draft.detected,!!draft.complete])
}
function calendar(offset=0){
 if(page!=='month')month=new Date(day.slice(0,7)+'-01T12:00')
 month.setMonth(month.getMonth()+offset)
 page='month'
 const days=new Date(month.getFullYear(),month.getMonth()+1,0).getDate()
 const cells=Array.from({length:days},(_,i)=>{
  const k=date(month).slice(0,8)+pad(i+1)
  const entries=db.rows.filter(r=>r.local.startsWith(k))
  return btn('day:'+k,(i+1)+'<i class="'+(entries.length?'dot':'')+'"></i>',(entries.some(r=>r.type==='s')?'symptom ':'')+(day===k?'chosen':''))
 }).join('')
 show(header('Kalender')+`<h1>Monatsübersicht</h1><div class="card">
 <div class="between">${btn('prevMonth',icon('back'),'round')}<b>${fmt(month,{month:'long',year:'numeric'})}</b>${btn('nextMonth',icon('next'),'round')}</div>
 <div class="week month">${['Mo','Di','Mi','Do','Fr','Sa','So'].map(t=>'<small>'+t+'</small>').join('')}${'<span></span>'.repeat((month.getDay()+6)%7)}${cells}</div>
 <p><span class="legend"></span> Beschwerden　 • Eintrag vorhanden</p></div>${btn('today','Heute anzeigen','soft')}`)
}
function recipes(){
 page='recipes'
 show(`<h1>Rezepte</h1><p>Hinterlege deine Zutaten einmal und übernimm sie bei Bedarf in eine Mahlzeit.</p>
 ${btn('makeRecipe',icon('add')+' Neues Rezept','primary')}
 ${db.recipes.map(r=>btn('recipe:'+r.id,`<span class="badge">${icon('m')}</span><span class="grow"><b>${esc(r.name)}</b><small>${esc(r.items.join(', '))}</small>${r.auto?'<small>Automatisch verwenden</small>':''}</span>${icon('next')}`,'entry')).join('')}`,true)
}
function recipeFields(){
 return {name:$('#recipeName').value.trim(),items:foods($('#ingredients').value),auto:$('#auto').checked}
}
function recipeEditor(r,fromMeal=false){
 if(fromMeal)capture()
 recipeDraft={id:r?.id||uuid(),fromMeal}
 page='recipe'
 show(header('Rezepte')+`<h1>${r?'Rezept bearbeiten':'Neues Rezept'}</h1>
 <label>Rezeptname<input id="recipeName" value="${esc(r?.name||(fromMeal?draft.dish:''))}" placeholder="z. B. Lasagne"></label>
 <label>Zutaten<textarea id="ingredients" placeholder="Durch Kommas trennen">${esc((r?.items||(fromMeal?draft.items:[])).join(', '))}</textarea></label>
 <label class="row"><input type="checkbox" id="auto" ${r?.auto?'checked':''}>Bei passender Fotoerkennung automatisch verwenden</label>
 <p>Bei gleichem Gericht werden diese Zutaten vorgeschlagen. Gespeicherte Mahlzeiten bleiben unverändert.</p>
 ${btn('storeRecipe','Rezept speichern','primary')}${r?btn('dropRecipe','Rezept löschen','danger'):''}`)
 recipeInitial=JSON.stringify(recipeFields())
}
function closeRecipe(){
 recipeDraft.fromMeal?form():recipes()
}
function saveRecipe(drop=false){
 const r={...recipeFields(),id:recipeDraft.id}
 const rest=db.recipes.filter(x=>x.id!==r.id)
 if(!drop){
  if(!r.name||!r.items.length)return toast('Bitte Rezeptname und Zutaten eintragen.')
  if(rest.some(x=>norm(x.name)===norm(r.name)))return toast('Dieser Rezeptname ist schon vergeben.')
  rest.push(r)
 }
 if(!commit({recipes:rest}))return
 if(recipeDraft.fromMeal&&!drop)applyRecipe(r)
 closeRecipe()
 toast(drop?'Rezept gelöscht':'Rezept gespeichert')
}
function applyRecipe(r){
 draft.dish=r.name
 draft.items=[...r.items]
 draft.raw=draft.items.join(', ')
 draft.hint='Aus Rezept „'+r.name+'“'
}
function backupForm(restore){
 restoring=restore
 page='backup'
 show(header('Datensicherung')+`<h1>${restore?'Wiederherstellen':'Backup erstellen'}</h1>
 <div class="card"><b>${restore?'Datei mit Endung .bgbackup':'Verschlüsselte Sicherung'}</b>
 <p>${restore?'Die App prüft die Datei zuerst. Du entscheidest danach, ob der aktuelle Bestand ersetzt wird.':'Enthält alle Einträge, Rezepte, Fotokopien und Einstellungen. API-Schlüssel bleiben auf dem Gerät. Bewahre das Passwort getrennt auf. Ohne Passwort ist die Sicherung nicht wiederherstellbar.'}</p></div>
 <label>Backup-Passwort<input type="password" id="pass" autocomplete="off"></label>
 ${restore?'':'<small>Mindestens 12 Zeichen. Am besten mehrere zufällige Wörter.</small><label>Passwort wiederholen<input type="password" id="repeat" autocomplete="off"></label>'}
 ${btn('archive',restore?'Backup auswählen':'Speicherort auswählen','primary')}`)
}
function startArchive(){
 const pass=$('#pass').value
 if(!pass||(!restoring&&pass.trim().length<12))return toast('Bitte ein ausreichend langes Passwort eingeben.')
 if(!restoring&&pass!==$('#repeat').value)return toast('Passwörter stimmen nicht überein.')
 if(!restoring&&!commit({}))return
 working=true
 show('<h1>'+ (restoring?'Backup prüfen':'Backup erstellen')+'</h1><progress></progress><p>Bitte die App geöffnet lassen.</p>')
 Device.archive(restoring,pass)
}
function confirmRestore(){
 let data
 try{
  data=JSON.parse(Device.stagedJournal())
  validateJournal(data)
 }catch{
  Device.finishRestore(false)
  working=false
  settings()
  return toast('Ungültige Sicherung. Deine Daten bleiben erhalten.')
 }
 modal('Daten ersetzen?',`Das Backup enthält ${data.rows.length} Einträge, ${data.rows.filter(r=>r.photo).length} Fotos und ${data.recipes.length} Rezepte. Deine bisherigen Einträge, Fotos, Rezepte und Einstellungen werden ersetzt. API-Schlüssel bleiben unverändert.`,'Ersetzen',yes=>{
  const ok=Device.finishRestore(yes)
  working=false
  if(yes&&ok){
   db=data;day=date(Date.now());home()
   toast('Backup wiederhergestellt')
  }else{
   settings();toast(ok?'Wiederherstellung abgebrochen':'Speichern fehlgeschlagen')
  }
 },true)
}
function specialAction(a,v){
 switch(a){
  case 'cancelModal':closeModal(false);break
  case 'okModal':closeModal(true);break
  case 'month':calendar();break
  case 'prevMonth':calendar(-1);break
  case 'nextMonth':calendar(1);break
  case 'recipes':recipes();break
  case 'recipe':recipeEditor(db.recipes.find(r=>r.id===v));break
  case 'makeRecipe':recipeEditor();break
  case 'fromMeal':recipeEditor(null,true);break
  case 'storeRecipe':saveRecipe();break
  case 'dropRecipe':modal('Rezept löschen?','Deine bisherigen Mahlzeiten bleiben erhalten.','Löschen',yes=>{if(yes)saveRecipe(true)},true);break
  case 'useRecipe':{
   capture()
   const r=db.recipes.find(x=>x.id===v)
   const apply=()=>{applyRecipe(r);form()}
   if(draft.items.length)modal('Zutaten übernehmen?','Die aktuelle Zutatenliste wird durch das Rezept ersetzt.','Übernehmen',yes=>{if(yes)apply()})
   else apply()
   break
  }
  case 'original':capture();draft.items=[...draft.extracted];draft.raw=draft.items.join(', ');draft.dish=draft.detected||'';delete draft.hint;form();break
  case 'backup':backupForm(false);break
  case 'restore':backupForm(true);break
  case 'archive':startArchive();break
 }
}

function reminders(list){
 if(!list.length)return ''
 return `<section class="follow"><b>Noch Zutaten ergänzen?</b><p>Diese kurzen Einträge liegen bis zu 24 Stunden vor einer Beschwerde. Ergänze Zutaten oder markiere sie als vollständig.</p>
 ${list.map(r=>btn('detail:'+r.id,`<span class="grow"><small>${fmt(r.time,{day:'numeric',month:'short'})} · ${r.local.slice(11)}</small><b>${esc(r.dish||r.items[0]||'Foto')}</b></span>${icon('next')}`,'entry')).join('')}</section>`
}
function detailsFor(s){
 const pending=incomplete(db.rows,[s])
 if(!pending.length)return home()
 page='details'
 show(`<h1>Beschwerde erfasst</h1>${reminders(pending)}${btn('home','Später ergänzen','soft')}`)
}

