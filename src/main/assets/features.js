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
 return JSON.stringify([draft.local,draft.note,draft.name||'',draft.level,draft.duration,draft.photo,draft.items,draft.dish||'',draft.extracted,draft.qa,draft.detected,draft.recipeId,!!draft.complete])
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
 ${db.recipes.map(r=>btn('recipe:'+r.id,`<span class="badge">${icon('m')}</span><span class="grow"><b>${esc(r.name)}</b><small>${esc(r.items.join(', '))}</small>${!r.manualOnly?'<small>Automatisch verwenden</small>':''}</span>${icon('next')}`,'entry')).join('')}`,true)
}
function recipeFields(){
 return {name:$('#recipeName').value.trim(),items:foods($('#ingredients').value),auto:$('#auto').checked,manualOnly:!$('#auto').checked}
}
function recipeEditor(r,fromMeal=false){
 if(fromMeal)capture()
 recipeDraft={id:r?.id||uuid(),fromMeal}
 page='recipe'
 show(header('Rezepte')+`<h1>${r?'Rezept bearbeiten':'Neues Rezept'}</h1>
 <label>Rezeptname<input id="recipeName" value="${esc(r?.name||(fromMeal?draft.dish:''))}" placeholder="z. B. Lasagne"></label>
 <label>Zutaten<textarea id="ingredients" placeholder="Durch Kommas trennen">${esc((r?.items||(fromMeal?draft.items:[])).join(', '))}</textarea></label>
 <label class="row"><input type="checkbox" id="auto" ${!r?.manualOnly?'checked':''}>Bei passender Fotoerkennung automatisch verwenden</label>
 <p>Bei eindeutiger Zuordnung übernimmt die App diese Zutaten. Gespeicherte Mahlzeiten bleiben unverändert.</p>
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
 draft.recipeId=r.id
 draft.manualRecipe=true
 draft.dish=r.name
 draft.items=[...r.items]
 draft.raw=draft.items.join(', ')
 delete draft.hint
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
let lookupToken,autoUpdate
function refreshModels(){
 const k=$('#key').value.trim()
 if(!k&&!Device.hasKey(provider))return toast('Bitte API-Schlüssel eingeben.')
 lookupToken=uuid()
 $('#modelStatus').textContent='Modellliste wird geladen …'
 Device.listModels(provider,k,lookupToken)
}
function modelResponse(type,data){
 if(page!=='config'||!lookupToken)return
 if(type==='modelError'+lookupToken)$('#modelStatus').textContent=data
 if(type!=='models'+lookupToken)return
 const list=JSON.parse(data)
 const current=$('#model').value
 const menu=$('#modelList')
 if(!list.length){$('#modelStatus').textContent='Keine Modelle gefunden. Modell-ID von Hand eintragen.';return}
 menu.innerHTML='<option value="">Modell auswählen …</option>'+options(list,current)+'<option value="@">Eigene Modell-ID</option>'
 menu.value=list.includes(current)?current:''
 $('#manual').hidden=list.includes(current)
 $('#modelStatus').textContent=list.length+' Modelle vom Anbieter. Bildunterstützung und verfügbares Guthaben sind nicht garantiert.'
}
function refine(error=''){
 capture()
 const el=document.createElement('dialog')
 el.id='refinement'
 el.innerHTML=`<h2>Refine</h2><p>${esc(error||'Ergänze, was auf dem Foto nicht eindeutig ist.')}</p>
 ${(draft.qa||[]).map((q,i)=>`<label>${esc(q.q)}<textarea id="q${i}" placeholder="Deine Antwort">${esc(q.a)}</textarea></label>`).join('')}
 <label>Weitere Korrekturen<textarea id="correction" placeholder="Was soll geändert werden?">${esc(draft.note)}</textarea></label>
 <small>Foto und Angaben an ${names[db.p]} senden. ${previous?'Der Eintrag wird bei Erfolg direkt gespeichert.':'Der Entwurf wird direkt aktualisiert.'}</small>
 ${btn('submitRefine',error?'Erneut versuchen':'Antworten senden','primary')}${btn('cancelModal','Schließen','soft')}`
 dialogAction=submit=>{
  if(!submit)return
  draft.qa?.forEach((q,i)=>q.a=el.querySelector('#q'+i).value.trim())
  $('#note').value=el.querySelector('#correction').value
  preview(true,true)
 }
 document.body.append(el)
 el.oncancel=e=>{e.preventDefault();closeModal(false)}
 el.showModal()
}
function refineFailure(message){
 if(request.refining)refine(message+' Deine Antworten bleiben erhalten.')
 else toast(message)
}
function handleUpdate(type,data){
 if(type==='newVersion'){
  if($('dialog')||busy||working||!['home','config'].includes(page)){autoUpdate=data;return}
  autoUpdate=null
  modal('Update verfügbar','Bauchgefühl '+data+' ist verfügbar. Möchtest du die Versionshinweise auf GitHub ansehen?','Hinweise lesen',yes=>{
   if(yes)Device.releaseNotes()
  })
 }else toast(data)
}
function recipeMenu(d){
 const list=[...db.recipes].sort((a,b)=>a.name.localeCompare(b.name,'de'))
 if(!list.length)return ''
 return `<label>Rezept<select id="mealRecipe"><option value="">Ohne Rezept</option>${list.map(r=>`<option value="${esc(r.id)}" ${r.id===d.recipeId?'selected':''}>${esc(r.name)}</option>`).join('')}</select></label>`
}
function chooseRecipe(id){
 capture()
 const selected=db.recipes.find(r=>r.id===id)
 if(!selected){
  delete draft.recipeId
  delete draft.manualRecipe
  delete draft.hint
  toast('Zuordnung entfernt. Zutaten bleiben erhalten.')
  return
 }
 const apply=()=>{
  applyRecipe(selected)
  $('#dish').value=draft.dish
  $('#items').value=draft.raw
  $('.suggestion')?.remove()
  $('#mealRecipe').value=selected.id
 }
 if(!draft.items.length||signature(draft.items)===signature(selected.items))return apply()
 modal('Zutaten ersetzen?', 'Die Zutaten dieser Mahlzeit durch „'+selected.name+'“ ersetzen?','Übernehmen',yes=>{
  if(yes)apply()
  else $('#mealRecipe').value=draft.recipeId||''
 })
}

